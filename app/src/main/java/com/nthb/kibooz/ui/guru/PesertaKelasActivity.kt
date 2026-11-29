package com.nthb.kibooz.ui.guru

import android.app.Activity
import android.os.Bundle
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.nthb.kibooz.R
import com.nthb.kibooz.appContainer
import com.nthb.kibooz.data.remote.ApiResult
import com.nthb.kibooz.data.remote.ClassStudent
import com.nthb.kibooz.data.session.Role
import com.nthb.kibooz.ui.components.SNACKBAR_LONG_MILLIS
import com.nthb.kibooz.ui.components.showTimed
import com.nthb.kibooz.ui.theme.KiboozTheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class PesertaKelasActivity : AppCompatActivity() {

    private val teacherTexts by lazy { ClassTeacherTexts.of(this) }

    private val viewModel: PesertaKelasViewModel by viewModels {
        PesertaKelasViewModel.Factory(
            appContainer.classRepository,
            appContainer.leaderboardRepository,
            appContainer.authRepository,
            appContainer.classManagementRepository,
            appContainer.chatRepository
        )
    }

    private var classId: String? = null
    private var namaKelas: String = ""
    private var headerTitle: String = ""

    // Kartu permintaan pindah, null selama bukan guru atau kelasnya belum diketahui
    private var moveCard by mutableStateOf<PesertaMoveCard?>(null)

    private val snackbarHostState = SnackbarHostState()
    private var snackbarJob: Job? = null

    private val moveRequestsLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val id = classId
        if (result.resultCode == Activity.RESULT_OK && !id.isNullOrBlank()) {
            viewModel.loadPeserta(id, namaKelas)
            refreshPendingMoveCard(id)
        }
    }

    // Dibuat sekali, supaya layar tidak menggambar ulang isinya hanya karena objek aksi baru
    private val actions by lazy {
        PesertaActions(
            onBack = ::finish,
            onMenu = ::showNisnSummary,
            onMoveRequests = ::openMoveRequests,
            onStudent = { showStudentOptionsDialog(it, viewModel.uiState.value) },
            onNisn = { onStudentNisnClicked(it, viewModel.uiState.value) }
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val rombelName = intent.getStringExtra("ROMBEL_NAME")?.takeIf { it.isNotBlank() }
            ?: intent.getStringExtra("CHILD_CLASS_NAME")?.takeIf { it.isNotBlank() }
        namaKelas = rombelName.orEmpty()
        headerTitle = rombelName
            ?: intent.getStringExtra("NAMA_KELAS")?.takeIf { it.isNotBlank() }
            ?: "Daftar Peserta"
        classId = intent.getStringExtra("CLASS_ID")
        val initialTeacherNames = intent.getStringArrayExtra("TEACHER_NAMES")?.filter { it.isNotBlank() }.orEmpty()
        val initialTeacherAvatarUrl = intent.getStringExtra("TEACHER_AVATAR_URL")?.takeIf { it.isNotBlank() }

        val sessionUser = appContainer.authRepository.session.value?.user
        val isTeacher = sessionUser?.role == Role.GURU

        setupMoveRequestsSection(isTeacher)

        setContent {
            KiboozTheme {
                val state by viewModel.uiState.collectAsStateWithLifecycle()
                PesertaKelasScreen(
                    state = state,
                    fallbackTitle = headerTitle,
                    teacherHeadline = teacherTexts.headline(state.teacherNames),
                    teacherRole = teacherTexts.subtitle(state.teacherNames.size, state.className),
                    moveCard = moveCard,
                    avatarLoader = appContainer.avatarLoader,
                    snackbarHostState = snackbarHostState,
                    actions = actions
                )
            }
        }

        observeActionMessages()

        viewModel.loadPeserta(classId, namaKelas, initialTeacherNames, initialTeacherAvatarUrl)
    }

    private fun refreshPendingMoveCard(targetClassId: String) {
        lifecycleScope.launch {
            val res = appContainer.moveRequestRepository.classMoveRequests(targetClassId)
            if (res is ApiResult.Success) {
                val count = res.data.size
                moveCard = if (count > 0) {
                    PesertaMoveCard(
                        getString(R.string.guru_pindah_cek_jumlah, count),
                        getString(R.string.peserta_ui_pindah_sub_jumlah, count)
                    )
                } else {
                    PesertaMoveCard(getString(R.string.guru_pindah_cek), getString(R.string.peserta_ui_pindah_sub_kosong))
                }
            }
        }
    }

    private fun setupMoveRequestsSection(isTeacher: Boolean) {
        val id = classId
        if (isTeacher && !id.isNullOrBlank()) {
            moveCard = PesertaMoveCard(getString(R.string.guru_pindah_cek), getString(R.string.peserta_ui_pindah_sub_awal))
            refreshPendingMoveCard(id)
        }
    }

    private fun openMoveRequests() {
        val id = classId?.takeIf { it.isNotBlank() } ?: return
        val currentTitle = viewModel.uiState.value.className.takeIf { it.isNotBlank() } ?: headerTitle
        moveRequestsLauncher.launch(PermintaanPindahKelasActivity.intent(this, id, currentTitle))
    }

    private fun observeActionMessages() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state ->
                    state.actionMessage?.let { msg ->
                        showSnackbar(formatActionMessage(msg))
                        viewModel.actionMessageShown()
                    }
                }
            }
        }
    }

    /** Pesan baru menggantikan yang sedang tampil, dan hilang sendiri seperti Snackbar Material. */
    private fun showSnackbar(message: String) {
        snackbarJob?.cancel()
        snackbarJob = lifecycleScope.launch {
            snackbarHostState.showTimed(this@PesertaKelasActivity, message, SNACKBAR_LONG_MILLIS)
        }
    }

    private fun formatActionMessage(msg: PesertaMessage): String = when (msg.resId) {
        R.string.peserta_nisn_sukses_verif_geser -> getString(msg.resId, msg.studentName.orEmpty(), msg.count)
        R.string.peserta_nisn_sukses_verif,
        R.string.peserta_nisn_sukses_batal,
        R.string.peserta_keluarkan_sukses -> getString(msg.resId, msg.studentName.orEmpty())
        else -> getString(msg.resId)
    }

    private fun showStudentOptionsDialog(student: ClassStudent, state: PesertaUiState) {
        if (state.busyStudentId != null) return
        if (state.classArchived) {
            showSnackbar(getString(R.string.error_class_archived))
            return
        }

        val needsInput = needsNisnInput(student)
        val nisnLabel: CharSequence = when {
            needsInput -> getString(R.string.peserta_opsi_nisn_kosong)
            student.nisnVerified -> getString(R.string.peserta_opsi_batal_nisn, student.nisn)
            else -> getString(R.string.peserta_opsi_verifikasi_nisn, student.nisn)
        }
        val kickText = SpannableString(getString(R.string.peserta_opsi_keluarkan)).apply {
            setSpan(
                ForegroundColorSpan(ContextCompat.getColor(this@PesertaKelasActivity, R.color.kibooz_red_danger)),
                0,
                length,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )
        }

        AlertDialog.Builder(this)
            .setTitle(getString(R.string.peserta_opsi_judul, student.fullName))
            .setItems(arrayOf(nisnLabel, kickText)) { _, which ->
                when (which) {
                    0 -> onStudentNisnClicked(student, state)
                    1 -> confirmRemoveStudent(student)
                }
            }
            .setNegativeButton(R.string.batal, null)
            .show()
    }

    private fun confirmRemoveStudent(student: ClassStudent) {
        val dialog = AlertDialog.Builder(this)
            .setTitle(getString(R.string.peserta_keluarkan_judul, student.fullName))
            .setMessage(getString(R.string.peserta_keluarkan_pesan, student.fullName))
            .setPositiveButton(R.string.peserta_keluarkan_ya) { _, _ ->
                viewModel.removeStudent(student)
            }
            .setNegativeButton(R.string.batal, null)
            .show()

        dialog.getButton(AlertDialog.BUTTON_POSITIVE)
            ?.setTextColor(ContextCompat.getColor(this, R.color.kibooz_red_danger))
    }

    private fun onStudentNisnClicked(student: ClassStudent, state: PesertaUiState) {
        if (state.busyStudentId != null) return
        if (state.classArchived) {
            showSnackbar(getString(R.string.error_class_archived))
            return
        }

        val needsInput = needsNisnInput(student)
        when {
            needsInput -> {
                AlertDialog.Builder(this)
                    .setTitle(R.string.peserta_nisn_dialog_kosong_judul)
                    .setMessage(getString(R.string.peserta_nisn_dialog_kosong_pesan, student.fullName))
                    .setPositiveButton(android.R.string.ok, null)
                    .show()
            }
            student.nisnVerified -> {
                AlertDialog.Builder(this)
                    .setTitle(getString(R.string.peserta_nisn_dialog_batal_judul, student.fullName))
                    .setMessage(getString(R.string.peserta_nisn_dialog_batal_pesan, student.nisn))
                    .setPositiveButton(R.string.peserta_nisn_dialog_batal_ya) { _, _ ->
                        viewModel.unverifyStudentNisn(student)
                    }
                    .setNegativeButton(R.string.batal, null)
                    .show()
            }
            else -> {
                AlertDialog.Builder(this)
                    .setTitle(getString(R.string.peserta_nisn_dialog_verif_judul, student.fullName))
                    .setMessage(getString(R.string.peserta_nisn_dialog_verif_pesan, student.nisn))
                    .setPositiveButton(R.string.peserta_nisn_dialog_verif_ya) { _, _ ->
                        viewModel.verifyStudentNisn(student)
                    }
                    .setNegativeButton(R.string.batal, null)
                    .show()
            }
        }
    }

    private fun showNisnSummary() {
        val state = viewModel.uiState.value
        val counts = nisnCounts(state.students)
        val title = state.className.ifBlank { headerTitle }
        AlertDialog.Builder(this)
            .setTitle(R.string.peserta_nisn_ringkasan_judul)
            .setMessage(getString(R.string.peserta_nisn_ringkasan_isi, title, counts.verified, counts.pending, counts.needsInput))
            .setPositiveButton(android.R.string.ok, null)
            .show()
    }
}
