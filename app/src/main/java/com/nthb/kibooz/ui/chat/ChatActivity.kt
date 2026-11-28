package com.nthb.kibooz.ui.chat

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.nthb.kibooz.R
import com.nthb.kibooz.appContainer
import com.nthb.kibooz.data.remote.ChatConversation
import com.nthb.kibooz.data.remote.ServiceOutage
import com.nthb.kibooz.ui.components.SNACKBAR_LONG_MILLIS
import com.nthb.kibooz.ui.components.showTimed
import com.nthb.kibooz.ui.theme.KiboozTheme
import com.nthb.kibooz.util.ClassNames
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Satu percakapan, langsung atau ruang kelas. Riwayat dimuat dari yang terbaru dan yang lebih lama dimuat saat
 * digulir ke atas. Pesan baru diambil saat [ChatTicker] memberi tick, hanya selagi layar terlihat. Tick datang dari
 * frame socket selagi tersambung, dan dari polling 5 detik selagi putus. Mengetuk pesan
 * sendiri menawarkan hapus. Satu foto atau video bisa dilampirkan lewat pemilih foto sistem, yang tidak butuh
 * izin penyimpanan. Jika percakapan tertutup, kotak tulis diganti keterangan alasannya.
 */
class ChatActivity : AppCompatActivity() {

    private var ownUserId = ""
    private var isRoom = false
    private var peerDeleted = false

    private val viewModel: ChatViewModel by viewModels {
        ChatViewModel.Factory(
            appContainer.chatRepository,
            ChatInfo(
                conversationId = intent.getStringExtra(EXTRA_CONVERSATION_ID).orEmpty(),
                isRoom = isRoom,
                peerDeleted = peerDeleted,
                canSend = intent.getBooleanExtra(EXTRA_CAN_SEND, true),
                peerLastReadMessageId = intent.getLongExtra(EXTRA_PEER_READ, 0L)
            ),
            ownUserId,
            appContainer.chatAttachmentPreparer
        )
    }

    private val pickMedia = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let { viewModel.attach(it.toString()) }
    }

    private var deleteDialog: AlertDialog? = null

    // Detik sampai percobaan otomatis berikutnya, null saat tidak ada gangguan
    private var outageSecondsLeft by mutableStateOf<Int?>(null)

    private val snackbarHostState = SnackbarHostState()
    private var snackbarJob: Job? = null

    private val actions by lazy {
        ChatActions(
            onBack = ::finish,
            onRetryLoad = viewModel::load,
            onDelete = ::confirmDelete,
            onRetrySend = viewModel::retry,
            onDiscard = viewModel::discardFailed,
            onOlder = { viewModel.loadOlder(retry = true) },
            onOpenMedia = viewModel::openMedia,
            onMediaFailed = viewModel::refreshMedia,
            onSend = viewModel::send,
            onAttach = ::openPicker,
            onRemoveAttachment = viewModel::removeAttachment,
            onDraftRestored = viewModel::draftRestored,
            onAtBottom = viewModel::setAtBottom,
            onNearTop = { viewModel.loadOlder() }
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val conversationId = intent.getStringExtra(EXTRA_CONVERSATION_ID)
        val userId = appContainer.authRepository.session.value?.user?.id
        if (conversationId.isNullOrBlank() || userId == null) {
            finish()
            return
        }
        ownUserId = userId
        isRoom = intent.getBooleanExtra(EXTRA_IS_ROOM, false)
        peerDeleted = intent.getBooleanExtra(EXTRA_PEER_DELETED, false)

        val header = ChatHeaderInfo(
            title = intent.getStringExtra(EXTRA_TITLE).orEmpty(),
            subtitle = when {
                isRoom -> R.string.chat_subjudul_ruang
                intent.getStringExtra(EXTRA_PEER_ROLE) == ROLE_GURU -> R.string.chat_peran_guru
                intent.getStringExtra(EXTRA_PEER_ROLE) == ROLE_WALI -> R.string.chat_peran_wali
                else -> R.string.chat_subjudul_kosong
            },
            isRoom = isRoom,
            avatarUrl = intent.getStringExtra(EXTRA_PEER_AVATAR).takeUnless { peerDeleted }
        )

        setContent {
            KiboozTheme {
                val state by viewModel.state.collectAsStateWithLifecycle()
                ChatScreen(
                    state = state,
                    header = header,
                    ownUserId = ownUserId,
                    peerDeleted = peerDeleted,
                    avatarLoader = appContainer.avatarLoader,
                    mediaLoader = appContainer.chatMediaLoader,
                    outageSecondsLeft = outageSecondsLeft,
                    snackbarHostState = snackbarHostState,
                    actions = actions
                )
            }
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.state.collect(::handleState) }
                launch { viewModel.state.map { it.outage }.distinctUntilChanged().collectLatest(::runOutageCountdown) }
                launch {
                    // Tick dan tanda baca hanya jalan selagi layar terlihat
                    viewModel.setVisible(true)
                    try {
                        ChatTicker(appContainer.chatSocket).run(
                            tickFor = { it.tickForConversation(conversationId, ownUserId) },
                            onTick = { viewModel.poll(reload = it == ChatTick.RELOAD) }
                        )
                    } finally {
                        viewModel.setVisible(false)
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        deleteDialog?.dismiss()
        super.onDestroy()
    }

    private fun openPicker() {
        try {
            pickMedia.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
        } catch (_: ActivityNotFoundException) {
            showSnackbar(getString(R.string.chat_error_tidak_ada_pemilih))
        }
    }

    /**
     * Hitung mundur sampai percobaan otomatis berikutnya saat server tidak terjangkau di muat awal (FE-12).
     * Berhenti sendiri saat layar tidak terlihat, dan dimulai lagi dari awal saat layar tampil kembali.
     */
    private suspend fun runOutageCountdown(outage: ServiceOutage?) {
        if (outage == null) {
            outageSecondsLeft = null
            return
        }

        for (secondsLeft in outage.waitSeconds downTo 1) {
            outageSecondsLeft = secondsLeft.toInt()
            delay(1_000)
        }
        viewModel.retryAfterOutage()
    }

    private fun handleState(state: ChatState) {
        state.notice?.let {
            showSnackbar(getString(it.res))
            viewModel.noticeShown()
        }

        state.openMedia?.let {
            startActivity(ChatMediaActivity.intent(this, it))
            viewModel.mediaOpened()
        }
    }

    /** Pesan baru menggantikan yang sedang tampil, dan hilang sendiri seperti Snackbar Material. */
    private fun showSnackbar(message: String) {
        snackbarJob?.cancel()
        snackbarJob = lifecycleScope.launch {
            snackbarHostState.showTimed(this@ChatActivity, message, SNACKBAR_LONG_MILLIS)
        }
    }

    private fun confirmDelete(messageId: Long) {
        deleteDialog?.dismiss()
        deleteDialog = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.chat_hapus_judul)
            .setMessage(R.string.chat_hapus_isi)
            .setPositiveButton(R.string.chat_hapus_ya) { _, _ -> viewModel.delete(messageId) }
            .setNegativeButton(R.string.batal, null)
            .show()
    }

    companion object {
        private const val EXTRA_CONVERSATION_ID = "CONVERSATION_ID"
        private const val EXTRA_IS_ROOM = "IS_ROOM"
        private const val EXTRA_TITLE = "TITLE"
        private const val EXTRA_PEER_ROLE = "PEER_ROLE"
        private const val EXTRA_PEER_AVATAR = "PEER_AVATAR"
        private const val EXTRA_PEER_DELETED = "PEER_DELETED"
        private const val EXTRA_CAN_SEND = "CAN_SEND"
        private const val EXTRA_PEER_READ = "PEER_READ"

        private const val ROLE_GURU = "GURU"
        private const val ROLE_WALI = "WALI"

        /** Membuka [conversation], dari daftar percakapan atau dari balasan buka percakapan. */
        fun intent(context: Context, conversation: ChatConversation): Intent {
            val deletedLabel = context.getString(R.string.chat_akun_dihapus)
            val title = if (conversation.isRoom) {
                ClassNames.chatRoomTitle(context, conversation.classRoom?.name)
            } else {
                conversation.peer?.displayName(deletedLabel).orEmpty()
            }

            return Intent(context, ChatActivity::class.java)
                .putExtra(EXTRA_CONVERSATION_ID, conversation.id)
                .putExtra(EXTRA_IS_ROOM, conversation.isRoom)
                .putExtra(EXTRA_TITLE, title)
                .putExtra(EXTRA_PEER_ROLE, conversation.peer?.role)
                .putExtra(EXTRA_PEER_AVATAR, conversation.peer?.avatarUrl)
                .putExtra(EXTRA_PEER_DELETED, conversation.peer?.deleted == true)
                .putExtra(EXTRA_CAN_SEND, conversation.canSend)
                .putExtra(EXTRA_PEER_READ, conversation.peerLastReadMessageId)
        }
    }
}
