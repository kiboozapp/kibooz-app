package com.nthb.kibooz.ui.wali

import com.nthb.kibooz.R
import com.nthb.kibooz.data.remote.ClassSummary
import com.nthb.kibooz.data.remote.LeaderboardPeriod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val MATAHARI = "Matahari"
private const val BULAN = "Bulan"
private const val CHILD = "Dimas"

class LeaderboardScreenTest {

    private fun classSummary(id: String, name: String, students: Int) =
        ClassSummary(id, name, "TK-A", "TK", "2026/2027", "ABC123", true, students, "2026-01-01T00:00:00Z")

    private val format = { name: String, students: Int -> "$name - $students" }

    @Test
    fun `every period has its own title`() {
        assertEquals(R.string.leaderboard_judul, periodTitle(LeaderboardPeriod.SEMESTER))
        assertEquals(R.string.leaderboard_judul_hari, periodTitle(LeaderboardPeriod.TODAY))
        assertEquals(R.string.leaderboard_judul_minggu, periodTitle(LeaderboardPeriod.WEEK))
        assertEquals(R.string.leaderboard_judul_bulan, periodTitle(LeaderboardPeriod.MONTH))
    }

    @Test
    fun `the class switcher stays hidden until there is a class`() {
        assertNull(switcherUi(emptyList(), null, format))
    }

    @Test
    fun `a teacher with one class sees the label but cannot switch`() {
        val switcher = switcherUi(listOf(classSummary("c1", MATAHARI, 16)), "c1", format)

        assertEquals("$MATAHARI - 16", switcher?.label)
        assertEquals(false, switcher?.canSwitch)
    }

    @Test
    fun `a teacher with several classes can switch and sees the selected one`() {
        val classes = listOf(classSummary("c1", MATAHARI, 16), classSummary("c2", BULAN, 9))

        val switcher = switcherUi(classes, "c2", format)

        assertEquals("$BULAN - 9", switcher?.label)
        assertEquals(true, switcher?.canSwitch)
    }

    @Test
    fun `an unknown selected class falls back to the first one`() {
        val classes = listOf(classSummary("c1", MATAHARI, 16), classSummary("c2", BULAN, 9))

        assertEquals("$MATAHARI - 16", switcherUi(classes, "missing", format)?.label)
    }

    @Test
    fun `a row is highlighted only for the exact child name`() {
        assertTrue(isHighlighted(CHILD, CHILD))
        assertFalse(isHighlighted(CHILD, "dimas"))
        assertFalse(isHighlighted(CHILD, null))
    }

    @Test
    fun `a successful reload dismisses the old error`() {
        assertTrue(shouldDismissError(previous = Any(), current = Any(), error = null))
        assertTrue(shouldDismissError(previous = null, current = Any(), error = null))
    }

    @Test
    fun `a new error does not dismiss itself`() {
        val data = Any()

        assertFalse(shouldDismissError(previous = data, current = data, error = 1))
        assertFalse(shouldDismissError(previous = data, current = data, error = null))
    }

    @Test
    fun `no data never dismisses an error`() {
        assertFalse(shouldDismissError(previous = Any(), current = null, error = null))
    }

    @Test
    fun `the sheet overlaps the podium by the overlap when the podium is taller`() {
        assertEquals(300 - 42, sheetTop(podiumHeight = 300, overlap = 42))
    }

    @Test
    fun `the sheet never rises above the top edge of its area`() {
        assertEquals(0, sheetTop(podiumHeight = 16, overlap = 42))
        assertEquals(0, sheetTop(podiumHeight = 0, overlap = 42))
        assertEquals(0, sheetTop(podiumHeight = 42, overlap = 42))
    }
}
