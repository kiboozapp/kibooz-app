package com.nthb.kibooz.ui.guru

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.nthb.kibooz.R
import com.nthb.kibooz.data.remote.ForumThreadItem
import com.nthb.kibooz.data.session.SessionUser
import com.nthb.kibooz.ui.theme.KiboozTheme
import com.nthb.kibooz.util.ForumSubject
import com.nthb.kibooz.util.ForumSubjects
import com.nthb.kibooz.util.TimeFormat
import java.util.TimeZone

private const val ROLE_GURU = "GURU"
internal const val ROLE_LABEL_GURU = "Guru"
internal const val ROLE_LABEL_WALI = "Wali Murid"
internal const val DEFAULT_TIME_LABEL = "09:00"
internal const val SELF_LABEL = "Anda"

// Tinggi yang cukup besar agar daftar berhenti di ujung bawah isi, juga untuk gelembung yang lebih tinggi dari layar
private const val SCROLL_TO_END_OFFSET = 100_000

private val ChipShape = RoundedCornerShape(14.dp)
private val InputShape = RoundedCornerShape(16.dp)
private val SelfBubbleShape = RoundedCornerShape(28.dp)
private val SelfBubbleBrush = Brush.horizontalGradient(listOf(Color(0xFF5D40B3), Color(0xFF7A5DC2)))
private val SubtitleColor = Color(0xFFE0DBF5)

/** Satu gelembung pesan. [self] membuatnya ungu di kanan, sisanya putih di kiri. */
internal data class ForumMessage(val sender: String, val body: String, val time: String, val self: Boolean)

/**
 * Isi layar forum. [placeholder] dan [messages] tidak pernah terisi bersamaan. [className] kosong memakai judul
 * netral, dan jumlah siswa serta guru ikut ke subjudul.
 */
internal data class ForumState(
    val className: String?,
    val subject: ForumSubject,
    val studentCount: Int = 1,
    val teacherCount: Int = 1,
    val placeholder: String? = null,
    val messages: List<ForumMessage> = emptyList()
)

/** Satu gelembung dari satu thread. Penulis yang sama dengan pengguna ditandai lewat id atau nama tanpa beda huruf besar. */
internal fun forumMessage(thread: ForumThreadItem, user: SessionUser?, zone: TimeZone = TimeZone.getDefault()): ForumMessage {
    val isSelf = user != null && (
        thread.author.id == user.id || thread.author.fullName.equals(user.fullName, ignoreCase = true)
        )
    val roleLabel = if (thread.author.role.equals(ROLE_GURU, ignoreCase = true)) ROLE_LABEL_GURU else ROLE_LABEL_WALI
    return ForumMessage(
        sender = if (isSelf) "$SELF_LABEL ($roleLabel)" else "${thread.author.fullName} ($roleLabel)",
        body = thread.body,
        time = TimeFormat.localTime(thread.createdAt, zone) ?: DEFAULT_TIME_LABEL,
        self = isSelf
    )
}

/**
 * Gelembung untuk satu mapel. Server mengurutkan thread dari yang terbaru, sedangkan layar menatanya dari yang
 * terlama di atas ke yang terbaru di bawah.
 */
internal fun forumMessages(
    threads: List<ForumThreadItem>,
    subject: ForumSubject,
    user: SessionUser?,
    zone: TimeZone = TimeZone.getDefault()
): List<ForumMessage> = ForumSubjects.filterThreadsBySubject(threads, subject.code)
    .sortedBy { it.createdAt }
    .map { forumMessage(it, user, zone) }

/** Yang dilakukan layar ini. [onSend] menerima teks yang sudah dipangkas, dan teks kosong berarti belum ada yang ditulis. */
internal data class ForumActions(
    val onBack: () -> Unit,
    val onSubject: (ForumSubject) -> Unit,
    val onSend: (String) -> Unit
)

@Composable
internal fun ForumDiskusiScreen(state: ForumState, actions: ForumActions) {
    Column(Modifier.fillMaxSize().background(colorResource(R.color.kibooz_background))) {
        Header(state, actions.onBack)
        SubjectStrip(state.subject, actions.onSubject)
        MessageList(state, Modifier.weight(1f))
        InputBar(state.subject, actions.onSend)
    }
}

@Composable
private fun Header(state: ForumState, onBack: () -> Unit) {
    val gradient = Brush.horizontalGradient(
        listOf(colorResource(R.color.kibooz_topbar_start), colorResource(R.color.kibooz_topbar_end))
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(gradient)
            .statusBarsPadding()
            .height(68.dp)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Image(
            painter = painterResource(R.drawable.ic_arrow_back),
            contentDescription = stringResource(R.string.kembali),
            modifier = Modifier.size(26.dp).clickable(role = Role.Button, onClick = onBack),
        )
        Image(
            painter = painterResource(R.drawable.ic_kibooz_bear),
            contentDescription = null,
            modifier = Modifier.padding(start = 12.dp).size(40.dp)
        )
        Column(Modifier.weight(1f).padding(start = 10.dp)) {
            Text(
                text = ForumSubjects.headerTitle(state.className),
                modifier = Modifier.semantics { heading() },
                color = Color.White,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = ForumSubjects.subtitle(state.subject, state.studentCount, state.teacherCount),
                color = SubtitleColor,
                fontSize = 12.sp
            )
        }
    }
}

@Composable
private fun SubjectStrip(selected: ForumSubject, onSubject: (ForumSubject) -> Unit) {
    val scroll = rememberScrollState()
    // Posisi kiri tiap chip di dalam baris, untuk menggulir chip aktif ke dekat tepi kiri seperti layar XML
    val lefts = remember { mutableStateMapOf<ForumSubject, Float>() }
    val startPadding = with(LocalDensity.current) { 12.dp.toPx() }
    val activeLeft = lefts[selected]
    LaunchedEffect(selected, activeLeft) {
        if (activeLeft != null) scroll.animateScrollTo((activeLeft - startPadding).toInt().coerceAtLeast(0))
    }
    Row(
        modifier = Modifier
            .zIndex(1f)
            .fillMaxWidth()
            .shadow(2.dp)
            .background(Color.White)
            .padding(vertical = 10.dp)
            // Padding di dalam gulir, supaya isi yang tergulir tetap terlihat di bawah padding seperti clipToPadding=false
            .horizontalScroll(scroll)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ForumSubjects.filterSubjects.forEach { subject ->
            val active = subject == selected
            Text(
                text = subject.chipLabel,
                modifier = Modifier
                    .onGloballyPositioned { lefts[subject] = it.positionInParent().x }
                    .padding(end = 8.dp)
                    .clip(ChipShape)
                    .background(if (active) colorResource(R.color.kibooz_primary_purple) else colorResource(R.color.kibooz_lavender))
                    // Chip di layar XML tidak punya riak, jadi sentuhannya tanpa indikasi
                    .selectable(
                        selected = active,
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.Tab
                    ) { onSubject(subject) }
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                color = if (active) Color.White else colorResource(R.color.kibooz_primary_purple),
                fontSize = 13.sp,
                // Layar XML memakai teks tebal palsu di atas huruf biasa, jadi bobotnya di antara biasa dan tebal
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun MessageList(state: ForumState, modifier: Modifier) {
    val listState = rememberLazyListState()
    LaunchedEffect(state.messages) {
        if (state.messages.isNotEmpty()) listState.scrollToItem(state.messages.lastIndex, SCROLL_TO_END_OFFSET)
    }
    LazyColumn(modifier = modifier.fillMaxWidth(), state = listState, contentPadding = PaddingValues(16.dp)) {
        state.placeholder?.let { text ->
            item {
                Text(
                    text = text,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
                    color = colorResource(R.color.kibooz_text_muted),
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center
                )
            }
        }
        itemsIndexed(state.messages) { _, message -> Bubble(message) }
    }
}

@Composable
private fun Bubble(message: ForumMessage) {
    val self = message.self
    val bubble = if (self) {
        Modifier.background(SelfBubbleBrush, SelfBubbleShape)
    } else {
        Modifier
            .background(Color.White, InputShape)
            .border(1.5.dp, colorResource(R.color.kibooz_border), InputShape)
    }
    Box(
        Modifier
            .fillMaxWidth()
            .padding(top = 12.dp, start = if (self) 64.dp else 0.dp, end = if (self) 0.dp else 64.dp),
        contentAlignment = if (self) Alignment.CenterEnd else Alignment.CenterStart
    ) {
        Column(
            // Lebar gelembung mengikuti baris terpanjang, dan waktunya rata kanan di dalamnya
            Modifier.width(IntrinsicSize.Max).then(bubble).padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Text(
                text = message.sender,
                modifier = Modifier.fillMaxWidth(),
                color = if (self) colorResource(R.color.kibooz_yellow_gold) else colorResource(R.color.kibooz_primary_purple),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = message.body,
                modifier = Modifier.fillMaxWidth(),
                color = if (self) Color.White else colorResource(R.color.kibooz_text_dark),
                fontSize = 14.sp
            )
            Text(
                text = message.time,
                modifier = Modifier.fillMaxWidth(),
                color = if (self) colorResource(R.color.kibooz_lavender_surface) else colorResource(R.color.kibooz_text_muted),
                fontSize = 10.sp,
                textAlign = TextAlign.End
            )
        }
    }
}

@Composable
private fun InputBar(subject: ForumSubject, onSend: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    val hint = ForumSubjects.inputHint(subject)
    val textStyle = MaterialTheme.typography.bodyLarge.copy(color = colorResource(R.color.kibooz_text_dark), fontSize = 14.sp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(10.dp)
            .background(Color.White)
            // Bilah naik di atas keyboard, atau di atas bilah navigasi bila keyboard tertutup
            .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        BasicTextField(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier.weight(1f).height(46.dp),
            textStyle = textStyle,
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions = KeyboardOptions.Default,
            decorationBox = { inner ->
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color.White, InputShape)
                        .border(1.5.dp, colorResource(R.color.kibooz_border), InputShape)
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (text.isEmpty()) Text(hint, color = colorResource(R.color.kibooz_text_muted), style = textStyle)
                    inner()
                }
            }
        )
        Box(
            Modifier
                .size(46.dp)
                .clip(CircleShape)
                .background(SelfBubbleBrush)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = ripple(color = Color(0x33FFFFFF)),
                    role = Role.Button,
                    onClickLabel = stringResource(R.string.forum_kirim_pesan)
                ) {
                    onSend(text.trim())
                    if (text.isNotBlank()) text = ""
                },
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(R.drawable.ic_send),
                contentDescription = stringResource(R.string.forum_kirim_pesan),
                modifier = Modifier.size(26.dp)
            )
        }
    }
}

private val PreviewMessages = listOf(
    ForumMessage("Bu Sari (Guru)", "Selamat pagi, ayah dan bunda.", "07:10", self = false),
    ForumMessage("Anda (Wali Murid)", "Selamat pagi, Bu.", "07:12", self = true)
)

@Preview(showBackground = true, heightDp = 700)
@Composable
private fun ForumDiskusiPreview() {
    KiboozTheme {
        ForumDiskusiScreen(
            state = ForumState("Kelas Matahari", ForumSubject.SENI, 12, 2, messages = PreviewMessages),
            actions = ForumActions({}, {}, {})
        )
    }
}

@Preview(showBackground = true, heightDp = 700)
@Composable
private fun ForumDiskusiEmptyPreview() {
    KiboozTheme {
        ForumDiskusiScreen(
            state = ForumState(null, ForumSubject.BAHASA, placeholder = ForumSubjects.emptyMessage(ForumSubject.BAHASA)),
            actions = ForumActions({}, {}, {})
        )
    }
}
