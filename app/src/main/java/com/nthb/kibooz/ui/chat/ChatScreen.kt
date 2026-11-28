package com.nthb.kibooz.ui.chat

import android.widget.ImageView
import androidx.annotation.StringRes
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.nthb.kibooz.R
import com.nthb.kibooz.data.remote.CHAT_MEDIA_PHOTO
import com.nthb.kibooz.data.remote.CHAT_MEDIA_VIDEO
import com.nthb.kibooz.data.remote.ChatAttachment
import com.nthb.kibooz.data.remote.ChatMessage
import com.nthb.kibooz.ui.components.AvatarImage
import com.nthb.kibooz.ui.components.ConnectionStatusCard
import com.nthb.kibooz.ui.theme.KiboozTheme
import com.nthb.kibooz.util.AvatarLoader
import com.nthb.kibooz.util.formatWaitSeconds
import kotlinx.coroutines.flow.distinctUntilChanged

private val TOP_BAR_HEIGHT = 68.dp
private val MEDIA_WIDTH = 220.dp
private val MEDIA_HEIGHT = 165.dp

private val BubbleRadius = 18.dp
private val BubbleTail = 4.dp
private val OwnShape = RoundedCornerShape(BubbleRadius, BubbleRadius, BubbleTail, BubbleRadius)
private val OtherShape = RoundedCornerShape(BubbleRadius, BubbleRadius, BubbleRadius, BubbleTail)
private val MediaShape = RoundedCornerShape(12.dp)
private val PillShape = RoundedCornerShape(24.dp)
private val ClosedShape = RoundedCornerShape(16.dp)

private const val MAX_MESSAGE_LENGTH = 4000
private const val MAX_INPUT_LINES = 5
private const val DISABLED_ALPHA = 0.4f

/** Pesan teratas yang terlihat sampai indeks ini memicu muat pesan yang lebih lama. */
private const val LOAD_OLDER_THRESHOLD = 3

/** Judul, keterangan dan avatar kepala percakapan, yang tetap sama selama layar terbuka. */
internal data class ChatHeaderInfo(
    val title: String,
    @StringRes val subtitle: Int,
    val isRoom: Boolean,
    val avatarUrl: String?
)

/** Yang dilakukan layar. Semua keputusan tetap di [ChatViewModel]. */
internal data class ChatActions(
    val onBack: () -> Unit,
    val onRetryLoad: () -> Unit,
    val onDelete: (Long) -> Unit,
    val onRetrySend: () -> Unit,
    val onDiscard: () -> Unit,
    val onOlder: () -> Unit,
    val onOpenMedia: (Long) -> Unit,
    val onMediaFailed: (Long) -> Unit,
    val onSend: (String) -> Boolean,
    val onAttach: () -> Unit,
    val onRemoveAttachment: () -> Unit,
    val onDraftRestored: () -> Unit,
    val onAtBottom: (Boolean) -> Unit,
    val onNearTop: () -> Unit
)

/** Keadaan daftar yang sudah diukur, untuk mengikuti posisi gulir dan tinggi daftar. */
private data class ListSnapshot(
    val height: Int,
    val atBottom: Boolean,
    val canScrollForward: Boolean,
    val firstIndex: Int,
    val total: Int
)

/** Baris terakhir yang dikirim ke daftar, untuk memutuskan perlu tidaknya menggulir ke bawah. */
private class PreviousRows {
    var rows: List<ChatRow> = emptyList()
}

/**
 * Satu percakapan, langsung atau ruang kelas. Tampilannya sama dengan layar XML sebelumnya, dan semua keputusan
 * tetap di [ChatViewModel]. Foto di gelembung dimuat [ChatMediaLoader], yaitu pemuat yang sama dengan layar XML.
 */
@Composable
internal fun ChatScreen(
    state: ChatState,
    header: ChatHeaderInfo,
    ownUserId: String,
    peerDeleted: Boolean,
    avatarLoader: AvatarLoader,
    mediaLoader: ChatMediaLoader,
    outageSecondsLeft: Int?,
    snackbarHostState: SnackbarHostState,
    actions: ChatActions
) {
    val rows = remember(state, ownUserId, header.isRoom) { buildChatRows(state, ownUserId, header.isRoom) }
    val view = chatBodyView(state)
    // Tetap di sini supaya teks ketikan bertahan saat layar diputar, seperti EditText
    var text by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(state.restoreDraft) {
        state.restoreDraft?.let { draft ->
            if (text.isEmpty()) text = draft
            actions.onDraftRestored()
        }
    }

    Column(Modifier.fillMaxSize().background(colorResource(R.color.kibooz_background))) {
        Header(header, avatarLoader, actions.onBack)
        if (state.offline) OfflineBanner()
        // Kartu baru tampil bersama hitung mundurnya, supaya tidak ada bingkai dengan teks tanpa detik
        state.outage?.takeIf { outageSecondsLeft != null }?.let { outage ->
            ConnectionStatusCard(
                kind = outage.kind,
                onRetry = actions.onRetryLoad,
                modifier = Modifier.padding(start = 16.dp, top = 12.dp, end = 16.dp),
                secondsLeft = outageSecondsLeft
            )
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (view.loading) Loading(R.string.chat_memuat_pesan)
            if (view.failed) {
                Message(
                    title = stringResource(R.string.chat_percakapan_gagal),
                    body = state.loadError?.let { stringResource(it) }.orEmpty(),
                    action = if (state.gone) null else stringResource(R.string.coba_lagi),
                    onAction = actions.onRetryLoad
                )
            }
            if (view.empty) {
                Message(
                    title = stringResource(R.string.chat_kosong_pesan_judul),
                    body = stringResource(
                        if (state.canSend) R.string.chat_kosong_pesan_bisa else R.string.chat_kosong_pesan_tutup
                    ),
                    action = null,
                    onAction = {}
                )
            }
            if (view.list) MessageList(rows, mediaLoader, actions)
            SnackbarHost(snackbarHostState, Modifier.align(Alignment.BottomCenter))
        }
        InputBar(
            state = state,
            text = text,
            onText = { text = it },
            closedReason = closedReasonRes(header.isRoom, peerDeleted),
            mediaLoader = mediaLoader,
            actions = actions,
            onSend = { if (actions.onSend(text)) text = "" }
        )
    }
}

@Composable
private fun Header(info: ChatHeaderInfo, avatarLoader: AvatarLoader, onBack: () -> Unit) {
    val gradient = Brush.horizontalGradient(
        listOf(colorResource(R.color.kibooz_topbar_start), colorResource(R.color.kibooz_topbar_end))
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(gradient)
            .statusBarsPadding()
            .height(TOP_BAR_HEIGHT)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
            Icon(
                painter = painterResource(R.drawable.ic_arrow_back),
                contentDescription = stringResource(R.string.kembali),
                modifier = Modifier.size(26.dp),
                tint = Color.White
            )
        }
        Box(
            modifier = Modifier
                .padding(start = 4.dp)
                .size(40.dp)
                .clip(CircleShape)
                .background(colorResource(R.color.kibooz_lavender))
                .clearAndSetSemantics {},
            contentAlignment = Alignment.Center
        ) {
            if (info.isRoom) {
                Icon(
                    painter = painterResource(R.drawable.ic_class),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize().padding(10.dp),
                    tint = colorResource(R.color.kibooz_purple_dark)
                )
            } else {
                Text(
                    text = initialsOf(info.title),
                    color = colorResource(R.color.kibooz_purple_dark),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
                AvatarImage(
                    url = info.avatarUrl,
                    placeholder = R.drawable.bg_chat_empty,
                    loader = avatarLoader,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        Column(Modifier.weight(1f).padding(start = 10.dp, end = 8.dp)) {
            Text(
                text = info.title,
                color = Color.White,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = stringResource(info.subtitle),
                color = colorResource(R.color.chat_own_meta_text),
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** Polling gagal karena tidak ada koneksi. Pesan lama tetap tampil. */
@Composable
private fun OfflineBanner() {
    Text(
        text = stringResource(R.string.chat_offline),
        modifier = Modifier
            .fillMaxWidth()
            .background(colorResource(R.color.chat_offline_background))
            .padding(horizontal = 16.dp, vertical = 8.dp),
        color = colorResource(R.color.chat_offline_text),
        fontSize = 13.sp,
        textAlign = TextAlign.Center
    )
}

@Composable
private fun MessageList(rows: List<ChatRow>, mediaLoader: ChatMediaLoader, actions: ChatActions) {
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = rows.lastIndex.coerceAtLeast(0))
    val previous = remember { PreviousRows() }
    val keys = remember(rows) { uniqueRowKeys(rows) }
    // Diputuskan dari tata letak sebelum baris baru, yaitu saat daftar masih di bawah atau pesan sendiri baru ditambah
    val scrollToEnd = remember(rows) {
        val old = previous.rows
        previous.rows = rows
        rows.isNotEmpty() && (
            old.isEmpty() ||
                Snapshot.withoutReadObservation { listState.atBottom() } ||
                (rows.last() is LocalRow && old.lastOrNull() !is LocalRow)
            )
    }

    LaunchedEffect(rows) {
        if (scrollToEnd) listState.scrollToItem(rows.lastIndex)
    }
    // Dibaca dari tata letak yang sudah diukur. Bila tinggi daftar menyusut (keyboard, lampiran, spanduk) selagi daftar
    // di ujung bawah, daftar digulir lagi ke bawah seperti stackFromEnd di layar XML. Ujung bawah di sini berarti sudah
    // tergulir habis, karena pesan terakhir yang setengah terlihat tetap harus ikut naik
    LaunchedEffect(listState) {
        var height = -1
        var atEnd = true
        var reported: Boolean? = null
        snapshotFlow {
            ListSnapshot(
                height = listState.layoutInfo.viewportSize.height,
                atBottom = listState.atBottom(),
                canScrollForward = listState.canScrollForward,
                firstIndex = listState.firstVisibleItemIndex,
                total = listState.layoutInfo.totalItemsCount
            )
        }.distinctUntilChanged().collect { snapshot ->
            if (height != -1 && snapshot.height != height && atEnd && snapshot.canScrollForward && snapshot.total > 0) {
                listState.scrollToItem(snapshot.total - 1)
            } else {
                atEnd = !snapshot.canScrollForward
                if (snapshot.atBottom != reported) {
                    reported = snapshot.atBottom
                    actions.onAtBottom(snapshot.atBottom)
                }
            }
            height = snapshot.height
            if (snapshot.firstIndex in 0..LOAD_OLDER_THRESHOLD) actions.onNearTop()
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        // Sedikit pesan menumpuk dari bawah, seperti stackFromEnd di layar XML
        verticalArrangement = Arrangement.Bottom
    ) {
        itemsIndexed(rows, key = { index, _ -> keys[index] }) { _, row -> RowItem(row, mediaLoader, actions) }
    }
}

/** Benar jika baris terakhir sudah terlihat, walau hanya sebagian. */
private fun LazyListState.atBottom(): Boolean {
    val info = layoutInfo
    val last = info.visibleItemsInfo.lastOrNull()?.index ?: return info.totalItemsCount == 0
    return last >= info.totalItemsCount - 1
}

@Composable
private fun RowItem(row: ChatRow, mediaLoader: ChatMediaLoader, actions: ChatActions) {
    when (row) {
        is OlderRow -> OlderItem(row, actions.onOlder)
        is DateRow -> DateChip(row.label)
        is MessageRow -> {
            val message = row.message
            val media: @Composable () -> Unit = {
                MessageMedia(
                    message = message,
                    loader = mediaLoader,
                    onOpen = { actions.onOpenMedia(message.id) },
                    onFailed = { actions.onMediaFailed(message.id) },
                    onLongPress = if (row.own && row.deletable) ({ actions.onDelete(message.id) }) else null
                )
            }
            if (row.own) OwnBubble(row, actions.onDelete, media) else OtherBubble(row, media)
        }
        is LocalRow -> LocalBubble(
            row = row,
            onRetry = actions.onRetrySend,
            onDiscard = actions.onDiscard,
            media = { row.local.attachment?.let { LocalMedia(it, mediaLoader) } }
        )
    }
}

/** Baris paling atas selama masih ada pesan lama. Memuat, atau ketuk untuk mencoba lagi setelah gagal. */
@Composable
private fun OlderItem(row: OlderRow, onOlder: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .then(if (row.loading) Modifier else Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onOlder))
            .padding(8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (row.loading) {
            CircularProgressIndicator(
                modifier = Modifier.padding(end = 10.dp).size(20.dp).clearAndSetSemantics {},
                color = colorResource(R.color.kibooz_primary_purple)
            )
        }
        Text(
            text = stringResource(if (row.loading) R.string.chat_riwayat_memuat else R.string.chat_riwayat_gagal),
            color = colorResource(R.color.kibooz_text_secondary),
            fontSize = 13.sp
        )
    }
}

@Composable
private fun DateChip(label: String) {
    Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
        Text(
            text = label,
            modifier = Modifier
                .background(colorResource(R.color.kibooz_lavender), RoundedCornerShape(14.dp))
                .padding(horizontal = 12.dp, vertical = 4.dp),
            color = colorResource(R.color.kibooz_purple_dark),
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

/**
 * Ketukan untuk menghapus pesan sendiri. Aksinya untuk TalkBack berupa aksi khusus, bukan klik, supaya lampiran di
 * dalam gelembung tetap bisa dibuka lewat klik miliknya sendiri.
 */
private fun deleteGesture(messageId: Long, label: String, onDelete: (Long) -> Unit): Modifier = Modifier
    .pointerInput(messageId) { detectTapGestures { onDelete(messageId) } }
    .semantics(mergeDescendants = true) {
        customActions = listOf(CustomAccessibilityAction(label) { onDelete(messageId); true })
    }

/** Pesan sendiri di kanan. Mengetuknya menawarkan hapus selagi pesannya masih bisa dihapus. */
@Composable
private fun OwnBubble(row: MessageRow, onDelete: (Long) -> Unit, media: @Composable () -> Unit) {
    val message = row.message
    val deleteAction = stringResource(R.string.chat_hapus_aksi)
    val meta = when {
        row.deleting -> stringResource(R.string.chat_menghapus)
        row.readByPeer -> stringResource(R.string.chat_meta_dibaca, row.time)
        else -> row.time
    }
    val metaColor = colorResource(R.color.chat_own_meta_text)
    Box(
        modifier = Modifier.fillMaxWidth().padding(start = 48.dp, top = 3.dp, bottom = 3.dp),
        contentAlignment = Alignment.CenterEnd
    ) {
        Column(
            modifier = Modifier
                .clip(OwnShape)
                .background(colorResource(R.color.kibooz_primary_purple))
                .then(if (row.deletable) deleteGesture(message.id, deleteAction, onDelete) else Modifier)
                .defaultMinSize(minWidth = 96.dp, minHeight = 48.dp)
                .padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            Text(
                text = stringResource(R.string.chat_anda),
                color = metaColor,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
            media()
            BodyText(message, own = true)
            Text(
                text = meta,
                modifier = Modifier.align(Alignment.End).padding(top = 2.dp),
                color = metaColor,
                fontSize = 11.sp
            )
        }
    }
}

@Composable
private fun OtherBubble(row: MessageRow, media: @Composable () -> Unit) {
    val message = row.message
    Box(Modifier.fillMaxWidth().padding(end = 48.dp, top = 3.dp, bottom = 3.dp)) {
        Column(
            modifier = Modifier
                .clip(OtherShape)
                .background(Color.White)
                .border(1.dp, colorResource(R.color.kibooz_border), OtherShape)
                .defaultMinSize(minWidth = 96.dp)
                .padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            Text(
                text = message.sender.displayName(stringResource(R.string.chat_akun_dihapus)),
                color = colorResource(R.color.kibooz_purple_dark),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            media()
            BodyText(message, own = false)
            Text(
                text = row.time,
                modifier = Modifier.align(Alignment.End).padding(top = 2.dp),
                color = colorResource(R.color.kibooz_text_secondary),
                fontSize = 11.sp
            )
        }
    }
}

/**
 * Isi pesan, keterangan pesan yang dihapus, atau keterangan lampiran yang tidak dikenal. Keterangan memakai warna
 * yang lebih pudar, dan tetap terbaca karena rasio kontrasnya di atas 4,5:1. Disembunyikan untuk foto atau video
 * tanpa teks.
 */
@Composable
private fun BodyText(message: ChatMessage, own: Boolean) {
    if (message.shownMedia() != null && message.body.isBlank()) return

    val normal = colorResource(if (own) R.color.kibooz_white else R.color.kibooz_text_primary)
    val faded = colorResource(if (own) R.color.chat_own_meta_text else R.color.kibooz_text_secondary)
    val (text, color) = when (message.previewKind()) {
        PreviewKind.TEXT -> message.body to normal
        PreviewKind.DELETED -> stringResource(R.string.chat_pesan_dihapus) to faded
        PreviewKind.ATTACHMENT -> stringResource(R.string.chat_lampiran_lain) to faded
        PreviewKind.PHOTO, PreviewKind.VIDEO, PreviewKind.EMPTY -> "" to normal
    }
    Text(text = text, color = color, fontSize = 15.sp)
}

/** Pesan sendiri yang belum diterima server. Bergaris ungu, dengan status kirim dan aksi saat gagal. */
@Composable
private fun LocalBubble(row: LocalRow, onRetry: () -> Unit, onDiscard: () -> Unit, media: @Composable () -> Unit) {
    val local = row.local
    val primary = colorResource(R.color.kibooz_primary_purple)
    Box(
        modifier = Modifier.fillMaxWidth().padding(start = 48.dp, top = 3.dp, bottom = 3.dp),
        contentAlignment = Alignment.CenterEnd
    ) {
        Column(
            modifier = Modifier
                .clip(OwnShape)
                .background(Color.White)
                .border(1.5.dp, primary, OwnShape)
                .defaultMinSize(minWidth = 96.dp)
                .padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            Text(
                text = stringResource(R.string.chat_anda),
                color = colorResource(R.color.kibooz_purple_dark),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
            media()
            if (local.pending.body.isNotEmpty()) {
                Text(text = local.pending.body, color = colorResource(R.color.kibooz_text_primary), fontSize = 15.sp)
            }
            when (val status = local.status) {
                is LocalStatus.Sending -> SendingStatus(status)
                is LocalStatus.Failed -> FailedStatus(status, onRetry, onDiscard)
            }
        }
    }
}

@Composable
private fun SendingStatus(status: LocalStatus.Sending) {
    val percent = status.uploadPercent
    // Teksnya tidak memuat persen, supaya pembaca layar tidak mengumumkannya berulang kali
    val text = when {
        status.waitSeconds > 0 ->
            stringResource(R.string.chat_mengirim_menunggu, formatWaitSeconds(status.waitSeconds))
        percent != null -> stringResource(R.string.chat_mengunggah)
        else -> stringResource(R.string.chat_mengirim)
    }
    StatusText(text, colorResource(R.color.kibooz_text_secondary), bold = false)
    if (percent != null) {
        val description = stringResource(R.string.chat_unggah_cd)
        LinearProgressIndicator(
            progress = { percent / PERCENT_BASE },
            modifier = Modifier.padding(top = 4.dp).width(MEDIA_WIDTH).semantics { contentDescription = description },
            color = colorResource(R.color.kibooz_primary_purple),
            trackColor = colorResource(R.color.kibooz_lavender),
            gapSize = 0.dp,
            drawStopIndicator = {}
        )
    }
}

private const val PERCENT_BASE = 100f

@Composable
private fun ColumnScope.FailedStatus(status: LocalStatus.Failed, onRetry: () -> Unit, onDiscard: () -> Unit) {
    StatusText(stringResource(R.string.chat_belum_terkirim), colorResource(R.color.kibooz_text_secondary), bold = false)
    StatusText(stringResource(status.error), colorResource(R.color.chat_error_text), bold = true, top = 0.dp)
    Row(
        modifier = Modifier.align(Alignment.End).padding(top = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .heightIn(min = 48.dp)
                .clickable(role = Role.Button, onClick = onDiscard)
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stringResource(R.string.chat_buang),
                color = colorResource(R.color.kibooz_purple_dark),
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Button(
            onClick = onRetry,
            modifier = Modifier.heightIn(min = 48.dp),
            shape = PillShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = colorResource(R.color.kibooz_primary_purple),
                contentColor = Color.White
            ),
            contentPadding = PaddingValues(horizontal = 18.dp)
        ) {
            Text(stringResource(R.string.chat_kirim_ulang), fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
    }
}

/** Status kirim yang dibacakan pembaca layar saat berubah, seperti `accessibilityLiveRegion=polite`. */
@Composable
private fun StatusText(text: String, color: Color, bold: Boolean, top: Dp = 4.dp) {
    Text(
        text = text,
        modifier = Modifier.padding(top = top).semantics { liveRegion = LiveRegionMode.Polite },
        color = color,
        fontSize = 12.sp,
        fontWeight = if (bold) FontWeight.Bold else null
    )
}

/**
 * Kotak foto atau video 220x165dp, dengan label di bawah dan tombol putar di tengah untuk video. Ukurannya tetap
 * supaya daftar tidak bergeser saat foto selesai dimuat.
 */
@Composable
private fun MediaFrame(modifier: Modifier, label: String?, showPlay: Boolean, content: @Composable BoxScope.() -> Unit) {
    val lavender = colorResource(R.color.kibooz_lavender)
    Box(
        modifier = Modifier
            .padding(vertical = 4.dp)
            .size(MEDIA_WIDTH, MEDIA_HEIGHT)
            .clip(MediaShape)
            .background(lavender)
            .then(modifier)
    ) {
        content()
        if (showPlay) {
            Image(
                painter = painterResource(R.drawable.ic_play),
                contentDescription = null,
                modifier = Modifier.align(Alignment.Center).size(48.dp)
            )
        }
        if (label != null) {
            Text(
                text = label,
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(lavender).padding(8.dp),
                color = colorResource(R.color.kibooz_purple_dark),
                fontSize = 12.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}

/**
 * Lampiran pesan yang sudah ada di server. Foto tampil sebagai gambar kecil, video sebagai kotak dengan tombol
 * putar. Mengetuk membuka lampirannya, dan [onLongPress] terisi untuk pesan sendiri yang bisa dihapus.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageMedia(
    message: ChatMessage,
    loader: ChatMediaLoader,
    onOpen: () -> Unit,
    onFailed: () -> Unit,
    onLongPress: (() -> Unit)?
) {
    val media = message.shownMedia() ?: return
    val video = media.kind == CHAT_MEDIA_VIDEO
    val size = fileSizeLabel(media.sizeBytes)
    val cacheKey = message.mediaCacheKey()
    var loaded by remember(cacheKey) { mutableStateOf(!video && loader.isCached(cacheKey)) }
    var failed by remember(cacheKey) { mutableStateOf(false) }
    val description = when {
        video -> stringResource(R.string.chat_media_putar_cd, size)
        failed -> stringResource(R.string.chat_media_gagal)
        else -> stringResource(R.string.chat_media_buka_foto_cd)
    }
    val label = when {
        video -> stringResource(R.string.chat_lampiran_label_video, size)
        failed -> stringResource(R.string.chat_media_gagal)
        else -> stringResource(R.string.chat_media_memuat)
    }
    MediaFrame(
        modifier = Modifier
            .combinedClickable(onClick = onOpen, onLongClick = onLongPress)
            .clearAndSetSemantics { contentDescription = description },
        label = if (video || !loaded) label else null,
        showPlay = video
    ) {
        if (!video) {
            // Alamat bertanda tangan berganti di setiap jawaban server, tetapi fotonya sama. Pemuat sudah menyimpannya
            // menurut kunci pesan, jadi ImageView yang sama dipasang ulang dan tidak berkedip
            AndroidView(
                factory = { context -> ImageView(context).apply { scaleType = ImageView.ScaleType.CENTER_CROP } },
                update = { view ->
                    if (view.tag != media.url) {
                        view.tag = media.url
                        loader.showPhoto(view, cacheKey, media.url) { ok ->
                            loaded = ok
                            failed = !ok
                            if (!ok) onFailed()
                        }
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

/** Lampiran pesan yang belum terkirim. Tidak bisa dibuka. */
@Composable
private fun LocalMedia(attachment: ChatAttachment, loader: ChatMediaLoader) {
    val photo = attachment.kind == CHAT_MEDIA_PHOTO
    val file = attachment.tempFile
    val label = stringResource(
        if (photo) R.string.chat_lampiran_label_foto else R.string.chat_lampiran_label_video,
        fileSizeLabel(attachment.sizeBytes)
    )
    MediaFrame(
        modifier = Modifier.clearAndSetSemantics { contentDescription = label },
        label = if (photo) null else label,
        showPlay = !photo
    ) {
        if (photo && file != null) {
            key(file.absolutePath) {
                AndroidView(
                    factory = { context ->
                        ImageView(context).apply {
                            scaleType = ImageView.ScaleType.CENTER_CROP
                            post { loader.showFile(this, file) }
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

/** Kotak tulis di atas bilah bawah, atau keterangan bahwa percakapan ditutup. */
@Composable
private fun InputBar(
    state: ChatState,
    text: String,
    onText: (String) -> Unit,
    @StringRes closedReason: Int,
    mediaLoader: ChatMediaLoader,
    actions: ChatActions,
    onSend: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(10.dp)
            .background(colorResource(R.color.kibooz_white))
            // Seperti InsetsUtil di layar XML, bilah naik di atas keyboard atau bilah navigasi yang lebih tinggi
            .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        if (state.canSend) {
            Composer(state, text, onText, mediaLoader, actions, onSend)
        } else {
            ClosedNote(closedReason)
        }
    }
}

@Composable
private fun Composer(
    state: ChatState,
    text: String,
    onText: (String) -> Unit,
    mediaLoader: ChatMediaLoader,
    actions: ChatActions,
    onSend: () -> Unit
) {
    val sendEnabled = state.canCompose && !state.preparing && (text.isNotBlank() || state.attachment != null)
    Column {
        if (state.preparing || state.attachment != null) {
            AttachmentStrip(state, mediaLoader, actions.onRemoveAttachment)
        }
        Row(verticalAlignment = Alignment.Bottom) {
            if (!state.attachmentsOff) {
                IconButton(
                    onClick = actions.onAttach,
                    modifier = Modifier.padding(end = 4.dp).size(48.dp).alpha(if (state.canAttach) 1f else DISABLED_ALPHA),
                    enabled = state.canAttach
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_attach),
                        contentDescription = stringResource(R.string.chat_lampirkan_cd),
                        modifier = Modifier.size(24.dp),
                        tint = Color.Unspecified
                    )
                }
            }
            MessageField(text, onText, Modifier.weight(1f).padding(end = 10.dp))
            SendButton(sendEnabled, onSend)
        }
    }
}

/** Lampiran yang dipilih dan belum dikirim, dengan gambar kecil, ukuran berkas dan tombol buang. */
@Composable
private fun AttachmentStrip(state: ChatState, loader: ChatMediaLoader, onRemove: () -> Unit) {
    val attachment = state.attachment
    val label = when {
        state.preparing -> stringResource(R.string.chat_lampiran_menyiapkan)
        attachment != null -> stringResource(
            if (attachment.kind == CHAT_MEDIA_PHOTO) R.string.chat_lampiran_label_foto else R.string.chat_lampiran_label_video,
            fileSizeLabel(attachment.sizeBytes)
        )
        else -> ""
    }
    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(56.dp).background(colorResource(R.color.kibooz_lavender), MediaShape).clearAndSetSemantics {}) {
            AttachmentThumbnail(attachment, loader)
            if (state.preparing) {
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center).size(28.dp),
                    color = colorResource(R.color.kibooz_primary_purple)
                )
            }
        }
        Text(
            text = label,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
            color = colorResource(R.color.kibooz_text_primary),
            fontSize = 14.sp
        )
        Box(
            modifier = Modifier
                .height(48.dp)
                .clickable(role = Role.Button, onClick = onRemove)
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stringResource(R.string.chat_buang),
                color = colorResource(R.color.kibooz_purple_dark),
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun BoxScope.AttachmentThumbnail(attachment: ChatAttachment?, loader: ChatMediaLoader) {
    val file = attachment?.tempFile
    if (attachment?.kind == CHAT_MEDIA_PHOTO && file != null) {
        key(file.absolutePath) {
            AndroidView(
                factory = { context ->
                    ImageView(context).apply {
                        scaleType = ImageView.ScaleType.CENTER_CROP
                        post { loader.showFile(this, file) }
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        }
    } else if (attachment?.kind == CHAT_MEDIA_VIDEO) {
        Image(painter = painterResource(R.drawable.ic_play), contentDescription = null, modifier = Modifier.align(Alignment.Center))
    }
}

@Composable
private fun MessageField(text: String, onText: (String) -> Unit, modifier: Modifier) {
    val hint = stringResource(R.string.chat_tulis_hint)
    BasicTextField(
        value = text,
        onValueChange = { onText(limitedMessage(text, it, MAX_MESSAGE_LENGTH)) },
        modifier = modifier,
        textStyle = MaterialTheme.typography.bodyLarge.copy(
            fontSize = 15.sp,
            color = colorResource(R.color.kibooz_text_dark)
        ),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        maxLines = MAX_INPUT_LINES,
        cursorBrush = SolidColor(colorResource(R.color.kibooz_primary_purple)),
        decorationBox = { inner ->
            Box(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .background(Color.White, PillShape)
                    .border(1.5.dp, colorResource(R.color.chat_input_stroke), PillShape)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                contentAlignment = Alignment.TopStart
            ) {
                // Tetap disusun saat terisi, karena teks ini juga nama kolom bagi pembaca layar
                Text(
                    text = hint,
                    color = if (text.isEmpty()) colorResource(R.color.kibooz_text_secondary) else Color.Transparent,
                    fontSize = 15.sp
                )
                inner()
            }
        }
    )
}

@Composable
private fun SendButton(enabled: Boolean, onClick: () -> Unit) {
    val gradient = Brush.horizontalGradient(
        listOf(colorResource(R.color.kibooz_primary_purple), colorResource(R.color.kibooz_purple_gradient_end))
    )
    Box(
        modifier = Modifier
            .size(48.dp)
            .alpha(if (enabled) 1f else DISABLED_ALPHA)
            .clip(CircleShape)
            .background(gradient)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_send),
            contentDescription = stringResource(R.string.chat_kirim_cd),
            modifier = Modifier.size(24.dp),
            tint = Color.Unspecified
        )
    }
}

@Composable
private fun ClosedNote(@StringRes reason: Int) {
    Text(
        text = stringResource(reason),
        modifier = Modifier
            .fillMaxWidth()
            .background(colorResource(R.color.kibooz_lavender_light), ClosedShape)
            .border(1.dp, colorResource(R.color.chat_filter_border), ClosedShape)
            .padding(14.dp),
        color = colorResource(R.color.kibooz_text_primary),
        fontSize = 14.sp
    )
}

@Preview(showBackground = true)
@Composable
private fun DateChipPreview() {
    KiboozTheme { DateChip("29 November 2026") }
}

@Preview(showBackground = true)
@Composable
private fun ClosedNotePreview() {
    KiboozTheme { Box(Modifier.padding(16.dp)) { ClosedNote(R.string.chat_ditutup_kelas_arsip) } }
}

@Preview(showBackground = true)
@Composable
private fun MessageFieldPreview() {
    KiboozTheme { Box(Modifier.padding(16.dp)) { MessageField("", {}, Modifier.fillMaxWidth()) } }
}

@Preview(showBackground = true)
@Composable
private fun OlderItemPreview() {
    KiboozTheme { OlderItem(OlderRow(loading = true, error = null)) {} }
}
