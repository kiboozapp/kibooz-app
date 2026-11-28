package com.nthb.kibooz.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LearningSubjectsTest {

    @Test
    fun `an empty query shows every subject`() {
        assertEquals(LearningSubjects, LearningSubjects.filter { subjectMatches("", it.keywords) })
    }

    @Test
    fun `a single word finds the subject that lists it`() {
        val found = LearningSubjects.filter { subjectMatches("origami", it.keywords) }

        assertEquals(listOf("MOT-A1"), found.map { it.code })
    }

    @Test
    fun `every word of a longer query has to be listed`() {
        assertTrue(subjectMatches("hitung pola", MATH_KEYWORDS))
        assertFalse(subjectMatches("hitung doa", MATH_KEYWORDS))
    }

    @Test
    fun `a query that nothing lists finds no subject`() {
        assertTrue(LearningSubjects.none { subjectMatches("xyz", it.keywords) })
    }

    @Test
    fun `every subject has its own code`() {
        assertEquals(LearningSubjects.size, LearningSubjects.map { it.code }.toSet().size)
    }

    private companion object {
        const val MATH_KEYWORDS = "berpikir logika hitung angka matematika geometri pola"
    }
}
