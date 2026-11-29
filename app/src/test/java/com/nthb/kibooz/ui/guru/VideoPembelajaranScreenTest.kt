package com.nthb.kibooz.ui.guru

import com.nthb.kibooz.data.remote.VideoItem
import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val CREATED = "2026-11-20T07:00:00Z"
private const val SENI = "Seni & Kreativitas"
private const val TITLE_HURUF = "Huruf"
private const val TITLE_WARNA = "Warna"
private const val TITLE_HURUFKU = "Hurufku"
private const val ID_ONE = "1"
private const val ID_TWO = "2"
private const val ID_THREE = "3"
private const val EMPTY_QUERY = ""

class VideoPembelajaranScreenTest {

    private fun video(id: String, title: String, description: String? = null) =
        VideoItem(id, title, description, "https://example.org/$id", null, null, CREATED)

    private fun card(title: String) = StarterCard(title, "tanggal", "https://example.org/$title")

    private val noStarter = { emptyList<StarterCard>() }

    @Test
    fun `videos from the server win over everything`() {
        val loaded = listOf(video(ID_ONE, TITLE_HURUF))

        assertEquals(VideoBody.Videos(loaded), videoBody(loaded, isTeacher = true, serverFetchSucceeded = true, starter = noStarter))
        assertEquals(VideoBody.Videos(loaded), videoBody(loaded, isTeacher = false, serverFetchSucceeded = false, starter = noStarter))
    }

    @Test
    fun `a teacher whose server answered with no videos sees the empty state`() {
        assertEquals(VideoBody.EmptyTeacher, videoBody(emptyList(), isTeacher = true, serverFetchSucceeded = true, starter = noStarter))
    }

    @Test
    fun `a parent or an unreachable server falls back to the starter cards`() {
        val cards = listOf(card("a"))

        assertEquals(VideoBody.Starter(cards), videoBody(emptyList(), isTeacher = false, serverFetchSucceeded = true) { cards })
        assertEquals(VideoBody.Starter(cards), videoBody(emptyList(), isTeacher = true, serverFetchSucceeded = false) { cards })
    }

    @Test
    fun `the search matches title or description without regard to case and trims the query`() {
        val items = listOf(
            video(ID_ONE, "Mengenal Huruf", "Belajar lagu"),
            video(ID_TWO, "Dongeng", "tentang HURUF besar"),
            video(ID_THREE, TITLE_WARNA, null)
        )

        assertEquals(listOf(ID_ONE, ID_TWO), filterVideos(items, "  huruf ").map { it.id })
        assertEquals(listOf(ID_THREE), filterVideos(items, "warna").map { it.id })
        assertTrue(filterVideos(items, "tidak ada").isEmpty())
    }

    @Test
    fun `an empty query keeps every video`() {
        val items = listOf(video(ID_ONE, "A"), video(ID_TWO, "B"))

        assertEquals(items, filterVideos(items, EMPTY_QUERY))
        assertEquals(items, filterVideos(items, "   "))
    }

    @Test
    fun `the starter search looks at titles only and keeps the original index`() {
        val cards = listOf(card(TITLE_HURUF), card(TITLE_WARNA), card(TITLE_HURUFKU))

        val result = filterStarter(cards, "huruf")

        assertEquals(listOf(0, 2), result.map { it.index })
        assertEquals(listOf(TITLE_HURUF, TITLE_HURUFKU), result.map { it.value.title })
        assertEquals(3, filterStarter(cards, EMPTY_QUERY).size)
    }

    @Test
    fun `starter cards are dated today, two days ago and five days ago`() {
        val now = Calendar.getInstance().apply { set(2026, Calendar.NOVEMBER, 29, 12, 0, 0) }.time

        val cards = starterCards(SENI, now, { "hari ini $it" }, { "2 hari $it" }, { "5 hari $it" })

        assertEquals(3, cards.size)
        assertEquals("hari ini 29 November 2026", cards[0].dateLine)
        assertEquals("2 hari 27 November 2026", cards[1].dateLine)
        assertEquals("5 hari 24 November 2026", cards[2].dateLine)
    }

    @Test
    fun `starter cards carry the title and the link of the subject videos`() {
        val now = Calendar.getInstance().time

        val cards = starterCards(SENI, now, { it }, { it }, { it })
        val specs = StarterVideos.forSubject(SENI)

        assertEquals(specs.map { it.title }, cards.map { it.title })
        assertEquals(specs.map { it.videoUrl }, cards.map { it.url })
    }
}
