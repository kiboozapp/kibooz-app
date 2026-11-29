package com.nthb.kibooz.ui.guru

import com.nthb.kibooz.R
import com.nthb.kibooz.data.remote.ClassStudent
import com.nthb.kibooz.ml.Emotion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val NISN = "0012345678"
private const val DASH = "-"

class PesertaKelasScreenTest {

    private fun student(
        nisn: String = NISN,
        verified: Boolean = false,
        needsUpdate: Boolean = false,
        mood: Emotion? = null
    ) = ClassStudent("s1", "Rani", nisn, null, 10, 5, 3, mood, nisnVerified = verified, nisnNeedsUpdate = needsUpdate)

    @Test
    fun `an empty, dashed or flagged NISN needs input`() {
        assertTrue(needsNisnInput(student(nisn = "")))
        assertTrue(needsNisnInput(student(nisn = "  ")))
        assertTrue(needsNisnInput(student(nisn = DASH)))
        assertTrue(needsNisnInput(student(needsUpdate = true)))
        assertFalse(needsNisnInput(student()))
    }

    @Test
    fun `the counts split verified, needing input and pending`() {
        val students = listOf(
            student(verified = true),
            student(verified = true, nisn = DASH),
            student(nisn = ""),
            student(needsUpdate = true),
            student()
        )

        assertEquals(NisnCounts(verified = 2, pending = 1, needsInput = 2), nisnCounts(students))
    }

    @Test
    fun `no students gives zero counts`() {
        assertEquals(NisnCounts(0, 0, 0), nisnCounts(emptyList()))
    }

    @Test
    fun `a teacher sees an empty NISN announced`() {
        assertEquals(SubtitleKind.NISN_EMPTY, studentSubtitleKind(student(nisn = ""), isTeacher = true))
        assertEquals(SubtitleKind.NISN_EMPTY, studentSubtitleKind(student(needsUpdate = true), isTeacher = true))
    }

    @Test
    fun `a parent never sees the empty NISN note and falls back to the rank`() {
        assertEquals(SubtitleKind.RANK, studentSubtitleKind(student(nisn = ""), isTeacher = false))
        assertEquals(SubtitleKind.RANK, studentSubtitleKind(student(nisn = DASH), isTeacher = false))
    }

    @Test
    fun `a real NISN is shown to everyone`() {
        assertEquals(SubtitleKind.NISN, studentSubtitleKind(student(), isTeacher = true))
        assertEquals(SubtitleKind.NISN, studentSubtitleKind(student(), isTeacher = false))
    }

    @Test
    fun `a dashed NISN falls back to the rank even for a teacher`() {
        assertEquals(SubtitleKind.RANK, studentSubtitleKind(student(nisn = DASH), isTeacher = true))
    }

    @Test
    fun `each mood has its own label and no mood reads as active`() {
        assertEquals(R.string.peserta_ui_mood_senang, moodBadge(Emotion.SENANG).label)
        assertEquals(R.string.peserta_ui_mood_sedih, moodBadge(Emotion.SEDIH).label)
        assertEquals(R.string.peserta_ui_mood_bingung, moodBadge(Emotion.BINGUNG).label)
        assertEquals(R.string.peserta_ui_mood_marah, moodBadge(Emotion.MARAH).label)
        assertEquals(R.string.peserta_ui_mood_aktif, moodBadge(null).label)
    }

    @Test
    fun `a busy student shows the processing badge first`() {
        val badge = nisnBadge(student(verified = true), busy = true)

        assertEquals(R.string.peserta_nisn_memproses, badge.label)
        assertNull(badge.wrapper)
    }

    @Test
    fun `a verified student shows the verified badge`() {
        val badge = nisnBadge(student(verified = true), busy = false)

        assertEquals(R.string.peserta_nisn_terverifikasi, badge.label)
        assertEquals(R.string.peserta_ui_nisn_terverifikasi, badge.wrapper)
        assertTrue(badge.bold)
    }

    @Test
    fun `a student needing input shows the fill in badge without bold text`() {
        val badge = nisnBadge(student(nisn = ""), busy = false)

        assertEquals(R.string.peserta_nisn_perlu_isi, badge.label)
        assertEquals(R.string.peserta_ui_nisn_perlu_isi, badge.wrapper)
        assertFalse(badge.bold)
    }

    @Test
    fun `a student with a NISN waiting for the teacher shows the verify action`() {
        val badge = nisnBadge(student(), busy = false)

        assertEquals(R.string.peserta_nisn_verifikasi_aksi, badge.label)
        assertNull(badge.wrapper)
        assertTrue(badge.bold)
    }
}
