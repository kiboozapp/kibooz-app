package com.nthb.kibooz.ui.guru

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.nthb.kibooz.R
import com.nthb.kibooz.appContainer
import com.nthb.kibooz.ml.Emotion
import com.nthb.kibooz.ui.camera.CameraScanMoodActivity
import com.nthb.kibooz.ui.common.MoodChartMath
import com.nthb.kibooz.ui.common.displayName
import com.nthb.kibooz.ui.components.GuruTab
import com.nthb.kibooz.ui.profile.ProfilGuruActivity
import com.nthb.kibooz.ui.theme.KiboozTheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class StatistikMoodActivity : AppCompatActivity() {

    private val viewModel: MoodStatsViewModel by viewModels {
        val userId = currentUserId()
        val extraClassId = intent.getStringExtra(EXTRA_CLASS_ID)
        if (!extraClassId.isNullOrBlank() && appContainer.guruClassSelection.current(userId) == null) {
            appContainer.guruClassSelection.select(userId, extraClassId)
        }
        MoodStatsViewModel.Factory(
            guruRepository = appContainer.guruRepository,
            classRepository = appContainer.classRepository,
            initialClassId = extraClassId ?: appContainer.guruClassSelection.current(userId),
            loadClassOptions = true
        )
    }

    private val snackbarHostState = SnackbarHostState()
    private var snackbarJob: Job? = null

    private fun currentUserId(): String? = appContainer.authRepository.session.value?.user?.id

    private fun activeClassId(): String? =
        viewModel.state.value.selectedClassId ?: appContainer.guruClassSelection.current(currentUserId())

    // Dibuat sekali, supaya layar tidak menggambar ulang isinya hanya karena objek aksi baru
    private val actions by lazy {
        StatistikMoodActions(
            onBack = ::finish,
            onTab = ::openTab,
            onScan = ::openScan,
            onPickClass = ::pickClass,
            // Menyentuh irisan donat menampilkan emosi dan persentasenya (FR-3.4)
            onSlice = ::showSlice
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            KiboozTheme {
                val state by viewModel.state.collectAsStateWithLifecycle()
                StatistikMoodScreen(state, snackbarHostState, actions)
            }
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect(::handleState)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Selesai scan atau berpindah kelas di layar lain menampilkan hasil untuk kelas terpilih
        val sharedClassId = appContainer.guruClassSelection.current(currentUserId())
        val state = viewModel.state.value
        if (sharedClassId != null && sharedClassId != state.selectedClassId) {
            viewModel.selectClass(sharedClassId)
        } else if (!state.loading) {
            viewModel.load(sharedClassId)
        }
    }

    private fun handleState(state: MoodStatsState) {
        val userId = currentUserId()
        if (!state.selectedClassId.isNullOrBlank() && appContainer.guruClassSelection.current(userId) == null) {
            appContainer.guruClassSelection.select(userId, state.selectedClassId)
        }

        state.error?.let { message ->
            showError(getString(message))
            viewModel.errorShown()
        }
    }

    /** Pesan baru menggantikan yang sedang tampil. Pesan galat bertahan sampai diketuk coba lagi, seperti di layar XML. */
    private fun showError(message: String) {
        snackbarJob?.cancel()
        snackbarJob = lifecycleScope.launch {
            val result = snackbarHostState.showSnackbar(
                message = message,
                actionLabel = getString(R.string.coba_lagi),
                duration = SnackbarDuration.Indefinite
            )
            if (result == SnackbarResult.ActionPerformed) viewModel.load()
        }
    }

    private fun showSlice(emotion: Emotion, percent: Float) {
        Toast.makeText(
            this,
            getString(R.string.stat_irisan_detail, emotion.displayName(), MoodChartMath.percentText(percent)),
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun pickClass() {
        val state = viewModel.state.value
        val userId = currentUserId()
        val activeClass = resolveSelectedClass(state.classes, state.selectedClassId)
        showGuruClassPickerDialog(this, state.classes, activeClass?.id ?: state.selectedClassId) { chosen ->
            appContainer.guruClassSelection.select(userId, chosen.id)
            viewModel.selectClass(chosen.id)
        }
    }

    private fun openTab(tab: GuruTab) {
        when (tab) {
            GuruTab.HOME -> finish()
            GuruTab.STATS -> Unit
            GuruTab.CLASS -> {
                startActivity(Intent(this, RuangKelasGuruActivity::class.java))
                finish()
            }
            GuruTab.PROFILE -> {
                startActivity(Intent(this, ProfilGuruActivity::class.java))
                finish()
            }
        }
    }

    private fun openScan() {
        startActivity(
            Intent(this, CameraScanMoodActivity::class.java)
                .putExtra(CameraScanMoodActivity.EXTRA_CLASS_ID, activeClassId())
        )
    }

    companion object {
        const val EXTRA_CLASS_ID = "CLASS_ID"
    }
}
