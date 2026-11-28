package com.nthb.kibooz.ui.camera

import org.junit.Assert.assertEquals
import org.junit.Test

class ReviewScanMoodStylesTest {

    @Test
    fun `every review mood label has a chip style in the same order`() {
        assertEquals(REVIEW_MOOD_LABELS, MoodStyles.map { it.label })
    }
}
