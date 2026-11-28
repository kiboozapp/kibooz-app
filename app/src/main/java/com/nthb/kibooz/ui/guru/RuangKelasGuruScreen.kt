package com.nthb.kibooz.ui.guru

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.nthb.kibooz.R
import com.nthb.kibooz.data.remote.ClassSummary
import com.nthb.kibooz.ui.components.ConnectionStatusCard
import com.nthb.kibooz.ui.components.GuruTab
import com.nthb.kibooz.ui.components.KiboozGuruScaffold
import com.nthb.kibooz.ui.components.outlinedCard
import com.nthb.kibooz.ui.theme.KiboozTheme
import com.nthb.kibooz.util.ClassNames

/** Jarak samping tombol teks bawaan MaterialButton gaya teks di layar XML. */
private val TEXT_BUTTON_PADDING = 12.dp

/** Jarak samping tiga tombol aksi kelas di layar XML. */
private val ACTION_BUTTON_PADDING = 4.dp

/** Sudut bilah bawah layar ini, sama dengan kartu putih bersudut 24dp di layar XML. */
private val BAR_CORNER = 24.dp
private const val FALLBACK_CLASS_NAME = "ini"

private val HeaderShape = RoundedCornerShape(bottomStart = 36.dp, bottomEnd = 36.dp)
private val ChipShape = RoundedCornerShape(12.dp)
private val SubtitleColor = Color(0xFFE0DBF5)

/** Yang dilakukan kartu kelas. Tiap fungsi menerima kelas yang kartunya ditekan. */
internal data class ClassCardActions(
    val onOpen: (ClassSummary) -> Unit,
    val onMoveRequests: (ClassSummary) -> Unit,
    val onCopyCode: (ClassSummary) -> Unit,
    val onNewCode: (ClassSummary) -> Unit,
    val onToggleJoin: (ClassSummary) -> Unit,
    val onArchive: (ClassSummary) -> Unit,
    val onRestore: (ClassSummary) -> Unit
)

/** Yang dilakukan layar di luar kartu, yaitu kembali, tambah kelas, coba lagi, cari, tab bawah dan tombol scan. */
internal data class RuangKelasGuruActions(
    val onBack: () -> Unit,
    val onAdd: () -> Unit,
    val onRetry: () -> Unit,
    val onQuery: (String) -> Unit,
    val onTab: (GuruTab) -> Unit,
    val onScan: () -> Unit
)

/**
 * Ruang kelas Guru: daftar kelas aktif dan arsip dengan pencarian, kode kelas dan aksi tiap kelas. Tampilannya sama
 * dengan layar XML, dan semua keputusan tetap di [KelolaKelasViewModel].
 */
@Composable
internal fun RuangKelasGuruScreen(
    state: KelolaKelasState,
    outageSecondsLeft: Int?,
    snackbarHostState: SnackbarHostState,
    moveRefresh: Int,
    loadMoveCount: suspend (String) -> Int?,
    actions: RuangKelasGuruActions,
    cardActions: ClassCardActions
) {
    KiboozGuruScaffold(
        selected = GuruTab.CLASS,
        onTab = actions.onTab,
        onScan = actions.onScan,
        barShape = RoundedCornerShape(BAR_CORNER)
    ) {
        Box(Modifier.fillMaxSize().background(colorResource(R.color.kibooz_background))) {
            Column(Modifier.fillMaxSize()) {
                Header(actions.onBack)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(start = 20.dp, top = 16.dp, end = 20.dp, bottom = 24.dp)
                ) {
                    Body(state, outageSecondsLeft, moveRefresh, loadMoveCount, actions, cardActions)
                }
            }
            SnackbarHost(snackbarHostState, Modifier.align(Alignment.BottomCenter))
        }
    }
}

@Composable
private fun Header(onBack: () -> Unit) {
    val gradient = Brush.verticalGradient(
        listOf(colorResource(R.color.kibooz_topbar_start), colorResource(R.color.kibooz_topbar_end))
    )
    Column(
        Modifier
            .fillMaxWidth()
            .background(gradient, HeaderShape)
            .statusBarsPadding()
            .padding(start = 20.dp, top = 20.dp, end = 20.dp, bottom = 36.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                Icon(
                    painter = painterResource(R.drawable.ic_arrow_back),
                    contentDescription = stringResource(R.string.kembali),
                    modifier = Modifier.size(28.dp),
                    tint = Color.White
                )
            }
            Text(
                text = stringResource(R.string.ruang_guru_judul),
                modifier = Modifier.padding(start = 4.dp).semantics { heading() },
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Text(
            text = stringResource(R.string.ruang_guru_subjudul),
            modifier = Modifier.padding(top = 4.dp),
            color = SubtitleColor,
            fontSize = 14.sp
        )
    }
}

@Composable
private fun Body(
    state: KelolaKelasState,
    outageSecondsLeft: Int?,
    moveRefresh: Int,
    loadMoveCount: suspend (String) -> Int?,
    actions: RuangKelasGuruActions,
    cardActions: ClassCardActions
) {
    val noData = state.classes == null
    TitleRow(state, noData, actions.onAdd)
    if (!state.classes.isNullOrEmpty()) SearchField(state.query, actions.onQuery)

    state.outage?.let { outage ->
        ConnectionStatusCard(
            kind = outage.kind,
            onRetry = actions.onRetry,
            modifier = Modifier.padding(top = 16.dp),
            secondsLeft = outageSecondsLeft
        )
    }
    if (noData && state.loading && state.outage == null) Loading()
    if (state.empty) EmptyState()
    if (noData && !state.loading && state.loadError != null && state.outage == null) {
        LoadFailed(state.loadError, actions.onRetry)
    }
    if (state.noMatch) {
        Text(
            text = stringResource(R.string.kelola_tidak_ada_hasil),
            modifier = Modifier.fillMaxWidth().padding(top = 24.dp),
            color = colorResource(R.color.kibooz_text_secondary),
            fontSize = 14.sp,
            textAlign = TextAlign.Center
        )
    }

    Column(Modifier.fillMaxWidth().padding(top = 16.dp)) {
        state.active.forEach { item ->
            key(item.id) { ClassCard(item, state.busyClassId == item.id, moveRefresh, loadMoveCount, cardActions) }
        }
    }
    if (state.archived.isNotEmpty()) ArchivedSection(state, moveRefresh, loadMoveCount, cardActions)
}

@Composable
private fun TitleRow(state: KelolaKelasState, noData: Boolean, onAdd: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = if (noData) {
                stringResource(R.string.kelola_judul_polos)
            } else {
                stringResource(R.string.kelola_judul_daftar, state.activeTotal)
            },
            modifier = Modifier.weight(1f),
            color = colorResource(R.color.kibooz_text_dark),
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold
        )
        PurpleButton(
            text = stringResource(R.string.kelola_tambah),
            enabled = !noData && !state.creating,
            fontSize = 13.sp,
            horizontalPadding = 16.dp,
            onClick = onAdd
        )
    }
}

/** Tombol ungu bersudut bulat. Warnanya tidak berubah saat nonaktif, seperti MaterialButton di layar XML. */
@Composable
private fun PurpleButton(
    text: String,
    enabled: Boolean,
    fontSize: TextUnit,
    horizontalPadding: Dp,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val purple = colorResource(R.color.kibooz_primary_purple)
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        enabled = enabled,
        shape = RoundedCornerShape(24.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = purple,
            contentColor = Color.White,
            disabledContainerColor = purple,
            disabledContentColor = Color.White
        ),
        contentPadding = PaddingValues(horizontal = horizontalPadding)
    ) {
        Text(text, fontSize = fontSize, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun SearchField(query: String, onQuery: (String) -> Unit) {
    var text by remember { mutableStateOf(query) }
    val description = stringResource(R.string.kelola_cari_cd)
    val secondary = colorResource(R.color.kibooz_text_secondary)
    val shape = RoundedCornerShape(16.dp)
    val textStyle = MaterialTheme.typography.bodyLarge.copy(
        color = colorResource(R.color.kibooz_text_dark),
        fontSize = 14.sp
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp)
            .height(48.dp)
            .background(Color.White, shape)
            .border(1.5.dp, colorResource(R.color.kibooz_border), shape)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_search),
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = secondary
        )
        BasicTextField(
            value = text,
            onValueChange = {
                text = it
                onQuery(it)
            },
            modifier = Modifier.weight(1f).fillMaxHeight().padding(start = 10.dp).semantics { contentDescription = description },
            textStyle = textStyle,
            singleLine = true,
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            decorationBox = { field ->
                Box(Modifier.fillMaxHeight(), contentAlignment = Alignment.CenterStart) {
                    if (text.isEmpty()) {
                        Text(stringResource(R.string.kelola_cari_hint), color = secondary, style = textStyle)
                    }
                    field()
                }
            }
        )
    }
}

@Composable
private fun Loading() {
    val label = stringResource(R.string.kelola_memuat)
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        CircularProgressIndicator(modifier = Modifier.semantics { contentDescription = label })
        Text(
            text = label,
            modifier = Modifier.padding(top = 8.dp),
            color = colorResource(R.color.kibooz_text_secondary),
            fontSize = 14.sp
        )
    }
}

@Composable
private fun EmptyState() {
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = stringResource(R.string.kelola_kosong_judul),
            color = colorResource(R.color.kibooz_text_dark),
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = stringResource(R.string.kelola_kosong_isi),
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            color = colorResource(R.color.kibooz_text_secondary),
            fontSize = 14.sp,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun LoadFailed(@StringRes message: Int, onRetry: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = stringResource(R.string.kelola_gagal_judul),
            color = colorResource(R.color.kibooz_text_dark),
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = stringResource(message),
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            color = colorResource(R.color.kibooz_text_secondary),
            fontSize = 14.sp,
            textAlign = TextAlign.Center
        )
        PurpleButton(
            text = stringResource(R.string.coba_lagi),
            enabled = true,
            fontSize = 14.sp,
            horizontalPadding = 24.dp,
            modifier = Modifier.padding(top = 12.dp),
            onClick = onRetry
        )
    }
}

@Composable
private fun ArchivedSection(
    state: KelolaKelasState,
    moveRefresh: Int,
    loadMoveCount: suspend (String) -> Int?,
    cardActions: ClassCardActions
) {
    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Text(
            text = stringResource(R.string.kelola_arsip_judul, state.archivedTotal),
            color = colorResource(R.color.kibooz_text_dark),
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = stringResource(R.string.kelola_arsip_info),
            modifier = Modifier.padding(top = 2.dp, bottom = 12.dp),
            color = colorResource(R.color.kibooz_text_secondary),
            fontSize = 13.sp
        )
        state.archived.forEach { item ->
            key(item.id) { ClassCard(item, state.busyClassId == item.id, moveRefresh, loadMoveCount, cardActions) }
        }
    }
}

@Composable
private fun ClassCard(
    item: ClassSummary,
    busy: Boolean,
    moveRefresh: Int,
    loadMoveCount: suspend (String) -> Int?,
    actions: ClassCardActions
) {
    val archived = item.archived
    val secondary = colorResource(R.color.kibooz_text_secondary)
    val cardModifier = Modifier
        .fillMaxWidth()
        .padding(bottom = 12.dp)
        .outlinedCard(20.dp, 3.dp, Color.White, colorResource(R.color.kibooz_border))
    // Kelas yang diarsipkan tidak bisa dibuka, karena server menolak perubahan selain pulihkan
    val clickable = if (archived) cardModifier else cardModifier.clickable { actions.onOpen(item) }

    Column(clickable.padding(16.dp)) {
        Row(Modifier.fillMaxWidth()) {
            Text(
                text = item.name,
                modifier = Modifier.weight(1f),
                color = colorResource(R.color.kibooz_text_dark),
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold
            )
            StatusChip(item)
        }
        Text(
            text = stringResource(R.string.kelola_meta, item.gradeLevel, item.academicYear, item.schoolName),
            modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
            color = secondary,
            fontSize = 13.sp
        )
        Text(
            text = stringResource(R.string.kelola_anak, item.totalStudents),
            modifier = Modifier.fillMaxWidth(),
            color = secondary,
            fontSize = 13.sp
        )
        if (archived) {
            ArchivedAction(item, busy, actions.onRestore)
        } else {
            ActiveContent(item, busy, moveRefresh, loadMoveCount, actions)
        }
    }
}

@Composable
private fun StatusChip(item: ClassSummary) {
    val (text, fill, color) = when {
        item.archived -> Triple(R.string.kelola_status_arsip, R.color.kelola_status_arsip_fill, R.color.kelola_status_arsip_text)
        item.joinOpen -> Triple(R.string.kelola_status_buka, R.color.kelola_status_buka_fill, R.color.kelola_status_buka_text)
        else -> Triple(R.string.kelola_status_tutup, R.color.kelola_status_tutup_fill, R.color.kelola_status_tutup_text)
    }
    Text(
        text = stringResource(text),
        modifier = Modifier
            .padding(start = 8.dp)
            .background(colorResource(fill), ChipShape)
            .padding(horizontal = 10.dp, vertical = 3.dp),
        color = colorResource(color),
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold
    )
}

@Composable
private fun ArchivedAction(item: ClassSummary, busy: Boolean, onRestore: (ClassSummary) -> Unit) {
    val name = ClassNames.stemOrFallback(item.name, FALLBACK_CLASS_NAME)
    val description = stringResource(R.string.kelola_aksi_pulihkan_cd, name)
    ClassTextButton(
        text = stringResource(R.string.kelola_aksi_pulihkan),
        color = colorResource(R.color.kibooz_primary_purple),
        enabled = !busy,
        description = description,
        modifier = Modifier.padding(top = 4.dp),
        onClick = { onRestore(item) }
    )
}

@Composable
private fun ActiveContent(
    item: ClassSummary,
    busy: Boolean,
    moveRefresh: Int,
    loadMoveCount: suspend (String) -> Int?,
    actions: ClassCardActions
) {
    val purple = colorResource(R.color.kibooz_primary_purple)
    val name = ClassNames.stemOrFallback(item.name, FALLBACK_CLASS_NAME)

    CodeRow(item, actions.onCopyCode)
    MoveRequestsButton(item, moveRefresh, loadMoveCount, actions.onMoveRequests)

    val closing = item.joinOpen
    val toggleText = if (closing) R.string.kelola_aksi_tutup else R.string.kelola_aksi_buka
    val toggleDescription = if (closing) R.string.kelola_aksi_tutup_cd else R.string.kelola_aksi_buka_cd
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.Center) {
        ClassTextButton(
            text = stringResource(R.string.kelola_aksi_kode_baru),
            color = purple,
            enabled = !busy,
            description = stringResource(R.string.kelola_aksi_kode_baru_cd, name),
            modifier = Modifier.weight(1f),
            fontSize = 12.sp,
            horizontalPadding = ACTION_BUTTON_PADDING,
            onClick = { actions.onNewCode(item) }
        )
        ClassTextButton(
            text = stringResource(toggleText),
            color = purple,
            enabled = !busy,
            description = stringResource(toggleDescription, name),
            modifier = Modifier.weight(1f),
            fontSize = 12.sp,
            horizontalPadding = ACTION_BUTTON_PADDING,
            onClick = { actions.onToggleJoin(item) }
        )
        ClassTextButton(
            text = stringResource(R.string.kelola_aksi_arsip),
            color = colorResource(R.color.kibooz_red_danger),
            enabled = !busy,
            description = stringResource(R.string.kelola_aksi_arsip_cd, name),
            modifier = Modifier.weight(1f),
            fontSize = 12.sp,
            horizontalPadding = ACTION_BUTTON_PADDING,
            onClick = { actions.onArchive(item) }
        )
    }
}

@Composable
private fun CodeRow(item: ClassSummary, onCopy: (ClassSummary) -> Unit) {
    val purple = colorResource(R.color.kibooz_primary_purple)
    val copyDescription = stringResource(R.string.kelola_salin_cd, item.joinCode)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp)
            .background(colorResource(R.color.kibooz_lavender), RoundedCornerShape(14.dp))
            .padding(start = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(R.string.kelola_kode_label),
            modifier = Modifier.weight(1f),
            color = colorResource(R.color.kibooz_text_secondary),
            fontSize = 12.sp
        )
        Text(
            text = item.joinCode,
            color = purple,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.08.em
        )
        ClassTextButton(
            text = stringResource(R.string.kelola_salin),
            color = purple,
            enabled = true,
            description = copyDescription,
            modifier = Modifier.heightIn(min = 48.dp),
            onClick = { onCopy(item) }
        )
    }
}

@Composable
private fun MoveRequestsButton(
    item: ClassSummary,
    moveRefresh: Int,
    loadMoveCount: suspend (String) -> Int?,
    onClick: (ClassSummary) -> Unit
) {
    var count by remember(item.id) { mutableStateOf<Int?>(null) }
    LaunchedEffect(item.id, item.totalStudents, moveRefresh) { count = loadMoveCount(item.id) }

    val purple = colorResource(R.color.kibooz_primary_purple)
    val pending = count?.takeIf { it > 0 }
    OutlinedButton(
        onClick = { onClick(item) },
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 4.dp).height(40.dp),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, purple),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = if (pending != null) colorResource(R.color.kibooz_lavender_light) else Color.Transparent,
            contentColor = purple
        ),
        contentPadding = PaddingValues(horizontal = 12.dp)
    ) {
        Text(
            text = if (pending != null) {
                stringResource(R.string.guru_pindah_cek_jumlah, pending)
            } else {
                stringResource(R.string.guru_pindah_cek)
            },
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

/** Tombol teks kelas. Warnanya tidak memudar saat nonaktif, seperti MaterialButton bergaya teks di layar XML. */
@Composable
private fun ClassTextButton(
    text: String,
    color: Color,
    enabled: Boolean,
    description: String,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 13.sp,
    horizontalPadding: Dp = TEXT_BUTTON_PADDING,
    onClick: () -> Unit
) {
    TextButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp).semantics { contentDescription = description },
        enabled = enabled,
        colors = ButtonDefaults.textButtonColors(contentColor = color, disabledContentColor = color),
        contentPadding = PaddingValues(horizontal = horizontalPadding)
    ) {
        Text(text, fontSize = fontSize, fontWeight = FontWeight.Bold, maxLines = 2, textAlign = TextAlign.Center)
    }
}

private const val SAMPLE_SCHOOL = "SD Contoh"
private const val SAMPLE_YEAR = "2026/2027"
private const val SAMPLE_CREATED = "2026-07-01T00:00:00Z"

private val SampleClasses = listOf(
    ClassSummary("c1", "Kelas 2A", "2", SAMPLE_SCHOOL, SAMPLE_YEAR, "AB12CD", true, 24, SAMPLE_CREATED),
    ClassSummary("c2", "Kelas 3B", "3", SAMPLE_SCHOOL, SAMPLE_YEAR, "EF34GH", false, 18, SAMPLE_CREATED),
    ClassSummary("c3", "Kelas 1C", "1", SAMPLE_SCHOOL, "2025/2026", "IJ56KL", false, 20, SAMPLE_CREATED, "2026-06-30T00:00:00Z")
)

@Preview(showBackground = true, heightDp = 900)
@Composable
private fun RuangKelasGuruPreview() {
    KiboozTheme {
        RuangKelasGuruScreen(
            state = KelolaKelasState(loading = false, classes = SampleClasses),
            outageSecondsLeft = null,
            snackbarHostState = remember { SnackbarHostState() },
            moveRefresh = 0,
            loadMoveCount = { null },
            actions = RuangKelasGuruActions({}, {}, {}, {}, {}, {}),
            cardActions = ClassCardActions({}, {}, {}, {}, {}, {}, {})
        )
    }
}
