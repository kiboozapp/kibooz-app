package com.nthb.kibooz.ui.guru

import com.nthb.kibooz.R
import com.nthb.kibooz.data.remote.ClassStudent
import com.nthb.kibooz.data.remote.DailyMoodDistribution
import com.nthb.kibooz.ml.Emotion
import com.nthb.kibooz.ui.common.MoodChartMath
import org.junit.Assert.assertEquals
import org.junit.Test

class StatistikMoodTableTest {

    private fun student(id: String, name: String) =
        ClassStudent(id, name, "00$id", null, 0, 0, 1, null)

    private val rani = student("1", "Rani Pratama")
    private val budi = student("2", "Budi Santoso")

    @Test
    fun `an empty query shows every student`() {
        assertEquals(StudentTable.Rows(listOf(rani, budi)), studentTable(listOf(rani, budi), "", loading = false))
    }

    @Test
    fun `the query ignores case and surrounding spaces`() {
        assertEquals(StudentTable.Rows(listOf(budi)), studentTable(listOf(rani, budi), "  SANTO ", loading = false))
    }

    @Test
    fun `a query with no match explains that nobody was found`() {
        val table = studentTable(listOf(rani, budi), "zzz", loading = false)

        assertEquals(StudentTable.Empty(R.string.stat_siswa_tidak_ditemukan), table)
    }

    @Test
    fun `a class without students says it has none`() {
        assertEquals(StudentTable.Empty(R.string.stat_belum_ada_siswa), studentTable(emptyList(), "", loading = false))
    }

    @Test
    fun `no empty note shows while the list is loading`() {
        assertEquals(StudentTable.Hidden, studentTable(emptyList(), "", loading = true))
    }

    @Test
    fun `students still show while a refresh is loading`() {
        assertEquals(StudentTable.Rows(listOf(rani)), studentTable(listOf(rani), "", loading = true))
    }

    @Test
    fun `the legend names the emotion and rounds the percentage`() {
        val percentages = mapOf(
            Emotion.SENANG to 44.6f,
            Emotion.BINGUNG to 0f,
            Emotion.SEDIH to 55.4f,
            Emotion.MARAH to 0f
        )

        assertEquals("🟡 Senang (45%)", legendText("🟡", Emotion.SENANG, percentages))
        assertEquals("🔵 Sedih (55%)", legendText("🔵", Emotion.SEDIH, percentages))
    }

    @Test
    fun `the legend of an empty day shows zero for every emotion`() {
        val empty = MoodChartMath.percentages(DailyMoodDistribution(0, 0, 0, 0))

        assertEquals("🔴 Marah (0%)", legendText("🔴", Emotion.MARAH, empty))
    }
}
