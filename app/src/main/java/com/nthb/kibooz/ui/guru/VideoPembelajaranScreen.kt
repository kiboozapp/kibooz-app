package com.nthb.kibooz.ui.guru

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nthb.kibooz.R
import com.nthb.kibooz.data.remote.VideoItem
import com.nthb.kibooz.ui.components.KiboozCurvedListHeader
import com.nthb.kibooz.ui.components.outlinedCard
import com.nthb.kibooz.ui.theme.KiboozTheme
import com.nthb.kibooz.util.TimeFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val CardOutline = Color(0xFFECEAF5)
private val TitleColor = Color(0xFF221C38)
private val MutedColor = Color(0xFF75718E)
private val HintColor = Color(0xFF9E9E9E)
private val BadgeShape = RoundedCornerShape(14.dp)
private val ChipShape = RoundedCornerShape(12.dp)
private val ChipEdit = Color(0xFFF1EEFD)
private val ChipDelete = Color(0xFFFEE2E2)
private val ChipDeleteText = Color(0xFFDC2626)
private val IndonesianLocale: Locale = Locale.forLanguageTag("id-ID")

/** Satu kartu video bawaan yang tampil bila kelas tidak punya video dari server. */
internal data class StarterCard(val title: String, val dateLine: String, val url: String)

/** Isi daftar. [Hidden] berlaku sampai pemuatan pertama selesai, supaya kartu cadangan tidak berkedip. */
internal sealed interface VideoBody {
    data object Hidden : VideoBody
    data object EmptyTeacher : VideoBody
    data class Videos(val items: List<VideoItem>) : VideoBody
    data class Starter(val cards: List<StarterCard>) : VideoBody
}

internal data class VideoState(
    val subject: String,
    val isTeacher: Boolean,
    val body: VideoBody = VideoBody.Hidden,
    val seeding: Boolean = false
)

/**
 * Isi daftar setelah memuat. Video dari server menang. Guru yang server-nya menjawab tetapi tanpa video melihat
 * status kosong dengan tombol muat bawaan. Selain itu, yakni wali atau saat server tidak terjangkau, kartu bawaan.
 */
internal fun videoBody(
    loaded: List<VideoItem>,
    isTeacher: Boolean,
    serverFetchSucceeded: Boolean,
    starter: () -> List<StarterCard>
): VideoBody = when {
    loaded.isNotEmpty() -> VideoBody.Videos(loaded)
    isTeacher && serverFetchSucceeded -> VideoBody.EmptyTeacher
    else -> VideoBody.Starter(starter())
}

/** Video yang cocok dengan [query] pada judul atau deskripsi, tanpa beda huruf besar. Kata cari kosong meloloskan semuanya. */
internal fun filterVideos(items: List<VideoItem>, query: String): List<VideoItem> {
    val clean = query.trim()
    return items.filter {
        clean.isEmpty() ||
            it.title.contains(clean, ignoreCase = true) ||
            it.description.orEmpty().contains(clean, ignoreCase = true)
    }
}

/** Kartu bawaan yang judulnya cocok dengan [query]. Urutan asli dipertahankan lewat pasangan dengan indeksnya. */
internal fun filterStarter(cards: List<StarterCard>, query: String): List<IndexedValue<StarterCard>> {
    val clean = query.trim()
    return cards.withIndex().filter { clean.isEmpty() || it.value.title.contains(clean, ignoreCase = true) }
}

/** Tiga kartu bawaan untuk satu mapel. Tanggal unggahnya berjarak hari ini, 2 hari lalu dan 5 hari lalu dari [now]. */
internal fun starterCards(
    subject: String,
    now: Date,
    today: (String) -> String,
    twoDays: (String) -> String,
    fiveDays: (String) -> String
): List<StarterCard> {
    val format = SimpleDateFormat("d MMMM yyyy", IndonesianLocale)
    val calendar = Calendar.getInstance().apply { time = now }
    val lines = mutableListOf(today(format.format(calendar.time)))
    calendar.add(Calendar.DAY_OF_YEAR, -2)
    lines += twoDays(format.format(calendar.time))
    calendar.add(Calendar.DAY_OF_YEAR, -3)
    lines += fiveDays(format.format(calendar.time))
    return StarterVideos.forSubject(subject).take(3).mapIndexed { index, spec ->
        StarterCard(spec.title, lines[index], spec.videoUrl)
    }
}

/** Yang bisa dilakukan di layar ini. */
internal data class VideoActions(
    val onBack: () -> Unit,
    val onMenu: () -> Unit,
    val onAdd: () -> Unit,
    val onSeed: () -> Unit,
    val onPlay: (url: String, title: String) -> Unit,
    val onShare: (title: String, url: String) -> Unit,
    val onEdit: (VideoItem) -> Unit,
    val onDelete: (VideoItem) -> Unit
)

@Composable
internal fun VideoPembelajaranScreen(state: VideoState, actions: VideoActions) {
    var query by rememberSaveable { mutableStateOf("") }
    // Sama seperti InsetsUtil di layar XML, root diberi bantalan bilah navigasi atau keyboard yang lebih besar
    val bottomInsets = WindowInsets.navigationBars.union(WindowInsets.ime)
    Box(Modifier.fillMaxSize().background(Color(0xFFF8F7FD)).windowInsetsPadding(bottomInsets)) {
        Column(Modifier.fillMaxSize()) {
            KiboozCurvedListHeader(
                title = state.subject,
                onBack = actions.onBack,
                menuDescription = stringResource(R.string.video_ui_menu),
                onMenu = actions.onMenu
            )
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 20.dp, top = 16.dp, end = 20.dp, bottom = 128.dp)
            ) {
                SearchBox(query) { query = it }
                when (val body = state.body) {
                    VideoBody.Hidden -> Unit
                    VideoBody.EmptyTeacher -> EmptyCard(state.seeding, actions.onSeed)
                    is VideoBody.Videos -> filterVideos(body.items, query).forEach { video ->
                        key(video.id) { LiveCard(video, state.isTeacher, actions) }
                    }
                    is VideoBody.Starter -> filterStarter(body.cards, query).forEach { (index, card) ->
                        StarterCardView(card, index, actions)
                    }
                }
            }
        }
        if (state.isTeacher) {
            // Layar XML menambahkan inset ini ke margin tombol di atas bantalan root, jadi posisinya dua kali inset.
            // windowInsetsPadding tidak cukup, karena anak dari bantalan root menganggap inset itu sudah terpakai
            val fabInset = bottomInsets.asPaddingValues().calculateBottomPadding()
            FloatingActionButton(
                onClick = actions.onAdd,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 20.dp, bottom = 24.dp + fabInset),
                containerColor = colorResource(R.color.kibooz_primary_purple),
                contentColor = Color.White,
                elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 8.dp)
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_video),
                    contentDescription = stringResource(R.string.video_ui_tambah),
                    colorFilter = ColorFilter.tint(Color.White)
                )
            }
        }
    }
}

@Composable
private fun SearchBox(query: String, onQuery: (String) -> Unit) {
    val hint = stringResource(R.string.video_ui_cari_hint)
    val textStyle = MaterialTheme.typography.bodyLarge.copy(
        color = colorResource(R.color.kibooz_text_primary),
        fontSize = 13.sp
    )
    Row(
        Modifier
            .fillMaxWidth()
            .height(48.dp)
            .background(Color.White, SearchShape)
            .border(1.5.dp, colorResource(R.color.kibooz_border), SearchShape)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Image(
            painter = painterResource(R.drawable.ic_search),
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            colorFilter = ColorFilter.tint(HintColor)
        )
        BasicTextField(
            value = query,
            onValueChange = onQuery,
            modifier = Modifier.weight(1f).fillMaxSize().padding(start = 10.dp).semantics { contentDescription = hint },
            textStyle = textStyle,
            singleLine = true,
            cursorBrush = SolidColor(colorResource(R.color.kibooz_primary_purple)),
            // EditText di layar XML tidak mengoreksi otomatis
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false),
            decorationBox = { inner ->
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) Text(hint, color = HintColor, style = textStyle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    inner()
                }
            }
        )
    }
}

private val SearchShape = RoundedCornerShape(16.dp)
private val CardShape = RoundedCornerShape(18.dp)

/** Kartu putih bersudut 18dp dengan bayangan 2dp dan garis tepi, [onClick] memutar videonya. */
@Composable
private fun CardFrame(top: Dp, bottom: Dp, onClick: (() -> Unit)?, content: @Composable () -> Unit) {
    Column(
        Modifier
            .padding(top = top, bottom = bottom)
            .fillMaxWidth()
            .outlinedCard(18.dp, 2.dp, Color.White, CardOutline)
            .clip(CardShape)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(16.dp)
    ) { content() }
}

@Composable
private fun TitleRow(title: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(38.dp).background(colorResource(R.color.kibooz_lavender), BadgeShape),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(R.drawable.ic_video),
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                colorFilter = ColorFilter.tint(colorResource(R.color.kibooz_primary_purple))
            )
        }
        Text(
            text = title,
            modifier = Modifier.weight(1f).padding(start = 12.dp),
            color = TitleColor,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun DateRow(text: String, top: Dp, iconSize: Dp) {
    Row(Modifier.fillMaxWidth().padding(top = top), verticalAlignment = Alignment.CenterVertically) {
        Image(
            painter = painterResource(R.drawable.ic_calendar),
            contentDescription = null,
            modifier = Modifier.size(iconSize),
            colorFilter = ColorFilter.tint(MutedColor)
        )
        Text(text, modifier = Modifier.weight(1f).padding(start = 6.dp), color = MutedColor, fontSize = 12.sp)
    }
}

/** Tombol bagikan 28dp berikon 20dp. Hanya kartu bawaan yang punya riak tanpa batas, seperti di layar XML. */
@Composable
private fun ShareButton(withRipple: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .size(28.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = if (withRipple) ripple(bounded = false) else null,
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(R.drawable.ic_share),
            contentDescription = stringResource(R.string.video_ui_bagikan),
            modifier = Modifier.size(20.dp),
            colorFilter = ColorFilter.tint(colorResource(R.color.kibooz_primary_purple))
        )
    }
}

@Composable
private fun LiveCard(video: VideoItem, isTeacher: Boolean, actions: VideoActions) {
    val purple = colorResource(R.color.kibooz_primary_purple)
    val play = { actions.onPlay(video.videoUrl, video.title) }
    CardFrame(top = 14.dp, bottom = 0.dp, onClick = play) {
        TitleRow(video.title)
        Text(
            text = video.description?.trim()?.takeIf { it.isNotEmpty() } ?: stringResource(R.string.video_ui_deskripsi_awal),
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            color = MutedColor,
            fontSize = 13.sp
        )
        TimeFormat.localDate(video.createdAt)?.let { DateRow(stringResource(R.string.video_ui_diunggah, it), 6.dp, 14.dp) }
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.video_ui_putar),
                modifier = Modifier.clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    role = Role.Button,
                    onClick = play
                ),
                color = purple,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.weight(1f))
            if (isTeacher) {
                ActionChip(stringResource(R.string.video_ui_edit), purple, ChipEdit) { actions.onEdit(video) }
                ActionChip(stringResource(R.string.video_ui_hapus), ChipDeleteText, ChipDelete) { actions.onDelete(video) }
            }
            ShareButton(withRipple = false) { actions.onShare(video.title, video.videoUrl) }
        }
    }
}

@Composable
private fun ActionChip(label: String, textColor: Color, background: Color, onClick: () -> Unit) {
    Text(
        text = label,
        modifier = Modifier
            .padding(end = 8.dp)
            .background(background, ChipShape)
            .clip(ChipShape)
            // Chip di layar XML hanya TextView berlatar, jadi ketukannya tanpa riak
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 10.dp, vertical = 4.dp),
        color = textColor,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold
    )
}

@Composable
private fun StarterCardView(card: StarterCard, index: Int, actions: VideoActions) {
    // Kartu pertama berjarak 16dp dari kolom cari, kartu lain 14dp, dan kartu ketiga menyisakan 12dp di bawah
    CardFrame(
        top = if (index == 0) 16.dp else 14.dp,
        bottom = if (index == 2) 12.dp else 0.dp,
        onClick = { actions.onPlay(card.url, card.title) }
    ) {
        TitleRow(card.title)
        DateRow(card.dateLine, 10.dp, 16.dp)
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.video_ui_putar),
                modifier = Modifier.weight(1f),
                color = colorResource(R.color.kibooz_primary_purple),
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
            ShareButton(withRipple = true) { actions.onShare(card.title, card.url) }
        }
    }
}

@Composable
private fun EmptyCard(seeding: Boolean, onSeed: () -> Unit) {
    val purple = colorResource(R.color.kibooz_primary_purple)
    CardFrame(top = 16.dp, bottom = 12.dp, onClick = null) {
        Column(Modifier.fillMaxWidth().padding(4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = stringResource(R.string.video_ui_kosong_judul),
                color = TitleColor,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
            Text(
                text = stringResource(R.string.video_ui_kosong_isi),
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                color = MutedColor,
                fontSize = 13.sp,
                textAlign = TextAlign.Center
            )
            Button(
                onClick = onSeed,
                modifier = Modifier.padding(top = 14.dp).height(44.dp),
                enabled = !seeding,
                shape = RoundedCornerShape(22.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = purple,
                    contentColor = Color.White,
                    disabledContainerColor = purple,
                    disabledContentColor = Color.White
                ),
                contentPadding = PaddingValues(horizontal = 20.dp)
            ) {
                Text(
                    text = stringResource(if (seeding) R.string.video_ui_menyimpan else R.string.video_ui_muat_bawaan),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

private val PreviewVideos = listOf(
    VideoItem("1", "Mengenal Huruf dan Suara", "Belajar huruf lewat lagu.", "https://example.org/v1", null, null, "2026-11-20T07:00:00Z"),
    VideoItem("2", "Dongeng Interaktif", null, "https://example.org/v2", null, null, "2026-11-22T07:00:00Z")
)

@Preview(showBackground = true, heightDp = 800)
@Composable
private fun VideoPreview() {
    KiboozTheme {
        VideoPembelajaranScreen(
            state = VideoState("Bahasa & Komunikasi", isTeacher = true, body = VideoBody.Videos(PreviewVideos)),
            actions = VideoActions({}, {}, {}, {}, { _, _ -> }, { _, _ -> }, {}, {})
        )
    }
}
