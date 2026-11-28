package com.nthb.kibooz.ui.camera

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.nthb.kibooz.R
import com.nthb.kibooz.appContainer
import com.nthb.kibooz.model.ScannedStudentMood
import com.nthb.kibooz.ui.guru.DashboardGuruActivity
import com.nthb.kibooz.ui.theme.KiboozTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class ReviewScanMoodActivity : AppCompatActivity() {

    private val studentList = mutableStateListOf<ScannedStudentMood>()

    private val viewModel: ReviewMoodViewModel by viewModels { ReviewMoodViewModel.Factory(appContainer.moodRepository) }
    private val roster: ReviewRosterViewModel by viewModels {
        ReviewRosterViewModel.Factory(appContainer.classRepository, intent.getStringExtra(EXTRA_CLASS_ID))
    }
    private val classId: String? get() = intent.getStringExtra(EXTRA_CLASS_ID)

    private var saving = false
    private var retryInSeconds: Int? = null

    // Hitungan di layar. Baris diubah langsung oleh pilihan mood, jadi hitungannya disusun ulang setiap perubahan
    private var summary by mutableStateOf(ReviewSummary())

    private val snackbarHostState = SnackbarHostState()
    private var snackbarJob: Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val dateFormat = SimpleDateFormat("EEEE, d MMMM yyyy", Locale("id", "ID"))
        val date = dateFormat.format(Date())

        loadScannedData()
        updateSummaryStats()

        setContent {
            KiboozTheme {
                ReviewScanMoodScreen(
                    date = date,
                    summary = summary,
                    students = studentList,
                    snackbarHostState = snackbarHostState,
                    onBack = ::finish,
                    // Kembali ke kamera untuk memindai ulang
                    onRescan = ::finish,
                    // Siswa yang terlewat dipilih dari daftar kelas yang sebenarnya (id dari server), bukan dari nama yang diketik
                    onAddStudent = ::addMissedStudent,
                    onConfirmAll = ::confirmAndSaveAll,
                    onMoodChanged = ::updateSummaryStats,
                    onConfirmed = ::updateSummaryStats,
                    onDelete = ::showDeleteConfirmationDialog
                )
            }
        }

        observeSaveState()
    }

    private fun loadScannedData() {
        // Hanya hasil dari kamera yang ditampilkan. Tanpa hasil, layar menampilkan keadaan kosong
        @Suppress("DEPRECATION")
        val passedList = intent.getSerializableExtra(EXTRA_STUDENTS) as? ArrayList<ScannedStudentMood>

        if (!passedList.isNullOrEmpty()) {
            // Satu baris untuk tiap siswa. Id yang sama membuat kunci baris di layar bentrok
            studentList.addAll(passedList.distinctBy { it.id })
        }
    }

    private fun addMissedStudent() {
        val state = roster.state.value
        when {
            state.error != null -> {
                showSnackbar(state.error, SnackbarDuration.Long) { roster.load() }
                roster.errorShown()
            }
            !state.loaded -> Toast.makeText(this, R.string.review_tambah_memuat, Toast.LENGTH_SHORT).show()
            else -> {
                val listed = studentList.map { it.id }.toSet()
                if (roster.addable(listed).isEmpty()) {
                    Toast.makeText(this, R.string.review_tambah_semua_ada, Toast.LENGTH_SHORT).show()
                    return
                }
                StudentPickerDialog.show(this, state.students, isTaken = { it.id in listed }) { student -> askMood(student) }
            }
        }
    }

    /** Guru memilih mood siswa yang ditambahkan. Tidak ada nilai bawaan supaya tidak ada mood yang tersimpan tanpa dipilih. */
    private fun askMood(student: Student) {
        val labels = REVIEW_MOOD_LABELS
        MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.review_tambah_pilih_mood, student.name))
            .setItems(labels.map(::reviewMoodText).toTypedArray()) { _, which ->
                studentList += manualRow(student, labels[which], R.drawable.img_avatar_siswa)
                updateSummaryStats()
                Toast.makeText(this, getString(R.string.review_tambah_berhasil, student.name), Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton(R.string.konsen_batal, null)
            .show()
    }

    private fun updateSummaryStats() {
        summary = ReviewSummary(
            total = studentList.size,
            unconfirmed = studentList.count { it.needsConfirmation() },
            counts = REVIEW_MOOD_LABELS.associateWith { label -> studentList.count { it.currentMood == label } },
            saving = saving,
            retryInSeconds = retryInSeconds
        )
    }

    private fun showDeleteConfirmationDialog(student: ScannedStudentMood) {
        MaterialAlertDialogBuilder(this)
            .setTitle("Hapus dari Daftar Scan?")
            .setMessage("Data emosi ${student.studentName} akan dihapus dari sesi review ini.")
            .setPositiveButton("Hapus") { _, _ ->
                studentList.removeAll { it.id == student.id }
                updateSummaryStats()
                Toast.makeText(this, "${student.studentName} dihapus dari daftar", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun confirmAndSaveAll() {
        MaterialAlertDialogBuilder(this)
            .setTitle("Simpan Data Presensi Mood?")
            .setMessage("Seluruh data mood ${studentList.size} siswa akan disimpan ke statistik kelas dan dibagikan ke wali murid.")
            .setPositiveButton("Ya, Simpan") { _, _ -> viewModel.save(classId, studentList) }
            .setNegativeButton("Periksa Lagi", null)
            .show()
    }

    private fun observeSaveState() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect { state ->
                    saving = state.saving
                    retryInSeconds = state.retryInSeconds
                    updateSummaryStats()

                    state.savedCount?.let { count -> onSaved(count) }
                    state.error?.let { error -> showError(error, state.limitReachedFor) }
                }
            }
        }
    }

    private fun onSaved(count: Int) {
        Toast.makeText(this, getString(R.string.review_berhasil, count), Toast.LENGTH_LONG).show()

        // Navigasi tuntas kembali ke Dashboard Guru
        val intent = Intent(this, DashboardGuruActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        startActivity(intent)
        finish()
    }

    private fun showError(@StringRes errorRes: Int, limitReachedFor: List<String>) {
        val names = studentList.filter { it.id in limitReachedFor }.joinToString { it.studentName }
        val messageRes = if (names.isNotEmpty()) R.string.review_batas_siswa else errorRes
        val message = if (names.isNotEmpty()) getString(messageRes, names) else getString(messageRes)

        showSnackbar(message, SnackbarDuration.Indefinite) { viewModel.save(classId, studentList) }
        viewModel.errorShown()
    }

    private fun showSnackbar(@StringRes messageRes: Int, duration: SnackbarDuration, onRetry: () -> Unit) {
        showSnackbar(getString(messageRes), duration, onRetry)
    }

    /** Snackbar baru menggantikan yang lama, karena SnackbarHostState mengantrekan dan yang tanpa batas waktu menahan antrean. */
    private fun showSnackbar(message: String, duration: SnackbarDuration, onRetry: () -> Unit) {
        snackbarJob?.cancel()
        val retryLabel = getString(R.string.review_coba_lagi)
        snackbarJob = lifecycleScope.launch {
            val result = snackbarHostState.showSnackbar(
                message = message,
                actionLabel = retryLabel,
                // Snackbar Material lama bisa digeser untuk ditutup, jadi yang tanpa batas waktu diberi tombol tutup
                withDismissAction = duration == SnackbarDuration.Indefinite,
                duration = duration
            )
            if (result == SnackbarResult.ActionPerformed) onRetry()
        }
    }

    companion object {
        const val EXTRA_STUDENTS = "EXTRA_STUDENTS"
        const val EXTRA_CLASS_ID = "EXTRA_CLASS_ID"
    }
}
