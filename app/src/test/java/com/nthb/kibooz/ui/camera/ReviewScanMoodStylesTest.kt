package com.nthb.kibooz.ui.camera

import androidx.compose.ui.text.TextRange
import org.junit.Assert.assertEquals
import org.junit.Test

class ReviewScanMoodStylesTest {

    @Test
    fun `every review mood label has a chip style in the same order`() {
        assertEquals(REVIEW_MOOD_LABELS, MoodStyles.map { it.label })
    }

    @Test
    fun `notes within the limit are taken as typed`() {
        assertEquals("$SHORT!", limitedNotes(SHORT, "$SHORT!", FULL.length + 1))
    }

    @Test
    fun `a paste past the limit is cut to the free room and keeps the old text`() {
        assertEquals("${FULL}XY", limitedNotes(FULL, "${FULL}XYZ", FULL.length + 2))
    }

    @Test
    fun `an insertion at the start of a full note is cut and the end stays`() {
        assertEquals(FULL, limitedNotes(FULL, "XY$FULL", FULL.length))
    }

    @Test
    fun `an insertion in the middle only takes the free room`() {
        assertEquals("abXcd", limitedNotes(SHORT, "abXYZcd", FULL.length))
    }

    @Test
    fun `a cut that falls inside an emoji drops the lone half`() {
        assertEquals("$FULL!", limitedNotes("$FULL!", "$FULL!\uD83D\uDE00", FULL.length + 2))
    }

    @Test
    fun `a paste over the whole selected note takes the free room even when it contains the old text`() {
        assertEquals("XYZab", limitedNotes(FULL, "XYZ$FULL", FULL.length, TextRange(0, FULL.length)))
    }

    private companion object {
        const val FULL = "abcde"
        const val SHORT = "abcd"
    }
}
