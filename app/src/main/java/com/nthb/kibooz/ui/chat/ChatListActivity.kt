package com.nthb.kibooz.ui.chat

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.nthb.kibooz.R
import com.nthb.kibooz.appContainer
import com.nthb.kibooz.data.remote.ServiceOutage
import com.nthb.kibooz.data.session.Role
import com.nthb.kibooz.ui.components.SNACKBAR_LONG_MILLIS
import com.nthb.kibooz.ui.components.showTimed
import com.nthb.kibooz.ui.theme.KiboozTheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Daftar pesan untuk Guru dan Wali. Tab pertama berisi percakapan yang sudah punya pesan, yang terbaru dulu, dengan
 * jumlah belum dibaca. Tab "Mulai baru" berisi ruang kelas dan kontak untuk memulai percakapan. Daftar dimuat ulang
 * saat layar tampil lagi, saat socket memberi tahu ada yang berubah, dan lewat tombol muat ulang di atas.
 */
class ChatListActivity : AppCompatActivity() {

    private val session get() = appContainer.authRepository.session.value
    private val role: Role? get() = session?.user?.role

    private val viewModel: ChatListViewModel by viewModels {
        ChatListViewModel.Factory(appContainer.chatRepository, appContainer.classRepository, role)
    }

    // Galat muat ulang yang sudah dijelaskan, supaya pesannya tidak muncul lagi di setiap perubahan state
    private var announcedError: Int? = null

    // Detik sampai percobaan otomatis berikutnya, null saat tidak ada gangguan
    private var outageSecondsLeft by mutableStateOf<Int?>(null)

    private val snackbarHostState = SnackbarHostState()
    private var snackbarJob: Job? = null

    private val actions by lazy {
        ChatListActions(
            onBack = ::finish,
            onRefresh = viewModel::refresh,
            onTab = viewModel::selectTab,
            onConversation = viewModel::openConversation,
            onContact = viewModel::openContact,
            onClass = viewModel::openClass,
            onSelectClass = viewModel::selectContactClass
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            KiboozTheme {
                val state by viewModel.state.collectAsStateWithLifecycle()
                ChatListScreen(
                    state = state,
                    role = role,
                    ownUserId = session?.user?.id.orEmpty(),
                    avatarLoader = appContainer.avatarLoader,
                    outageSecondsLeft = outageSecondsLeft,
                    snackbarHostState = snackbarHostState,
                    actions = actions
                )
            }
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.state.collect(::handleState) }
                launch { viewModel.state.map { activeOutage(it) }.distinctUntilChanged().collectLatest(::runOutageCountdown) }
                launch {
                    // onResume sudah memuat ulang saat layar tampil, jadi tidak ada tick awal
                    ChatTicker(appContainer.chatSocket, pollMillis = CHAT_LIST_POLL_INTERVAL_MILLIS, catchUpOnStart = false).run(
                        tickFor = { it.tickForList(session?.user?.id.orEmpty()) },
                        onTick = { viewModel.refreshOnTick() }
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Kembali dari percakapan bisa membawa pesan baru dan jumlah belum dibaca yang berubah
        viewModel.refreshQuietly()
    }

    private fun activeOutage(state: ChatListState): ServiceOutage? = chatSectionView(state).outage

    /**
     * Hitung mundur sampai percobaan otomatis berikutnya saat server tidak terjangkau (FE-12). Berhenti sendiri
     * saat layar tidak terlihat, dan dimulai lagi dari awal saat layar tampil kembali.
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

    private fun handleState(state: ChatListState) {
        val section = chatSectionView(state)

        // Muat ulang yang gagal saat daftar lama masih tampil dijelaskan lewat pesan singkat, bukan layar penuh
        val error = section.error
        if (error == null) {
            announcedError = null
        } else if (section.hasData && section.outage == null && error != announcedError) {
            announcedError = error
            showSnackbar(getString(error), getString(R.string.coba_lagi)) { viewModel.refresh() }
        }

        state.notice?.let {
            showSnackbar(getString(it))
            viewModel.noticeShown()
        }

        state.opened?.let {
            viewModel.openedHandled()
            startActivity(ChatActivity.intent(this, it))
        }
    }

    /** Pesan baru menggantikan yang sedang tampil, dan hilang sendiri seperti Snackbar Material. */
    private fun showSnackbar(message: String, actionLabel: String? = null, onAction: () -> Unit = {}) {
        snackbarJob?.cancel()
        snackbarJob = lifecycleScope.launch {
            val result = snackbarHostState.showTimed(this@ChatListActivity, message, SNACKBAR_LONG_MILLIS, actionLabel)
            if (result == SnackbarResult.ActionPerformed) onAction()
        }
    }

    companion object {
        fun intent(context: Context): Intent = Intent(context, ChatListActivity::class.java)
    }
}
