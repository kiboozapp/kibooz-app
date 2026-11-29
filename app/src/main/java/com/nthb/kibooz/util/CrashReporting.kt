package com.nthb.kibooz.util

import io.sentry.android.core.SentryAndroidOptions

/** Laporan crash hanya menyala di build rilis yang diberi DSN. Build debug dan build uji tidak pernah mengirim apa pun. */
internal fun crashReportingEnabled(isDebug: Boolean, dsn: String): Boolean = !isDebug && dsn.isNotBlank()

/** Persentase transaksi kinerja yang dikirim. Kecil, karena tiap kejadian ikut dihitung ke kuota Sentry. */
internal const val TRACES_SAMPLE_RATE = 0.05

/** Hanya build rilis yang melapor, jadi lingkungan dipatok ke produksi agar perubahan bawaan SDK tidak mengganti label kejadian. */
internal const val SENTRY_ENVIRONMENT = "production"

/**
 * Pengaturan Sentry untuk aplikasi anak. Tidak ada data akun, tangkapan layar, hierarki tampilan, atau isi permintaan.
 * Yang tetap terkirim adalah bawaan SDK, yaitu jejak crash, jejak aktivitas bawaan, konteks perangkat seperti model
 * dan versi Android, serta satu id instalasi acak per pemasangan. Aturannya ada di docs/product-rules.md.
 */
internal fun configureSentry(options: SentryAndroidOptions, dsn: String, versionName: String) {
    options.dsn = dsn
    options.release = "com.nthb.kibooz@$versionName"
    options.environment = SENTRY_ENVIRONMENT
    options.isSendDefaultPii = false
    options.isAttachScreenshot = false
    options.isAttachViewHierarchy = false
    options.tracesSampleRate = TRACES_SAMPLE_RATE
}
