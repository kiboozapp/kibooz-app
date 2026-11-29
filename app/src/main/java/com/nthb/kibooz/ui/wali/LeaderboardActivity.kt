package com.nthb.kibooz.ui.wali

import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.nthb.kibooz.R
import com.nthb.kibooz.appContainer
import com.nthb.kibooz.data.remote.LeaderboardPeriod
import com.nthb.kibooz.data.remote.RankEntry
import com.nthb.kibooz.data.session.Role
import com.nthb.kibooz.ui.common.animationsEnabled
import com.nthb.kibooz.ui.guru.resolveSelectedClass
import com.nthb.kibooz.ui.guru.showGuruClassPickerDialog
import com.nthb.kibooz.ui.theme.KiboozTheme
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import nl.dionsegijn.konfetti.core.Angle
import nl.dionsegijn.konfetti.core.Party
import nl.dionsegijn.konfetti.core.Position
import nl.dionsegijn.konfetti.core.emitter.Emitter
import nl.dionsegijn.konfetti.core.models.Shape
import nl.dionsegijn.konfetti.xml.KonfettiView

/**
 * Papan peringkat kelas. Bawaannya poin semester yang berjalan, dan tab di atas mengganti rentangnya ke hari,
 * minggu atau bulan ini. Dibuka dari portal Wali dan dari banner ranking di dasbor Guru.
 */
class LeaderboardActivity : AppCompatActivity() {

    private val viewModel: LeaderboardViewModel by viewModels {
        val user = sessionUser()
        val extraClassId = intent.getStringExtra(EXTRA_CLASS_ID)
        val guruMode = user?.role == Role.GURU
        if (guruMode && !extraClassId.isNullOrBlank() && appContainer.guruClassSelection.current(user?.id) == null) {
            appContainer.guruClassSelection.select(user?.id, extraClassId)
        }
        val initialClassId = if (guruMode) {
            extraClassId ?: appContainer.guruClassSelection.current(user?.id)
        } else {
            extraClassId
        }
        LeaderboardViewModel.Factory(
            repository = appContainer.leaderboardRepository,
            classId = initialClassId,
            classRepository = if (guruMode) appContainer.classRepository else null
        )
    }

    /** True selama podium sedang tampil, supaya animasi hanya diputar saat data berganti dari kosong ke ada. */
    private var podiumShown = false

    // Data yang terakhir dilihat, untuk mengenali muat ulang yang berhasil
    private var lastData: Any? = null

    private var ui by mutableStateOf(LeaderboardUi(period = LeaderboardPeriod.SEMESTER))

    // Konfetti memakai timer sendiri dan bukan bagian dari Compose, jadi dimiliki activity
    private val konfetti by lazy {
        KonfettiView(this).apply { importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO }
    }

    private val snackbarHostState = SnackbarHostState()
    private var snackbarJob: Job? = null

    // Dibuat sekali, supaya layar tidak menggambar ulang isinya hanya karena objek aksi baru
    private val actions by lazy {
        LeaderboardActions(
            onBack = ::finish,
            onPeriod = viewModel::selectPeriod,
            onSwitcher = ::pickClass,
            onPodiumFinished = ::celebrateIfChildOnPodium
        )
    }

    private fun sessionUser() = appContainer.authRepository.session.value?.user

    private val isGuru: Boolean get() = sessionUser()?.role == Role.GURU

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Setelah layar diputar, data yang sama masih ada di ViewModel, jadi podium tidak dianimasikan ulang
        podiumShown = savedInstanceState != null && viewModel.state.value.data != null

        setContent {
            KiboozTheme {
                LeaderboardScreen(
                    ui = ui,
                    avatarLoader = appContainer.avatarLoader,
                    snackbarHostState = snackbarHostState,
                    actions = actions
                )
            }
        }

        // Konfetti jadi saudara dari tampilan Compose di atasnya, bukan bagian dari Compose. Compose menahan sentuhan
        // untuk tampilan yang menumpuk, sedangkan tampilan biasa meneruskan sentuhan yang tidak diambilnya
        addContentView(konfetti, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect(::render)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Muat ulang setiap kali layar kembali terlihat supaya poin anak lain yang masuk sementara itu ikut tampil.
        // Dilewati saat masih memuat, sehingga pembukaan pertama (sudah dimuat oleh init) tidak mengirim dua request.
        if (isGuru) {
            val sharedId = appContainer.guruClassSelection.current(sessionUser()?.id)
            if (sharedId != null && sharedId != viewModel.state.value.selectedClassId) {
                viewModel.syncClass(sharedId)
                return
            }
        }
        if (!viewModel.state.value.loading) viewModel.load()
    }

    private fun pickClass() {
        val state = viewModel.state.value
        val userId = sessionUser()?.id
        val activeId = resolveSelectedClass(state.classes, state.selectedClassId)?.id ?: state.selectedClassId
        showGuruClassPickerDialog(this, state.classes, activeId) { chosen ->
            appContainer.guruClassSelection.select(userId, chosen.id)
            viewModel.selectClass(chosen.id)
        }
    }

    private fun render(state: LeaderboardState) {
        val switcher = if (isGuru) {
            val userId = sessionUser()?.id
            if (!state.selectedClassId.isNullOrBlank() && appContainer.guruClassSelection.current(userId) == null) {
                appContainer.guruClassSelection.select(userId, state.selectedClassId)
            }
            switcherUi(state.classes, state.selectedClassId) { name, students ->
                getString(R.string.guru_kelas_ringkas, name, students)
            }
        } else {
            null
        }

        val data = state.data
        // Reload saat kembali ke layar ini tidak mengosongkan data, jadi tidak memutar ulang. Ganti tab atau kelas
        // mengosongkan data dulu di ViewModel, sehingga podium yang baru ikut dianimasikan.
        var play = ui.podiumPlay
        if (data != null && !podiumShown) {
            podiumShown = true
            play += 1
        } else if (data == null && podiumShown) {
            podiumShown = false
            konfetti.stopGracefully()
        }

        ui = LeaderboardUi(
            period = state.period,
            switcher = switcher,
            // Tanpa data, misalnya saat rentang baru dimuat, daftar lama tidak boleh terlihat di bawah tab yang baru
            podium = data?.podium,
            rows = if (data != null) state.allRanks else emptyList(),
            empty = data != null && state.empty,
            highlightName = intent.getStringExtra(EXTRA_HIGHLIGHT_NAME),
            podiumPlay = play
        )

        if (shouldDismissError(lastData, data, state.error)) {
            // Muat ulang berhasil, jadi pesan galat lama yang masih menunggu tidak berlaku lagi
            snackbarJob?.cancel()
        }
        lastData = data

        state.error?.let { message ->
            snackbarJob?.cancel()
            snackbarJob = lifecycleScope.launch {
                val result = snackbarHostState.showSnackbar(
                    message = getString(message),
                    actionLabel = getString(R.string.coba_lagi),
                    duration = SnackbarDuration.Indefinite
                )
                if (result == SnackbarResult.ActionPerformed) viewModel.load()
            }
            viewModel.errorShown()
        }
    }

    /**
     * Confetti hanya untuk Wali yang anaknya masuk 3 besar. Guru tidak mengirim nama sorotan, jadi tidak pernah melihatnya.
     * Konfetti memakai timer sendiri dan tidak ikut setelan animasi perangkat, sehingga dicek manual di sini.
     */
    private fun celebrateIfChildOnPodium() {
        val podium = ui.podium.orEmpty()
        if (!podium.hasStudent(intent.getStringExtra(EXTRA_HIGHLIGHT_NAME)) || !animationsEnabled()) return

        val colors = listOf(
            R.color.kibooz_yellow_gold,
            R.color.kibooz_primary_purple,
            R.color.kibooz_teal_guru,
            R.color.mood_marah,
            R.color.mood_happy,
            R.color.kibooz_white
        ).map { ContextCompat.getColor(this, it) }

        // Hujan confetti dari sepanjang tepi atas layar. Jumlah diatur dengan perSecond(), bukan max(n): Konfetti
        // menghitung max(n) dengan pembagian bulat, dan jika n lebih besar dari durasi dalam ms hasilnya 0, lalu partikel
        // dibuat tanpa batas sampai aplikasi kehabisan memori.
        konfetti.start(
            Party(
                angle = Angle.BOTTOM,
                spread = 45,
                speed = 2f,
                maxSpeed = 8f,
                damping = 0.95f,
                colors = colors,
                shapes = listOf(Shape.Square, Shape.Circle),
                timeToLive = 3000L,
                position = Position.Relative(0.0, 0.0).between(Position.Relative(1.0, 0.0)),
                emitter = Emitter(duration = 2000, TimeUnit.MILLISECONDS).perSecond(100)
            )
        )
    }

    companion object {
        /** Id kelas yang ditampilkan. Tanpa extra ini server memilih kelas anak yang berlaku. */
        const val EXTRA_CLASS_ID = "CLASS_ID"

        /** Nama anak milik Wali yang barisnya disorot. Opsional, Guru tidak mengirimnya. */
        const val EXTRA_HIGHLIGHT_NAME = "HIGHLIGHT_NAME"
    }
}

/** True jika [name] ada di daftar ini. Dicocokkan dari nama seperti sorotan baris, karena balasan server tidak membawa id. */
internal fun List<RankEntry>.hasStudent(name: String?): Boolean = name != null && any { it.studentName == name }
