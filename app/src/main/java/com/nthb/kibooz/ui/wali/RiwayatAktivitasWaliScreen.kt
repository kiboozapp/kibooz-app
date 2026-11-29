package com.nthb.kibooz.ui.wali

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.layout
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nthb.kibooz.R
import com.nthb.kibooz.data.remote.ApiResult
import com.nthb.kibooz.data.remote.RecommendedGuidance
import com.nthb.kibooz.data.remote.WaliHistoryEvent
import com.nthb.kibooz.data.remote.WaliHistoryResponse
import com.nthb.kibooz.data.remote.isTechnical
import com.nthb.kibooz.ui.components.HistoryEventCard
import com.nthb.kibooz.ui.components.KiboozCurvedTitleHeader
import com.nthb.kibooz.ui.components.outlinedCard
import com.nthb.kibooz.ui.theme.KiboozTheme
import com.nthb.kibooz.util.TimeFormat

private val ChipShape = RoundedCornerShape(14.dp)
private val SampahColor = Color(0xFF38A169)
private val SampahTitleColor = Color(0xFF2F855A)
private val PanduanColor = Color(0xFF3182CE)
private val PanduanTitleColor = Color(0xFF2B6CB0)

/** Penyaring jenis riwayat lintas tanggal. [apiValue] dikirim sebagai `type` ke server. */
internal enum class WaliHistoryFilter(val apiValue: String, @StringRes val label: Int) {
    ALL("all", R.string.wali_history_filter_semua),
    MOOD("mood", R.string.wali_history_filter_mood),
    TRASH("trash", R.string.wali_history_filter_sampah),
    GUIDANCE("guidance", R.string.wali_history_filter_panduan)
}

/**
 * Ringkasan di atas layar dari dasbor Wali. [Loading] dan [Unavailable] memakai teks bawaan layar XML, dan [Loaded]
 * membawa teks yang sudah jadi. [Loaded.guidance] null menyembunyikan kartu panduan.
 */
internal sealed interface WaliSummary {
    data object Loading : WaliSummary
    data object Unavailable : WaliSummary
    data class Loaded(
        val subtitle: String,
        val rank: String,
        val points: String,
        val sorted: String,
        val moodTitle: String,
        val moodNotes: String,
        val moodTime: String,
        val trashDetail: String,
        val guidance: RecommendedGuidance?,
        val category: String
    ) : WaliSummary
}

/** Isi riwayat lintas tanggal. Hanya satu yang tampil. [Initial] berlaku sampai dasbor selesai dimuat. */
internal sealed interface WaliCrossBody {
    data object Initial : WaliCrossBody
    data object Loading : WaliCrossBody
    data object NoStudent : WaliCrossBody
    data object Empty : WaliCrossBody
    data object NotAvailable : WaliCrossBody
    data object Offline : WaliCrossBody
    data class Failed(val message: String) : WaliCrossBody
    data class Events(val events: List<WaliHistoryEvent>) : WaliCrossBody
}

/**
 * Mengubah balasan server menjadi isi daftar. Status 404 berarti server belum mengaktifkan riwayat lintas tanggal.
 * Kegagalan teknis memakai pesan kosong, sehingga layar menampilkan teks bawaan dan bukan pesan Inggris dari klien.
 */
internal fun waliCrossBody(result: ApiResult<WaliHistoryResponse>): WaliCrossBody = when (result) {
    is ApiResult.Success ->
        if (result.data.events.isEmpty()) WaliCrossBody.Empty else WaliCrossBody.Events(result.data.events)
    is ApiResult.Failure ->
        if (result.status == 404) WaliCrossBody.NotAvailable else WaliCrossBody.Failed(if (result.isTechnical()) "" else result.message.orEmpty())
    is ApiResult.NetworkError -> WaliCrossBody.Offline
}

/** Peringkat kelas untuk kartu ringkasan. Peringkat 0 atau kurang berarti belum ada, ditulis "-". */
internal fun rankText(classRank: Int): String = if (classRank > 0) "#$classRank" else "-"

/** Catatan guru yang dipakai, atau null jika kosong atau hanya spasi. */
internal fun teacherNote(raw: String?): String? = raw?.takeIf { it.isNotBlank() }

/** Warna dan label lencana jenis riwayat. Jenis yang tidak dikenal dianggap panduan asuh, seperti sebelumnya. */
internal data class WaliBadge(@StringRes val label: Int, val text: Color, val background: Color)

internal fun waliBadge(type: String): WaliBadge = when (type) {
    "mood" -> WaliBadge(R.string.wali_history_badge_mood, Color(0xFF6B46C1), Color(0xFFF1EEFD))
    "trash" -> WaliBadge(R.string.wali_history_badge_sampah, Color(0xFF2F855A), Color(0xFFE6FFFA))
    else -> WaliBadge(R.string.wali_history_badge_panduan, Color(0xFF2B6CB0), Color(0xFFEBF8FF))
}

/** Keterangan di bawah judul. Kategori dan deskripsi yang kosong dilewati, null bila keduanya kosong. */
internal fun waliDetail(event: WaliHistoryEvent, categoryLabel: String): String? {
    val parts = buildList {
        event.guidanceCategory?.takeIf { it.isNotBlank() }?.let { add("$categoryLabel $it") }
        event.description?.takeIf { it.isNotBlank() }?.let { add(it) }
    }
    return parts.takeIf { it.isNotEmpty() }?.joinToString("\n")
}

/** Yang dilakukan layar ini. Kartu mood memilih penyaring mood, dan kartu panduan membuka detail panduan. */
internal data class WaliHistoryActions(
    val onBack: () -> Unit,
    val onMood: () -> Unit,
    val onTrash: () -> Unit,
    val onGuidance: (RecommendedGuidance) -> Unit,
    val onFilter: (WaliHistoryFilter) -> Unit
)

/**
 * Riwayat aktivitas anak untuk Wali. Tampilannya sama dengan layar XML, termasuk kartu angka yang menimpa kepala
 * melengkung. Layar tidak punya ViewModel, jadi pemuatannya tetap di activity.
 */
@Composable
internal fun RiwayatAktivitasWaliScreen(
    summary: WaliSummary,
    filter: WaliHistoryFilter,
    body: WaliCrossBody,
    actions: WaliHistoryActions
) {
    val loaded = summary as? WaliSummary.Loaded
    Column(Modifier.fillMaxSize().background(colorResource(R.color.kibooz_background)).navigationBarsPadding()) {
        KiboozCurvedTitleHeader(
            title = stringResource(R.string.wali_history_judul),
            subtitle = when (summary) {
                is WaliSummary.Loaded -> summary.subtitle
                WaliSummary.Unavailable -> stringResource(R.string.wali_history_subjudul_aman)
                WaliSummary.Loading -> stringResource(R.string.wali_history_subjudul_memuat)
            },
            onBack = actions.onBack,
            titleSize = 22.sp,
            topPadding = 20.dp,
            bottomPadding = 36.dp
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                // Kartu angka menimpa 20dp kepala melengkung, jadi area gulir naik ke atas dan tidak memotongnya
                .extendUp(METRICS_OVERLAP)
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 24.dp)
        ) {
            Metrics(loaded)
            SectionTitle(R.string.wali_history_kronologi, 20.dp)
            MoodCard(loaded, actions.onMood)
            TrashCard(loaded, actions.onTrash)
            // Tanpa panduan yang cocok kartunya hilang. Sebelum dasbor termuat ia tampil dengan teks awal, tanpa aksi
            if (loaded == null || loaded.guidance != null) GuidanceCard(loaded, actions.onGuidance)
            SectionTitle(R.string.wali_history_lintas_judul, 20.dp)
            Filters(filter, actions.onFilter)
            CrossDate(body)
        }
    }
}

private val METRICS_OVERLAP = 20.dp

/**
 * Memperpanjang area ke atas sejauh [amount] tanpa mengubah tinggi yang dipakainya, sehingga isinya menimpa yang di atas.
 * Tanpa tinggi maksimum yang terbatas, area diukur biasa karena tinggi tak hingga tidak bisa ditambah.
 */
private fun Modifier.extendUp(amount: Dp): Modifier = layout { measurable, constraints ->
    if (!constraints.hasBoundedHeight) {
        val plain = measurable.measure(constraints)
        return@layout layout(plain.width, plain.height) { plain.place(0, 0) }
    }
    val up = amount.roundToPx()
    val height = constraints.maxHeight
    val placeable = measurable.measure(constraints.copy(minHeight = height + up, maxHeight = height + up))
    layout(placeable.width, height) { placeable.place(0, -up) }
}

@Composable
private fun SectionTitle(@StringRes text: Int, top: Dp) {
    Text(
        text = stringResource(text),
        modifier = Modifier.padding(top = top),
        color = colorResource(R.color.kibooz_text_dark),
        fontSize = 16.sp,
        fontWeight = FontWeight.Bold
    )
}

@Composable
private fun Metrics(loaded: WaliSummary.Loaded?) {
    Row(Modifier.fillMaxWidth()) {
        Metric(loaded?.rank ?: "-", colorResource(R.color.kibooz_yellow_accent), R.string.wali_history_peringkat, Modifier.weight(1f).padding(end = 6.dp))
        Metric(loaded?.points ?: "0", colorResource(R.color.kibooz_primary_purple), R.string.wali_history_poin_eco, Modifier.weight(1f).padding(horizontal = 3.dp))
        Metric(loaded?.sorted ?: "0", SampahColor, R.string.wali_history_pilah_sampah, Modifier.weight(1f).padding(start = 6.dp))
    }
}

@Composable
private fun Metric(value: String, valueColor: Color, @StringRes label: Int, modifier: Modifier) {
    Column(
        modifier = modifier
            .height(80.dp)
            .outlinedCard(16.dp, 3.dp, Color.White, MaterialTheme.colorScheme.outlineVariant)
            .padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(text = value, color = valueColor, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Text(text = stringResource(label), color = colorResource(R.color.kibooz_text_muted), fontSize = 11.sp)
    }
}

/** Kartu satu catatan kronologi. [onClick] null membuat kartunya tidak bisa diketuk. */
@Composable
private fun TimelineCard(
    @DrawableRes icon: Int,
    iconTint: Color,
    @StringRes title: Int,
    titleColor: Color,
    tag: String,
    onClick: (() -> Unit)?,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        Modifier
            .padding(top = 12.dp)
            .fillMaxWidth()
            .outlinedCard(16.dp, 2.dp, Color.White, MaterialTheme.colorScheme.outlineVariant)
            .clip(shape)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(painter = painterResource(icon), contentDescription = null, modifier = Modifier.size(22.dp), tint = iconTint)
            Text(
                text = stringResource(title),
                modifier = Modifier.weight(1f).padding(start = 8.dp),
                color = titleColor,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
            Text(text = tag, color = colorResource(R.color.kibooz_text_muted), fontSize = 11.sp)
        }
        content()
    }
}

@Composable
private fun CardTitle(text: String, bold: Boolean = true) {
    Text(
        text = text,
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        color = colorResource(R.color.kibooz_text_dark),
        fontSize = 13.sp,
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal
    )
}

@Composable
private fun CardNote(text: String) {
    Text(
        text = text,
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        color = colorResource(R.color.kibooz_text_muted),
        fontSize = 12.sp
    )
}

@Composable
private fun MoodCard(loaded: WaliSummary.Loaded?, onClick: () -> Unit) {
    TimelineCard(
        icon = R.drawable.ic_scan_face,
        iconTint = colorResource(R.color.kibooz_primary_purple),
        title = R.string.wali_history_mood_judul_kartu,
        titleColor = colorResource(R.color.kibooz_primary_purple),
        tag = loaded?.moodTime ?: stringResource(R.string.wali_history_mood_hari_ini),
        onClick = onClick
    ) {
        CardTitle(loaded?.moodTitle ?: stringResource(R.string.wali_history_mood_belum))
        CardNote(loaded?.moodNotes ?: stringResource(R.string.wali_history_mood_catatan_awal))
    }
}

@Composable
private fun TrashCard(loaded: WaliSummary.Loaded?, onClick: () -> Unit) {
    TimelineCard(
        icon = R.drawable.ic_scan_waste,
        iconTint = SampahColor,
        title = R.string.wali_history_sampah_judul_kartu,
        titleColor = SampahTitleColor,
        tag = stringResource(R.string.wali_history_sampah_terkini),
        onClick = onClick
    ) {
        CardTitle(loaded?.trashDetail ?: stringResource(R.string.wali_history_sampah_detail_awal), bold = false)
    }
}

@Composable
private fun GuidanceCard(loaded: WaliSummary.Loaded?, onGuidance: (RecommendedGuidance) -> Unit) {
    val guidance = loaded?.guidance
    TimelineCard(
        icon = R.drawable.ic_shield_check,
        iconTint = PanduanColor,
        title = R.string.wali_history_panduan_judul_kartu,
        titleColor = PanduanTitleColor,
        tag = stringResource(R.string.wali_history_panduan_aktif),
        onClick = guidance?.let { { onGuidance(it) } }
    ) {
        CardTitle(guidance?.title ?: stringResource(R.string.wali_history_panduan_judul_awal))
        CardNote(loaded?.category ?: stringResource(R.string.wali_history_panduan_kategori_awal))
    }
}

@Composable
private fun Filters(selected: WaliHistoryFilter, onFilter: (WaliHistoryFilter) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp).horizontalScroll(rememberScrollState())) {
        WaliHistoryFilter.entries.forEachIndexed { index, filter ->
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
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                color = if (active) Color.White else colorResource(R.color.kibooz_text_muted),
                fontSize = 12.sp,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal
            )
        }
    }
}

@Composable
private fun CrossDate(body: WaliCrossBody) {
    Column(Modifier.fillMaxWidth().padding(top = 10.dp)) {
        when (body) {
            is WaliCrossBody.Events -> body.events.forEach { CrossDateCard(it) }
            WaliCrossBody.Initial -> Status(stringResource(R.string.wali_history_lintas_awal))
            WaliCrossBody.Loading -> Status(stringResource(R.string.wali_history_lintas_memuat))
            WaliCrossBody.NoStudent -> Status(stringResource(R.string.wali_history_lintas_tanpa_siswa))
            WaliCrossBody.Empty -> Status(stringResource(R.string.wali_history_lintas_kosong))
            WaliCrossBody.NotAvailable -> Status(stringResource(R.string.wali_history_lintas_belum_aktif))
            WaliCrossBody.Offline -> Status(stringResource(R.string.wali_history_lintas_offline))
            is WaliCrossBody.Failed -> Status(body.message.ifBlank { stringResource(R.string.riwayat_ui_gagal_default) })
        }
    }
}

@Composable
private fun Status(text: String) {
    Text(
        text = text,
        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
        color = colorResource(R.color.kibooz_text_muted),
        fontSize = 13.sp,
        textAlign = TextAlign.Start
    )
}

@Composable
private fun CrossDateCard(event: WaliHistoryEvent) {
    val badge = waliBadge(event.type)
    HistoryEventCard(
        badgeLabel = stringResource(badge.label),
        badgeText = badge.text,
        badgeBackground = badge.background,
        time = TimeFormat.localDateTime(event.occurredAt) ?: event.occurredAt,
        title = event.title,
        detail = waliDetail(event, categoryLabel = stringResource(R.string.wali_history_kategori))
    )
}

private val NoActions = WaliHistoryActions({}, {}, {}, {}, {})

@Preview(showBackground = true, heightDp = 900)
@Composable
private fun RiwayatAktivitasWaliPreview() {
    KiboozTheme {
        RiwayatAktivitasWaliScreen(
            summary = WaliSummary.Loaded(
                subtitle = "Rani • Kelas 1A • NISN: 0012345678",
                rank = "#2",
                points = "120",
                sorted = "14",
                moodTitle = "Mood: 😊 Senang",
                moodNotes = "Catatan guru: Aktif sekali hari ini.",
                moodTime = "07:05",
                trashDetail = "Pilah Sampah Mandiri: 8 Organik & 6 Anorganik (14 Total Terpilah)",
                guidance = RecommendedGuidance("g1", "Menjaga semangat anak", "Sosio-emosional", ""),
                category = "Kategori: Sosio-emosional"
            ),
            filter = WaliHistoryFilter.ALL,
            body = WaliCrossBody.Events(
                listOf(WaliHistoryEvent(id = "e1", type = "mood", title = "Mood dicatat", occurredAt = "2026-11-25T07:05:00Z"))
            ),
            actions = NoActions
        )
    }
}

@Preview(showBackground = true, heightDp = 900)
@Composable
private fun RiwayatAktivitasWaliLoadingPreview() {
    KiboozTheme {
        RiwayatAktivitasWaliScreen(
            summary = WaliSummary.Loading,
            filter = WaliHistoryFilter.MOOD,
            body = WaliCrossBody.Initial,
            actions = NoActions
        )
    }
}
