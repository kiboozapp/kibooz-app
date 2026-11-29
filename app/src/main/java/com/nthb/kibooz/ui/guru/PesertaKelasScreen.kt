package com.nthb.kibooz.ui.guru

import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nthb.kibooz.R
import com.nthb.kibooz.data.remote.ClassStudent
import com.nthb.kibooz.ml.Emotion
import com.nthb.kibooz.ui.components.AvatarImage
import com.nthb.kibooz.ui.components.outlinedCard
import com.nthb.kibooz.ui.theme.KiboozTheme
import com.nthb.kibooz.util.AvatarLoader
import okhttp3.OkHttpClient

private val HeaderShape = RoundedCornerShape(bottomStart = 36.dp, bottomEnd = 36.dp)
private val PillShape = RoundedCornerShape(12.dp)
private val TagShape = RoundedCornerShape(14.dp)

private val ScreenBackground = Color(0xFFF8F7FD)
private val HeadingColor = Color(0xFF221C38)
private val CardOutline = Color(0xFFECEAF5)
private val NameColor = Color(0xFF2A2740)
private val SubColor = Color(0xFF75718E)
private val DividerColor = Color(0xFFF3F0F9)
private val HintColor = Color(0xFF6B6586)

/** Kartu permintaan pindah di atas daftar. Hanya ada untuk guru kelas, dan teksnya mengikuti jumlah yang menunggu. */
internal data class PesertaMoveCard(val title: String, val subtitle: String)

/** NISN siswa kosong, ditandai kosong, atau perlu diisi ulang oleh wali. */
internal fun needsNisnInput(student: ClassStudent): Boolean =
    student.nisnNeedsUpdate || student.nisn.isBlank() || student.nisn == "-"

/** Jumlah siswa per status NISN untuk ringkasan. Siswa yang sudah terverifikasi tidak dihitung sebagai perlu diisi. */
internal data class NisnCounts(val verified: Int, val pending: Int, val needsInput: Int)

internal fun nisnCounts(students: List<ClassStudent>): NisnCounts {
    val verified = students.count { it.nisnVerified }
    val needsInput = students.count { !it.nisnVerified && needsNisnInput(it) }
    return NisnCounts(verified, students.size - verified - needsInput, needsInput)
}

/** Teks kedua di bawah nama siswa. NISN kosong hanya diumumkan kepada guru, selain itu NISN atau peringkat. */
internal fun studentSubtitleKind(student: ClassStudent, isTeacher: Boolean): SubtitleKind = when {
    isTeacher && (student.nisnNeedsUpdate || student.nisn.isBlank()) -> SubtitleKind.NISN_EMPTY
    student.nisn != "-" && student.nisn.isNotBlank() -> SubtitleKind.NISN
    else -> SubtitleKind.RANK
}

internal enum class SubtitleKind { NISN_EMPTY, NISN, RANK }

/** Lencana mood di ujung baris. Tanpa mood hari ini yang tampil "Siswa Aktif" berwarna abu-abu. */
internal data class MoodBadge(@StringRes val label: Int, val color: Color)

internal fun moodBadge(mood: Emotion?): MoodBadge = when (mood) {
    Emotion.SENANG -> MoodBadge(R.string.peserta_ui_mood_senang, Color(0xFF10B981))
    Emotion.SEDIH -> MoodBadge(R.string.peserta_ui_mood_sedih, Color(0xFF6366F1))
    Emotion.BINGUNG -> MoodBadge(R.string.peserta_ui_mood_bingung, Color(0xFFF59E0B))
    Emotion.MARAH -> MoodBadge(R.string.peserta_ui_mood_marah, Color(0xFFEF4444))
    null -> MoodBadge(R.string.peserta_ui_mood_aktif, Color(0xFF6B7280))
}

/** Lencana status NISN untuk guru. [wrapper] membungkus [label] dengan tanda di depannya, atau null bila label tampil apa adanya. */
internal data class NisnBadge(
    @StringRes val label: Int,
    @StringRes val wrapper: Int?,
    val fill: Color,
    val stroke: Color,
    val text: Color,
    val bold: Boolean
)

internal fun nisnBadge(student: ClassStudent, busy: Boolean): NisnBadge {
    val needsInput = needsNisnInput(student)
    return when {
        busy -> NisnBadge(R.string.peserta_nisn_memproses, null, Color(0xFFECEBFA), Color(0xFFD1C4E9), Color(0xFF5D40B3), !needsInput)
        student.nisnVerified ->
            NisnBadge(R.string.peserta_nisn_terverifikasi, R.string.peserta_ui_nisn_terverifikasi, Color(0xFFDCFCE7), Color(0xFF86EFAC), Color(0xFF166534), !needsInput)
        needsInput ->
            NisnBadge(R.string.peserta_nisn_perlu_isi, R.string.peserta_ui_nisn_perlu_isi, Color(0xFFFEF3C7), Color(0xFFFCD34D), Color(0xFF92400E), false)
        else ->
            NisnBadge(R.string.peserta_nisn_verifikasi_aksi, null, Color(0xFFF5F3FF), Color(0xFF5D40B3), Color(0xFF5D40B3), true)
    }
}

/** Yang bisa dilakukan di layar ini. [onStudent] membuka pilihan siswa dan [onNisn] membuka dialog NISN. */
internal data class PesertaActions(
    val onBack: () -> Unit,
    val onMenu: () -> Unit,
    val onMoveRequests: () -> Unit,
    val onStudent: (ClassStudent) -> Unit,
    val onNisn: (ClassStudent) -> Unit
)

/**
 * Daftar peserta kelas. [state] datang dari [PesertaKelasViewModel], dan [teacherHeadline] serta [teacherRole] sudah
 * jadi teksnya. [fallbackTitle] dipakai sampai nama kelas dari server tiba.
 */
@Composable
internal fun PesertaKelasScreen(
    state: PesertaUiState,
    fallbackTitle: String,
    teacherHeadline: String,
    teacherRole: String,
    moveCard: PesertaMoveCard?,
    avatarLoader: AvatarLoader,
    snackbarHostState: SnackbarHostState,
    actions: PesertaActions
) {
    Box(Modifier.fillMaxSize().background(ScreenBackground).navigationBarsPadding()) {
        Column(Modifier.fillMaxSize()) {
            Header(state.className.ifBlank { fallbackTitle }, state.isTeacher, actions)
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 20.dp, top = 20.dp, end = 20.dp, bottom = 48.dp)
            ) {
                if (moveCard != null) MoveCard(moveCard, actions.onMoveRequests)
                Heading(R.string.peserta_ui_guru_judul)
                TeacherCard(state.teacherAvatarUrl, teacherHeadline, teacherRole, avatarLoader)
                Row(Modifier.fillMaxWidth().padding(top = 24.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(R.string.peserta_ui_siswa_judul),
                        modifier = Modifier.weight(1f),
                        color = HeadingColor,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = stringResource(R.string.peserta_ui_siswa_jumlah, state.students.size),
                        color = SubColor,
                        fontSize = 13.sp
                    )
                }
                if (state.isTeacher && state.students.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.peserta_nisn_petunjuk_guru),
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        color = HintColor,
                        fontSize = 12.sp
                    )
                }
                StudentList(state, avatarLoader, actions)
            }
        }
        SnackbarHost(snackbarHostState, Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
private fun Header(title: String, isTeacher: Boolean, actions: PesertaActions) {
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
        HeaderIcon(R.drawable.ic_arrow_back, stringResource(R.string.kembali), Modifier.align(Alignment.TopStart).padding(start = 16.dp, top = 16.dp), actions.onBack)
        // Tanpa tombol menu, judul meluas sampai tepi kanan seperti batas ConstraintLayout yang hilang
        Box(
            Modifier
                .padding(start = 64.dp, top = 16.dp, end = if (isTeacher) 64.dp else 8.dp)
                .height(40.dp)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (isTeacher) {
            HeaderIcon(R.drawable.ic_menu, stringResource(R.string.peserta_ui_menu), Modifier.align(Alignment.TopEnd).padding(end = 16.dp, top = 16.dp), actions.onMenu)
        }
    }
}

/** Ikon 24dp putih di area 40dp dengan riak tanpa batas, seperti `selectableItemBackgroundBorderless` di layar XML. */
@Composable
private fun HeaderIcon(icon: Int, description: String, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .size(40.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = false),
                role = Role.Button,
                onClick = onClick
            )
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(icon),
            contentDescription = null,
            modifier = Modifier.size(24.dp),
            colorFilter = ColorFilter.tint(Color.White)
        )
    }
}

@Composable
private fun Heading(@StringRes text: Int) {
    Text(stringResource(text), color = HeadingColor, fontSize = 18.sp, fontWeight = FontWeight.Bold)
}

@Composable
private fun MoveCard(card: PesertaMoveCard, onClick: () -> Unit) {
    val purple = colorResource(R.color.kibooz_primary_purple)
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier
            .padding(bottom = 16.dp)
            .fillMaxWidth()
            .background(Color(0xFFF5F3FF), shape)
            .border(1.dp, purple, shape)
            .clip(shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(card.title, color = purple, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Text(card.subtitle, color = colorResource(R.color.kibooz_text_secondary), fontSize = 12.sp)
        }
        Text(
            text = stringResource(R.string.peserta_ui_buka),
            modifier = Modifier.padding(start = 8.dp),
            color = purple,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun TeacherCard(avatarUrl: String?, headline: String, role: String, loader: AvatarLoader) {
    Row(
        Modifier
            .padding(top = 10.dp)
            .fillMaxWidth()
            .outlinedCard(16.dp, 1.dp, Color.White, CardOutline)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(48.dp)) {
            AvatarImage(
                url = avatarUrl,
                placeholder = R.drawable.img_avatar_guru,
                loader = loader,
                modifier = Modifier.fillMaxSize(),
                contentDescription = stringResource(R.string.peserta_ui_guru_avatar)
            )
            Box(Modifier.fillMaxSize().border(1.dp, Color(0xFFD1C4E9), CircleShape))
        }
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Text(headline, color = HeadingColor, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text(role, color = SubColor, fontSize = 12.sp)
        }
        Text(
            text = stringResource(R.string.peserta_ui_guru_tag),
            modifier = Modifier
                .background(colorResource(R.color.kibooz_lavender), TagShape)
                .padding(horizontal = 10.dp, vertical = 4.dp),
            color = colorResource(R.color.kibooz_primary_purple),
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun StudentList(state: PesertaUiState, loader: AvatarLoader, actions: PesertaActions) {
    // Garis pemisah setebal `density.toInt()` piksel layar, seperti `(1 * density).toInt()` di layar XML
    val dividerHeight = with(LocalDensity.current) { density.toInt().toDp() }
    Column(
        Modifier
            .padding(top = 10.dp, bottom = 8.dp)
            .fillMaxWidth()
            .outlinedCard(20.dp, 2.dp, Color.White, CardOutline)
            .padding(vertical = 8.dp)
    ) {
        if (state.students.isEmpty() && !state.isLoading) {
            Text(
                text = stringResource(R.string.peserta_ui_siswa_kosong),
                modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                color = colorResource(R.color.kibooz_text_muted),
                fontSize = 14.sp,
                textAlign = TextAlign.Center
            )
        }
        state.students.forEachIndexed { index, student ->
            StudentRow(student, state, loader, actions)
            if (index < state.students.lastIndex) {
                Box(Modifier.padding(horizontal = 16.dp).fillMaxWidth().height(dividerHeight).background(DividerColor))
            }
        }
    }
}

@Composable
private fun StudentRow(student: ClassStudent, state: PesertaUiState, loader: AvatarLoader, actions: PesertaActions) {
    val isTeacher = state.isTeacher
    val mood = moodBadge(student.todayMood)
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 66.dp)
            .then(if (isTeacher) Modifier.clickable(role = Role.Button) { actions.onStudent(student) } else Modifier)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AvatarImage(
            url = student.avatarUrl,
            placeholder = R.drawable.img_avatar_siswa,
            loader = loader,
            modifier = Modifier.size(40.dp)
        )
        Column(Modifier.weight(1f).padding(start = 14.dp, end = 8.dp)) {
            Text(student.fullName, color = NameColor, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text(studentSubtitle(student, isTeacher), color = SubColor, fontSize = 11.5.sp)
            if (isTeacher) NisnPill(student, state.busyStudentId == student.id) { actions.onNisn(student) }
        }
        Text(stringResource(mood.label), color = mood.color, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        if (isTeacher) {
            Box(
                Modifier
                    .padding(start = 4.dp)
                    .size(36.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = ripple(bounded = false),
                        role = Role.Button
                    ) { actions.onStudent(student) },
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_more_vert),
                    contentDescription = stringResource(R.string.peserta_opsi_cd, student.fullName),
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

@Composable
private fun studentSubtitle(student: ClassStudent, isTeacher: Boolean): String = when (studentSubtitleKind(student, isTeacher)) {
    SubtitleKind.NISN_EMPTY ->
        stringResource(R.string.peserta_ui_sub_nisn_kosong, stringResource(R.string.peserta_nisn_kosong_label), student.currentPoints)
    SubtitleKind.NISN -> stringResource(R.string.peserta_ui_sub_nisn, student.nisn, student.currentPoints)
    SubtitleKind.RANK -> stringResource(R.string.peserta_ui_sub_peringkat, student.classRank, student.currentPoints)
}

@Composable
private fun NisnPill(student: ClassStudent, busy: Boolean, onClick: () -> Unit) {
    val badge = nisnBadge(student, busy)
    val label = stringResource(badge.label)
    // Garis tepi setebal satu piksel layar dibulatkan ke bawah, seperti `(1 * density).toInt()` di layar XML
    val stroke = with(LocalDensity.current) { density.toInt().coerceAtLeast(1).toDp() }
    Text(
        text = if (badge.wrapper != null) stringResource(badge.wrapper, label) else label,
        modifier = Modifier
            .padding(top = 5.dp)
            .background(badge.fill, PillShape)
            .border(stroke, badge.stroke, PillShape)
            .clip(PillShape)
            // Lencana di layar XML hanya gambar berlatar, jadi ketukannya tanpa riak
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 10.dp, vertical = 3.dp),
        color = badge.text,
        fontSize = 11.sp,
        fontWeight = if (badge.bold) FontWeight.SemiBold else FontWeight.Normal
    )
}

private fun previewStudent(id: String, name: String, nisn: String, verified: Boolean, mood: Emotion?) =
    ClassStudent(id, name, nisn, null, 120, 40, 2, mood, nisnVerified = verified)

@Preview(showBackground = true, heightDp = 900)
@Composable
private fun PesertaKelasPreview() {
    KiboozTheme {
        PesertaKelasScreen(
            state = PesertaUiState(
                className = "Kelas Matahari",
                isTeacher = true,
                students = listOf(
                    previewStudent("1", "Rani Putri", "0012345678", true, Emotion.SENANG),
                    previewStudent("2", "Budi Santoso", "", false, null)
                )
            ),
            fallbackTitle = "Daftar Peserta",
            teacherHeadline = "Bu Sari",
            teacherRole = "Guru Pengajar",
            moveCard = PesertaMoveCard("Permintaan Pindah", "Belum ada pengajuan pindah masuk yang menunggu"),
            avatarLoader = AvatarLoader(OkHttpClient()),
            snackbarHostState = SnackbarHostState(),
            actions = PesertaActions({}, {}, {}, {}, {})
        )
    }
}
