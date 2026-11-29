package com.nthb.kibooz.ui.camera

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.nthb.kibooz.R
import com.nthb.kibooz.data.remote.MoodSource
import com.nthb.kibooz.model.ScannedStudentMood
import com.nthb.kibooz.ui.components.outlinedCard
import com.nthb.kibooz.ui.theme.KiboozTheme
import kotlinx.coroutines.delay

private val ScreenBackground = Color(0xFFF8F7FD)
private val CardOutline = Color(0xFFECEAF5)
private val HeaderShape = RoundedCornerShape(bottomStart = 36.dp, bottomEnd = 36.dp)
private val ChipShape = RoundedCornerShape(10.dp)
private val BarShape = RoundedCornerShape(24.dp)

/** Ringkasan sesi review: jumlah siswa, yang belum dikonfirmasi, hitungan tiap mood dan keadaan tombol simpan. */
internal data class ReviewSummary(
    val total: Int = 0,
    val unconfirmed: Int = 0,
    /** Jumlah siswa untuk tiap label di [REVIEW_MOOD_LABELS]. */
    val counts: Map<String, Int> = emptyMap(),
    val saving: Boolean = false,
    val retryInSeconds: Int? = null
)

/** Warna satu mood dan teks chip-nya. Label mengikuti [REVIEW_MOOD_LABELS]. */
internal data class MoodStyle(
    val label: String,
    val fill: Color,
    val stroke: Color,
    val text: Color,
    @StringRes val countRes: Int,
    @StringRes val pickRes: Int
)

internal val MoodStyles = listOf(
    MoodStyle("SENANG", Color(0xFFFFF9C4), Color(0xFFFFA000), Color(0xFF7A4F01), R.string.review_hitung_senang, R.string.review_pilih_senang),
    MoodStyle("KALEM", Color(0xFFE8F5E9), Color(0xFF4CAF50), Color(0xFF2E7D32), R.string.review_hitung_kalem, R.string.review_pilih_kalem),
    MoodStyle("SEDIH", Color(0xFFE3F2FD), Color(0xFF2196F3), Color(0xFF1565C0), R.string.review_hitung_sedih, R.string.review_pilih_sedih),
    MoodStyle("BINGUNG", Color(0xFFFFF3E0), Color(0xFFFF9800), Color(0xFFE65100), R.string.review_hitung_ragu, R.string.review_pilih_ragu),
    MoodStyle("MARAH", Color(0xFFFFEBEE), Color(0xFFE53935), Color(0xFFC62828), R.string.review_hitung_kesal, R.string.review_pilih_kesal)
)

/**
 * Layar review hasil scan mood: ringkasan, daftar siswa dengan koreksi mood dan catatan, dan bilah simpan. Dialog
 * dan konfirmasi diatur oleh activity. [students] adalah daftar milik activity yang barisnya diubah langsung oleh
 * pilihan mood dan catatan, jadi [onMoodChanged] dan [onConfirmed] memberi tahu activity untuk menghitung ulang
 * [summary].
 */
@Composable
internal fun ReviewScanMoodScreen(
    date: String,
    summary: ReviewSummary,
    students: List<ScannedStudentMood>,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onAddStudent: () -> Unit,
    onRescan: () -> Unit,
    onConfirmAll: () -> Unit,
    onMoodChanged: () -> Unit,
    onConfirmed: () -> Unit,
    onDelete: (ScannedStudentMood) -> Unit
) {
    // Tinggi bilah bawah, supaya daftar bisa digulir di bawahnya dan snackbar duduk di atasnya
    var barHeightPx by remember { mutableStateOf(0) }
    val barHeight = with(LocalDensity.current) { barHeightPx.toDp() }

    Box(Modifier.fillMaxSize().background(ScreenBackground).imePadding()) {
        Column(Modifier.fillMaxSize()) {
            Header(date, onBack, onAddStudent)
            CompositionLocalProvider(LocalBarClearance provides barHeight) {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(start = 20.dp, top = 16.dp, end = 20.dp, bottom = 100.dp)
                ) {
                    item { SummaryCard(summary) }
                    item { SectionLabel(onAddStudent) }
                    if (students.isEmpty()) {
                        item { EmptyState() }
                    } else {
                        items(students, key = { it.id }) { student ->
                            StudentCard(student, onMoodChanged, onConfirmed, onDelete)
                        }
                    }
                }
            }
        }
        SnackbarHost(snackbarHostState, Modifier.align(Alignment.BottomCenter).padding(bottom = barHeight))
        BottomBar(
            summary = summary,
            onRescan = onRescan,
            onConfirmAll = onConfirmAll,
            modifier = Modifier.align(Alignment.BottomCenter).onSizeChanged { barHeightPx = it.height }
        )
    }
}

/** Kepala ungu setinggi 100dp. Ikon 24dp berada di tengah area sentuh 48dp, 24dp dari tepi seperti layar XML. */
@Composable
private fun Header(date: String, onBack: () -> Unit, onAddStudent: () -> Unit) {
    val gradient = Brush.verticalGradient(
        listOf(colorResource(R.color.kibooz_topbar_start), colorResource(R.color.kibooz_topbar_end))
    )
    Box(
        Modifier
            .fillMaxWidth()
            .background(gradient, HeaderShape)
            .statusBarsPadding()
            .height(100.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 12.dp, top = 12.dp, end = 12.dp).height(48.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    painter = painterResource(R.drawable.ic_arrow_back),
                    contentDescription = stringResource(R.string.review_kembali_kamera),
                    modifier = Modifier.size(24.dp),
                    tint = Color.White
                )
            }
            Column(Modifier.weight(1f).padding(start = 4.dp, end = 12.dp)) {
                Text(
                    text = stringResource(R.string.review_judul),
                    modifier = Modifier.semantics { heading() },
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(text = date, color = Color(0xFFE5DEFF), fontSize = 12.sp)
            }
            IconButton(onClick = onAddStudent) {
                Icon(
                    painter = painterResource(R.drawable.ic_join_class),
                    contentDescription = stringResource(R.string.review_tambah_manual),
                    modifier = Modifier.size(24.dp),
                    tint = Color.White
                )
            }
        }
    }
}

@Composable
private fun SummaryCard(summary: ReviewSummary) {
    Column(
        Modifier
            .fillMaxWidth()
            .outlinedCard(16.dp, 2.dp, Color.White, CardOutline)
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                painter = painterResource(R.drawable.ic_shield_check),
                contentDescription = null,
                modifier = Modifier.size(22.dp),
                tint = colorResource(R.color.kibooz_primary_purple)
            )
            Text(
                text = stringResource(R.string.review_siap_disimpan, summary.total),
                modifier = Modifier.padding(start = 8.dp),
                color = colorResource(R.color.kibooz_text_dark),
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Text(
            text = stringResource(R.string.review_petunjuk),
            modifier = Modifier.padding(top = 4.dp),
            color = colorResource(R.color.kibooz_text_secondary),
            fontSize = 12.sp
        )
        // Digulir ke samping karena lima chip bisa lebih lebar dari layar
        Row(
            modifier = Modifier.padding(top = 12.dp).horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MoodStyles.forEachIndexed { index, style ->
                if (index > 0) Spacer(Modifier.width(6.dp))
                Text(
                    text = stringResource(style.countRes, summary.counts[style.label] ?: 0),
                    modifier = Modifier
                        .background(style.fill, ChipShape)
                        .border(1.5.dp, style.stroke, ChipShape)
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                    color = style.text,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun SectionLabel(onAddStudent: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(R.string.review_daftar_judul),
            modifier = Modifier.weight(1f).semantics { heading() },
            color = colorResource(R.color.kibooz_text_dark),
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = stringResource(R.string.review_tambah_siswa),
            modifier = Modifier
                .clickable(role = Role.Button, onClick = onAddStudent)
                .padding(horizontal = 8.dp, vertical = 4.dp),
            color = colorResource(R.color.kibooz_primary_purple),
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun EmptyState() {
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_search),
            contentDescription = null,
            modifier = Modifier.size(80.dp),
            tint = colorResource(R.color.kibooz_disabled_gray)
        )
        Text(
            text = stringResource(R.string.review_kosong_judul),
            modifier = Modifier.padding(top = 12.dp),
            color = colorResource(R.color.kibooz_text_dark),
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = stringResource(R.string.review_kosong_isi),
            modifier = Modifier.padding(top = 4.dp),
            color = colorResource(R.color.kibooz_text_secondary),
            fontSize = 13.sp,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * Satu siswa. Pilihan mood, konfirmasi dan catatan ditulis langsung ke [student], seperti adapter lama, dan keadaan
 * yang terlihat disimpan di sini supaya baris digambar ulang.
 */
@Composable
private fun StudentCard(
    student: ScannedStudentMood,
    onMoodChanged: () -> Unit,
    onConfirmed: () -> Unit,
    onDelete: (ScannedStudentMood) -> Unit
) {
    var mood by remember(student.id) { mutableStateOf(student.currentMood) }
    var needsConfirmation by remember(student.id) { mutableStateOf(student.needsConfirmation()) }

    Column(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp)
            .outlinedCard(16.dp, 1.5.dp, Color.White, CardOutline)
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .border(1.dp, Color(0xFFE2E8F0), CircleShape)
            ) {
                Image(
                    painter = painterResource(student.avatarRes),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            }
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(
                    text = student.studentName,
                    color = colorResource(R.color.kibooz_text_dark),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
                Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    DetectionBadge(student)
                    if (needsConfirmation) {
                        Text(
                            text = stringResource(R.string.review_perlu_dicek),
                            modifier = Modifier
                                .padding(start = 6.dp)
                                .background(Color(0xFFFFEBEE))
                                .clickable(role = Role.Button) {
                                    // BR-04: di bawah 75% guru harus mengonfirmasi atau mengganti labelnya
                                    student.isConfirmed = true
                                    needsConfirmation = student.needsConfirmation()
                                    onConfirmed()
                                }
                                .padding(horizontal = 6.dp, vertical = 1.dp),
                            color = Color(0xFFC62828),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            IconButton(onClick = { onDelete(student) }, modifier = Modifier.offset(x = 6.dp)) {
                Icon(
                    painter = painterResource(R.drawable.ic_trash_delete),
                    contentDescription = stringResource(R.string.review_hapus),
                    modifier = Modifier.size(22.dp),
                    tint = Color.Unspecified
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFFF1F5F9)))
        Text(
            text = stringResource(R.string.review_pilihan_mood),
            modifier = Modifier.padding(top = 12.dp),
            color = colorResource(R.color.kibooz_text_secondary),
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )

        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp).selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            MoodStyles.forEach { style ->
                MoodChoice(
                    style = style,
                    selected = style.label == mood,
                    modifier = Modifier.weight(1f)
                ) {
                    if (student.currentMood != style.label) {
                        student.currentMood = style.label
                        mood = style.label
                        needsConfirmation = student.needsConfirmation()
                        onMoodChanged()
                    }
                }
            }
        }

        TeacherNotes(student)
    }
}

@Composable
private fun DetectionBadge(student: ScannedStudentMood) {
    val text = if (student.source == MoodSource.MANUAL_INPUT) {
        stringResource(R.string.review_dipilih_guru)
    } else {
        stringResource(R.string.review_ai_badge, student.detectedMood, (student.confidenceScore * 100).toInt())
    }
    Text(
        text = text,
        modifier = Modifier.background(Color(0xFFFFF9C4)).padding(horizontal = 6.dp, vertical = 1.dp),
        color = Color(0xFFB78103),
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold
    )
}

/** Emoji di atas nama supaya lima chip muat di layar 360dp. Yang terpilih memakai warna moodnya. */
@Composable
private fun MoodChoice(
    style: MoodStyle,
    selected: Boolean,
    modifier: Modifier,
    onClick: () -> Unit
) {
    val fill = if (selected) style.fill else Color(0xFFF8FAFC)
    val stroke = if (selected) style.stroke else Color(0xFFCBD5E1)
    val strokeWidth = if (selected) 1.5.dp else 1.dp
    Box(
        modifier = modifier
            .height(48.dp)
            .background(fill, ChipShape)
            .border(strokeWidth, stroke, ChipShape)
            .clip(ChipShape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = stringResource(style.pickRes),
            color = if (selected) style.text else colorResource(R.color.kibooz_text_dark),
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 2,
            style = chipTextStyle()
        )
    }
}

@Composable
private fun chipTextStyle(): TextStyle = MaterialTheme.typography.bodyLarge.copy(
    fontSize = 11.sp,
    // Baloo 2 setinggi 1,602 kali huruf, dikalikan 0,9 seperti lineSpacingMultiplier di layar XML
    lineHeight = (11 * 1.602f * 0.9f).sp,
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both)
)

/** Jarak huruf bawaan MaterialComponents.Button.OutlinedButton yang dipakai tombol di layar XML. */
private val OUTLINED_BUTTON_LETTER_SPACING = 0.0892857.em

/** Tinggi bilah bawah yang menutupi daftar, supaya kolom catatan yang sedang diisi digulir ke atasnya. */
private val LocalBarClearance = compositionLocalOf { 0.dp }

/** Jeda agar papan ketik sudah mengecilkan layar sebelum kolom digulir ke tempat yang terlihat. */
private const val KEYBOARD_SETTLE_MILLIS = 300L

@Composable
private fun TeacherNotes(student: ScannedStudentMood) {
    var field by remember(student.id) { mutableStateOf(TextFieldValue(student.teacherNotes)) }
    var focused by remember { mutableStateOf(false) }
    var fieldSize by remember { mutableStateOf(IntSize.Zero) }
    val requester = remember { BringIntoViewRequester() }
    val clearancePx = with(LocalDensity.current) { LocalBarClearance.current.toPx() }

    LaunchedEffect(focused) {
        if (focused) {
            delay(KEYBOARD_SETTLE_MILLIS)
            requester.bringIntoView(Rect(0f, 0f, fieldSize.width.toFloat(), fieldSize.height + clearancePx))
        }
    }
    val shape = RoundedCornerShape(16.dp)
    val textStyle = MaterialTheme.typography.bodyLarge.copy(
        color = colorResource(R.color.kibooz_text_dark),
        fontSize = 12.sp
    )

    BasicTextField(
        value = field,
        onValueChange = {
            val limited = limitedNotes(field.text, it.text, MAX_NOTES_LENGTH, field.selection)
            // Setelah dipotong, kursor tetap berada di akhir sisipan dan teks sesudahnya tidak berubah
            val tail = it.text.length - it.selection.end
            field = if (limited == it.text) it else TextFieldValue(limited, TextRange((limited.length - tail).coerceAtLeast(0)))
            student.teacherNotes = limited
        },
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp)
            .height(40.dp)
            .bringIntoViewRequester(requester)
            .onSizeChanged { fieldSize = it }
            .onFocusChanged { focused = it.isFocused }
            .background(Color.White, shape)
            .border(1.5.dp, colorResource(R.color.kibooz_border), shape)
            .padding(horizontal = 12.dp),
        textStyle = textStyle,
        singleLine = true,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        decorationBox = { innerField ->
            Box(contentAlignment = Alignment.CenterStart) {
                if (field.text.isEmpty()) {
                    Text(
                        text = stringResource(R.string.review_catatan_hint),
                        color = colorResource(R.color.kibooz_text_muted),
                        style = textStyle
                    )
                }
                innerField()
            }
        }
    )
}

/**
 * Teks lama dipertahankan dan hanya bagian yang baru disisipkan yang dipotong sampai muat di [max], seperti
 * `InputFilter.LengthFilter`. Dengan begitu tempelan atau ketikan di awal tidak membuang huruf di ujung teks.
 * [replaced] adalah bagian teks lama yang terpilih saat perubahan terjadi, dipakai agar tempelan yang menimpa
 * seluruh isi dan memuat teks lama tetap dibaca sebagai sisipan baru.
 */
internal fun limitedNotes(old: String, new: String, max: Int, replaced: TextRange = TextRange.Zero): String {
    if (new.length <= max) return new

    val keepsSelectionEdges = !replaced.collapsed &&
        new.length >= old.length - replaced.length &&
        new.startsWith(old.take(replaced.min)) &&
        new.endsWith(old.drop(replaced.max))
    val prefix = if (keepsSelectionEdges) replaced.min else old.commonPrefixWith(new).length
    val suffix = if (keepsSelectionEdges) {
        old.length - replaced.max
    } else {
        old.substring(prefix).commonSuffixWith(new.substring(prefix)).length
    }
    val inserted = new.substring(prefix, new.length - suffix)
    // Yang dipertahankan dari teks lama adalah awalan dan akhiran yang sama, selebihnya diganti oleh sisipan
    val room = (max - prefix - suffix).coerceAtLeast(0)
    val cut = inserted.take(room).let { if (it.isNotEmpty() && it.last().isHighSurrogate()) it.dropLast(1) else it }
    return old.take(prefix) + cut + old.takeLast(suffix)
}

/** Bilah simpan di bawah. Warna tombol simpan tetap ungu saat nonaktif, seperti MaterialButton di layar XML. */
@Composable
private fun BottomBar(
    summary: ReviewSummary,
    onRescan: () -> Unit,
    onConfirmAll: () -> Unit,
    modifier: Modifier
) {
    val purple = colorResource(R.color.kibooz_primary_purple)
    val saveLabel = when {
        summary.retryInSeconds != null -> stringResource(R.string.batas_laju_menunggu, summary.retryInSeconds)
        summary.saving -> stringResource(R.string.review_menyimpan)
        summary.unconfirmed > 0 -> stringResource(R.string.review_konfirmasi_dulu, summary.unconfirmed)
        else -> stringResource(R.string.review_simpan, summary.total)
    }
    // BR-04: hasil di bawah 75% harus dikonfirmasi atau diganti dulu
    val canSave = summary.total > 0 && !summary.saving && summary.unconfirmed == 0

    Row(
        modifier = modifier
            .fillMaxWidth()
            .shadow(8.dp, BarShape)
            .background(Color.White, BarShape)
            .navigationBarsPadding()
            .padding(start = 20.dp, top = 14.dp, end = 20.dp, bottom = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        OutlinedButton(
            onClick = onRescan,
            modifier = Modifier.weight(1f).height(50.dp),
            shape = RoundedCornerShape(25.dp),
            border = BorderStroke(1.5.dp, purple),
            contentPadding = PaddingValues(horizontal = 16.dp),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = purple)
        ) {
            Text(
                stringResource(R.string.review_scan_ulang),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = OUTLINED_BUTTON_LETTER_SPACING
            )
        }
        Button(
            onClick = onConfirmAll,
            modifier = Modifier.weight(1.8f).height(50.dp),
            enabled = canSave,
            shape = RoundedCornerShape(25.dp),
            contentPadding = PaddingValues(horizontal = 24.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = purple,
                contentColor = Color.White,
                disabledContainerColor = purple,
                disabledContentColor = Color.White
            )
        ) {
            Text(saveLabel, fontSize = 14.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        }
    }
}

private fun previewStudents() = listOf(
    ScannedStudentMood("s1", "Amelia Siti Zahra", R.drawable.img_avatar_siswa, MoodStyles[0].label, 0.94f),
    ScannedStudentMood("s2", "Bima Pratama", R.drawable.img_avatar_siswa, MoodStyles[2].label, 0.6f, isConfirmed = false)
)

@Preview(widthDp = 360, heightDp = 740)
@Composable
private fun ReviewScanMoodPreview() {
    KiboozTheme {
        ReviewScanMoodScreen(
            date = "Sabtu, 28 November 2026",
            summary = ReviewSummary(
                total = 2,
                unconfirmed = 1,
                counts = mapOf(MoodStyles[0].label to 1, MoodStyles[2].label to 1)
            ),
            students = previewStudents(),
            snackbarHostState = remember { SnackbarHostState() },
            onBack = {},
            onAddStudent = {},
            onRescan = {},
            onConfirmAll = {},
            onMoodChanged = {},
            onConfirmed = {},
            onDelete = {}
        )
    }
}

@Preview(widthDp = 360, heightDp = 740)
@Composable
private fun ReviewScanMoodEmptyPreview() {
    KiboozTheme {
        ReviewScanMoodScreen(
            date = "Sabtu, 28 November 2026",
            summary = ReviewSummary(),
            students = emptyList(),
            snackbarHostState = remember { SnackbarHostState() },
            onBack = {},
            onAddStudent = {},
            onRescan = {},
            onConfirmAll = {},
            onMoodChanged = {},
            onConfirmed = {},
            onDelete = {}
        )
    }
}
