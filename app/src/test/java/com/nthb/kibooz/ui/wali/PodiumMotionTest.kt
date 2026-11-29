package com.nthb.kibooz.ui.wali

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val DELTA = 0.0001f
private const val POINTS = 240

class PodiumMotionTest {

    @Test
    fun `columns rise from third place to first and skip missing places`() {
        assertEquals(listOf(2, 1, 0), PodiumMotion.order(3))
        assertEquals(listOf(1, 0), PodiumMotion.order(2))
        assertEquals(listOf(0), PodiumMotion.order(1))
        assertTrue(PodiumMotion.order(0).isEmpty())
    }

    @Test
    fun `a column waits its turn hidden and low with zero points`() {
        val first = PodiumMotion.slot(rank = 0, count = 3, points = POINTS, elapsed = 0f)

        assertEquals(0f, first.rise, DELTA)
        assertEquals(0f, first.alpha, DELTA)
        assertEquals(0.6f, first.scale, DELTA)
        assertEquals(0, first.points)
    }

    @Test
    fun `third place starts first and first place starts last`() {
        assertTrue(PodiumMotion.slot(2, 3, POINTS, 200f).rise > 0f)
        assertEquals(0f, PodiumMotion.slot(1, 3, POINTS, 100f).rise, DELTA)
        assertEquals(0f, PodiumMotion.slot(0, 3, POINTS, 299f).rise, DELTA)
        assertTrue(PodiumMotion.slot(0, 3, POINTS, 400f).rise > 0f)
    }

    @Test
    fun `a finished column sits in place, fully shown and with its final points`() {
        val done = PodiumMotion.slot(rank = 1, count = 3, points = POINTS, elapsed = PodiumMotion.FINISHED)

        assertEquals(1f, done.rise, DELTA)
        assertEquals(1f, done.alpha, DELTA)
        assertEquals(1f, done.scale, DELTA)
        assertEquals(POINTS, done.points)
    }

    @Test
    fun `the points count up and never go past the final value`() {
        val samples = (0..1500 step 50).map { PodiumMotion.slot(2, 3, POINTS, it.toFloat()).points }

        assertEquals(samples.sorted(), samples)
        assertTrue(samples.all { it in 0..POINTS })
        assertEquals(POINTS, samples.last())
    }

    @Test
    fun `the rise overshoots the final position before settling`() {
        val peak = (0..550 step 10).maxOf { PodiumMotion.slot(2, 3, POINTS, it.toFloat()).rise }

        assertTrue(peak > 1f)
    }

    @Test
    fun `the crown drops after the first place column has risen`() {
        val before = PodiumMotion.crown(count = 3, elapsed = 0f)
        val done = PodiumMotion.crown(count = 3, elapsed = PodiumMotion.FINISHED)

        assertEquals(-40f, before.translationDp, DELTA)
        assertEquals(0f, before.alpha, DELTA)
        assertEquals(-15f, before.rotation, DELTA)
        assertEquals(0f, done.translationDp, DELTA)
        assertEquals(1f, done.alpha, DELTA)
        assertEquals(0f, done.rotation, DELTA)
    }

    @Test
    fun `the crown never gets an alpha above one`() {
        assertTrue((0..2000 step 25).all { PodiumMotion.crown(3, it.toFloat()).alpha in 0f..1f })
    }

    @Test
    fun `the whole animation ends after the crown has dropped`() {
        assertEquals(0f, PodiumMotion.totalMillis(0), DELTA)
        assertEquals(1000f + 300f, PodiumMotion.totalMillis(3), DELTA)
        assertEquals(1000f + 150f, PodiumMotion.totalMillis(2), DELTA)
        assertEquals(1000f, PodiumMotion.totalMillis(1), DELTA)
    }

    @Test
    fun `no value changes once the animation is over`() {
        val total = PodiumMotion.totalMillis(3)

        assertEquals(PodiumMotion.slot(0, 3, POINTS, total), PodiumMotion.slot(0, 3, POINTS, total + 5000f))
        assertEquals(PodiumMotion.crown(3, total), PodiumMotion.crown(3, total + 5000f))
    }
}
