package com.nthb.kibooz.ui.guru

import com.nthb.kibooz.R
import com.nthb.kibooz.data.remote.ClassSummary
import com.nthb.kibooz.data.remote.ModuleItem
import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val SENI = "Seni & Kreativitas"
private const val STATUS_COMPLETED = "completed"
private const val STATUS_ONGOING = "ongoing"
private const val STATUS_UPCOMING = "upcoming"
private const val LABEL_SELESAI = "Selesai"
private const val ID_A = "a"
private const val ID_B = "b"
private const val EMPTY = ""
private const val NAME_2A = "Kelas 2A"
private const val NAME_2B = "Kelas 2B"
private const val CODE_2A = "AB12CD"
private const val CODE_2B = "EF34GH"
private const val ID_C1 = "c1"
private const val ID_C2 = "c2"
private const val GONE_ID = "gone"

class DetailKelasLogicTest {

    private fun module(id: String, status: String) = ModuleItem(id = id, meetingNumber = 1, title = "T$id", status = status)

    @Test
    fun `the class code prefix picks the subject`() {
        assertEquals(R.drawable.img_mapel_bahasa, resolveSubjectPreset("BHS-1", SENI).iconRes)
        assertEquals(R.drawable.img_mapel_logika, resolveSubjectPreset("LOG1", SENI).iconRes)
        assertEquals(R.drawable.img_mapel_motorik, resolveSubjectPreset("MOT1", SENI).iconRes)
        assertEquals(R.drawable.img_mapel_agama, resolveSubjectPreset("AGM1", SENI).iconRes)
        assertEquals(R.drawable.img_mapel_sosial, resolveSubjectPreset("SOS1", SENI).iconRes)
    }

    @Test
    fun `the class name picks the subject when the code does not`() {
        assertEquals(R.drawable.img_mapel_bahasa, resolveSubjectPreset(EMPTY, "Bahasa & Komunikasi").iconRes)
        assertEquals(R.drawable.img_mapel_logika, resolveSubjectPreset(EMPTY, "berpikir logis").iconRes)
        assertEquals(R.drawable.img_mapel_motorik, resolveSubjectPreset(EMPTY, "Fisik").iconRes)
        assertEquals(R.drawable.img_mapel_agama, resolveSubjectPreset(EMPTY, "Moral").iconRes)
        assertEquals(R.drawable.img_mapel_sosial, resolveSubjectPreset(EMPTY, "Emosional").iconRes)
    }

    @Test
    fun `an unknown subject falls back to art`() {
        assertEquals(R.drawable.img_mapel_seni, resolveSubjectPreset(EMPTY, "Matematika").iconRes)
        assertEquals(R.drawable.img_mapel_seni, resolveSubjectPreset(EMPTY, EMPTY).iconRes)
    }

    @Test
    fun `every preset has four meeting titles`() {
        listOf("BHS", "LOG", "MOT", "AGM", "SOS", "XYZ").forEach {
            assertEquals(4, resolveSubjectPreset(it, EMPTY).moduleTitles.size)
        }
    }

    @Test
    fun `meetings are dated two weeks ago, a week ago, today and a week ahead`() {
        val now = Calendar.getInstance().apply { set(2026, Calendar.NOVEMBER, 29, 12, 0, 0) }.time

        val lines = meetingLines(now, { "selesai $it" }, { "aktif $it" }, { "nanti $it" })

        assertEquals(listOf("selesai 15 Nov 2026", "selesai 22 Nov 2026", "aktif 29 Nov 2026", "nanti 6 Des 2026"), lines)
    }

    @Test
    fun `the status style follows the module status`() {
        assertEquals(R.string.detail_ui_status_selesai, moduleStatusStyle(STATUS_COMPLETED).label)
        assertEquals(R.string.detail_ui_status_berlangsung, moduleStatusStyle(STATUS_ONGOING).label)
        assertEquals(R.string.detail_ui_status_mendatang, moduleStatusStyle(STATUS_UPCOMING).label)
        assertEquals(R.string.detail_ui_status_mendatang, moduleStatusStyle("anything").label)
    }

    @Test
    fun `only an ongoing module is bold and uses the theme color`() {
        assertTrue(moduleStatusStyle(STATUS_ONGOING).bold)
        assertNull(moduleStatusStyle(STATUS_ONGOING).color)
        assertFalse(moduleStatusStyle(STATUS_COMPLETED).bold)
        assertFalse(moduleStatusStyle(STATUS_UPCOMING).bold)
    }

    @Test
    fun `the status line adds the date only when there is one`() {
        assertEquals("Selesai • 1 Nov 2026", moduleStatusLine(LABEL_SELESAI, "1 Nov 2026"))
        assertEquals(LABEL_SELESAI, moduleStatusLine(LABEL_SELESAI, null))
    }

    @Test
    fun `the ongoing module is selected first, then the first one`() {
        val modules = listOf(module(ID_A, STATUS_COMPLETED), module(ID_B, STATUS_ONGOING), module("c", STATUS_UPCOMING))

        assertEquals(ID_B, defaultSelectedModule(modules))
        assertEquals(ID_A, defaultSelectedModule(modules.filter { it.status != STATUS_ONGOING }))
        assertNull(defaultSelectedModule(emptyList()))
    }

    @Test
    fun `an ongoing module always looks selected next to the tapped one`() {
        val ongoing = module(ID_B, STATUS_ONGOING)
        val done = module(ID_A, STATUS_COMPLETED)

        assertTrue(isModuleSelected(ongoing, null))
        assertTrue(isModuleSelected(done, ID_A))
        assertFalse(isModuleSelected(done, ID_B))
    }

    private fun classOf(id: String, name: String, joinCode: String = EMPTY) = ClassSummary(
        id = id,
        name = name,
        gradeLevel = "2",
        schoolName = "SD",
        academicYear = "2026/2027",
        joinCode = joinCode,
        joinOpen = true,
        totalStudents = 3,
        createdAt = "2026-07-01T00:00:00Z"
    )

    @Test
    fun `a class is matched by its id first`() {
        val classes = listOf(classOf(ID_C1, NAME_2A, CODE_2A), classOf(ID_C2, NAME_2B, CODE_2B))

        assertEquals(ID_C2, matchTeacherClass(classes, ID_C2, EMPTY, EMPTY)?.id)
    }

    @Test
    fun `the id wins over a code or a name that belongs to an earlier class`() {
        val classes = listOf(classOf(ID_C1, NAME_2A, CODE_2A), classOf(ID_C2, NAME_2B, CODE_2B))

        assertEquals(ID_C2, matchTeacherClass(classes, ID_C2, CODE_2A, NAME_2A)?.id)
    }

    @Test
    fun `an unknown id is an error even when another class has the same name or code`() {
        val classes = listOf(classOf(ID_C1, NAME_2A, CODE_2A))

        assertNull(matchTeacherClass(classes, GONE_ID, CODE_2A, NAME_2A))
    }

    @Test
    fun `the join code is tried before the name when there is no id`() {
        val classes = listOf(classOf(ID_C1, NAME_2B), classOf(ID_C2, NAME_2A, CODE_2A))

        assertEquals(ID_C2, matchTeacherClass(classes, null, CODE_2A, NAME_2B)?.id)
    }

    @Test
    fun `a class is matched by its join code when the id is unknown`() {
        val classes = listOf(classOf(ID_C1, NAME_2A, CODE_2A), classOf(ID_C2, NAME_2B, CODE_2B))

        assertEquals(ID_C2, matchTeacherClass(classes, null, "ef34gh", EMPTY)?.id)
    }

    @Test
    fun `a class is matched by its name as the last resort`() {
        val classes = listOf(classOf(ID_C1, NAME_2A), classOf(ID_C2, NAME_2B))

        assertEquals(ID_C2, matchTeacherClass(classes, EMPTY, EMPTY, "kelas 2b")?.id)
    }

    @Test
    fun `an unknown class is not replaced by the first class`() {
        val classes = listOf(classOf(ID_C1, NAME_2A, CODE_2A))

        assertNull(matchTeacherClass(classes, GONE_ID, "ZZ99ZZ", "Kelas 9"))
        assertNull(matchTeacherClass(emptyList(), ID_C1, CODE_2A, NAME_2A))
    }

    @Test
    fun `a blank join code never matches a blank code of another class`() {
        val classes = listOf(classOf(ID_C1, NAME_2A, EMPTY))

        assertNull(matchTeacherClass(classes, null, EMPTY, "Kelas 9"))
    }
}
