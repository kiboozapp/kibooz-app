package com.nthb.kibooz.ui.chat

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nthb.kibooz.R
import com.nthb.kibooz.data.remote.ChatContact
import com.nthb.kibooz.data.remote.ChatConversation
import com.nthb.kibooz.data.remote.ChatMessage
import com.nthb.kibooz.data.session.Role as UserRole
import com.nthb.kibooz.ui.components.AvatarImage
import com.nthb.kibooz.ui.components.ConnectionStatusCard
import com.nthb.kibooz.ui.components.KiboozTopBar
import com.nthb.kibooz.ui.components.outlinedCard
import com.nthb.kibooz.util.AvatarLoader
import com.nthb.kibooz.util.ClassNames

/** Tinggi bilah atas layar ini, 4dp lebih tinggi dari bilah standar. */
private val TOP_BAR_HEIGHT = 68.dp

private const val MAX_BADGE = 99

/** Jarak samping isi daftar, dan jarak tepi atas daftar. */
private val LIST_SIDE = 20.dp

private val CardShape = RoundedCornerShape(20.dp)
private val SpaceRegex = Regex("\\s+")

/** Yang dilakukan layar, yaitu kembali, muat ulang, ganti tab, membuka baris dan memilih filter kelas. */
internal data class ChatListActions(
    val onBack: () -> Unit,
    val onRefresh: () -> Unit,
    val onTab: (ChatListTab) -> Unit,
    val onConversation: (ChatConversation) -> Unit,
    val onContact: (ChatContact) -> Unit,
    val onClass: (ChatClassOption) -> Unit,
    val onSelectClass: (String?) -> Unit
)

/**
 * Daftar pesan untuk Guru dan Wali. Dua tab, yaitu percakapan yang ada dan pilihan untuk memulai yang baru. Tampilannya
 * sama dengan layar XML, dan semua keputusan tetap di [ChatListViewModel].
 */
@Composable
internal fun ChatListScreen(
    state: ChatListState,
    role: UserRole?,
    ownUserId: String,
    avatarLoader: AvatarLoader,
    outageSecondsLeft: Int?,
    snackbarHostState: SnackbarHostState,
    actions: ChatListActions
) {
    val section = chatSectionView(state)
    val rows = remember(state) { buildChatListRows(state) }

    Box(Modifier.fillMaxSize().background(colorResource(R.color.kibooz_background))) {
        Column(Modifier.fillMaxSize().navigationBarsPadding()) {
            KiboozTopBar(
                title = stringResource(R.string.chat_judul),
                onBack = actions.onBack,
                height = TOP_BAR_HEIGHT
            ) {
                IconButton(onClick = actions.onRefresh) {
                    Icon(
                        painter = painterResource(R.drawable.ic_refresh),
                        contentDescription = stringResource(R.string.chat_muat_ulang_cd),
                        modifier = Modifier.size(24.dp),
                        tint = Color.White
                    )
                }
            }
            Tabs(state.tab, actions.onTab)
            TopProgress(visible = (section.loading && section.hasData) || state.opening != null)
            // Kartu baru tampil bersama hitung mundurnya, supaya tidak ada bingkai dengan teks tanpa detik
            section.outage?.takeIf { outageSecondsLeft != null }?.let { outage ->
                ConnectionStatusCard(
                    kind = outage.kind,
                    onRetry = actions.onRefresh,
                    modifier = Modifier.padding(start = LIST_SIDE, top = 8.dp, end = LIST_SIDE),
                    secondsLeft = outageSecondsLeft
                )
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when {
                    section.showLoading -> Loading()
                    section.showFailed -> Failed(section.error, actions.onRefresh)
                    section.hasData && section.empty -> Empty(state.tab, role, actions.onTab)
                    section.hasData -> RowList(rows, ownUserId, avatarLoader, actions)
                }
            }
        }
        SnackbarHost(snackbarHostState, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
    }
}

@Composable
private fun Tabs(selected: ChatListTab, onTab: (ChatListTab) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = LIST_SIDE, top = 12.dp, end = LIST_SIDE)
            .background(colorResource(R.color.kibooz_lavender), RoundedCornerShape(24.dp))
            .padding(4.dp)
            .selectableGroup()
    ) {
        Tab(R.string.chat_tab_percakapan, selected == ChatListTab.CONVERSATIONS, Modifier.weight(1f)) {
            onTab(ChatListTab.CONVERSATIONS)
        }
        Tab(R.string.chat_tab_baru, selected == ChatListTab.NEW, Modifier.weight(1f)) { onTab(ChatListTab.NEW) }
    }
}

@Composable
private fun Tab(@StringRes label: Int, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(if (selected) colorResource(R.color.kibooz_primary_purple) else Color.Transparent)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = stringResource(label),
            color = if (selected) Color.White else colorResource(R.color.chat_tab_idle_text),
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

/** Muat ulang di belakang layar selagi daftar lama tetap tampil. Ruangnya tetap ada saat tidak terlihat. */
@Composable
private fun TopProgress(visible: Boolean) {
    Box(Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 4.dp)) {
        if (visible) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth(),
                color = colorResource(R.color.kibooz_primary_purple),
                trackColor = colorResource(R.color.kibooz_lavender)
            )
        }
    }
}

@Composable
private fun Loading() {
    val description = stringResource(R.string.chat_memuat)
    Column(Modifier.fillMaxWidth().padding(top = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        CircularProgressIndicator(
            modifier = Modifier.semantics { contentDescription = description },
            color = colorResource(R.color.kibooz_primary_purple)
        )
        Text(
            text = description,
            modifier = Modifier.padding(top = 8.dp),
            color = colorResource(R.color.kibooz_text_secondary),
            fontSize = 14.sp
        )
    }
}

@Composable
private fun Failed(@StringRes message: Int?, onRetry: () -> Unit) {
    Message(
        title = stringResource(R.string.chat_gagal_judul),
        body = message?.let { stringResource(it) }.orEmpty(),
        action = stringResource(R.string.coba_lagi),
        onAction = onRetry
    )
}

@Composable
private fun Empty(tab: ChatListTab, role: UserRole?, onTab: (ChatListTab) -> Unit) {
    if (tab == ChatListTab.CONVERSATIONS) {
        Message(
            title = stringResource(R.string.chat_kosong_judul),
            body = stringResource(R.string.chat_kosong_isi),
            action = stringResource(R.string.chat_kosong_tombol),
            onAction = { onTab(ChatListTab.NEW) }
        )
    } else {
        Message(
            title = stringResource(R.string.chat_baru_kosong_judul),
            body = stringResource(
                if (role == UserRole.GURU) R.string.chat_baru_kosong_guru else R.string.chat_baru_kosong_wali
            ),
            action = null,
            onAction = {}
        )
    }
}

/** Judul, keterangan dan tombol di tengah layar, untuk keadaan gagal dan kosong. */
@Composable
private fun Message(title: String, body: String, action: String?, onAction: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(start = LIST_SIDE, top = 32.dp, end = LIST_SIDE),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = title,
            color = colorResource(R.color.kibooz_text_dark),
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = body,
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            color = colorResource(R.color.kibooz_text_secondary),
            fontSize = 14.sp,
            textAlign = TextAlign.Center
        )
        if (action != null) {
            Button(
                onClick = onAction,
                modifier = Modifier.padding(top = 12.dp).heightIn(min = 48.dp),
                shape = RoundedCornerShape(24.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colorResource(R.color.kibooz_primary_purple),
                    contentColor = Color.White
                ),
                contentPadding = PaddingValues(horizontal = 24.dp)
            ) {
                Text(action, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun RowList(rows: List<ChatListRow>, ownUserId: String, avatarLoader: AvatarLoader, actions: ChatListActions) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = LIST_SIDE, top = 4.dp, end = LIST_SIDE, bottom = 24.dp)
    ) {
        items(rows, key = { it.key }) { row ->
            when (row) {
                is SectionRow -> Section(row, actions.onSelectClass)
                is EmptyFilterRow -> EmptyFilter(row.message)
                is ConversationRow -> ConversationCard(row.conversation, ownUserId, avatarLoader, actions.onConversation)
                is ContactRow -> ContactCard(row, avatarLoader, actions.onContact)
                is ClassRow -> ClassCard(row, actions.onClass)
            }
        }
    }
}

@Composable
private fun Section(row: SectionRow, onSelectClass: (String?) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(row.title),
            modifier = Modifier.weight(1f),
            color = colorResource(R.color.kibooz_text_dark),
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold
        )
        if (row.shouldShowFilter()) ClassFilter(row, onSelectClass)
    }
}

@Composable
private fun ClassFilter(row: SectionRow, onSelect: (String?) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val allLabel = stringResource(R.string.chat_semua_kelas)
    val selectedName = row.filterClasses.firstOrNull { it.id == row.selectedClassId }
        ?.let { ClassNames.withPrefix(it.name) }
        ?: allLabel
    val description = stringResource(R.string.chat_filter_kelas_terpilih_cd, selectedName)
    val shape = RoundedCornerShape(12.dp)

    Box(Modifier.padding(start = 8.dp)) {
        Box(
            modifier = Modifier
                .heightIn(min = 48.dp)
                .clip(shape)
                .background(colorResource(R.color.kibooz_lavender_light))
                .border(1.dp, colorResource(R.color.chat_filter_border), shape)
                .clickable(role = Role.Button) { open = true }
                .semantics { contentDescription = description },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "$selectedName ▾",
                modifier = Modifier.widthIn(max = 180.dp).padding(horizontal = 12.dp).clearAndSetSemantics {},
                color = colorResource(R.color.kibooz_primary_purple),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.chat_filter_opsi_jumlah, allLabel, row.filterContacts.size)) },
                onClick = {
                    open = false
                    onSelect(null)
                }
            )
            row.filterClasses.forEach { option ->
                val count = row.filterContacts.count { contact -> contact.classes.any { it.id == option.id } }
                DropdownMenuItem(
                    text = {
                        Text(stringResource(R.string.chat_filter_opsi_jumlah, ClassNames.withPrefix(option.name), count))
                    },
                    onClick = {
                        open = false
                        onSelect(option.id)
                    }
                )
            }
        }
    }
}

@Composable
private fun EmptyFilter(@StringRes message: Int) {
    val shape = RoundedCornerShape(16.dp)
    Text(
        text = stringResource(message),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .background(colorResource(R.color.kibooz_lavender_light), shape)
            .border(1.dp, colorResource(R.color.chat_filter_border), shape)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        color = colorResource(R.color.kibooz_text_secondary),
        fontSize = 13.sp,
        textAlign = TextAlign.Center
    )
}

/** Kartu putih bersudut bulat dengan garis tepi, dasar semua baris percakapan, kontak dan ruang kelas. */
@Composable
private fun RowCard(onClick: () -> Unit, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .outlinedCard(20.dp, 2.dp, Color.White, colorResource(R.color.chat_card_border))
            .clip(CardShape)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 72.dp)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        content()
    }
}

/** Lingkaran 48dp berwarna lavender, dasar avatar orang dan ikon ruang kelas. */
@Composable
private fun AvatarCircle(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier.size(48.dp).clip(CircleShape).background(colorResource(R.color.kibooz_lavender)),
        contentAlignment = Alignment.Center
    ) { content() }
}

/** Inisial dengan foto di atasnya. Foto yang belum atau tidak ada membiarkan inisial terlihat. */
@Composable
private fun PersonAvatar(name: String, url: String?, avatarLoader: AvatarLoader) {
    AvatarCircle {
        Text(
            text = initialsOf(name),
            color = colorResource(R.color.kibooz_purple_dark),
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold
        )
        AvatarImage(url = url, placeholder = R.drawable.bg_chat_empty, loader = avatarLoader, modifier = Modifier.fillMaxSize())
    }
}

@Composable
private fun RoomAvatar() {
    AvatarCircle {
        Icon(
            painter = painterResource(R.drawable.ic_class),
            contentDescription = null,
            modifier = Modifier.padding(12.dp).fillMaxSize(),
            tint = colorResource(R.color.kibooz_purple_dark)
        )
    }
}

@Composable
private fun ConversationCard(
    conversation: ChatConversation,
    ownUserId: String,
    avatarLoader: AvatarLoader,
    onOpen: (ChatConversation) -> Unit
) {
    val context = LocalContext.current
    val peer = conversation.peer
    val name = if (conversation.isRoom) {
        ClassNames.chatRoomTitle(context, conversation.classRoom?.name)
    } else {
        peer?.displayName(stringResource(R.string.chat_akun_dihapus)).orEmpty()
    }
    val last = conversation.lastMessage
    val unread = conversation.unreadCount

    RowCard(onClick = { onOpen(conversation) }) {
        if (conversation.isRoom) {
            RoomAvatar()
        } else {
            PersonAvatar(name, peer?.avatarUrl.takeUnless { peer?.deleted == true }, avatarLoader)
        }
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = name,
                    modifier = Modifier.weight(1f),
                    color = colorResource(R.color.kibooz_text_dark),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = last?.let { listTimeLabel(it.createdAt) }.orEmpty(),
                    modifier = Modifier.padding(start = 8.dp),
                    color = colorResource(R.color.kibooz_text_secondary),
                    fontSize = 12.sp
                )
            }
            Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = last?.let { previewText(context, conversation, it, ownUserId) }.orEmpty(),
                    modifier = Modifier.weight(1f),
                    color = colorResource(R.color.kibooz_text_secondary),
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (unread > 0) UnreadBadge(unread)
            }
            if (!conversation.canSend) ClosedTag()
        }
    }
}

@Composable
private fun UnreadBadge(count: Int) {
    val description = stringResource(R.string.chat_belum_dibaca_cd, count)
    Box(
        modifier = Modifier
            .padding(start = 8.dp)
            .heightIn(min = 24.dp)
            .widthIn(min = 24.dp)
            .background(colorResource(R.color.kibooz_primary_purple), RoundedCornerShape(12.dp))
            .padding(horizontal = 7.dp)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = if (count > MAX_BADGE) "$MAX_BADGE+" else count.toString(),
            modifier = Modifier.clearAndSetSemantics {},
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun ClosedTag() {
    Text(
        text = stringResource(R.string.chat_hanya_baca),
        modifier = Modifier
            .padding(top = 6.dp)
            .background(colorResource(R.color.kibooz_lavender), RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 2.dp),
        color = colorResource(R.color.kibooz_purple_dark),
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold
    )
}

@Composable
private fun ContactCard(row: ContactRow, avatarLoader: AvatarLoader, onOpen: (ChatContact) -> Unit) {
    val contact = row.contact
    val subtitle = contact.subtitle(
        guruLabel = stringResource(R.string.chat_peran_guru),
        waliLabel = stringResource(R.string.chat_peran_wali)
    )
    StarterCard(
        title = contact.title(),
        subtitle = subtitle.takeIf { it.isNotEmpty() },
        opening = row.opening,
        onClick = { onOpen(contact) }
    ) { PersonAvatar(contact.fullName, contact.avatarUrl, avatarLoader) }
}

@Composable
private fun ClassCard(row: ClassRow, onOpen: (ChatClassOption) -> Unit) {
    val context = LocalContext.current
    StarterCard(
        title = ClassNames.chatRoomTitle(context, row.option.name),
        subtitle = stringResource(R.string.chat_ruang_isi),
        opening = row.opening,
        onClick = { onOpen(row.option) }
    ) { RoomAvatar() }
}

/** Baris kontak atau ruang kelas di tab "Mulai baru", dengan panah, atau lingkaran putar selagi dibuka. */
@Composable
private fun StarterCard(
    title: String,
    subtitle: String?,
    opening: Boolean,
    onClick: () -> Unit,
    avatar: @Composable () -> Unit
) {
    RowCard(onClick = onClick) {
        avatar()
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(
                text = title,
                color = colorResource(R.color.kibooz_text_dark),
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    modifier = Modifier.padding(top = 2.dp),
                    color = colorResource(R.color.kibooz_text_secondary),
                    fontSize = 13.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (opening) {
            val description = stringResource(R.string.chat_membuka)
            CircularProgressIndicator(
                modifier = Modifier.padding(start = 8.dp).size(24.dp).semantics { contentDescription = description },
                color = colorResource(R.color.kibooz_primary_purple)
            )
        } else {
            Icon(
                painter = painterResource(R.drawable.ic_chevron_right),
                contentDescription = null,
                modifier = Modifier.padding(start = 8.dp).size(24.dp),
                tint = colorResource(R.color.kibooz_primary_purple)
            )
        }
    }
}

/** Teks pratinjau pesan terakhir, dengan "Anda" atau nama pengirim di depannya sesuai jenis percakapan. */
private fun previewText(context: Context, conversation: ChatConversation, message: ChatMessage, ownUserId: String): String {
    val base = when (message.previewKind()) {
        PreviewKind.TEXT -> message.body.trim().replace(SpaceRegex, " ")
        PreviewKind.DELETED -> context.getString(R.string.chat_pratinjau_dihapus)
        PreviewKind.PHOTO -> context.getString(R.string.chat_pratinjau_foto)
        PreviewKind.VIDEO -> context.getString(R.string.chat_pratinjau_video)
        PreviewKind.ATTACHMENT -> context.getString(R.string.chat_pratinjau_lampiran)
        PreviewKind.EMPTY -> ""
    }
    return when {
        message.deleted -> base
        message.senderId == ownUserId -> context.getString(R.string.chat_pratinjau_anda, base)
        conversation.isRoom -> context.getString(
            R.string.chat_pratinjau_nama,
            message.sender.displayName(context.getString(R.string.chat_akun_dihapus)),
            base
        )
        else -> base
    }
}
