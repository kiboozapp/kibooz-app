package com.nthb.kibooz.ui.guru

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import com.nthb.kibooz.R
import com.nthb.kibooz.appContainer
import com.nthb.kibooz.data.remote.ApiResult
import com.nthb.kibooz.data.remote.VideoItem
import com.nthb.kibooz.data.session.Role
import com.nthb.kibooz.ui.theme.KiboozTheme
import java.util.Date
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Layar daftar video pembelajaran kelas. Guru dapat menambah, mengubah metadata, dan menghapus video. */
class VideoPembelajaranActivity : AppCompatActivity() {

    private var activeClassId: String? = null
    private var currentSubjectName: String = "Bahasa & Komunikasi"
    private var isTeacher: Boolean = false
    private var serverFetchSucceeded: Boolean = false
    private var seedingInProgress: Boolean = false

    private val loadedVideos = mutableListOf<VideoItem>()

    private var ui by mutableStateOf(VideoState(subject = currentSubjectName, isTeacher = false))

    // Dibuat sekali, supaya layar tidak menggambar ulang isinya hanya karena objek aksi baru
    private val actions by lazy {
        VideoActions(
            onBack = ::finish,
            onMenu = {
                Toast.makeText(this, "Opsi Video Kelas $currentSubjectName", Toast.LENGTH_SHORT).show()
            },
            onAdd = { showVideoFormDialog() },
            onSeed = ::onSeedClicked,
            onPlay = ::playVideo,
            onShare = { title, url -> shareVideo(title, url) },
            onEdit = { showVideoFormDialog(it) },
            onDelete = ::confirmDeleteVideo
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        currentSubjectName = intent.getStringExtra("NAMA_KELAS") ?: "Bahasa & Komunikasi"
        activeClassId = intent.getStringExtra("CLASS_ID")

        // Periksa peran pengguna untuk Role-Gating: Wali murid hanya menonton, Guru dapat mengelola video
        val sessionUser = appContainer.authRepository.session.value?.user
        isTeacher = sessionUser?.role == Role.GURU
        ui = VideoState(subject = currentSubjectName, isTeacher = isTeacher)

        setContent {
            KiboozTheme {
                VideoPembelajaranScreen(ui, actions)
            }
        }

        resolveClassAndLoadVideos()
    }

    private fun onSeedClicked() {
        val classId = activeClassId
        if (classId.isNullOrBlank()) {
            Toast.makeText(this, "Kelas belum tersedia, muat ulang halaman", Toast.LENGTH_SHORT).show()
        } else {
            seedStarterVideosToServer(classId, silent = false)
        }
    }

    private fun resolveClassAndLoadVideos() {
        val videoRepo = appContainer.videoRepository
        val classRepo = appContainer.classRepository

        lifecycleScope.launch {
            if (activeClassId.isNullOrBlank()) {
                val childrenRes = classRepo.children()
                if (childrenRes is ApiResult.Success) {
                    activeClassId = childrenRes.data.firstOrNull()?.classId
                }

                if (activeClassId.isNullOrBlank()) {
                    val teacherClasses = classRepo.teacherClasses()
                    if (teacherClasses is ApiResult.Success) {
                        activeClassId = teacherClasses.data.firstOrNull()?.id
                    }
                }
            }

            val classId = activeClassId
            val result = if (!classId.isNullOrBlank()) videoRepo.videos(classId) else null
            loadedVideos.clear()
            if (result is ApiResult.Success) {
                serverFetchSucceeded = true
                if (result.data.videos.isNotEmpty()) {
                    loadedVideos.addAll(result.data.videos)
                } else if (isTeacher && !classId.isNullOrBlank() && shouldAutoSeedClass(classId)) {
                    // Pertama kali Guru membuka kelas kosong: jadikan 3 video bawaan data resmi di server
                    seedStarterVideosToServer(classId, silent = true)
                    return@launch
                }
            } else {
                serverFetchSucceeded = false
            }
            renderVideoList()
        }
    }

    private fun seedPrefs() = getSharedPreferences(PREFS_SEED_NAME, Context.MODE_PRIVATE)

    private fun shouldAutoSeedClass(classId: String): Boolean =
        !seedPrefs().getBoolean(SEED_KEY_PREFIX + classId, false)

    private fun markClassSeeded(classId: String) {
        seedPrefs().edit().putBoolean(SEED_KEY_PREFIX + classId, true).apply()
    }

    /**
     * Menyimpan 3 video bawaan ke server via `POST /classes/{classId}/videos` agar tersimpan persisten,
     * dapat diedit maupun dihapus Guru, dan tetap ada saat Guru menambahkan video baru.
     */
    private fun seedStarterVideosToServer(classId: String, silent: Boolean) {
        if (seedingInProgress) return
        seedingInProgress = true
        ui = ui.copy(seeding = true)

        lifecycleScope.launch {
            val specs = StarterVideos.forSubject(currentSubjectName)
            var savedAny = false
            // Urutan terbalik dengan jeda tipis agar urutan `created_at DESC` server tampil #1, #2, #3
            specs.reversed().forEachIndexed { idx, spec ->
                if (idx > 0) delay(150L)
                val res = appContainer.videoRepository.createVideo(
                    classId = classId,
                    title = spec.title,
                    videoUrl = spec.videoUrl,
                    description = spec.description
                )
                if (res is ApiResult.Success) savedAny = true
            }

            if (savedAny) {
                markClassSeeded(classId)
                val refreshed = appContainer.videoRepository.videos(classId)
                loadedVideos.clear()
                if (refreshed is ApiResult.Success) {
                    loadedVideos.addAll(refreshed.data.videos)
                }
                if (!silent) {
                    Toast.makeText(
                        this@VideoPembelajaranActivity,
                        "3 video bawaan berhasil disimpan ke kelas!",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            } else if (!silent) {
                Toast.makeText(
                    this@VideoPembelajaranActivity,
                    "Gagal menyimpan video bawaan ke server",
                    Toast.LENGTH_SHORT
                ).show()
            }

            ui = ui.copy(seeding = false)
            seedingInProgress = false
            renderVideoList()
        }
    }

    private fun renderVideoList() {
        ui = ui.copy(
            body = videoBody(loadedVideos.toList(), isTeacher, serverFetchSucceeded) {
                starterCards(
                    subject = currentSubjectName,
                    now = Date(),
                    today = { getString(R.string.video_ui_diunggah_hari_ini, it) },
                    twoDays = { getString(R.string.video_ui_diunggah_2_hari, it) },
                    fiveDays = { getString(R.string.video_ui_diunggah_5_hari, it) }
                )
            }
        )
    }

    private fun playVideo(url: String, title: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: Exception) {
            Toast.makeText(this, "Membuka video: $title", Toast.LENGTH_SHORT).show()
        }
    }

    private fun showVideoFormDialog(existing: VideoItem? = null) {
        val classId = activeClassId
        if (classId.isNullOrBlank()) {
            Toast.makeText(this, "Kelas belum tersedia, muat ulang halaman", Toast.LENGTH_SHORT).show()
            return
        }

        val density = resources.displayMetrics.density
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding((24 * density).toInt(), (16 * density).toInt(), (24 * density).toInt(), 0)
        }

        val etTitle = EditText(this).apply {
            hint = "Judul Video (cth. Belajar Berhitung)"
            setSingleLine()
            setText(existing?.title.orEmpty())
        }
        val etUrl = EditText(this).apply {
            hint = "Alamat URL Video (https://...)"
            setSingleLine()
            setText(existing?.videoUrl.orEmpty())
            if (existing != null) {
                isEnabled = false
                alpha = 0.65f
            }
        }
        val etDesc = EditText(this).apply {
            hint = if (existing != null) "Deskripsi Singkat (kosongkan untuk hapus)" else "Deskripsi Singkat (opsional)"
            setSingleLine()
            setText(existing?.description.orEmpty())
        }

        container.addView(etTitle)
        container.addView(etUrl)
        if (existing != null) {
            val urlNote = TextView(this).apply {
                text = "URL video tidak dapat diubah setelah ditambahkan"
                textSize = 11f
                setTextColor(Color.parseColor("#75718E"))
            }
            container.addView(urlNote)
        }
        container.addView(etDesc)

        val dialog = AlertDialog.Builder(this)
            .setTitle(if (existing == null) "Tambah Video Pembelajaran" else "Edit Video Pembelajaran")
            .setView(container)
            .setPositiveButton(if (existing == null) "Unggah" else "Simpan", null)
            .setNegativeButton("Batal", null)
            .create()

        dialog.setOnShowListener {
            val submitBtn = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
            submitBtn.setOnClickListener {
                val title = etTitle.text.toString().trim()
                val url = etUrl.text.toString().trim()
                val desc = etDesc.text.toString().trim()

                if (title.isBlank()) {
                    Toast.makeText(this, "Judul video wajib diisi", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                if (existing == null) {
                    if (url.isBlank() || !url.startsWith("https://", ignoreCase = true)) {
                        Toast.makeText(this, "URL video wajib diawali https://", Toast.LENGTH_SHORT).show()
                        return@setOnClickListener
                    }
                    submitBtn.isEnabled = false
                    lifecycleScope.launch {
                        val result = appContainer.videoRepository.createVideo(
                            classId = classId,
                            title = title,
                            videoUrl = url,
                            description = desc.ifBlank { null }
                        )
                        submitBtn.isEnabled = true
                        handleVideoMutationResult(result, "Video berhasil ditambahkan!", dialog) { saved ->
                            markClassSeeded(classId)
                            loadedVideos.add(0, saved)
                        }
                    }
                } else {
                    submitBtn.isEnabled = false
                    lifecycleScope.launch {
                        val result = appContainer.videoRepository.updateVideo(
                            classId = classId,
                            videoId = existing.id,
                            title = title,
                            description = desc
                        )
                        submitBtn.isEnabled = true
                        handleVideoMutationResult(result, "Video berhasil diperbarui!", dialog) { updated ->
                            val idx = loadedVideos.indexOfFirst { it.id == updated.id }
                            if (idx >= 0) loadedVideos[idx] = updated else loadedVideos.add(0, updated)
                        }
                    }
                }
            }
        }
        dialog.show()
    }

    private fun handleVideoMutationResult(
        result: ApiResult<VideoItem>,
        successMessage: String,
        dialog: AlertDialog,
        onSuccess: (VideoItem) -> Unit
    ) {
        when (result) {
            is ApiResult.Success -> {
                onSuccess(result.data)
                renderVideoList()
                Toast.makeText(this, successMessage, Toast.LENGTH_SHORT).show()
                dialog.dismiss()
            }
            is ApiResult.Failure -> Toast.makeText(this, result.message, Toast.LENGTH_SHORT).show()
            is ApiResult.NetworkError -> Toast.makeText(this, "Koneksi internet bermasalah", Toast.LENGTH_SHORT).show()
        }
    }

    private fun confirmDeleteVideo(video: VideoItem) {
        val classId = activeClassId ?: return
        AlertDialog.Builder(this)
            .setTitle("Hapus Video?")
            .setMessage("Video \"${video.title}\" akan dihapus dari daftar kelas ini.")
            .setPositiveButton("Hapus") { _, _ ->
                lifecycleScope.launch {
                    when (val result = appContainer.videoRepository.deleteVideo(classId, video.id)) {
                        is ApiResult.Success -> {
                            loadedVideos.removeAll { it.id == video.id }
                            renderVideoList()
                            Toast.makeText(this@VideoPembelajaranActivity, "Video berhasil dihapus", Toast.LENGTH_SHORT).show()
                        }
                        is ApiResult.Failure -> Toast.makeText(this@VideoPembelajaranActivity, result.message, Toast.LENGTH_SHORT).show()
                        is ApiResult.NetworkError -> Toast.makeText(this@VideoPembelajaranActivity, "Koneksi internet bermasalah", Toast.LENGTH_SHORT).show()
                    }
                }
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun shareVideo(title: String, url: String? = null) {
        val shareIntent = Intent().apply {
            action = Intent.ACTION_SEND
            val text = if (url != null) "Tonton video pembelajaran Kibooz: $title\n$url" else "Tonton video pembelajaran Kibooz: $title"
            putExtra(Intent.EXTRA_TEXT, text)
            type = "text/plain"
        }
        startActivity(Intent.createChooser(shareIntent, "Bagikan Video Pembelajaran"))
    }

    private companion object {
        const val PREFS_SEED_NAME = "kibooz_video_starter_seed"
        const val SEED_KEY_PREFIX = "seeded_"
    }
}
