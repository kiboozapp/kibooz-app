package com.nthb.kibooz.ui.guru

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.DialogInterface
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.accessibility.AccessibilityManager
import android.view.inputmethod.EditorInfo
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.annotation.StringRes
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.nthb.kibooz.R
import com.nthb.kibooz.appContainer
import com.nthb.kibooz.data.remote.ApiResult
import com.nthb.kibooz.data.remote.ClassSummary
import com.nthb.kibooz.data.remote.ServiceOutage
import com.nthb.kibooz.databinding.DialogTambahKelasBinding
import com.nthb.kibooz.ui.camera.CameraScanMoodActivity
import com.nthb.kibooz.ui.components.GuruTab
import com.nthb.kibooz.ui.profile.ProfilGuruActivity
import com.nthb.kibooz.ui.theme.KiboozTheme
import com.nthb.kibooz.util.ClassNames
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Ruang kelas Guru. Daftar kelas dan jumlah anaknya dari server, kode kelas dengan tombol salin, dan aksi kelas
 * (kode baru, buka atau tutup pendaftaran, arsip, pulihkan). Kelas yang diarsipkan tampil terpisah dan hanya
 * punya aksi pulihkan, karena server menolak perubahan lain dengan `CLASS_ARCHIVED`.
 */
class RuangKelasGuruActivity : AppCompatActivity() {

    private val viewModel: KelolaKelasViewModel by viewModels {
        KelolaKelasViewModel.Factory(appContainer.classManagementRepository)
    }

    private val moveRequestsLauncher = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            moveRefresh++
            viewModel.load()
        }
    }

    private var addDialog: AlertDialog? = null
    private var addDialogBinding: DialogTambahKelasBinding? = null

    private val snackbarHostState = SnackbarHostState()
    private var snackbarJob: Job? = null

    // Detik sampai percobaan otomatis berikutnya, null saat tidak ada gangguan
    private var outageSecondsLeft by mutableStateOf<Int?>(null)

    // Naik setiap kali jumlah permintaan pindah perlu dimuat ulang, misalnya setelah kembali dari layar permintaan
    private var moveRefresh by mutableIntStateOf(0)

    // Galat muat ulang yang sudah dijelaskan, supaya pesannya tidak muncul lagi di setiap perubahan state
    @StringRes private var announcedLoadError: Int? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            KiboozTheme {
                val state by viewModel.state.collectAsStateWithLifecycle()
                RuangKelasGuruScreen(
                    state = state,
                    outageSecondsLeft = outageSecondsLeft,
                    snackbarHostState = snackbarHostState,
                    moveRefresh = moveRefresh,
                    loadMoveCount = ::loadMoveCount,
                    actions = screenActions,
                    cardActions = cardActions
                )
            }
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.state.collect(::handleState) }
                launch { viewModel.state.map { it.outage }.distinctUntilChanged().collectLatest(::runOutageCountdown) }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Kembali dari layar lain bisa membawa jumlah anak yang baru
        val state = viewModel.state.value
        if (!state.loading && state.classes != null) viewModel.load()
    }

    override fun onDestroy() {
        addDialog?.setOnDismissListener(null)
        addDialog?.dismiss()
        super.onDestroy()
    }

    private fun openTab(tab: GuruTab) {
        when (tab) {
            GuruTab.HOME -> finish()
            GuruTab.STATS -> {
                startActivity(Intent(this, StatistikMoodActivity::class.java))
                finish()
            }
            GuruTab.CLASS -> Unit
            GuruTab.PROFILE -> {
                startActivity(Intent(this, ProfilGuruActivity::class.java))
                finish()
            }
        }
    }

    private suspend fun loadMoveCount(classId: String): Int? =
        (appContainer.moveRequestRepository.classMoveRequests(classId) as? ApiResult.Success)?.data?.size

    // Dibuat sekali, supaya kartu tidak digambar ulang setiap detik hitung mundur atau setiap ketikan di kolom cari
    private val screenActions by lazy {
        RuangKelasGuruActions(
            onBack = ::finish,
            onAdd = ::showAddDialog,
            onRetry = { viewModel.load() },
            onQuery = viewModel::setQuery,
            onTab = ::openTab,
            onScan = { startActivity(Intent(this, CameraScanMoodActivity::class.java)) }
        )
    }

    private val cardActions by lazy { createCardActions() }

    private fun createCardActions() = ClassCardActions(
        onOpen = ::openDetailKelas,
        onMoveRequests = { moveRequestsLauncher.launch(PermintaanPindahKelasActivity.intent(this, it.id, it.name)) },
        onCopyCode = { copyJoinCode(it.joinCode) },
        onNewCode = { item ->
            val name = ClassNames.stemOrFallback(item.name, FALLBACK_CLASS_NAME)
            confirm(
                R.string.kelola_konfirmasi_kode_judul,
                getString(R.string.kelola_konfirmasi_kode_isi, name),
                R.string.kelola_konfirmasi_kode_ya
            ) { viewModel.rotateJoinCode(item.id) }
        },
        onToggleJoin = { item ->
            val name = ClassNames.stemOrFallback(item.name, FALLBACK_CLASS_NAME)
            val closing = item.joinOpen
            confirm(
                if (closing) R.string.kelola_konfirmasi_tutup_judul else R.string.kelola_konfirmasi_buka_judul,
                getString(if (closing) R.string.kelola_konfirmasi_tutup_isi else R.string.kelola_konfirmasi_buka_isi, name),
                if (closing) R.string.kelola_konfirmasi_tutup_ya else R.string.kelola_konfirmasi_buka_ya
            ) { viewModel.setJoining(item.id, open = !closing) }
        },
        onArchive = { item ->
            val name = ClassNames.stemOrFallback(item.name, FALLBACK_CLASS_NAME)
            confirm(
                R.string.kelola_konfirmasi_arsip_judul,
                getString(R.string.kelola_konfirmasi_arsip_isi, name),
                R.string.kelola_konfirmasi_arsip_ya
            ) { viewModel.archive(item.id) }
        },
        onRestore = { item ->
            val name = ClassNames.stemOrFallback(item.name, FALLBACK_CLASS_NAME)
            confirm(
                R.string.kelola_konfirmasi_pulihkan_judul,
                getString(R.string.kelola_konfirmasi_pulihkan_isi, name),
                R.string.kelola_konfirmasi_pulihkan_ya
            ) { viewModel.restore(item.id) }
        }
    )

    /**
     * Hitung mundur sampai percobaan otomatis berikutnya saat server tidak terjangkau (FE-12). Berhenti sendiri
     * saat layar tidak terlihat, dan dimulai lagi dari awal saat layar tampil kembali.
     */
    private suspend fun runOutageCountdown(outage: ServiceOutage?) {
        if (outage == null) {
            outageSecondsLeft = null
            return
        }

        for (secondsLeft in outage.waitSeconds downTo 1) {
            outageSecondsLeft = secondsLeft.toInt()
            delay(1_000)
        }
        viewModel.retryAfterOutage()
    }

    private fun handleState(state: KelolaKelasState) {
        renderAddDialog(state)
        state.notice?.let(::renderNotice)

        if (state.createDone) {
            addDialog?.dismiss()
            viewModel.createHandled()
        }

        renderReloadError(state.classes == null, state)
    }

    private fun renderNotice(notice: KelolaNotice) {
        val args = if (notice.args.isNotEmpty() && notice.res in classNameNoticeResources) {
            notice.args.mapIndexed { index, value ->
                if (index == 0) ClassNames.stemOrFallback(value, FALLBACK_CLASS_NAME) else value
            }
        } else {
            notice.args
        }
        val message = when (args.size) {
            0 -> getString(notice.res)
            1 -> getString(notice.res, args[0])
            else -> getString(notice.res, args[0], args[1])
        }
        showSnackbar(message, NOTICE_MILLIS)
        viewModel.noticeShown()
    }

    private fun renderReloadError(noData: Boolean, state: KelolaKelasState) {
        val loadError = state.loadError
        if (loadError == null) {
            announcedLoadError = null
            return
        }
        if (!noData && state.outage == null && loadError != announcedLoadError) {
            announcedLoadError = loadError
            showSnackbar(getString(loadError), NOTICE_MILLIS, getString(R.string.coba_lagi)) { viewModel.load() }
        }
    }

    /** Pesan tanpa tombol hilang sendiri setelah [millis]. Pesan dengan tombol memakai lama bawaan Material. */
    private fun showSnackbar(
        message: String,
        millis: Long,
        actionLabel: String? = null,
        onAction: () -> Unit = {}
    ) {
        snackbarJob?.cancel()
        snackbarJob = lifecycleScope.launch {
            val result = if (actionLabel == null) {
                withTimeoutOrNull(recommendedMillis(millis)) {
                    snackbarHostState.showSnackbar(message = message, duration = SnackbarDuration.Indefinite)
                }
            } else {
                snackbarHostState.showSnackbar(message = message, actionLabel = actionLabel, duration = SnackbarDuration.Long)
            }
            if (result == SnackbarResult.ActionPerformed) onAction()
        }
    }

    /** Lama tayang yang diperpanjang oleh pengaturan "Waktu untuk bertindak" Android, seperti Snackbar Material. */
    private fun recommendedMillis(millis: Long): Long {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return millis
        val manager = getSystemService(AccessibilityManager::class.java) ?: return millis
        return manager.getRecommendedTimeoutMillis(millis.toInt(), AccessibilityManager.FLAG_CONTENT_TEXT).toLong()
    }

    private fun confirm(@StringRes title: Int, message: String, @StringRes positive: Int, onConfirm: () -> Unit) {
        MaterialAlertDialogBuilder(this)
            .setTitle(title)
            .setMessage(message)
            .setPositiveButton(positive) { _, _ -> onConfirm() }
            .setNegativeButton(R.string.batal, null)
            .show()
    }

    private fun copyJoinCode(code: String) {
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(getString(R.string.kelola_kode_label), code))
        showSnackbar(getString(R.string.kelola_kode_tersalin, code), COPIED_MILLIS)
    }

    private fun openDetailKelas(item: ClassSummary) {
        val intent = Intent(this, TemaKelasGuruActivity::class.java).apply {
            putExtra("KODE_KELAS", item.joinCode)
            putExtra("NAMA_KELAS", item.name)
            putExtra("CLASS_ID", item.id)
            putExtra("GRADE_LEVEL", item.gradeLevel)
            putExtra("TOTAL_STUDENTS", item.totalStudents)
        }
        startActivity(intent)
    }

    private fun showAddDialog() {
        viewModel.clearCreateError()
        val form = DialogTambahKelasBinding.inflate(layoutInflater)
        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.kelola_dialog_judul)
            .setView(form.root)
            .setPositiveButton(R.string.kelola_dialog_buat, null)
            .setNegativeButton(R.string.batal, null)
            .setOnDismissListener {
                addDialog = null
                addDialogBinding = null
                viewModel.clearCreateError()
            }
            .create()
        dialog.setCanceledOnTouchOutside(false)

        // Tombol dipasang sesudah show supaya dialog tidak menutup sendiri saat isian belum benar
        dialog.setOnShowListener {
            dialog.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener { submitAddDialog(form) }
        }
        form.etTahun.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) submitAddDialog(form)
            actionId == EditorInfo.IME_ACTION_DONE
        }

        addDialog = dialog
        addDialogBinding = form
        dialog.show()
        renderAddDialog(viewModel.state.value)
    }

    private fun submitAddDialog(form: DialogTambahKelasBinding) {
        viewModel.createClass(
            name = form.etNama.text?.toString().orEmpty(),
            gradeLevel = form.etTingkat.text?.toString().orEmpty(),
            academicYear = form.etTahun.text?.toString().orEmpty()
        )
    }

    private fun renderAddDialog(state: KelolaKelasState) {
        val dialog = addDialog ?: return
        val form = addDialogBinding ?: return

        val positive = dialog.getButton(DialogInterface.BUTTON_POSITIVE)
        positive?.isEnabled = !state.creating
        positive?.setText(if (state.creating) R.string.kelola_dialog_membuat else R.string.kelola_dialog_buat)
        dialog.getButton(DialogInterface.BUTTON_NEGATIVE)?.isEnabled = !state.creating
        listOf(form.etNama, form.etTingkat, form.etTahun).forEach { it.isEnabled = !state.creating }

        val error = state.createError
        form.tvError.isVisible = error != null
        if (error != null) form.tvError.setText(error)
    }

    private companion object {
        const val FALLBACK_CLASS_NAME = "ini"

        // Lama tampil notifikasi singkat, sama dengan Snackbar.LENGTH_LONG dan LENGTH_SHORT di layar lama
        const val NOTICE_MILLIS = 2_750L
        const val COPIED_MILLIS = 1_500L

        val classNameNoticeResources = setOf(
            R.string.kelola_hasil_dibuat,
            R.string.kelola_hasil_kode_baru,
            R.string.kelola_hasil_dibuka,
            R.string.kelola_hasil_ditutup,
            R.string.kelola_hasil_diarsipkan,
            R.string.kelola_hasil_dipulihkan
        )
    }
}
