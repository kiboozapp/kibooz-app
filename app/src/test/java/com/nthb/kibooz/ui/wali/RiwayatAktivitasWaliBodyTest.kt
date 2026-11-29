package com.nthb.kibooz.ui.wali

import com.nthb.kibooz.R
import com.nthb.kibooz.data.remote.ApiResult
import com.nthb.kibooz.data.remote.ERROR_MALFORMED_RESPONSE
import com.nthb.kibooz.data.remote.WaliHistoryEvent
import com.nthb.kibooz.data.remote.WaliHistoryResponse
import com.nthb.kibooz.data.remote.WaliHistoryStudent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.IOException

private const val MOOD = "mood"
private const val TRASH = "trash"
private const val GUIDANCE = "guidance"
private const val CATEGORY_LABEL = "Kategori:"
private const val CATEGORY = "Sosio-emosional"
private const val DESCRIPTION = "Dicatat guru"

class RiwayatAktivitasWaliBodyTest {

    private val student = WaliHistoryStudent("s1", "Rani", "1A")

    private fun event(category: String? = null, description: String? = null) = WaliHistoryEvent(
        id = "e1",
        type = MOOD,
        guidanceCategory = category,
        title = "Judul",
        description = description,
        occurredAt = "2026-11-25T07:05:00Z"
    )

    private fun failure(status: Int, message: String?) = ApiResult.Failure(status, null, message)

    @Test
    fun `a reply with events shows them`() {
        val events = listOf(event())

        val body = waliCrossBody(ApiResult.Success(WaliHistoryResponse(student, events)))

        assertEquals(WaliCrossBody.Events(events), body)
    }

    @Test
    fun `a reply without events shows the empty note`() {
        assertEquals(WaliCrossBody.Empty, waliCrossBody(ApiResult.Success(WaliHistoryResponse(student))))
    }

    @Test
    fun `a 404 means cross date history is not active yet`() {
        assertEquals(WaliCrossBody.NotAvailable, waliCrossBody(failure(404, "Not found")))
    }

    @Test
    fun `another failure shows the server message or nothing`() {
        assertEquals(WaliCrossBody.Failed("Gagal"), waliCrossBody(failure(500, "Gagal")))
        assertEquals(WaliCrossBody.Failed(""), waliCrossBody(failure(502, null)))
    }

    @Test
    fun `a malformed reply shows no technical message`() {
        val malformed = ApiResult.Failure(200, ERROR_MALFORMED_RESPONSE, "Response has no data")

        assertEquals(WaliCrossBody.Failed(""), waliCrossBody(malformed))
    }

    @Test
    fun `a failure without a status shows no technical message`() {
        assertEquals(WaliCrossBody.Failed(""), waliCrossBody(failure(0, "Expected BEGIN_OBJECT")))
    }

    @Test
    fun `no reply at all shows the offline note`() {
        assertEquals(WaliCrossBody.Offline, waliCrossBody(ApiResult.NetworkError(IOException("timeout"))))
    }

    @Test
    fun `a rank of zero or less is written as a dash`() {
        assertEquals("#3", rankText(3))
        assertEquals("-", rankText(0))
        assertEquals("-", rankText(-1))
    }

    @Test
    fun `a blank teacher note counts as no note`() {
        assertEquals("Aktif", teacherNote("Aktif"))
        assertNull(teacherNote("   "))
        assertNull(teacherNote(null))
    }

    @Test
    fun `each known type has its own badge`() {
        assertEquals(R.string.wali_history_badge_mood, waliBadge(MOOD).label)
        assertEquals(R.string.wali_history_badge_sampah, waliBadge(TRASH).label)
        assertEquals(R.string.wali_history_badge_panduan, waliBadge(GUIDANCE).label)
    }

    @Test
    fun `an unknown type falls back to the guidance badge`() {
        assertEquals(waliBadge(GUIDANCE), waliBadge("sesuatu-baru"))
    }

    @Test
    fun `the detail joins the category and the description on two lines`() {
        val detail = waliDetail(event(category = CATEGORY, description = DESCRIPTION), CATEGORY_LABEL)

        assertEquals("$CATEGORY_LABEL $CATEGORY\n$DESCRIPTION", detail)
    }

    @Test
    fun `blank parts are skipped and no detail remains when both are blank`() {
        assertEquals(DESCRIPTION, waliDetail(event(category = " ", description = DESCRIPTION), CATEGORY_LABEL))
        assertNull(waliDetail(event(category = "", description = null), CATEGORY_LABEL))
    }

    @Test
    fun `the filters send the type values the server expects`() {
        assertEquals(listOf("all", MOOD, TRASH, GUIDANCE), WaliHistoryFilter.entries.map { it.apiValue })
    }
}
