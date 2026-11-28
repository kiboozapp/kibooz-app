package com.nthb.kibooz.ui.wali

import android.content.Intent
import android.os.Bundle
import android.widget.EditText
import android.widget.FrameLayout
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
import com.nthb.kibooz.data.remote.MoveRequest
import com.nthb.kibooz.ui.camera.CameraScanSampahActivity
import com.nthb.kibooz.ui.components.WaliTab
import com.nthb.kibooz.ui.guru.DetailKelasActivity
import com.nthb.kibooz.ui.profile.ProfilWaliActivity
import com.nthb.kibooz.ui.theme.KiboozTheme
import com.nthb.kibooz.util.ClassCode
import com.nthb.kibooz.util.ClassNames
import kotlinx.coroutines.launch

/** Pengajuan pindah kelas yang menunggu untuk anak [studentId], yang bisa dibatalkan selama [cancelling] belum jalan. */
private data class PendingMove(val studentId: String, val request: MoveRequest, val cancelling: Boolean = false)

class RuangKelasWaliActivity : AppCompatActivity() {

    private var studentId: String? = null
    private var childClassName: String? = null
    private var childClassId: String? = null
    private var childJoinCode: String? = null

    private var subtitle by mutableStateOf<String?>(null)
    private var pendingMove by mutableStateOf<PendingMove?>(null)

    private val actions by lazy {
        RuangKelasWaliActions(
            onBack = ::finish,
            onJoin = ::showGabungKelasDialog,
            onCancelMove = { pendingMove?.let { confirmCancelMove(it.studentId, it.request) } },
            onSubject = { openDetailKelas(it.code, it.apiName) },
            onTab = ::openTab,
            onScan = { startActivity(Intent(this, CameraScanSampahActivity::class.java)) }
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        studentId = intent.getStringExtra(EXTRA_STUDENT_ID)

        setContent {
            KiboozTheme {
                RuangKelasWaliScreen(
                    subtitle = subtitle,
                    pending = pendingMove?.let { PendingMoveBanner(it.request.className, !it.cancelling) },
                    actions = actions
                )
            }
        }

        loadChildClassInfo()
    }

    private fun loadChildClassInfo() {
        lifecycleScope.launch {
            when (val dash = appContainer.waliRepository.dashboard()) {
                is ApiResult.Success -> {
                    val st = dash.data.student
                    studentId = st.id
                    childClassName = st.className
                    childClassId = st.classId
                    childJoinCode = st.joinCode?.takeIf { it.isNotBlank() }
                    val shortClass = ClassNames.stemOrFallback(st.className, st.className)
                    subtitle = getString(R.string.ruang_wali_subjudul_kelas, shortClass)
                    loadPendingMoveRequest(st.id)
                }
                else -> {}
            }
        }
    }

    private fun loadPendingMoveRequest(targetStudentId: String) {
        lifecycleScope.launch {
            when (val res = appContainer.moveRequestRepository.childMoveRequests(targetStudentId)) {
                is ApiResult.Success -> {
                    val pending = res.data.firstOrNull { it.status == "pending" }
                    pendingMove = pending?.let { PendingMove(targetStudentId, it) }
                }
                else -> Unit
            }
        }
    }

    private fun confirmCancelMove(targetStudentId: String, req: MoveRequest) {
        com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
            .setTitle("Batalkan Pengajuan Pindah?")
            .setMessage("Pengajuan pindah ke ${req.className} akan dibatalkan.")
            .setPositiveButton(R.string.pindah_kelas_batalkan) { _, _ ->
                cancelPendingMove(targetStudentId, req.id)
            }
            .setNegativeButton(R.string.batal, null)
            .show()
    }

    private fun cancelPendingMove(targetStudentId: String, requestId: String) {
        pendingMove = pendingMove?.copy(cancelling = true)
        lifecycleScope.launch {
            when (val res = appContainer.moveRequestRepository.cancelChildMoveRequest(targetStudentId, requestId)) {
                is ApiResult.Success -> {
                    pendingMove = null
                    Toast.makeText(this@RuangKelasWaliActivity, R.string.pindah_kelas_dibatalkan, Toast.LENGTH_SHORT).show()
                }
                is ApiResult.Failure -> {
                    pendingMove = pendingMove?.copy(cancelling = false)
                    if (res.errorCode == "MOVE_REQUEST_NOT_FOUND") {
                        pendingMove = null
                        loadChildClassInfo()
                    }
                    val msg = if (res.errorCode == "MOVE_REQUEST_NOT_FOUND") {
                        getString(R.string.error_move_request_not_found)
                    } else {
                        res.message ?: getString(R.string.error_unknown)
                    }
                    Toast.makeText(this@RuangKelasWaliActivity, msg, Toast.LENGTH_LONG).show()
                }
                is ApiResult.NetworkError -> {
                    pendingMove = pendingMove?.copy(cancelling = false)
                    Toast.makeText(this@RuangKelasWaliActivity, R.string.error_network, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    /** Semua tab menutup layar ini, dan tab Beranda hanya kembali ke dasbor. */
    private fun openTab(tab: WaliTab) {
        when (tab) {
            WaliTab.HOME -> Unit
            WaliTab.WASTE -> startActivity(Intent(this, StatistikSampahActivity::class.java))
            WaliTab.RANKING -> startActivity(Intent(this, LeaderboardActivity::class.java))
            WaliTab.PROFILE -> startActivity(Intent(this, ProfilWaliActivity::class.java))
        }
        finish()
    }

    private fun showGabungKelasDialog() {
        val input = EditText(this).apply {
            hint = "Contoh: K7M2QX4R"
            setSingleLine()
            setPadding(48, 24, 48, 24)
        }
        val container = FrameLayout(this).apply {
            setPadding(32, 16, 32, 0)
            addView(input)
        }

        AlertDialog.Builder(this)
            .setTitle("Ajukan Pindah Kelas Si Kecil")
            .setMessage("Anak hanya dapat terdaftar di 1 kelas aktif. Masukkan kode kelas tujuan dari wali kelas baru:")
            .setView(container)
            .setPositiveButton("Ajukan Pindah") { _, _ ->
                val raw = input.text.toString()
                val normalized = ClassCode.normalize(raw)
                when {
                    raw.isBlank() -> {
                        Toast.makeText(this, R.string.kelas_kode_kosong, Toast.LENGTH_SHORT).show()
                    }
                    normalized == null -> {
                        Toast.makeText(this, R.string.kelas_kode_tidak_valid, Toast.LENGTH_SHORT).show()
                    }
                    else -> {
                        submitMoveRequest(normalized)
                    }
                }
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun submitMoveRequest(classCode: String) {
        Toast.makeText(this, R.string.kelas_gabung_proses, Toast.LENGTH_SHORT).show()
        lifecycleScope.launch {
            val targetStudentId = studentId ?: run {
                when (val dash = appContainer.waliRepository.dashboard()) {
                    is ApiResult.Success -> {
                        val sid = dash.data.student.id
                        studentId = sid
                        sid
                    }
                    else -> null
                }
            }

            if (targetStudentId == null) {
                Toast.makeText(this@RuangKelasWaliActivity, R.string.kelas_gabung_siswa_tidak_ditemukan, Toast.LENGTH_SHORT).show()
                return@launch
            }

            when (val result = appContainer.waliRepository.requestMove(targetStudentId, classCode)) {
                is ApiResult.Success -> {
                    loadPendingMoveRequest(targetStudentId)
                    Toast.makeText(
                        this@RuangKelasWaliActivity,
                        getString(R.string.kelas_gabung_sukses, result.data.className),
                        Toast.LENGTH_LONG
                    ).show()
                }
                is ApiResult.Failure -> {
                    if (result.errorCode == "MOVE_REQUEST_PENDING") {
                        loadPendingMoveRequest(targetStudentId)
                    }
                    val (title, message) = when (result.errorCode) {
                        "MOVE_REQUEST_PENDING" -> "Pengajuan Masih Menunggu" to getString(R.string.kelas_gabung_menunggu)
                        "CLASS_CODE_NOT_FOUND" -> "Kode Kelas Tidak Ditemukan" to getString(R.string.kelas_gabung_kode_tidak_ditemukan)
                        "STUDENT_NOT_FOUND" -> "Siswa Tidak Ditemukan" to getString(R.string.kelas_gabung_siswa_tidak_ditemukan)
                        "ALREADY_IN_CLASS" -> "Sudah Terdaftar di Kelas Ini" to getString(R.string.error_already_in_class)
                        "CLASS_JOINING_CLOSED" -> "Pendaftaran Kelas Ditutup" to getString(R.string.anak_error_kelas_tutup)
                        "CLASS_FULL" -> "Kelas Sudah Penuh" to getString(R.string.error_class_full)
                        else -> "Gagal Mengajukan Pindah" to getString(R.string.kelas_gabung_gagal, result.message ?: result.errorCode ?: "Error")
                    }
                    com.google.android.material.dialog.MaterialAlertDialogBuilder(this@RuangKelasWaliActivity)
                        .setTitle(title)
                        .setMessage(message)
                        .setPositiveButton("Mengerti", null)
                        .show()
                }
                is ApiResult.NetworkError -> {
                    Toast.makeText(this@RuangKelasWaliActivity, R.string.error_network, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun openDetailKelas(kode: String, nama: String) {
        val intent = Intent(this, DetailKelasActivity::class.java).apply {
            putExtra("KODE_KELAS", ClassCode.fromServer(childJoinCode))
            putExtra("MAPEL_CODE", kode)
            putExtra("NAMA_KELAS", nama)
            putExtra("CLASS_ID", childClassId)
            putExtra("CHILD_CLASS_NAME", childClassName)
            studentId?.let { putExtra(EXTRA_STUDENT_ID, it) }
        }
        startActivity(intent)
    }

    companion object {
        const val EXTRA_STUDENT_ID = "EXTRA_STUDENT_ID"
    }
}
