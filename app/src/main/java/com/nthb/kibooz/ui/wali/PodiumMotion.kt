package com.nthb.kibooz.ui.wali

import kotlin.math.PI
import kotlin.math.cos

/** Posisi satu kolom juara pada satu saat. [rise] bernilai 1 saat kolom sudah naik penuh dan boleh sedikit melewati 1. */
internal data class SlotMotion(val rise: Float, val alpha: Float, val scale: Float, val points: Int)

/** Posisi mahkota pada satu saat. [translationDp] negatif berarti masih di atas tempat akhirnya. */
internal data class CrownMotion(val translationDp: Float, val alpha: Float, val rotation: Float)

/**
 * Jadwal animasi masuk podium sebagai fungsi waktu. Kolom juara 3, 2, lalu 1 naik bergantian dari balik bottom sheet,
 * avatar membesar, poin menghitung naik, dan mahkota jatuh ke atas juara 1. Semua nilai dihitung dari milidetik yang
 * sudah berlalu, jadi layar tinggal menggambar nilainya dan jadwalnya bisa diuji tanpa tampilan.
 */
internal object PodiumMotion {
    /** Waktu berlalu yang menandai animasi selesai, dipakai saat podium harus langsung tampil di keadaan akhir. */
    const val FINISHED = 1_000_000f

    private const val STAGGER_MILLIS = 150f
    private const val RISE_MILLIS = 550f
    private const val RISE_OVERSHOOT = 0.8f
    private const val COUNT_EXTRA_MILLIS = 250f
    private const val POP_MILLIS = 350f
    private const val POP_OVERSHOOT = 2.5f
    private const val AVATAR_START_SCALE = 0.6f
    private const val CROWN_MILLIS = 450f
    private const val CROWN_DROP_DP = 40f
    private const val CROWN_START_ROTATION = -15f

    /** Urutan naik dari juara 3 sampai 1 untuk [count] juara. Juara yang belum ada dilewati. */
    fun order(count: Int): List<Int> = listOf(2, 1, 0).filter { it < count }

    /** Gerak kolom [rank] (0 sampai 2) dengan poin akhir [points]. */
    fun slot(rank: Int, count: Int, points: Int, elapsed: Float): SlotMotion {
        val delay = delayOf(rank, count)
        val count01 = decelerate(fraction(elapsed, delay, RISE_MILLIS + COUNT_EXTRA_MILLIS))
        return SlotMotion(
            rise = overshoot(fraction(elapsed, delay, RISE_MILLIS), RISE_OVERSHOOT),
            alpha = accelerateDecelerate(fraction(elapsed, delay, RISE_MILLIS / 2)),
            scale = AVATAR_START_SCALE +
                (1f - AVATAR_START_SCALE) * overshoot(fraction(elapsed, delay + RISE_MILLIS * 2 / 3, POP_MILLIS), POP_OVERSHOOT),
            points = (points * count01).toInt()
        )
    }

    /** Gerak mahkota di atas juara 1. Mahkota jatuh setelah kolom juara 1 selesai naik. */
    fun crown(count: Int, elapsed: Float): CrownMotion {
        val delay = delayOf(0, count) + RISE_MILLIS
        val progress = overshoot(fraction(elapsed, delay, CROWN_MILLIS), POP_OVERSHOOT)
        return CrownMotion(
            translationDp = -CROWN_DROP_DP * (1f - progress),
            alpha = progress.coerceIn(0f, 1f),
            rotation = CROWN_START_ROTATION * (1f - progress)
        )
    }

    /** Lama seluruh animasi untuk [count] juara, 0 bila tidak ada juara. */
    fun totalMillis(count: Int): Float {
        val order = order(count)
        if (order.isEmpty()) return 0f
        val columns = order.maxOf { delayOf(it, count) + RISE_MILLIS + COUNT_EXTRA_MILLIS }
        val crown = delayOf(0, count) + RISE_MILLIS + CROWN_MILLIS
        return maxOf(columns, crown)
    }

    private fun delayOf(rank: Int, count: Int): Float = order(count).indexOf(rank).coerceAtLeast(0) * STAGGER_MILLIS

    private fun fraction(elapsed: Float, delay: Float, duration: Float): Float = ((elapsed - delay) / duration).coerceIn(0f, 1f)

    // Rumus yang sama dengan OvershootInterpolator, AccelerateDecelerateInterpolator dan DecelerateInterpolator
    private fun overshoot(t: Float, tension: Float): Float {
        val shifted = t - 1f
        return shifted * shifted * ((tension + 1f) * shifted + tension) + 1f
    }

    private fun accelerateDecelerate(t: Float): Float = (cos((t + 1f) * PI) / 2.0 + 0.5).toFloat()

    private fun decelerate(t: Float): Float = 1f - (1f - t) * (1f - t)
}
