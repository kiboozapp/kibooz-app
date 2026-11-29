package com.nthb.kibooz.ui.guru

import com.nthb.kibooz.R
import com.nthb.kibooz.data.remote.ApiResult
import com.nthb.kibooz.data.remote.ERROR_MALFORMED_RESPONSE
import com.nthb.kibooz.data.remote.GuruHistoryEvent
import com.nthb.kibooz.data.remote.GuruHistoryResponse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.IOException

private const val MOOD = "mood"
private const val GUIDANCE = "guidance"
private const val VIDEO = "video"

class GuruHistoryBodyTest {

    private val byLabel = "Oleh:"
    private val actor = "Bu Sari"
    private val description = "8 siswa senang"
    private val serverMessage = "Terjadi kesalahan"

    private fun event(
        type: String = MOOD,
        actor: String? = null,
        description: String? = null
    ) = GuruHistoryEvent(
        id = "e1",
        type = type,
        classId = "c1",
        className = "1A",
        actorName = actor,
        title = "Judul",
        description = description,
        occurredAt = "2026-11-25T07:05:00Z"
    )

    private fun failure(status: Int, message: String?) = ApiResult.Failure(status, null, message)

    @Test
    fun `a reply with events shows them`() {
        val response = GuruHistoryResponse(events = listOf(event()), total = 1)

        assertEquals(HistoryBody.Events(response), historyBody(ApiResult.Success(response)))
    }

    @Test
    fun `a reply without events shows the empty note`() {
        assertEquals(HistoryBody.Empty, historyBody(ApiResult.Success(GuruHistoryResponse())))
    }

    @Test
    fun `a 404 means the server has no cross date history yet`() {
        assertEquals(HistoryBody.NotAvailable, historyBody(failure(404, "Not found")))
    }

    @Test
    fun `another failure shows the server message`() {
        assertEquals(HistoryBody.Failed(serverMessage), historyBody(failure(500, serverMessage)))
    }

    @Test
    fun `a failure without a message shows an empty note`() {
        assertEquals(HistoryBody.Failed(""), historyBody(failure(502, null)))
    }

    @Test
    fun `a malformed reply shows the default note and not the technical message`() {
        val malformed = ApiResult.Failure(200, ERROR_MALFORMED_RESPONSE, "Response has no data")

        assertEquals(HistoryBody.Failed(""), historyBody(malformed))
    }

    @Test
    fun `a failure without a status shows the default note and not the technical message`() {
        assertEquals(HistoryBody.Failed(""), historyBody(failure(0, "Expected BEGIN_OBJECT")))
    }

    @Test
    fun `a 404 stays not available even when the reply was malformed`() {
        val malformed = ApiResult.Failure(404, ERROR_MALFORMED_RESPONSE, "Response has no data")

        assertEquals(HistoryBody.NotAvailable, historyBody(malformed))
    }

    @Test
    fun `a failure with a server error code still shows the server message`() {
        assertEquals(
            HistoryBody.Failed(serverMessage),
            historyBody(ApiResult.Failure(500, "SERVER_ERROR", serverMessage))
        )
    }

    @Test
    fun `no reply at all shows the offline note`() {
        assertEquals(HistoryBody.Offline, historyBody(ApiResult.NetworkError(IOException("timeout"))))
    }

    @Test
    fun `each known type has its own badge`() {
        assertEquals(R.string.guru_history_badge_mood, historyBadge(MOOD).label)
        assertEquals(R.string.guru_history_badge_panduan, historyBadge(GUIDANCE).label)
        assertEquals(R.string.guru_history_badge_video, historyBadge(VIDEO).label)
    }

    @Test
    fun `an unknown type falls back to the video badge`() {
        assertEquals(historyBadge(VIDEO), historyBadge("sesuatu-baru"))
    }

    @Test
    fun `the detail joins the actor and the description on two lines`() {
        val detail = historyDetail(event(actor = actor, description = description), byLabel)

        assertEquals("$byLabel $actor\n$description", detail)
    }

    @Test
    fun `blank parts are skipped and no detail remains when both are blank`() {
        assertEquals(description, historyDetail(event(actor = "  ", description = description), byLabel))
        assertNull(historyDetail(event(actor = "", description = null), byLabel))
    }

    @Test
    fun `the filters send the type values the server expects`() {
        assertEquals(listOf("all", MOOD, GUIDANCE, VIDEO), HistoryFilter.entries.map { it.apiValue })
    }
}
