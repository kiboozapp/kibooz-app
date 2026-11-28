package com.nthb.kibooz.ui.chat

import com.nthb.kibooz.R
import com.nthb.kibooz.data.remote.OutageKind
import com.nthb.kibooz.data.remote.ServiceOutage
import com.nthb.kibooz.data.repository.PendingMessage
import com.nthb.kibooz.ui.chat.ChatFixtures.message
import org.junit.Assert.assertEquals
import org.junit.Test

class ChatBodyViewTest {

    private val loadedWithMessage = ChatState(
        loading = false,
        loaded = true,
        timeline = ChatTimeline(listOf(message(1)))
    )

    @Test
    fun `the first load shows only the loader`() {
        assertEquals(ChatBodyView(loading = true, failed = false, empty = false, list = false), chatBodyView(ChatState()))
    }

    @Test
    fun `a loaded conversation with messages shows only the list`() {
        assertEquals(ChatBodyView(loading = false, failed = false, empty = false, list = true), chatBodyView(loadedWithMessage))
    }

    @Test
    fun `a loaded conversation without messages shows only the empty note`() {
        val state = loadedWithMessage.copy(timeline = ChatTimeline())

        assertEquals(ChatBodyView(loading = false, failed = false, empty = true, list = false), chatBodyView(state))
    }

    @Test
    fun `a pending local message alone counts as content`() {
        val state = loadedWithMessage.copy(
            timeline = ChatTimeline(),
            local = LocalMessage(PendingMessage(body = "halo"), LocalStatus.Sending())
        )

        assertEquals(ChatBodyView(loading = false, failed = false, empty = false, list = true), chatBodyView(state))
    }

    @Test
    fun `a failed first load shows only the failure`() {
        val state = ChatState(loading = false, loadError = R.string.error_network)

        assertEquals(ChatBodyView(loading = false, failed = true, empty = false, list = false), chatBodyView(state))
    }

    @Test
    fun `a conversation that is gone shows the failure and hides the messages`() {
        val state = loadedWithMessage.copy(gone = true, loadError = R.string.error_network)

        assertEquals(ChatBodyView(loading = false, failed = true, empty = false, list = false), chatBodyView(state))
    }

    @Test
    fun `a server outage hides the loader and the failure`() {
        val state = ChatState(loading = true, loadError = R.string.error_network, outage = ServiceOutage(OutageKind.OFFLINE, 30))

        assertEquals(ChatBodyView(loading = false, failed = false, empty = false, list = false), chatBodyView(state))
    }
}

class UniqueRowKeysTest {

    @Test
    fun `rows with distinct keys keep their keys`() {
        val rows = listOf(DateRow("a"), MessageRow(message(1), own = false, time = "", readByPeer = false, deletable = false, deleting = false))

        assertEquals(listOf("d:a", "m:1"), uniqueRowKeys(rows))
    }

    @Test
    fun `a repeated date marker gets a suffix so the list never sees a duplicate key`() {
        val rows = listOf(DateRow("a"), DateRow("b"), DateRow("a"), DateRow("a"))

        assertEquals(listOf("d:a", "d:b", "d:a#2", "d:a#3"), uniqueRowKeys(rows))
    }
}
