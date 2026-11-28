package com.nthb.kibooz.ui.chat

import com.nthb.kibooz.R
import com.nthb.kibooz.ui.chat.ChatFixtures.contact
import com.nthb.kibooz.ui.chat.ChatFixtures.direct
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatSectionViewTest {

    @Test
    fun `the conversation tab before any answer is loading and has no data`() {
        val view = chatSectionView(ChatListState())

        assertTrue(view.showLoading)
        assertFalse(view.hasData)
        assertFalse(view.showFailed)
    }

    @Test
    fun `an empty conversation list has data and is empty`() {
        val view = chatSectionView(ChatListState(conversations = ChatSection(loading = false, data = emptyList())))

        assertTrue(view.hasData)
        assertTrue(view.empty)
        assertFalse(view.showLoading)
    }

    @Test
    fun `a failed first load without data shows the full failure`() {
        val state = ChatListState(conversations = ChatSection(loading = false, error = R.string.error_network))
        val view = chatSectionView(state)

        assertTrue(view.showFailed)
        assertEquals(R.string.error_network, view.error)
    }

    @Test
    fun `a failed reload keeps the old data on screen instead of the full failure`() {
        val state = ChatListState(
            conversations = ChatSection(loading = false, data = listOf(direct("a")), error = R.string.error_network)
        )
        val view = chatSectionView(state)

        assertTrue(view.hasData)
        assertFalse(view.showFailed)
    }

    @Test
    fun `the new tab that was never opened counts as loading`() {
        val view = chatSectionView(ChatListState(tab = ChatListTab.NEW))

        assertTrue(view.loading)
        assertFalse(view.hasData)
    }

    @Test
    fun `the new tab with no contacts and no classes is empty`() {
        val empty = ChatListState(
            tab = ChatListTab.NEW,
            starters = ChatSection(loading = false, data = ChatStarters(emptyList(), emptyList()))
        )
        val filled = ChatListState(
            tab = ChatListTab.NEW,
            starters = ChatSection(loading = false, data = ChatStarters(listOf(contact("u1")), emptyList()))
        )

        assertTrue(chatSectionView(empty).empty)
        assertFalse(chatSectionView(filled).empty)
    }
}
