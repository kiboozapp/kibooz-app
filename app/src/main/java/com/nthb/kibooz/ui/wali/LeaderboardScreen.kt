package com.nthb.kibooz.ui.wali

import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nthb.kibooz.R
import com.nthb.kibooz.data.remote.ClassSummary
import com.nthb.kibooz.data.remote.LeaderboardPeriod
import com.nthb.kibooz.data.remote.RankEntry
import com.nthb.kibooz.ui.components.AvatarImage
import com.nthb.kibooz.ui.guru.resolveSelectedClass
import com.nthb.kibooz.ui.theme.KiboozTheme
import com.nthb.kibooz.util.AvatarLoader

private val ScreenGradient = Brush.verticalGradient(listOf(Color(0xFF5F27AF), Color(0xFF43187F)))
private val TabsShape = RoundedCornerShape(24.dp)
private val TabShape = RoundedCornerShape(20.dp)
private val SwitcherShape = RoundedCornerShape(18.dp)
private val SheetShape = RoundedCornerShape(topStart = 36.dp, topEnd = 36.dp)
private val RowShape = RoundedCornerShape(16.dp)
private val BadgeShape = RoundedCornerShape(14.dp)
private val BlockShape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
private val TabsFill = Color(0xFF2E1B5B)
private val TabActive = Color(0xFF7A4ED9)
private val TabInactiveText = Color(0xFFC7B4F5)
private val HighlightRow = Color(0xFFEFEBFF)
private val RowText = Color(0xFF221C38)
private val PointsText = Color(0xFFE65100)
private val RowOutline = Color(0xFFF0EEF7)
private val SheetFill = Color(0xFFFAF9FD)
private val BadgeBrush = Brush.linearGradient(
    colors = listOf(Color(0xFF5431B8), Color(0xFF3E1F88)),
    start = Offset.Infinite,
    end = Offset.Zero
)
private val PERIODS = listOf(
    LeaderboardPeriod.SEMESTER to R.string.leaderboard_tab_semester,
    LeaderboardPeriod.TODAY to R.string.leaderboard_tab_hari,
    LeaderboardPeriod.WEEK to R.string.leaderboard_tab_minggu,
    LeaderboardPeriod.MONTH to R.string.leaderboard_tab_bulan
)
private const val SHEET_OVERLAP_DP = 42

/** Pemilih kelas Guru. [label] sudah berisi nama dan jumlah siswa, dan [canSwitch] benar bila Guru punya lebih dari satu kelas. */
internal data class SwitcherUi(val label: String, val canSwitch: Boolean)

/** Isi layar. [podium] null selama rentang atau kelas baru belum selesai dimuat, dan [podiumPlay] naik tiap animasi masuk dimulai. */
internal data class LeaderboardUi(
    val period: LeaderboardPeriod,
    val switcher: SwitcherUi? = null,
    val podium: List<RankEntry>? = null,
    val rows: List<RankEntry> = emptyList(),
    val empty: Boolean = false,
    val highlightName: String? = null,
    val podiumPlay: Int = 0
)

/** Yang bisa dilakukan di layar ini. */
internal data class LeaderboardActions(
    val onBack: () -> Unit,
    val onPeriod: (LeaderboardPeriod) -> Unit,
    val onSwitcher: () -> Unit,
    val onPodiumFinished: () -> Unit
)

/** Judul bilah atas untuk satu rentang poin. */
@StringRes
internal fun periodTitle(period: LeaderboardPeriod): Int = when (period) {
    LeaderboardPeriod.SEMESTER -> R.string.leaderboard_judul
    LeaderboardPeriod.TODAY -> R.string.leaderboard_judul_hari
    LeaderboardPeriod.WEEK -> R.string.leaderboard_judul_minggu
    LeaderboardPeriod.MONTH -> R.string.leaderboard_judul_bulan
}

/**
 * Pemilih kelas untuk Guru. Kosong (disembunyikan) bila belum ada kelas yang bisa dipilih. [format] menyusun nama dan
 * jumlah siswa menjadi satu teks.
 */
internal fun switcherUi(classes: List<ClassSummary>, selectedClassId: String?, format: (String, Int) -> String): SwitcherUi? {
    val active = resolveSelectedClass(classes, selectedClassId) ?: return null
    return SwitcherUi(format(active.name, active.totalStudents), classes.size > 1)
}

/**
 * True bila pesan galat yang masih tampil harus hilang karena muat ulang berhasil. Muat ulang yang berhasil membawa
 * data baru dan tanpa galat. Galat yang baru muncul tidak mengganti data, jadi tidak menghapus pesannya sendiri.
 */
internal fun shouldDismissError(previous: Any?, current: Any?, error: Int?): Boolean =
    current != null && current !== previous && error == null

/**
 * Tepi atas sheet. Sheet naik sejauh [overlap] menimpa dasar podium, tetapi tidak boleh naik melewati tepi atas area ini.
 * Kelas tanpa siswa punya podium yang hampir setinggi nol, dan tanpa batas ini sheet menutupi tab periode di atasnya.
 */
internal fun sheetTop(podiumHeight: Int, overlap: Int): Int = (podiumHeight - overlap).coerceAtLeast(0)

/** True bila [name] adalah nama anak yang barisnya disorot. Balasan server tidak membawa id siswa, jadi dicocokkan dari nama. */
internal fun isHighlighted(name: String, highlight: String?): Boolean = highlight != null && name == highlight

@Composable
internal fun LeaderboardScreen(
    ui: LeaderboardUi,
    avatarLoader: AvatarLoader,
    snackbarHostState: SnackbarHostState,
    actions: LeaderboardActions
) {
    // Sama seperti InsetsUtil di layar XML, hanya bagian bawah root yang diberi bantalan bilah navigasi atau keyboard
    val bottomInsets = WindowInsets.navigationBars.union(WindowInsets.ime).only(WindowInsetsSides.Bottom)
    Box(Modifier.fillMaxSize().background(ScreenGradient).windowInsetsPadding(bottomInsets)) {
        Column(Modifier.fillMaxSize()) {
            TopBar(ui.period, actions.onBack)
            ui.switcher?.let { Switcher(it, actions.onSwitcher) }
            Tabs(ui.period, actions.onPeriod)
            PodiumAndSheet(ui, avatarLoader, actions.onPodiumFinished, Modifier.weight(1f).fillMaxWidth())
        }
        SnackbarHost(snackbarHostState, Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
private fun TopBar(period: LeaderboardPeriod, onBack: () -> Unit) {
    Box(Modifier.fillMaxWidth().statusBarsPadding().height(64.dp)) {
        Box(
            Modifier
                .padding(start = 16.dp)
                .size(40.dp)
                .align(Alignment.CenterStart)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = ripple(bounded = false),
                    role = Role.Button,
                    onClick = onBack
                )
                .padding(8.dp)
        ) {
            Image(
                painter = painterResource(R.drawable.ic_arrow_back),
                contentDescription = stringResource(R.string.kembali),
                modifier = Modifier.fillMaxSize(),
                colorFilter = ColorFilter.tint(Color.White)
            )
        }
        Text(
            text = stringResource(periodTitle(period)),
            modifier = Modifier.align(Alignment.Center),
            color = Color.White,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun Switcher(switcher: SwitcherUi, onClick: () -> Unit) {
    Box(Modifier.fillMaxWidth().padding(start = 24.dp, top = 2.dp, end = 24.dp), contentAlignment = Alignment.TopCenter) {
        Row(
            Modifier
                .background(Color(0x26FFFFFF), SwitcherShape)
                .border(1.dp, Color(0x4DFFFFFF), SwitcherShape)
                .clip(SwitcherShape)
                .then(if (switcher.canSwitch) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                painter = painterResource(R.drawable.ic_class),
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                colorFilter = ColorFilter.tint(Color.White)
            )
            Text(
                text = switcher.label,
                modifier = Modifier.padding(start = 8.dp).widthIn(max = 210.dp),
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (switcher.canSwitch) {
                Text(
                    text = stringResource(R.string.guru_ganti_kelas_singkat),
                    modifier = Modifier.padding(start = 8.dp),
                    color = Color(0xFFEDE8FF),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun Tabs(selected: LeaderboardPeriod, onPeriod: (LeaderboardPeriod) -> Unit) {
    Row(
        Modifier
            .padding(start = 24.dp, top = 8.dp, end = 24.dp)
            .fillMaxWidth()
            .height(44.dp)
            .background(TabsFill, TabsShape)
            .padding(4.dp)
    ) {
        PERIODS.forEach { (period, label) ->
            val active = period == selected
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxSize()
                    .then(if (active) Modifier.background(TabActive, TabShape) else Modifier)
                    // Tab di layar XML tidak punya riak, jadi sentuhannya tanpa indikasi
                    .selectable(
                        selected = active,
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.Tab,
                        onClick = { onPeriod(period) }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(label),
                    color = if (active) Color.White else TabInactiveText,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

/**
 * Podium di atas dan bottom sheet di bawahnya. Sheet naik 42dp menimpa dasar podium, dan memanjang sampai tepi bawah.
 * Tata letak ini memegang ukuran sheet sendiri, sehingga sheet tetap bisa disentuh pada bagian yang menimpa podium.
 */
@Composable
private fun PodiumAndSheet(ui: LeaderboardUi, avatarLoader: AvatarLoader, onFinished: () -> Unit, modifier: Modifier) {
    val podium = ui.podium
    val count = podium?.size ?: 0
    val elapsed = remember(ui.podiumPlay) { Animatable(if (ui.podiumPlay == 0) PodiumMotion.FINISHED else 0f) }
    // Animasi dibatalkan, tanpa memanggil onFinished, bila podium dikosongkan di tengah jalan
    LaunchedEffect(ui.podiumPlay, podium != null) {
        if (ui.podiumPlay > 0 && podium != null) {
            val total = PodiumMotion.totalMillis(count)
            elapsed.animateTo(total, tween(durationMillis = total.toInt(), easing = LinearEasing))
            // Podium yang terisi belakangan, misalnya kelas kosong yang menerima siswa, harus tampil di keadaan akhir
            elapsed.snapTo(PodiumMotion.FINISHED)
            onFinished()
        }
    }
    Layout(
        modifier = modifier,
        content = {
            Box {
                if (podium != null) Podium(podium, avatarLoader) { elapsed.value }
            }
            Box {
                if (podium != null) Sheet(ui, avatarLoader)
            }
        }
    ) { measurables, constraints ->
        val overlap = SHEET_OVERLAP_DP.dp.roundToPx()
        val podiumPlaceable = measurables[0].measure(constraints.copy(minWidth = 0, minHeight = 0))
        val sheetTop = sheetTop(podiumPlaceable.height, overlap)
        val sheetHeight = (constraints.maxHeight - sheetTop).coerceAtLeast(0)
        val sheetPlaceable = measurables[1].measure(
            constraints.copy(minHeight = sheetHeight, maxHeight = sheetHeight)
        )
        layout(constraints.maxWidth, constraints.maxHeight) {
            podiumPlaceable.placeRelative(0, 0)
            sheetPlaceable.placeRelative(0, sheetTop)
        }
    }
}

@Composable
private fun Podium(podium: List<RankEntry>, avatarLoader: AvatarLoader, elapsed: () -> Float) {
    val count = podium.size
    Row(
        Modifier.fillMaxWidth().padding(start = 20.dp, top = 16.dp, end = 20.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        // Kolom yang belum ada tidak ikut membagi lebar, kelas kecil bisa punya kurang dari tiga anak
        podium.getOrNull(1)?.let { PodiumColumn(PodiumStyle.Second, 1, count, it, avatarLoader, elapsed, Modifier.weight(1f)) }
        podium.getOrNull(0)?.let { PodiumColumn(PodiumStyle.First, 0, count, it, avatarLoader, elapsed, Modifier.weight(1.15f)) }
        podium.getOrNull(2)?.let { PodiumColumn(PodiumStyle.Third, 2, count, it, avatarLoader, elapsed, Modifier.weight(1f)) }
    }
}

/** Ukuran tiap kolom juara. */
private enum class PodiumStyle(
    val avatar: Dp,
    val avatarBorder: Dp,
    val badgeHorizontal: Dp,
    val badgeSize: Float,
    val badgeOverlap: Dp,
    val nameSize: Float,
    val blockHeight: Dp,
    val blockElevation: Dp,
    val blockTop: Dp,
    val rankSize: Float,
    val brush: Brush
) {
    First(
        74.dp, 3.dp, 11.dp, 12f, 12.dp, 15f, 165.dp, 6.dp, 20.dp, 34f,
        Brush.verticalGradient(listOf(Color(0xFF9D6CF8), Color(0xFF6B29D5)))
    ),
    Second(
        62.dp, 2.5.dp, 10.dp, 11f, 11.dp, 13f, 130.dp, 4.dp, 18.dp, 28f,
        Brush.verticalGradient(listOf(Color(0xFFB38EFA), Color(0xFF7B3CE0)))
    ),
    Third(
        62.dp, 2.5.dp, 10.dp, 11f, 11.dp, 13f, 115.dp, 3.dp, 16.dp, 26f,
        Brush.verticalGradient(listOf(Color(0xFFCBB5FA), Color(0xFF8E52EB)))
    )
}

@Composable
private fun PodiumColumn(
    style: PodiumStyle,
    rank: Int,
    count: Int,
    entry: RankEntry,
    avatarLoader: AvatarLoader,
    elapsed: () -> Float,
    modifier: Modifier
) {
    val points: State<Int> = remember(rank, count, entry.points, elapsed) {
        derivedStateOf { PodiumMotion.slot(rank, count, entry.points, elapsed()).points }
    }
    Column(
        modifier.graphicsLayer {
            val motion = PodiumMotion.slot(rank, count, entry.points, elapsed())
            translationY = size.height * (1f - motion.rise)
            alpha = motion.alpha
        },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (rank == 0) Crown(count, elapsed)
        Box(
            Modifier
                .then(if (rank == 0) Modifier.negativeTopMargin(4.dp) else Modifier)
                .size(style.avatar)
                .graphicsLayer {
                    val scale = PodiumMotion.slot(rank, count, entry.points, elapsed()).scale
                    scaleX = scale
                    scaleY = scale
                }
                .clip(CircleShape)
                .border(style.avatarBorder, Color.White, CircleShape)
        ) {
            AvatarImage(entry.avatarUrl, R.drawable.img_avatar_siswa, avatarLoader, Modifier.fillMaxSize())
        }
        Text(
            text = stringResource(R.string.leaderboard_poin, points.value),
            modifier = Modifier
                .negativeTopMargin(style.badgeOverlap)
                .shadow(4.dp, BadgeShape)
                .background(BadgeBrush, BadgeShape)
                .border(1.2.dp, Color(0xFFB39DFF), BadgeShape)
                .padding(horizontal = style.badgeHorizontal, vertical = 3.dp),
            color = Color.White,
            fontSize = style.badgeSize.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = entry.studentName,
            modifier = Modifier.padding(top = 4.dp),
            color = Color.White,
            fontSize = style.nameSize.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(6.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(style.blockHeight)
                .shadow(style.blockElevation, BlockShape)
                .background(style.brush, BlockShape)
                .padding(top = style.blockTop),
            contentAlignment = Alignment.TopCenter
        ) {
            Text(
                text = (rank + 1).toString(),
                color = Color.White,
                fontSize = style.rankSize.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun Crown(count: Int, elapsed: () -> Float) {
    Image(
        painter = painterResource(R.drawable.ic_crown),
        contentDescription = stringResource(R.string.leaderboard_ui_mahkota),
        modifier = Modifier
            .size(36.dp)
            .graphicsLayer {
                val motion = PodiumMotion.crown(count, elapsed())
                translationY = motion.translationDp.dp.toPx()
                alpha = motion.alpha
                rotationZ = motion.rotation
            }
    )
}

/** Seperti margin atas negatif di LinearLayout, anak digeser ke atas dan ruang yang dipakainya berkurang sebesar [amount]. */
private fun Modifier.negativeTopMargin(amount: Dp): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val pull = amount.roundToPx()
    layout(placeable.width, (placeable.height - pull).coerceAtLeast(0)) { placeable.placeRelative(0, -pull) }
}

@Composable
private fun Sheet(ui: LeaderboardUi, avatarLoader: AvatarLoader) {
    Column(
        Modifier
            .fillMaxSize()
            .shadow(16.dp, SheetShape)
            .background(SheetFill, SheetShape)
            .clip(SheetShape)
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, top = 12.dp, end = 20.dp, bottom = 24.dp)
    ) {
        Box(
            Modifier
                .align(Alignment.CenterHorizontally)
                .padding(bottom = 12.dp)
                .size(width = 40.dp, height = 4.dp)
                .drawBehind { drawOval(Color(0x66FFFFFF)) }
        )
        if (ui.rows.isNotEmpty()) {
            Text(
                text = stringResource(R.string.leaderboard_semua_judul),
                modifier = Modifier.padding(bottom = 8.dp),
                color = colorResource(R.color.kibooz_text_primary),
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
        }
        ui.rows.forEach { RankingRow(it, ui.highlightName, avatarLoader) }
        if (ui.empty) {
            Text(
                text = stringResource(R.string.leaderboard_kosong),
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                color = colorResource(R.color.kibooz_text_muted),
                fontSize = 14.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun RankingRow(entry: RankEntry, highlight: String?, avatarLoader: AvatarLoader) {
    val mine = isHighlighted(entry.studentName, highlight)
    // Warna sorotan mewarnai seluruh latar baris, termasuk garis tepinya, seperti backgroundTintList di layar XML
    val fill = if (mine) HighlightRow else Color.White
    val outline = if (mine) HighlightRow else RowOutline
    Row(
        Modifier
            .padding(bottom = 8.dp)
            .fillMaxWidth()
            .height(62.dp)
            .background(fill, RowShape)
            .border(1.dp, outline, RowShape)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = entry.rank.toString(),
            modifier = Modifier.width(24.dp),
            color = RowText,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold
        )
        AvatarImage(entry.avatarUrl, R.drawable.img_avatar_siswa, avatarLoader, Modifier.padding(start = 8.dp).size(38.dp))
        Text(
            text = if (mine) stringResource(R.string.leaderboard_anakmu, entry.studentName) else entry.studentName,
            modifier = Modifier.weight(1f).padding(start = 14.dp),
            color = RowText,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = stringResource(R.string.leaderboard_poin, entry.points),
            color = PointsText,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Preview(showBackground = true, heightDp = 800)
@Composable
private fun LeaderboardPreview() {
    KiboozTheme {
        Box(Modifier.fillMaxSize().background(ScreenGradient)) {
            Column {
                TopBar(LeaderboardPeriod.SEMESTER) {}
                Tabs(LeaderboardPeriod.SEMESTER) {}
            }
        }
    }
}
