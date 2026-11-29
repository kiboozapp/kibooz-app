package com.nthb.kibooz.ui.wali

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import com.nthb.kibooz.R
import com.nthb.kibooz.appContainer
import com.nthb.kibooz.data.remote.ApiResult
import com.nthb.kibooz.data.remote.RecommendedGuidance
import com.nthb.kibooz.data.remote.WaliDashboard
import com.nthb.kibooz.ui.common.displayName
import com.nthb.kibooz.ui.common.emoji
import com.nthb.kibooz.ui.theme.KiboozTheme
import com.nthb.kibooz.util.TimeFormat
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class RiwayatAktivitasWaliActivity : AppCompatActivity() {

    private var studentId: String? = null

    // Id anak dari dasbor, yang dikirim ke detail panduan. Bisa beda dari extra bila extra kosong
    private var dashboardStudentId: String? = null
    private var crossDateJob: Job? = null

    private var summary by mutableStateOf<WaliSummary>(WaliSummary.Loading)
    private var filter by mutableStateOf(WaliHistoryFilter.ALL)
    private var body by mutableStateOf<WaliCrossBody>(WaliCrossBody.Initial)

    // Dibuat sekali, supaya layar tidak menggambar ulang isinya hanya karena objek aksi baru
    private val actions by lazy {
        WaliHistoryActions(
            onBack = ::finish,
            onMood = { selectFilter(WaliHistoryFilter.MOOD) },
            onTrash = ::openTrashStats,
            onGuidance = ::openGuidance,
            onFilter = ::selectFilter
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        studentId = intent.getStringExtra(EXTRA_STUDENT_ID)

        setContent {
            KiboozTheme {
                RiwayatAktivitasWaliScreen(summary, filter, body, actions)
            }
        }

        loadActivityHistory()
    }

    private fun selectFilter(selected: WaliHistoryFilter) {
        filter = selected
        loadCrossDateTimeline()
    }

    private fun openTrashStats() {
        startActivity(
            Intent(this, StatistikSampahActivity::class.java)
                .putExtra(StatistikSampahActivity.EXTRA_STUDENT_ID, studentId)
        )
    }

    private fun openGuidance(guidance: RecommendedGuidance) {
        startActivity(
            Intent(this, DetailPenangananMoodActivity::class.java)
                .putExtra(GuidanceExtras.STUDENT_ID, dashboardStudentId)
                .putExtra(GuidanceExtras.GUIDANCE_ID, guidance.id)
                .putExtra(GuidanceExtras.TITLE, guidance.title)
                .putExtra(GuidanceExtras.CATEGORY, guidance.category)
        )
    }

    private fun loadActivityHistory() {
        lifecycleScope.launch {
            when (val result = appContainer.waliRepository.dashboard()) {
                is ApiResult.Success -> {
                    val data = result.data
                    dashboardStudentId = data.student.id
                    if (studentId.isNullOrBlank()) {
                        studentId = data.student.id
                    }
                    summary = loadedSummary(data)
                }
                else -> summary = WaliSummary.Unavailable
            }
            loadCrossDateTimeline()
        }
    }

    private fun loadedSummary(data: WaliDashboard): WaliSummary.Loaded {
        val student = data.student
        val points = data.pointsSummary
        val mood = data.todayMood
        val guidance = data.recommendedGuidance
        return WaliSummary.Loaded(
            subtitle = getString(R.string.wali_history_subjudul_data, student.fullName, student.className, student.nisn),
            rank = rankText(points.classRank),
            points = points.totalPoints.toString(),
            sorted = points.sortedCount.toString(),
            moodTitle = mood?.let { getString(R.string.wali_history_mood_judul, it.moodType.emoji(), it.moodType.displayName()) }
                ?: getString(R.string.wali_history_mood_belum),
            moodNotes = mood?.let {
                getString(
                    R.string.wali_history_mood_catatan,
                    teacherNote(it.teacherNotes) ?: getString(R.string.wali_history_mood_tanpa_catatan)
                )
            } ?: getString(R.string.wali_history_mood_catatan_kosong),
            moodTime = mood?.let { TimeFormat.localTime(it.recordedAt) } ?: getString(R.string.wali_history_mood_hari_ini),
            trashDetail = getString(
                R.string.wali_history_sampah_detail,
                points.organicCount,
                points.anorganicCount,
                points.sortedCount
            ),
            guidance = guidance,
            category = guidance?.let { "${getString(R.string.wali_history_kategori)} ${it.category}" }.orEmpty()
        )
    }

    private fun loadCrossDateTimeline() {
        val targetId = studentId?.takeIf { it.isNotBlank() }
        if (targetId == null) {
            body = WaliCrossBody.NoStudent
            return
        }

        body = WaliCrossBody.Loading
        // Memilih penyaring lain selagi memuat membatalkan permintaan lama, supaya balasan lama tidak menimpa yang baru
        crossDateJob?.cancel()
        crossDateJob = lifecycleScope.launch {
            val result = appContainer.historyRepository.waliChildHistory(targetId, type = filter.apiValue)
            body = waliCrossBody(result)
        }
    }

    companion object {
        const val EXTRA_STUDENT_ID = "EXTRA_STUDENT_ID"
    }
}
