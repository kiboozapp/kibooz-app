package com.nthb.kibooz.ui.guru

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.nthb.kibooz.R
import com.nthb.kibooz.appContainer
import com.nthb.kibooz.data.remote.ClassMoveRequest
import com.nthb.kibooz.ui.components.SNACKBAR_LONG_MILLIS
import com.nthb.kibooz.ui.components.SNACKBAR_SHORT_MILLIS
import com.nthb.kibooz.ui.components.showTimed
import com.nthb.kibooz.ui.theme.KiboozTheme
import com.nthb.kibooz.util.ClassNames
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Layar persetujuan pengajuan pindah kelas bagi Guru. Menampilkan daftar siswa yang orang tuanya mengajukan
 * pindah masuk ke kelas terkait, beserta aksi Terima (`accept`) dan Tolak (`reject`).
 */
class PermintaanPindahKelasActivity : AppCompatActivity() {

    private var className: String = "Kelas"

    private val viewModel: PermintaanPindahKelasViewModel by viewModels {
        PermintaanPindahKelasViewModel.Factory(
            repository = appContainer.moveRequestRepository,
            classId = intent.getStringExtra(EXTRA_CLASS_ID).orEmpty()
        )
    }

    private val snackbarHostState = SnackbarHostState()
    private var snackbarJob: Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        className = intent.getStringExtra(EXTRA_CLASS_NAME) ?: "Kelas"
        val subtitle = getString(R.string.guru_pindah_subjudul, ClassNames.stemOrFallback(className, "ini"))
        val actions = PermintaanPindahActions(
            onBack = ::finish,
            onRetry = viewModel::load,
            onAccept = ::confirmAccept,
            onReject = ::confirmReject
        )

        setContent {
            KiboozTheme {
                val state by viewModel.state.collectAsStateWithLifecycle()
                PermintaanPindahKelasScreen(subtitle, state, snackbarHostState, actions)
            }
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect(::handleState)
            }
        }
    }

    private fun handleState(state: PermintaanPindahState) {
        state.noticeText?.let { msg ->
            showSnackbar(msg, SNACKBAR_SHORT_MILLIS)
            viewModel.noticeShown()
        }
        state.errorNoticeRes?.let { res ->
            showSnackbar(getString(res), SNACKBAR_LONG_MILLIS)
            viewModel.noticeShown()
        }

        if (state.changed) {
            setResult(Activity.RESULT_OK)
        }
    }

    /** Pesan baru menggantikan yang sedang tampil, dan hilang sendiri seperti Snackbar Material. */
    private fun showSnackbar(message: String, millis: Long) {
        snackbarJob?.cancel()
        snackbarJob = lifecycleScope.launch {
            snackbarHostState.showTimed(this@PermintaanPindahKelasActivity, message, millis)
        }
    }

    private fun confirmAccept(req: ClassMoveRequest) {
        MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.guru_pindah_konfirmasi_terima_judul, req.studentName))
            .setMessage(
                getString(
                    R.string.guru_pindah_konfirmasi_terima_isi,
                    req.studentName,
                    ClassNames.stemOrFallback(className, "ini")
                )
            )
            .setPositiveButton(R.string.guru_pindah_terima) { _, _ ->
                viewModel.accept(req, getString(R.string.guru_pindah_diterima, req.studentName))
            }
            .setNegativeButton(R.string.batal, null)
            .show()
    }

    private fun confirmReject(req: ClassMoveRequest) {
        MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.guru_pindah_konfirmasi_tolak_judul, req.studentName))
            .setMessage(getString(R.string.guru_pindah_konfirmasi_tolak_isi, req.studentName))
            .setPositiveButton(R.string.guru_pindah_tolak) { _, _ ->
                viewModel.reject(req, getString(R.string.guru_pindah_ditolak, req.studentName))
            }
            .setNegativeButton(R.string.batal, null)
            .show()
    }

    companion object {
        const val EXTRA_CLASS_ID = "CLASS_ID"
        const val EXTRA_CLASS_NAME = "CLASS_NAME"

        fun intent(context: Context, classId: String, className: String): Intent =
            Intent(context, PermintaanPindahKelasActivity::class.java)
                .putExtra(EXTRA_CLASS_ID, classId)
                .putExtra(EXTRA_CLASS_NAME, className)
    }
}
