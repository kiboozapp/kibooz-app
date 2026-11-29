package com.nthb.kibooz.ui.guru

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import com.nthb.kibooz.R
import com.nthb.kibooz.appContainer
import com.nthb.kibooz.data.remote.GuruHistoryResponse
import com.nthb.kibooz.ui.theme.KiboozTheme
import com.nthb.kibooz.util.ClassNames
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Linimasa riwayat aktivitas kelas lintas tanggal untuk Guru (mood, panduan wali, video). */
class GuruHistoryActivity : AppCompatActivity() {

    private var activeClassId: String? = null
    private var loadJob: Job? = null

    private var filter by mutableStateOf(HistoryFilter.ALL)
    private var body by mutableStateOf<HistoryBody>(HistoryBody.Loading)

    // Null selama belum ada nama kelas, lalu layar memakai teks "memuat". Catatan terakhir yang berhasil tetap tampil
    private var subtitle by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        activeClassId = intent.getStringExtra(EXTRA_CLASS_ID)
            ?: appContainer.guruClassSelection.current(appContainer.authRepository.session.value?.user?.id)

        val className = intent.getStringExtra(EXTRA_CLASS_NAME)
        if (!className.isNullOrBlank()) {
            subtitle = getString(R.string.guru_history_subjudul_kelas, ClassNames.withPrefix(className))
        }

        setContent {
            KiboozTheme {
                GuruHistoryScreen(
                    subtitle = subtitle,
                    filter = filter,
                    body = body,
                    onBack = ::finish,
                    onFilter = ::selectFilter
                )
            }
        }

        loadHistory()
    }

    private fun selectFilter(selected: HistoryFilter) {
        filter = selected
        loadHistory()
    }

    private fun loadHistory() {
        body = HistoryBody.Loading
        // Memilih penyaring lain selagi memuat membatalkan permintaan lama, supaya balasan lama tidak menimpa yang baru
        loadJob?.cancel()
        loadJob = lifecycleScope.launch {
            val result = appContainer.historyRepository.guruHistory(classId = activeClassId, type = filter.apiValue)
            val next = historyBody(result)
            if (next is HistoryBody.Events) subtitle = countSubtitle(next.response)
            body = next
        }
    }

    private fun countSubtitle(response: GuruHistoryResponse): String {
        val label = ClassNames.withPrefix(response.events.first().className)
        return getString(R.string.guru_history_subjudul_jumlah, label, response.total)
    }

    companion object {
        const val EXTRA_CLASS_ID = "EXTRA_CLASS_ID"
        const val EXTRA_CLASS_NAME = "EXTRA_CLASS_NAME"
    }
}
