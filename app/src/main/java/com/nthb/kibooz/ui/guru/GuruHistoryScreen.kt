package com.nthb.kibooz.ui.guru

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nthb.kibooz.R
import com.nthb.kibooz.data.remote.ApiResult
import com.nthb.kibooz.data.remote.GuruHistoryEvent
import com.nthb.kibooz.data.remote.GuruHistoryResponse
import com.nthb.kibooz.data.remote.isTechnical
import com.nthb.kibooz.ui.components.HistoryEventCard
import com.nthb.kibooz.ui.components.KiboozCurvedTitleHeader
import com.nthb.kibooz.ui.theme.KiboozTheme
import com.nthb.kibooz.util.TimeFormat

private val ChipShape = RoundedCornerShape(14.dp)

/** Penyaring jenis aktivitas. [apiValue] dikirim sebagai `type` ke server. */
internal enum class HistoryFilter(val apiValue: String, @StringRes val label: Int) {
    ALL("all", R.string.guru_history_filter_semua),
    MOOD("mood", R.string.guru_history_filter_mood),
    GUIDANCE("guidance", R.string.guru_history_filter_panduan),
    VIDEO("video", R.string.guru_history_filter_video)
}

/** Isi daftar. Hanya satu yang tampil, dan [Events] memuat catatan dari server. */
internal sealed interface HistoryBody {
    data object Loading : HistoryBody
    data object Empty : HistoryBody
    data object NotAvailable : HistoryBody
    data object Offline : HistoryBody
    data class Failed(val message: String) : HistoryBody
    data class Events(val response: GuruHistoryResponse) : HistoryBody
}

/**
 * Mengubah balasan server menjadi isi daftar. Status 404 berarti server belum punya riwayat lintas tanggal.
 * Kegagalan teknis memakai pesan kosong, sehingga layar menampilkan teks bawaan dan bukan pesan Inggris dari klien.
 */
internal fun historyBody(result: ApiResult<GuruHistoryResponse>): HistoryBody = when (result) {
    is ApiResult.Success ->
        if (result.data.events.isEmpty()) HistoryBody.Empty else HistoryBody.Events(result.data)
    is ApiResult.Failure ->
        if (result.status == 404) HistoryBody.NotAvailable else HistoryBody.Failed(if (result.isTechnical()) "" else result.message.orEmpty())
    is ApiResult.NetworkError -> HistoryBody.Offline
}

/** Warna dan label lencana jenis aktivitas. Jenis yang tidak dikenal dianggap video belajar, seperti sebelumnya. */
internal data class HistoryBadge(@StringRes val label: Int, val text: Color, val background: Color)

internal fun historyBadge(type: String): HistoryBadge = when (type) {
    "mood" -> HistoryBadge(R.string.guru_history_badge_mood, Color(0xFF6B46C1), Color(0xFFF1EEFD))
    "guidance" -> HistoryBadge(R.string.guru_history_badge_panduan, Color(0xFF2B6CB0), Color(0xFFEBF8FF))
    else -> HistoryBadge(R.string.guru_history_badge_video, Color(0xFF2F855A), Color(0xFFE6FFFA))
}

/** Baris keterangan di bawah judul. Nama pelaku dan deskripsi yang kosong dilewati, null bila keduanya kosong. */
internal fun historyDetail(event: GuruHistoryEvent, byLabel: String): String? {
    val parts = buildList {
        event.actorName?.takeIf { it.isNotBlank() }?.let { add("$byLabel $it") }
        event.description?.takeIf { it.isNotBlank() }?.let { add(it) }
    }
    return parts.takeIf { it.isNotEmpty() }?.joinToString("\n")
}

/**
 * Linimasa riwayat aktivitas kelas untuk Guru. Tampilannya sama dengan layar XML. [subtitle] null memakai teks
 * "memuat" bawaan. Layar tidak punya ViewModel, jadi pemuatannya tetap di activity.
 */
@Composable
internal fun GuruHistoryScreen(
    subtitle: String?,
    filter: HistoryFilter,
    body: HistoryBody,
    onBack: () -> Unit,
    onFilter: (HistoryFilter) -> Unit
) {
    Column(Modifier.fillMaxSize().background(colorResource(R.color.kibooz_background)).navigationBarsPadding()) {
        KiboozCurvedTitleHeader(
            title = stringResource(R.string.guru_history_judul),
            subtitle = subtitle ?: stringResource(R.string.guru_history_subjudul_memuat),
            onBack = onBack,
            titleSize = 21.sp,
            topPadding = 20.dp,
            bottomPadding = 28.dp
        )
        Filters(filter, onFilter)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, top = 8.dp, end = 20.dp, bottom = 28.dp)
        ) {
            when (body) {
                is HistoryBody.Events -> body.response.events.forEach { EventCard(it) }
                HistoryBody.Loading -> Note(stringResource(R.string.guru_history_memuat))
                HistoryBody.Empty -> Note(stringResource(R.string.guru_history_kosong))
                HistoryBody.NotAvailable -> Note(stringResource(R.string.guru_history_belum_tersedia))
                HistoryBody.Offline -> Note(stringResource(R.string.guru_history_offline))
                is HistoryBody.Failed -> Note(body.message.ifBlank { stringResource(R.string.riwayat_ui_gagal_default) })
            }
        }
    }
}

@Composable
private fun Filters(selected: HistoryFilter, onFilter: (HistoryFilter) -> Unit) {
    // Jarak samping di luar gulir, jadi chip terpotong di tepi jarak seperti HorizontalScrollView di layar XML
    Row(
        Modifier
            .padding(horizontal = 20.dp)
            .horizontalScroll(rememberScrollState())
            .padding(top = 14.dp, bottom = 6.dp)
    ) {
        HistoryFilter.entries.forEachIndexed { index, filter ->
            val active = filter == selected
            Text(
                text = stringResource(filter.label),
                modifier = Modifier
                    .padding(start = if (index == 0) 0.dp else 8.dp)
                    .clip(ChipShape)
                    .background(if (active) colorResource(R.color.kibooz_primary_purple) else Color.Transparent)
                    // Chip di layar XML tidak punya riak, jadi sentuhannya tanpa indikasi
                    .selectable(
                        selected = active,
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.Tab
                    ) { onFilter(filter) }
                    .padding(horizontal = 16.dp, vertical = 7.dp),
                color = if (active) Color.White else colorResource(R.color.kibooz_text_muted),
                fontSize = 13.sp,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal
            )
        }
    }
}

@Composable
private fun Note(text: String) {
    Text(
        text = text,
        modifier = Modifier.fillMaxWidth().padding(vertical = 36.dp),
        color = colorResource(R.color.kibooz_text_muted),
        fontSize = 14.sp,
        textAlign = TextAlign.Center
    )
}

@Composable
private fun EventCard(event: GuruHistoryEvent) {
    val badge = historyBadge(event.type)
    HistoryEventCard(
        badgeLabel = stringResource(badge.label),
        badgeText = badge.text,
        badgeBackground = badge.background,
        time = TimeFormat.localDateTime(event.occurredAt) ?: event.occurredAt,
        title = event.title,
        detail = historyDetail(event, byLabel = stringResource(R.string.guru_history_oleh))
    )
}

private val SampleEvents = listOf(
    GuruHistoryEvent(
        id = "e1", type = "mood", classId = "c1", className = "1A", actorName = "Bu Sari",
        title = "Mood siswa dipindai", description = "8 siswa senang, 1 sedih", occurredAt = "2026-11-25T07:05:00Z"
    ),
    GuruHistoryEvent(
        id = "e2", type = "video", classId = "c1", className = "1A",
        title = "Video belajar diputar", occurredAt = "2026-11-24T09:30:00Z"
    )
)

@Preview(showBackground = true, heightDp = 640)
@Composable
private fun GuruHistoryPreview() {
    KiboozTheme {
        GuruHistoryScreen(
            subtitle = "Kelas 1A (2 catatan)",
            filter = HistoryFilter.ALL,
            body = HistoryBody.Events(GuruHistoryResponse(events = SampleEvents, total = 2)),
            onBack = {},
            onFilter = {}
        )
    }
}

@Preview(showBackground = true, heightDp = 640)
@Composable
private fun GuruHistoryEmptyPreview() {
    KiboozTheme {
        GuruHistoryScreen(
            subtitle = null,
            filter = HistoryFilter.MOOD,
            body = HistoryBody.Empty,
            onBack = {},
            onFilter = {}
        )
    }
}
