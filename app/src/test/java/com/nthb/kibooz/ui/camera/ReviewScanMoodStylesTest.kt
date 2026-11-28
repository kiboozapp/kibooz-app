package com.nthb.kibooz.ui.camera

import org.junit.Assert.assertEquals
import org.junit.Test

class ReviewScanMoodStylesTest {

    @Test
    fun `every review mood label has a chip style in the same order`() {
        assertEquals(REVIEW_MOOD_LABELS, MoodStyles.map { it.label })
    }

    @Test
    fun `notes within the limit are taken as typed`() {
        assertEquals("abcd", limitedNotes("abc", "abcd", 5))
    }

    @Test
    fun `a paste past the limit is cut to the free room and keeps the old text`() {
        assertEquals("abcdeXY", limitedNotes("abcde", "abcdeXYZ", 7))
    }

    @Test
    fun `an insertion at the start of a full note is cut and the end stays`() {
        assertEquals("abcde", limitedNotes("abcde", "XYabcde", 5))
    }

    @Test
    fun `an insertion in the middle only takes the free room`() {
        assertEquals("abXcd", limitedNotes("abcd", "abXYZcd", 5))
    }
}
