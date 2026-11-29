package com.nthb.kibooz.util

/** Laporan crash hanya menyala di build rilis yang diberi DSN. Build debug dan build uji tidak pernah mengirim apa pun. */
internal fun crashReportingEnabled(isDebug: Boolean, dsn: String): Boolean = !isDebug && dsn.isNotBlank()

/** Bagian jalur yang terlihat seperti id (angka, UUID atau kode kelas), diganti supaya tidak ikut terkirim. */
private val IdSegment = Regex("""^(\d+|[0-9a-fA-F]{8}(-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}|[0-9A-Z]{8,})$""")

private const val ID_PLACEHOLDER = ":id"

/**
 * Membersihkan satu alamat sebelum dikirim sebagai jejak. Query dan fragmen dibuang, dan bagian jalur yang berupa id
 * diganti [ID_PLACEHOLDER]. Host dan nama jalur biasa tetap ada supaya jejaknya masih berguna.
 */
internal fun scrubUrl(url: String): String {
    val withoutTail = url.substringBefore('#').substringBefore('?')
    val schemeEnd = withoutTail.indexOf("://")
    if (schemeEnd < 0) return withoutTail
    val hostStart = schemeEnd + 3
    val pathStart = withoutTail.indexOf('/', hostStart)
    if (pathStart < 0) return withoutTail
    val head = withoutTail.substring(0, pathStart)
    val path = withoutTail.substring(pathStart).split('/').joinToString("/") { segment ->
        if (IdSegment.matches(segment)) ID_PLACEHOLDER else segment
    }
    return head + path
}
