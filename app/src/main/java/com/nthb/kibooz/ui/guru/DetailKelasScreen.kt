package com.nthb.kibooz.ui.guru

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalDensity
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
import com.nthb.kibooz.data.remote.ModuleItem
import com.nthb.kibooz.ui.components.lineSpacedStyle
import com.nthb.kibooz.ui.theme.KiboozTheme
import com.nthb.kibooz.util.TimeFormat

private val TabShape = RoundedCornerShape(14.dp)
private val BadgeShape = RoundedCornerShape(14.dp)
private val ChipShape = RoundedCornerShape(12.dp)
private val CardShape = RoundedCornerShape(16.dp)
private val Green = Color(0xFF4CAF50)
private val ModuleTitleColor = Color(0xFF242038)
private val ModuleDescColor = Color(0xFF57536E)
private val ChipEdit = Color(0xFFF1EEFD)
private val ChipDelete = Color(0xFFFEE2E2)
private val ChipDeleteText = Color(0xFFDC2626)
private val SelfGradient = Brush.horizontalGradient(listOf(Color(0xFF5D40B3), Color(0xFF7A5DC2)))
private const val MEETING_COUNT = 4

/**
 * Isi layar detail kelas. [modules] kosong menampilkan empat pertemuan bawaan, dan berisi menampilkan modul dari
 * server. [selectedMeeting] (1 sampai 4) menandai pertemuan bawaan terpilih, dan [selectedModuleId] modul terpilih.
 */
internal data class DetailState(
    val title: String,
    val subject: String,
    val teacherLine: String,
    val preset: SubjectPreset,
    val isTeacher: Boolean,
    val code: String = "",
    val forumTitle: String,
    val forumSubtitle: String,
    val pesertaSubtitle: String,
    val studentCount: Int = 0,
    val meetingLines: List<String> = List(MEETING_COUNT) { "" },
    val selectedMeeting: Int = 3,
    val modules: List<ModuleItem> = emptyList(),
    val selectedModuleId: String? = null,
    val loadError: Boolean = false
)

/** Yang bisa dilakukan di layar ini. [onMeeting] menerima nomor pertemuan bawaan 1 sampai 4. */
internal data class DetailActions(
    val onBack: () -> Unit,
    val onShare: () -> Unit,
    val onPeserta: () -> Unit,
    val onPesertaTab: () -> Unit,
    val onForum: () -> Unit,
    val onVideo: () -> Unit,
    val onModulTab: () -> Unit,
    val onCopyCode: () -> Unit,
    val onAddModule: () -> Unit,
    val onMeeting: (Int) -> Unit,
    val onModule: (ModuleItem) -> Unit,
    val onEditModule: (ModuleItem) -> Unit,
    val onDeleteModule: (ModuleItem) -> Unit,
    val onRetry: () -> Unit
)

@Composable
internal fun DetailKelasScreen(state: DetailState, actions: DetailActions) {
    // Sama seperti InsetsUtil di layar XML, root diberi bantalan bilah navigasi atau keyboard yang lebih besar
    val bottomInsets = WindowInsets.navigationBars.union(WindowInsets.ime).only(WindowInsetsSides.Bottom)
    Box(Modifier.fillMaxSize().background(colorResource(R.color.kibooz_background)).windowInsetsPadding(bottomInsets)) {
        Column(Modifier.fillMaxSize()) {
            Header(state, actions)
            if (state.loadError) {
                LoadError(actions.onRetry, Modifier.weight(1f))
                return@Column
            }
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 20.dp, top = 16.dp, end = 20.dp, bottom = 96.dp)
            ) {
                InfoCard(state, actions)
                Tabs(state, actions)
                QuickCard(
                    fill = Color(0xFFF3EDFF),
                    stroke = colorResource(R.color.kibooz_lavender_surface),
                    top = 14.dp,
                    icon = R.drawable.ic_kibooz_bear,
                    iconTint = null,
                    title = state.forumTitle,
                    titleColor = colorResource(R.color.kibooz_primary_purple),
                    subtitle = state.forumSubtitle,
                    subtitleColor = colorResource(R.color.kibooz_text_on_tint),
                    arrowTint = colorResource(R.color.kibooz_primary_purple),
                    onClick = actions.onForum
                )
                QuickCard(
                    fill = Color(0xFFFFF8E7),
                    stroke = Color(0xFFFFE8B2),
                    top = 10.dp,
                    icon = R.drawable.ic_users,
                    iconTint = Color(0xFFFD9C27),
                    title = stringResource(R.string.detail_ui_peserta_judul),
                    titleColor = Color(0xFFB45309),
                    subtitle = state.pesertaSubtitle,
                    subtitleColor = Color(0xFFD97706),
                    arrowTint = Color(0xFFFD9C27),
                    onClick = actions.onPeserta
                )
                Text(
                    text = stringResource(R.string.detail_ui_modul_judul),
                    modifier = Modifier.padding(top = 16.dp),
                    color = colorResource(R.color.kibooz_text_dark),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
                if (state.modules.isEmpty()) {
                    FallbackMeetings(state, actions.onMeeting)
                } else {
                    Column(Modifier.padding(top = 10.dp)) {
                        state.modules.forEach { module -> ModuleCard(module, state, actions) }
                    }
                }
            }
        }
        if (state.isTeacher && !state.loadError) {
            // Bantalan root sudah menambahkan inset bawah satu kali, jadi tombol cukup memakai margin tetapnya
            ExtendedFloatingActionButton(
                onClick = actions.onAddModule,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 20.dp, bottom = 24.dp),
                shape = RoundedCornerShape(24.dp),
                containerColor = colorResource(R.color.kibooz_primary_purple),
                contentColor = Color.White,
                elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 8.dp)
            ) {
                Text(stringResource(R.string.detail_ui_tambah_modul))
            }
        }
    }
}

/** Pesan saat kelas yang dibuka tidak ditemukan atau tidak bisa dimuat, dengan tombol coba lagi. */
@Composable
private fun LoadError(onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = 32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = stringResource(R.string.detail_ui_kelas_gagal),
            color = colorResource(R.color.kibooz_text_muted),
            fontSize = 14.sp,
            textAlign = TextAlign.Center
        )
        Button(
            onClick = onRetry,
            modifier = Modifier.padding(top = 16.dp).heightIn(min = 48.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = colorResource(R.color.kibooz_primary_purple),
                contentColor = Color.White
            )
        ) {
            Text(stringResource(R.string.coba_lagi))
        }
    }
}

@Composable
private fun Header(state: DetailState, actions: DetailActions) {
    val gradient = Brush.horizontalGradient(
        listOf(colorResource(R.color.kibooz_topbar_start), colorResource(R.color.kibooz_topbar_end))
    )
    // Saat kelas tidak ditemukan, berbagi kode dan daftar peserta tidak punya kelas yang dituju
    val shareVisible = state.isTeacher && state.code.isNotBlank() && !state.loadError
    Box(
        Modifier
            .fillMaxWidth()
            .background(gradient)
            .statusBarsPadding()
            .height(64.dp)
            .padding(horizontal = 20.dp)
    ) {
        Image(
            painter = painterResource(R.drawable.ic_arrow_back),
            contentDescription = stringResource(R.string.kembali),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .size(26.dp)
                // Tombol kembali di layar XML tidak berlatar, jadi ketukannya tanpa riak
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    role = Role.Button,
                    onClick = actions.onBack
                ),
            colorFilter = ColorFilter.tint(Color.White)
        )
        // Judul berhenti 8dp sebelum tombol bagikan, atau sebelum tombol menu bila tombol bagikan tersembunyi
        Text(
            text = state.title,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 26.dp + 14.dp, end = if (shareVisible) 32.dp + 6.dp + 32.dp + 8.dp else 32.dp + 8.dp),
            color = Color.White,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Row(Modifier.align(Alignment.CenterEnd), verticalAlignment = Alignment.CenterVertically) {
            if (shareVisible) {
                HeaderIcon(R.drawable.ic_share, stringResource(R.string.detail_ui_bagikan_cd), 5.dp, actions.onShare)
                Spacer(Modifier.size(6.dp))
            }
            if (!state.loadError) {
                HeaderIcon(R.drawable.ic_menu, stringResource(R.string.detail_ui_daftar_peserta_cd), 4.dp, actions.onPeserta)
            }
        }
    }
}

/** Ikon putih di area 32dp dengan riak tanpa batas, seperti `selectableItemBackgroundBorderless` di layar XML. */
@Composable
private fun HeaderIcon(@DrawableRes icon: Int, description: String, padding: Dp, onClick: () -> Unit) {
    Box(
        Modifier
            .size(32.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = false),
                role = Role.Button,
                onClick = onClick
            )
            .semantics { contentDescription = description }
            .padding(padding),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(icon),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            colorFilter = ColorFilter.tint(Color.White)
        )
    }
}

@Composable
private fun InfoCard(state: DetailState, actions: DetailActions) {
    val purple = colorResource(R.color.kibooz_primary_purple)
    Column(
        Modifier
            .fillMaxWidth()
            .shadow(3.dp, RoundedCornerShape(20.dp))
            .background(Color.White, RoundedCornerShape(20.dp))
            // Tanpa baris kode, jarak 2dp dari baris terakhir deskripsi mengurangi bantalan bawah
            .padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = if (state.code.isBlank()) 14.dp else 16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(painter = painterResource(state.preset.iconRes), contentDescription = null, modifier = Modifier.size(48.dp))
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(
                    text = state.subject,
                    color = colorResource(R.color.kibooz_text_dark),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = state.teacherLine,
                    modifier = Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.Button,
                        onClick = actions.onPeserta
                    ),
                    color = purple,
                    fontSize = 13.sp
                )
            }
        }
        Text(
            text = state.preset.description,
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
            color = colorResource(R.color.kibooz_text_muted),
            style = lineSpacedStyle(13f, 2f)
        )
        if (state.code.isNotBlank()) {
            // Baris terakhir deskripsi membawa 2dp jarak tambahan, jadi jarak di atas garis berkurang 2dp
            Box(Modifier.padding(top = 10.dp, bottom = 12.dp).fillMaxWidth().height(1.dp).background(Color(0xFFF0F0F0)))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.detail_ui_kode_label), color = colorResource(R.color.kibooz_text_muted), fontSize = 13.sp)
                Text(
                    text = state.code,
                    modifier = Modifier
                        .padding(start = 8.dp)
                        .background(colorResource(R.color.kibooz_lavender), BadgeShape)
                        .padding(horizontal = 10.dp, vertical = 3.dp),
                    color = purple,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.weight(1f))
                if (state.isTeacher) {
                    Button(
                        onClick = actions.onCopyCode,
                        modifier = Modifier.heightIn(min = 34.dp),
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF2EDFD), contentColor = purple),
                        contentPadding = PaddingValues(horizontal = 14.dp)
                    ) {
                        Text(stringResource(R.string.detail_ui_salin), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun Tabs(state: DetailState, actions: DetailActions) {
    val moduleCount = if (state.modules.isEmpty()) MEETING_COUNT else state.modules.size
    Row(Modifier.fillMaxWidth().padding(top = 16.dp).horizontalScroll(rememberScrollState())) {
        Tab(stringResource(R.string.detail_ui_tab_modul, moduleCount), active = true, start = 0.dp, onClick = actions.onModulTab)
        Tab(stringResource(R.string.detail_ui_tab_video), active = false, start = 8.dp, onClick = actions.onVideo)
        Tab(stringResource(R.string.detail_ui_tab_forum), active = false, start = 8.dp, onClick = actions.onForum)
        Tab(stringResource(R.string.detail_ui_tab_peserta, state.studentCount), active = false, start = 8.dp, onClick = actions.onPesertaTab)
    }
}

@Composable
private fun Tab(label: String, active: Boolean, start: Dp, onClick: () -> Unit) {
    Text(
        text = label,
        modifier = Modifier
            .padding(start = start)
            .clip(TabShape)
            .background(if (active) colorResource(R.color.kibooz_primary_purple) else Color.Transparent)
            // Tab di layar XML tidak punya riak, jadi sentuhannya tanpa indikasi
            .selectable(
                selected = active,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Tab,
                onClick = onClick
            )
            .padding(horizontal = 18.dp, vertical = 8.dp),
        color = if (active) Color.White else colorResource(R.color.kibooz_text_muted),
        fontSize = 14.sp,
        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
    )
}

@Composable
private fun QuickCard(
    fill: Color,
    stroke: Color,
    top: Dp,
    @DrawableRes icon: Int,
    iconTint: Color?,
    title: String,
    titleColor: Color,
    subtitle: String,
    subtitleColor: Color,
    arrowTint: Color,
    onClick: () -> Unit
) {
    Row(
        Modifier
            .padding(top = top)
            .fillMaxWidth()
            .cardFrame(16.dp, 1.dp, fill, stroke, strokeWidth(1f))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Image(
            painter = painterResource(icon),
            contentDescription = null,
            modifier = Modifier.size(32.dp),
            colorFilter = iconTint?.let { ColorFilter.tint(it) }
        )
        Column(Modifier.weight(1f).padding(start = 10.dp)) {
            Text(title, color = titleColor, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = subtitleColor, fontSize = 12.sp)
        }
        Image(
            painter = painterResource(R.drawable.ic_arrow_forward),
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            colorFilter = ColorFilter.tint(arrowTint)
        )
    }
}

/** Kartu bersudut [radius] dengan bayangan, isian dan garis tepi setebal [strokeWidth] bila [stroke] ada. */
private fun Modifier.cardFrame(radius: Dp, elevation: Dp, fill: Color, stroke: Color?, strokeWidth: Dp): Modifier {
    val shape = RoundedCornerShape(radius)
    val framed = this.shadow(elevation, shape).background(fill, shape)
    return (if (stroke != null) framed.border(strokeWidth, stroke, shape) else framed).clip(shape)
}

/** Tebal garis tepi dalam piksel layar yang dibulatkan ke bawah, seperti `(n * density).toInt()` di layar XML. */
@Composable
private fun strokeWidth(dp: Float): Dp = with(LocalDensity.current) { (dp * density).toInt().toDp() }

/** Gaya satu pertemuan bawaan. Hanya pertemuan 3 yang berlencana ungu penuh, dan pertemuan 4 yang bernuansa abu-abu. */
private data class MeetingStyle(
    val badge: String,
    val filled: Boolean,
    val badgeTone: Tone,
    val statusTone: Tone,
    val statusBold: Boolean,
    val arrowTone: Tone
)

/** Warna yang dipilih saat digambar, supaya ungu tema dan abu-abu teks diambil dari sumber warna. */
private enum class Tone { Purple, Muted, Slate, Green, White }

private val MeetingStyles = listOf(
    MeetingStyle("P1", false, Tone.Purple, Tone.Green, false, Tone.Muted),
    MeetingStyle("P2", false, Tone.Purple, Tone.Green, false, Tone.Muted),
    MeetingStyle("P3", true, Tone.White, Tone.Purple, true, Tone.Purple),
    MeetingStyle("P4", false, Tone.Slate, Tone.Muted, false, Tone.Muted)
)

@Composable
private fun Tone.color(): Color = when (this) {
    Tone.Purple -> colorResource(R.color.kibooz_primary_purple)
    Tone.Muted -> colorResource(R.color.kibooz_text_muted)
    Tone.Slate -> colorResource(R.color.kibooz_text_on_tint)
    Tone.Green -> Green
    Tone.White -> Color.White
}

@Composable
private fun FallbackMeetings(state: DetailState, onMeeting: (Int) -> Unit) {
    val purple = colorResource(R.color.kibooz_primary_purple)
    val border = colorResource(R.color.kibooz_border)
    Column {
        MeetingStyles.forEachIndexed { index, style ->
            val number = index + 1
            val selected = number == state.selectedMeeting
            Row(
                Modifier
                    .padding(top = if (index == 0) 10.dp else 8.dp, bottom = if (index == MEETING_COUNT - 1) 12.dp else 0.dp)
                    .fillMaxWidth()
                    .cardFrame(
                        radius = 16.dp,
                        elevation = if (selected) 6.dp else 2.dp,
                        fill = Color.White,
                        stroke = if (selected) purple else border,
                        strokeWidth = strokeWidth(if (selected) 2f else 1f)
                    )
                    .clickable(role = Role.Button) { onMeeting(number) }
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MeetingBadge(style.badge, style.filled, style.badgeTone.color())
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text(
                        text = state.preset.moduleTitles[index],
                        color = colorResource(R.color.kibooz_text_dark),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = state.meetingLines[index],
                        color = style.statusTone.color(),
                        fontSize = 12.sp,
                        fontWeight = if (style.statusBold) FontWeight.SemiBold else FontWeight.Normal
                    )
                }
                Image(
                    painter = painterResource(R.drawable.ic_arrow_forward),
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    colorFilter = ColorFilter.tint(style.arrowTone.color())
                )
            }
        }
    }
}

/** Lencana 38dp berisi nomor pertemuan. [filled] memakai gradasi ungu, selain itu latar lavender. */
@Composable
private fun MeetingBadge(text: String, filled: Boolean, textColor: Color) {
    Box(
        Modifier
            .size(38.dp)
            .then(
                if (filled) {
                    Modifier.background(SelfGradient, CircleShape)
                } else {
                    Modifier.background(colorResource(R.color.kibooz_lavender), BadgeShape)
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = textColor, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun ModuleCard(module: ModuleItem, state: DetailState, actions: DetailActions) {
    val purple = colorResource(R.color.kibooz_primary_purple)
    val selected = isModuleSelected(module, state.selectedModuleId)
    val style = moduleStatusStyle(module.status)
    val dateText = (module.scheduledAt ?: module.createdAt).takeIf { it.isNotBlank() }?.let { TimeFormat.localDate(it) }
    val statusColor = style.color ?: purple
    Column(
        Modifier
            .padding(bottom = 8.dp)
            .fillMaxWidth()
            .cardFrame(
                radius = 16.dp,
                elevation = 2.dp,
                fill = Color.White,
                stroke = if (selected) purple else colorResource(R.color.kibooz_border),
                strokeWidth = strokeWidth(if (selected) 1.5f else 1f)
            )
            .clickable(role = Role.Button) { actions.onModule(module) }
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            MeetingBadge("P${module.meetingNumber}", selected, if (selected) Color.White else purple)
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(
                    text = stringResource(R.string.detail_ui_pertemuan_judul, module.meetingNumber, module.title),
                    color = ModuleTitleColor,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = moduleStatusLine(stringResource(style.label), dateText),
                    color = statusColor,
                    fontSize = 12.sp,
                    fontWeight = if (style.bold) FontWeight.SemiBold else FontWeight.Normal
                )
                module.description?.trim()?.takeIf { it.isNotEmpty() }?.let { description ->
                    Text(
                        text = description,
                        modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                        color = ModuleDescColor,
                        fontSize = 12.sp
                    )
                }
            }
        }
        if (state.isTeacher) {
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.End) {
                ActionChip(stringResource(R.string.detail_ui_edit), purple, ChipEdit) { actions.onEditModule(module) }
                ActionChip(stringResource(R.string.detail_ui_hapus), ChipDeleteText, ChipDelete) { actions.onDeleteModule(module) }
            }
        }
    }
}

@Composable
private fun ActionChip(label: String, textColor: Color, background: Color, onClick: () -> Unit) {
    Text(
        text = label,
        modifier = Modifier
            .padding(start = 8.dp)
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

private val PreviewModules = listOf(
    ModuleItem("1", 1, "Mengenal Warna", "Belajar warna dasar.", "completed", createdAt = "2026-11-10T07:00:00Z"),
    ModuleItem("2", 2, "Kolase Kertas", null, "ongoing", createdAt = "2026-11-17T07:00:00Z")
)

private fun previewState(modules: List<ModuleItem>) = DetailState(
    title = "Kelas Matahari",
    subject = "Seni & Kreativitas",
    teacherLine = "Pengajar: Bu Sari",
    preset = resolveSubjectPreset("", "Seni"),
    isTeacher = true,
    code = "ABCD1234",
    forumTitle = "Ruang Diskusi Kelas Matahari",
    forumSubtitle = "Memuat diskusi wali murid & guru...",
    pesertaSubtitle = "Guru Pengajar & Daftar Siswa",
    studentCount = 12,
    meetingLines = listOf("Selesai • 15 Nov 2026", "Selesai • 22 Nov 2026", "Sedang Berlangsung • 29 Nov 2026", "Mendatang • 6 Des 2026"),
    modules = modules,
    selectedModuleId = "2"
)

private val NoActions = DetailActions({}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {})

@Preview(showBackground = true, heightDp = 1000)
@Composable
private fun DetailKelasPreview() {
    KiboozTheme { DetailKelasScreen(previewState(emptyList()), NoActions) }
}

@Preview(showBackground = true, heightDp = 1000)
@Composable
private fun DetailKelasModulesPreview() {
    KiboozTheme { DetailKelasScreen(previewState(PreviewModules), NoActions) }
}
