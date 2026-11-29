package com.nthb.kibooz.ui.guru

import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import com.nthb.kibooz.R
import com.nthb.kibooz.appContainer
import com.nthb.kibooz.data.remote.ApiResult
import com.nthb.kibooz.data.remote.ForumThreadItem
import com.nthb.kibooz.data.repository.ClassRepository
import com.nthb.kibooz.data.session.Role
import com.nthb.kibooz.data.session.SessionUser
import com.nthb.kibooz.ui.theme.KiboozTheme
import com.nthb.kibooz.util.ClassTeachers
import com.nthb.kibooz.util.ForumSubject
import com.nthb.kibooz.util.ForumSubjects
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class ForumDiskusiActivity : AppCompatActivity() {

    private var activeClassId: String? = null
    private var activeClassName: String? = null
    private var activeSubject: ForumSubject = ForumSubject.SENI
    private var cachedCurrentUser: SessionUser? = null
    private var threadsLoadJob: Job? = null

    private var ui by mutableStateOf(ForumState(className = null, subject = ForumSubject.SENI))

    // Dibuat sekali, supaya layar tidak menggambar ulang isinya hanya karena objek aksi baru
    private val actions by lazy {
        ForumActions(onBack = ::finish, onSubject = ::selectSubject, onSend = ::sendMessage)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val rawRombelName = intent.getStringExtra(EXTRA_ROMBEL_NAME)?.takeIf { it.isNotBlank() }
        val rawNamaKelas = intent.getStringExtra(EXTRA_NAMA_KELAS)?.takeIf { it.isNotBlank() }
        activeClassName = rawRombelName ?: rawNamaKelas?.takeIf { ForumSubjects.fromName(it) == null }
        activeClassId = intent.getStringExtra(EXTRA_CLASS_ID)
        activeSubject = ForumSubjects.initialSubject(
            mapelCode = intent.getStringExtra(ForumSubjects.EXTRA_MAPEL_CODE),
            subjectName = intent.getStringExtra(ForumSubjects.EXTRA_MAPEL_NAME) ?: rawNamaKelas
        )
        ui = ForumState(className = activeClassName, subject = activeSubject)

        setContent {
            KiboozTheme {
                ForumDiskusiScreen(ui, actions)
            }
        }

        resolveClassAndLoadThreads()
    }

    private fun selectSubject(subject: ForumSubject) {
        activeSubject = subject
        ui = ui.copy(subject = subject)
        showForumPlaceholder(LOADING_FORUM_TEXT)
        loadFilteredThreads()
    }

    private fun resolveClassAndLoadThreads() {
        lifecycleScope.launch {
            val session = appContainer.sessionStore.readSession()
            cachedCurrentUser = session?.user
            val isWali = cachedCurrentUser?.role == Role.WALI
            ensureActiveClassMetadata(session == null, isWali)
            ui = ui.copy(className = activeClassName)

            val classId = activeClassId ?: return@launch
            // Angka di subjudul tidak boleh menahan daftar diskusi, jadi dimuat terpisah
            launch { loadForumCounts(classId, isWali) }
            loadFilteredThreads()
        }
    }

    private fun loadFilteredThreads() {
        val classId = activeClassId ?: return
        val requestedSubject = activeSubject
        threadsLoadJob?.cancel()
        threadsLoadJob = lifecycleScope.launch {
            val result = appContainer.forumRepository.threads(
                classId = classId,
                subjectCode = requestedSubject.code
            )
            if (requestedSubject != activeSubject) return@launch
            if (result is ApiResult.Success) {
                renderThreads(result.data.threads, cachedCurrentUser, requestedSubject)
            } else {
                showForumPlaceholder(FAILED_FORUM_TEXT)
                Toast.makeText(this@ForumDiskusiActivity, "Gagal memuat forum diskusi", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun showForumPlaceholder(message: String) {
        ui = ui.copy(placeholder = message, messages = emptyList())
    }

    private suspend fun loadForumCounts(classId: String, isWali: Boolean) {
        val students = fetchStudentCount(classId, isWali)
        val teachers = fetchTeacherCount(classId, isWali)
        // Hanya subjudul yang diperbarui, karena teks kosong dan pesan gagal memakai tampilan yang sama dengan daftar
        ui = ui.copy(studentCount = students, teacherCount = teachers)
    }

    private suspend fun ensureActiveClassMetadata(hasNoSession: Boolean, isWali: Boolean) {
        if (!activeClassId.isNullOrBlank() && !activeClassName.isNullOrBlank()) return
        val classRepo = appContainer.classRepository
        if (hasNoSession || isWali) {
            resolveFromChildren(classRepo)
        }
        val shouldCheckTeacherClasses = (hasNoSession && activeClassId.isNullOrBlank()) ||
            (!isWali && (activeClassId.isNullOrBlank() || activeClassName.isNullOrBlank()))
        if (shouldCheckTeacherClasses) {
            resolveFromTeacherClasses(classRepo)
        }
    }

    private suspend fun resolveFromChildren(classRepo: ClassRepository) {
        val children = (classRepo.children() as? ApiResult.Success)?.data ?: return
        val requestedId = activeClassId?.takeIf { it.isNotBlank() }
        val matched = if (requestedId != null) {
            children.firstOrNull { it.classId == requestedId }
        } else {
            children.firstOrNull()
        } ?: return
        if (requestedId == null) activeClassId = matched.classId
        matched.className.takeIf { it.isNotBlank() }?.let { activeClassName = it }
    }

    private suspend fun resolveFromTeacherClasses(classRepo: ClassRepository) {
        val classes = (classRepo.teacherClasses() as? ApiResult.Success)?.data ?: return
        val requestedId = activeClassId?.takeIf { it.isNotBlank() }
        val matched = if (requestedId != null) {
            classes.firstOrNull { it.id == requestedId }
        } else {
            classes.firstOrNull()
        } ?: return
        if (requestedId == null) activeClassId = matched.id
        matched.name.takeIf { it.isNotBlank() }?.let { activeClassName = it }
    }

    private suspend fun fetchStudentCount(classId: String, isWali: Boolean): Int {
        if (!isWali) {
            val studentsRes = appContainer.classRepository.allStudents(classId)
            return if (studentsRes is ApiResult.Success) studentsRes.data.size else 1
        }
        val lbRes = appContainer.leaderboardRepository.leaderboard(classId)
        return if (lbRes is ApiResult.Success) {
            maxOf(1, lbRes.data.podium.size + lbRes.data.rankings.size)
        } else {
            1
        }
    }

    private suspend fun fetchTeacherCount(classId: String, isWali: Boolean): Int {
        if (isWali) {
            val contactsRes = appContainer.chatRepository.recentContacts()
            return if (contactsRes is ApiResult.Success) {
                maxOf(1, ClassTeachers.fromChatContacts(contactsRes.data, classId).size)
            } else {
                1
            }
        }
        val teachersRes = appContainer.classManagementRepository.classTeachers(classId)
        return if (teachersRes is ApiResult.Success) {
            maxOf(1, ClassTeachers.fromClassTeachers(teachersRes.data).size)
        } else {
            1
        }
    }

    private fun renderThreads(
        threads: List<ForumThreadItem>,
        currentUser: SessionUser?,
        requestedSubject: ForumSubject
    ) {
        val messages = forumMessages(threads, requestedSubject, currentUser)
        if (messages.isEmpty()) {
            showForumPlaceholder(ForumSubjects.emptyMessage(requestedSubject))
        } else {
            ui = ui.copy(placeholder = null, messages = messages)
        }
    }

    private fun sendMessage(text: String) {
        if (text.isNotEmpty()) {
            postMessage(text)
        } else {
            Toast.makeText(this, "Tulis pesan terlebih dahulu", Toast.LENGTH_SHORT).show()
        }
    }

    private fun postMessage(content: String) {
        val forumRepo = appContainer.forumRepository
        val classId = activeClassId
        val targetSubject = activeSubject

        lifecycleScope.launch {
            val session = appContainer.sessionStore.readSession()
            val userRole = if (session?.user?.role == Role.GURU) ROLE_LABEL_GURU else ROLE_LABEL_WALI
            val currentTime = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())

            if (targetSubject == activeSubject) {
                val bubble = ForumMessage("$SELF_LABEL ($userRole)", content, currentTime, self = true)
                ui = ui.copy(placeholder = null, messages = ui.messages + bubble)
            }

            if (!classId.isNullOrBlank()) {
                val result = forumRepo.createThread(
                    classId = classId,
                    title = ForumSubjects.threadTitle(targetSubject),
                    body = content,
                    subjectCode = targetSubject.code
                )
                handleCreateThreadResult(result)
            }
        }
    }

    private fun handleCreateThreadResult(result: ApiResult<ForumThreadItem>) {
        when (result) {
            is ApiResult.Success -> {
                if (result.data.subjectCode.isNullOrBlank()) {
                    Toast.makeText(this, SERVER_LEGACY_NOTICE, Toast.LENGTH_LONG).show()
                } else {
                    loadFilteredThreads()
                }
            }
            is ApiResult.Failure -> Toast.makeText(this, result.message, Toast.LENGTH_SHORT).show()
            is ApiResult.NetworkError -> Toast.makeText(this, R.string.error_network, Toast.LENGTH_SHORT).show()
        }
    }

    private companion object {
        const val EXTRA_ROMBEL_NAME = "ROMBEL_NAME"
        const val EXTRA_NAMA_KELAS = "NAMA_KELAS"
        const val EXTRA_CLASS_ID = "CLASS_ID"
        const val LOADING_FORUM_TEXT = "Memuat diskusi..."
        const val FAILED_FORUM_TEXT = "Gagal memuat diskusi. Ketuk tab mapel di atas untuk mencoba lagi."
        const val SERVER_LEGACY_NOTICE = "Pesan terkirim, tetapi forum per mapel belum tersedia sehingga pesan akan hilang dari tab mapel saat dimuat ulang."
    }
}
