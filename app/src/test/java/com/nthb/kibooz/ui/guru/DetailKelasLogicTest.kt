package com.nthb.kibooz.ui.guru

import com.nthb.kibooz.R
import com.nthb.kibooz.data.remote.ModuleItem
import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val SENI = "Seni & Kreativitas"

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
        assertEquals(R.drawable.img_mapel_bahasa, resolveSubjectPreset("", "Bahasa & Komunikasi").iconRes)
        assertEquals(R.drawable.img_mapel_logika, resolveSubjectPreset("", "berpikir logis").iconRes)
        assertEquals(R.drawable.img_mapel_motorik, resolveSubjectPreset("", "Fisik").iconRes)
        assertEquals(R.drawable.img_mapel_agama, resolveSubjectPreset("", "Moral").iconRes)
        assertEquals(R.drawable.img_mapel_sosial, resolveSubjectPreset("", "Emosional").iconRes)
    }

    @Test
    fun `an unknown subject falls back to art`() {
        assertEquals(R.drawable.img_mapel_seni, resolveSubjectPreset("", "Matematika").iconRes)
        assertEquals(R.drawable.img_mapel_seni, resolveSubjectPreset("", "").iconRes)
    }

    @Test
    fun `every preset has four meeting titles`() {
        listOf("BHS", "LOG", "MOT", "AGM", "SOS", "XYZ").forEach {
            assertEquals(4, resolveSubjectPreset(it, "").moduleTitles.size)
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
        assertEquals(R.string.detail_ui_status_selesai, moduleStatusStyle("completed").label)
        assertEquals(R.string.detail_ui_status_berlangsung, moduleStatusStyle("ongoing").label)
        assertEquals(R.string.detail_ui_status_mendatang, moduleStatusStyle("upcoming").label)
        assertEquals(R.string.detail_ui_status_mendatang, moduleStatusStyle("anything").label)
    }

    @Test
    fun `only an ongoing module is bold and uses the theme color`() {
        assertTrue(moduleStatusStyle("ongoing").bold)
        assertNull(moduleStatusStyle("ongoing").color)
        assertFalse(moduleStatusStyle("completed").bold)
        assertFalse(moduleStatusStyle("upcoming").bold)
    }

    @Test
    fun `the status line adds the date only when there is one`() {
        assertEquals("Selesai • 1 Nov 2026", moduleStatusLine("Selesai", "1 Nov 2026"))
        assertEquals("Selesai", moduleStatusLine("Selesai", null))
    }

    @Test
    fun `the ongoing module is selected first, then the first one`() {
        val modules = listOf(module("a", "completed"), module("b", "ongoing"), module("c", "upcoming"))

        assertEquals("b", defaultSelectedModule(modules))
        assertEquals("a", defaultSelectedModule(modules.filter { it.status != "ongoing" }))
        assertNull(defaultSelectedModule(emptyList()))
    }

    @Test
    fun `an ongoing module always looks selected next to the tapped one`() {
        val ongoing = module("b", "ongoing")
        val done = module("a", "completed")

        assertTrue(isModuleSelected(ongoing, null))
        assertTrue(isModuleSelected(done, "a"))
        assertFalse(isModuleSelected(done, "b"))
    }
}
