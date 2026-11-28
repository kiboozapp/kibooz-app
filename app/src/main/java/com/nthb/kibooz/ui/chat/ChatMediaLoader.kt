package com.nthb.kibooz.ui.chat

import android.graphics.Bitmap
import android.util.LruCache
import android.widget.ImageView
import com.nthb.kibooz.R
import com.nthb.kibooz.data.remote.ApiResult
import com.nthb.kibooz.data.remote.CHAT_PHOTO_MAX_BYTES
import com.nthb.kibooz.data.remote.ChatStorage
import com.nthb.kibooz.util.decodeOrientedBitmap
import java.io.ByteArrayInputStream
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Memuat foto lampiran chat. Bitmap disimpan di memori menurut pesannya, bukan menurut alamatnya, karena alamat
 * bertanda tangan berganti di setiap jawaban server. Tidak ada yang ditulis ke disk. Hanya dipakai di main thread.
 */
class ChatMediaLoader(private val storage: ChatStorage) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val cache: LruCache<String, Bitmap> = object : LruCache<String, Bitmap>(MAX_CACHE_BYTES) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    /** Satu unduhan yang sedang jalan. [source] dan [load] diganti jika alamat yang lebih baru datang. */
    private class Download(var source: String, var load: suspend () -> Bitmap?) {
        lateinit var job: Deferred<Bitmap?>
    }

    /**
     * Unduhan yang sedang jalan menurut kunci fotonya, bukan menurut alamatnya, karena alamat bertanda tangan berganti
     * selagi unduhan berjalan. Dengan begitu satu foto tidak diambil dua kali sekaligus.
     */
    private val running = HashMap<String, Download>()

    /**
     * Menampilkan foto pesan [messageKey] di [target]. [onResult] menerima false jika fotonya gagal dimuat, dan
     * tidak dipanggil jika [target] sudah dipakai untuk foto lain. Dengan [full] foto didekode lebih besar, dan
     * gambar kecil yang tersimpan tampil dulu.
     */
    fun showPhoto(
        target: ImageView,
        messageKey: String,
        url: String,
        full: Boolean = false,
        onResult: (loaded: Boolean) -> Unit
    ) {
        val side = if (full) FULL_SIDE else THUMBNAIL_SIDE
        val placeholder = if (full) cache.get("$messageKey@$THUMBNAIL_SIDE") else null

        show(target, "$messageKey@$side", url, placeholder, onResult) {
            val bytes = (storage.download(url, MAX_DOWNLOAD_BYTES) as? ApiResult.Success)?.data
            bytes?.let { data ->
                withContext(Dispatchers.IO) { decodeOrientedBitmap(side) { ByteArrayInputStream(data) } }
            }
        }
    }

    /** True bila gambar kecil pesan [messageKey] sudah tersimpan, jadi tampil tanpa menunggu unduhan. */
    fun isCached(messageKey: String): Boolean = cache.get("$messageKey@$THUMBNAIL_SIDE") != null

    /** Menampilkan foto yang belum terkirim dari berkas sementaranya. */
    fun showFile(target: ImageView, file: File, onResult: (loaded: Boolean) -> Unit = {}) {
        show(target, file.absolutePath, file.absolutePath, null, onResult) {
            withContext(Dispatchers.IO) { decodeOrientedBitmap(THUMBNAIL_SIDE) { file.inputStream() } }
        }
    }

    /** Memastikan hasil unduhan yang datang terlambat tidak mengisi [target] lagi. */
    fun clear(target: ImageView) {
        target.setTag(R.id.tag_chat_media, null)
        target.setImageDrawable(null)
    }

    private fun show(
        target: ImageView,
        cacheKey: String,
        source: String,
        placeholder: Bitmap?,
        onResult: (loaded: Boolean) -> Unit,
        load: suspend () -> Bitmap?
    ) {
        target.setTag(R.id.tag_chat_media, cacheKey)
        cache.get(cacheKey)?.let {
            target.setImageBitmap(it)
            onResult(true)
            return
        }

        // setImageBitmap(null) tetap memasang drawable kosong, padahal layar memeriksa drawable yang null
        if (placeholder != null) target.setImageBitmap(placeholder) else target.setImageDrawable(null)
        val job = download(cacheKey, source, load)
        scope.launch {
            val bitmap = job.await()
            if (target.getTag(R.id.tag_chat_media) != cacheKey) return@launch

            if (bitmap != null) target.setImageBitmap(bitmap)
            onResult(bitmap != null)
        }
    }

    /** Memakai unduhan foto yang sedang jalan jika ada. Kalau gagal dan alamatnya sudah berganti, dicoba dengan yang baru. */
    private fun download(cacheKey: String, source: String, load: suspend () -> Bitmap?): Deferred<Bitmap?> {
        running[cacheKey]?.let {
            it.source = source
            it.load = load
            return it.job
        }

        val download = Download(source, load)
        running[cacheKey] = download
        val job = scope.async(start = CoroutineStart.LAZY) {
            try {
                var tried: String
                var bitmap: Bitmap?
                do {
                    tried = download.source
                    bitmap = download.load()
                } while (bitmap == null && download.source != tried)
                bitmap?.also { cache.put(cacheKey, it) }
            } finally {
                running.remove(cacheKey)
            }
        }
        download.job = job
        job.start()
        return job
    }

    private companion object {
        const val MAX_CACHE_BYTES = 24 * 1024 * 1024

        // Sisi sampel, hasil dekodenya paling besar hampir dua kali angka ini
        const val THUMBNAIL_SIDE = 480
        const val FULL_SIDE = 1280

        // Batas foto di server bisa diatur, jadi unduhan diberi kelonggaran
        const val MAX_DOWNLOAD_BYTES = CHAT_PHOTO_MAX_BYTES * 2
    }
}
