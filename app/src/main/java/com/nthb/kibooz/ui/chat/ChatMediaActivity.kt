package com.nthb.kibooz.ui.chat

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.ImageView
import android.widget.MediaController
import android.widget.VideoView
import androidx.activity.compose.setContent
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.nthb.kibooz.BuildConfig
import com.nthb.kibooz.R
import com.nthb.kibooz.appContainer
import com.nthb.kibooz.data.remote.CHAT_MEDIA_VIDEO
import com.nthb.kibooz.data.remote.ChatMessage
import com.nthb.kibooz.ui.theme.KiboozTheme

/**
 * Satu foto atau video lampiran chat dalam layar penuh. Video diputar [android.widget.VideoView] di dalam
 * aplikasi, supaya alamat bertanda tangan tidak dibagikan ke aplikasi lain.
 */
class ChatMediaActivity : AppCompatActivity() {

    private var ui by mutableStateOf(ChatMediaUi())

    /** Pemutar video yang sedang tampil, atau null selama belum ada atau untuk foto. */
    private var videoView: VideoView? = null

    /** Mengisi foto ke ImageView yang dibuat layar, diset oleh [showPhoto]. */
    private var photoHost: (ImageView) -> Unit = {}

    /** Menyiapkan VideoView yang dibuat layar, diset oleh [showVideo]. */
    private var videoHost: (VideoView) -> Unit = {}

    /** Posisi putar video, dipertahankan saat layar diputar atau ditinggal sebentar. */
    private var positionMillis = 0

    /** False setelah orang menjeda atau videonya selesai, supaya tidak berbunyi sendiri saat layar kembali. */
    private var autoPlay = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val url = intent.getStringExtra(EXTRA_URL)
        val key = intent.getStringExtra(EXTRA_KEY)
        if (url == null || key == null) {
            finish()
            return
        }

        positionMillis = savedInstanceState?.getInt(STATE_POSITION) ?: 0
        autoPlay = savedInstanceState?.getBoolean(STATE_AUTO_PLAY, true) ?: true

        setContent {
            KiboozTheme {
                ChatMediaScreen(
                    ui = ui,
                    onBack = ::finish,
                    onPhotoView = { photoHost(it) },
                    onVideoView = { videoHost(it) }
                )
            }
        }

        if (intent.getStringExtra(EXTRA_KIND) == CHAT_MEDIA_VIDEO) showVideo(url) else showPhoto(key, url)
    }

    override fun onPause() {
        // Durasi negatif berarti video belum siap, jadi keadaan yang tersimpan tidak ditimpa
        videoView?.let { view ->
            val duration = view.duration
            if (duration > 0) {
                autoPlay = view.isPlaying
                val position = view.currentPosition
                positionMillis = if (position < duration - END_MARGIN_MILLIS) position else 0
            }
        }
        super.onPause()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(STATE_POSITION, positionMillis)
        outState.putBoolean(STATE_AUTO_PLAY, autoPlay)
    }

    private fun showPhoto(key: String, url: String) {
        ui = ui.copy(title = R.string.chat_pratinjau_foto, showPhoto = true)
        photoHost = { view ->
            appContainer.chatMediaLoader.showPhoto(view, key, url, full = true) { loaded ->
                ui = ui.copy(loading = false)
                // Gambar kecil yang sudah tersimpan tetap tampil walaupun yang besar gagal
                if (!loaded && view.drawable == null) showError(R.string.chat_foto_gagal_dibuka)
            }
        }
    }

    private fun showVideo(url: String) {
        ui = ui.copy(title = R.string.chat_pratinjau_video)
        // Alamat tanpa TLS ditolak selagi API memakai TLS, sama seperti pada unduhan foto
        if (url.startsWith("http://", ignoreCase = true) && BuildConfig.API_BASE_URL.startsWith("https://")) {
            showError(R.string.chat_video_gagal)
            return
        }
        ui = ui.copy(showVideo = true)

        videoHost = { view ->
            videoView = view
            val controls = MediaController(this)
            controls.setAnchorView(view)
            view.setMediaController(controls)
            view.setOnPreparedListener {
                ui = ui.copy(loading = false)
                view.seekTo(positionMillis)
                if (autoPlay) view.start()
                controls.show()
            }
            view.setOnErrorListener { _, _, _ ->
                showError(R.string.chat_video_gagal)
                true
            }
            view.setVideoURI(Uri.parse(url))
        }
    }

    private fun showError(@StringRes message: Int) {
        ui = ui.copy(loading = false, error = message)
    }

    companion object {
        private const val EXTRA_KIND = "KIND"
        private const val EXTRA_URL = "URL"
        private const val EXTRA_KEY = "CACHE_KEY"
        private const val STATE_POSITION = "POSITION"
        private const val STATE_AUTO_PLAY = "AUTO_PLAY"
        private const val END_MARGIN_MILLIS = 500

        /** Membuka lampiran [message], yang harus punya lampiran. */
        fun intent(context: Context, message: ChatMessage): Intent =
            Intent(context, ChatMediaActivity::class.java)
                .putExtra(EXTRA_KIND, message.media?.kind)
                .putExtra(EXTRA_URL, message.media?.url)
                .putExtra(EXTRA_KEY, message.mediaCacheKey())
    }
}
