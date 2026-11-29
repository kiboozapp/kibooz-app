package com.nthb.kibooz.ui.guru

import com.nthb.kibooz.data.remote.ForumAuthor
import com.nthb.kibooz.data.remote.ForumThreadItem
import com.nthb.kibooz.data.session.Role
import com.nthb.kibooz.data.session.SessionUser
import com.nthb.kibooz.util.ForumSubject
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private const val USER_ID = "u-1"
private const val USER_NAME = "Rina Wulandari"
private const val OTHER_NAME = "Bu Sari"
private const val FIRST_TIME = "2026-11-25T07:05:00Z"
private const val SECOND_TIME = "2026-11-25T07:30:00Z"
private const val GURU = "GURU"
private const val WALI = "WALI"

class ForumDiskusiMessagesTest {

    private val utc = TimeZone.getTimeZone("UTC")
    private val user = SessionUser(USER_ID, "rina@example.org", USER_NAME, Role.WALI, null)

    private fun thread(
        id: String = "t1",
        authorId: String = "u-2",
        author: String = OTHER_NAME,
        role: String = GURU,
        subject: ForumSubject = ForumSubject.SENI,
        createdAt: String = FIRST_TIME
    ) = ForumThreadItem(
        id = id,
        title = "Diskusi",
        body = "Isi $id",
        subjectCode = subject.code,
        author = ForumAuthor(authorId, author, role),
        createdAt = createdAt
    )

    @Test
    fun `a thread by another author keeps the author name and the role label`() {
        val message = forumMessage(thread(role = GURU), user, utc)

        assertEquals("$OTHER_NAME ($ROLE_LABEL_GURU)", message.sender)
        assertFalse(message.self)
        assertEquals("07:05", message.time)
    }

    @Test
    fun `any role but guru is labelled as a parent`() {
        assertEquals("$OTHER_NAME ($ROLE_LABEL_WALI)", forumMessage(thread(role = WALI), user, utc).sender)
        assertEquals("$OTHER_NAME ($ROLE_LABEL_WALI)", forumMessage(thread(role = "ADMIN"), user, utc).sender)
    }

    @Test
    fun `the guru role matches without regard to case`() {
        assertEquals("$OTHER_NAME ($ROLE_LABEL_GURU)", forumMessage(thread(role = "guru"), user, utc).sender)
    }

    @Test
    fun `a thread with the same author id is the own message`() {
        val message = forumMessage(thread(authorId = USER_ID, author = "Nama Lain", role = WALI), user, utc)

        assertTrue(message.self)
        assertEquals("$SELF_LABEL ($ROLE_LABEL_WALI)", message.sender)
    }

    @Test
    fun `a thread with the same author name is the own message even in other letter case`() {
        val message = forumMessage(thread(authorId = "u-9", author = USER_NAME.uppercase()), user, utc)

        assertTrue(message.self)
    }

    @Test
    fun `nothing is own without a signed in user`() {
        assertFalse(forumMessage(thread(authorId = USER_ID), null, utc).self)
    }

    @Test
    fun `an unreadable time falls back to the default label`() {
        assertEquals(DEFAULT_TIME_LABEL, forumMessage(thread(createdAt = "kemarin"), user, utc).time)
    }

    @Test
    fun `messages of the other subjects are left out and the rest is oldest first`() {
        val newer = thread(id = "newer", createdAt = SECOND_TIME)
        val older = thread(id = "older", createdAt = FIRST_TIME)
        val elsewhere = thread(id = "elsewhere", subject = ForumSubject.BAHASA)

        val messages = forumMessages(listOf(newer, elsewhere, older), ForumSubject.SENI, user, utc)

        assertEquals(listOf("Isi older", "Isi newer"), messages.map { it.body })
    }

    @Test
    fun `a subject without threads gives no messages`() {
        assertTrue(forumMessages(listOf(thread()), ForumSubject.LOGIKA, user, utc).isEmpty())
    }
}
