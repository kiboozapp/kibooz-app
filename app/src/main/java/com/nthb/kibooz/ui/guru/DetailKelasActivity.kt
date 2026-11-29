package com.nthb.kibooz.ui.guru

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.res.ResourcesCompat
import androidx.lifecycle.lifecycleScope
import com.nthb.kibooz.R
import com.nthb.kibooz.appContainer
import com.nthb.kibooz.data.remote.ApiResult
import com.nthb.kibooz.data.remote.ModuleItem
import com.nthb.kibooz.data.session.Role
import com.nthb.kibooz.ui.theme.KiboozTheme
import com.nthb.kibooz.util.ClassCode
import com.nthb.kibooz.util.ClassTeacherSummary
import com.nthb.kibooz.util.ClassTeachers
import com.nthb.kibooz.util.ForumSubjects
import java.util.Date
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class DetailKelasActivity : AppCompatActivity() {

    private val teacherTexts by lazy { ClassTeacherTexts.of(this) }

    private var activeClassId: String? = null
    private var resolvedRombelName: String? = null
    private var isTeacherRole: Boolean = true
    private var selectedMeetingIndex: Int = 3
    private var currentKodeKelas: String = ""
    private var currentNamaKelas: String = ""
    private var loadedModules: List<ModuleItem> = emptyList()
    private var selectedModuleId: String? = null
    private var hasInitialized: Boolean = false
    private var resolvedTeachers: List<ClassTeacherSummary> = emptyList()
    private var lastStudentCount: Int = 0
    private var activeSubjectCode: String? = null
    private var teachersJob: Job? = null
    private var loadJob: Job? = null

    private var ui by mutableStateOf(
        DetailState(
            title = "",
            subject = "",
            teacherLine = "",
            preset = resolveSubjectPreset("", ""),
            isTeacher = false,
            forumTitle = "",
            forumSubtitle = "",
            pesertaSubtitle = ""
        )
    )

    // Dibuat sekali, supaya layar tidak menggambar ulang isinya hanya karena objek aksi baru
    private val actions by lazy {
        DetailActions(
            onBack = ::finish,
            onShare = ::shareClassCode,
            onPeserta = { openPesertaKelas(currentNamaKelas) },
            onPesertaTab = { openPesertaKelas(currentNamaKelas, currentKodeKelas) },
            onForum = { openForumDiskusi(currentKodeKelas) },
            onVideo = ::openVideo,
            onModulTab = { Toast.makeText(this, "Menampilkan daftar modul", Toast.LENGTH_SHORT).show() },
            onCopyCode = ::copyClassCode,
            onAddModule = { showModuleFormDialog() },
            onMeeting = ::selectMeeting,
            onModule = ::selectDynamicModule,
            onEditModule = { showModuleFormDialog(it) },
            onDeleteModule = ::confirmDeleteModule,
            onRetry = { loadClassData(currentKodeKelas, currentNamaKelas) }
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val rawKodeKelas = intent.getStringExtra("KODE_KELAS").orEmpty()
        val namaKelas = intent.getStringExtra("NAMA_KELAS") ?: "Seni & Kreativitas"
        activeSubjectCode = ForumSubjects.resolveCode(
            mapelCode = intent.getStringExtra(ForumSubjects.EXTRA_MAPEL_CODE),
            subjectName = namaKelas
        )
        activeClassId = intent.getStringExtra("CLASS_ID")
        resolvedRombelName = intent.getStringExtra(EXTRA_ROMBEL_NAME)?.takeIf { it.isNotBlank() }
            ?: intent.getStringExtra("CHILD_CLASS_NAME")?.takeIf { it.isNotBlank() }

        // Role-Gating: Wali murid hanya memantau modul dan aktivitas, Guru dapat mengelola modul dan menyalin kode
        val sessionUser = appContainer.authRepository.session.value?.user
        isTeacherRole = sessionUser?.role == Role.GURU

        val kodeKelas = if (rawKodeKelas.isNotBlank() && (ClassCode.normalize(rawKodeKelas) != null || !rawKodeKelas.contains("-"))) {
            rawKodeKelas.trim()
        } else {
            ""
        }

        val initialCount = if (intent.hasExtra("TOTAL_STUDENTS")) {
            intent.getIntExtra("TOTAL_STUDENTS", 0)
        } else {
            if (isTeacherRole) 0 else 1
        }
        currentKodeKelas = kodeKelas
        currentNamaKelas = namaKelas
        setupViews(kodeKelas, namaKelas, initialCount)

        setContent {
            KiboozTheme {
                DetailKelasScreen(ui, actions)
            }
        }

        setupDynamicMeetingSchedule(initialCount)
        loadClassData(kodeKelas, namaKelas)
        hasInitialized = true
    }

    override fun onResume() {
        super.onResume()
        if (hasInitialized && activeClassId != null) {
            loadClassData(currentKodeKelas, currentNamaKelas)
        }
    }

    private fun loadClassData(kodeKelas: String, namaKelas: String) {
        // Muat ulang dari onResume atau tombol coba lagi tidak boleh berjalan bersamaan dengan muatan sebelumnya
        loadJob?.cancel()
        loadJob = lifecycleScope.launch {
            var count = if (intent.hasExtra("TOTAL_STUDENTS")) {
                intent.getIntExtra("TOTAL_STUDENTS", 0)
            } else {
                if (isTeacherRole) 0 else 1
            }
            if (isTeacherRole) {
                count = applyTeacherClass(kodeKelas, namaKelas, count) ?: run {
                    ui = ui.copy(loadError = true)
                    return@launch
                }
            } else {
                applyWaliClass()
            }

            if (ui.loadError) ui = ui.copy(loadError = false)
            resolvedRombelName?.let { className ->
                ui = ui.copy(title = className, forumTitle = ForumSubjects.bannerTitle(className, activeSubjectCode))
            }

            val classId = activeClassId
            if (!classId.isNullOrBlank()) {
                loadClassTeachers(classId)
                count = loadStudentCount(classId, count)
                loadForumBanner(classId)
            } else {
                updateForumBanner(0)
            }
            setupDynamicMeetingSchedule(count)
            updatePesertaBanner(count)
        }
    }

    /**
     * Mengisi id, nama dan kode kelas dari daftar kelas guru, lalu mengembalikan jumlah siswanya. Gagal memuat daftar
     * tidak menghentikan layar selama id kelas sudah ada dan layar belum menampilkan galat. Null berarti kelas tidak
     * bisa ditentukan. Tidak ada kelas
     * pertama sebagai cadangan, karena itu menampilkan kode dan jumlah siswa kelas lain.
     */
    private suspend fun applyTeacherClass(kodeKelas: String, namaKelas: String, currentCount: Int): Int? {
        val teacherClasses = appContainer.classRepository.teacherClasses()
        if (teacherClasses !is ApiResult.Success) {
            // Setelah galat kelas tidak ditemukan, gagal memuat ulang tidak boleh menampilkan isi layar tanpa pencocokan
            return if (activeClassId.isNullOrBlank() || ui.loadError) null else currentCount
        }
        val match = matchTeacherClass(teacherClasses.data, activeClassId, kodeKelas, namaKelas) ?: return null
        if (activeClassId.isNullOrBlank()) activeClassId = match.id
        if (resolvedRombelName.isNullOrBlank()) resolvedRombelName = match.name
        showClassCode(ClassCode.fromServer(match.joinCode))
        return match.totalStudents
    }

    /** Mengisi id, nama dan kode kelas dari dasbor Wali. Gagal memuat membiarkan isi layar apa adanya. */
    private suspend fun applyWaliClass() {
        val dash = appContainer.waliRepository.dashboard()
        if (dash !is ApiResult.Success) return
        val st = dash.data.student
        if (activeClassId.isNullOrBlank()) activeClassId = st.classId
        if (resolvedRombelName.isNullOrBlank()) resolvedRombelName = st.className
        showClassCode(ClassCode.fromServer(st.joinCode))
    }

    /** Jumlah siswa dari server, yaitu daftar siswa untuk Guru dan papan peringkat untuk Wali. Gagal mengembalikan [fallback]. */
    private suspend fun loadStudentCount(classId: String, fallback: Int): Int {
        if (isTeacherRole) {
            val roster = appContainer.classRepository.students(classId)
            return if (roster is ApiResult.Success) roster.data.total else fallback
        }
        val lb = appContainer.leaderboardRepository.leaderboard(classId)
        return if (lb is ApiResult.Success) lb.data.podium.size + lb.data.rankings.size else fallback
    }

    private suspend fun loadForumBanner(classId: String) {
        val forumRes = appContainer.forumRepository.threads(classId, subjectCode = activeSubjectCode)
        if (forumRes !is ApiResult.Success) {
            updateForumBanner(0)
            return
        }
        updateForumBanner(
            ForumSubjects.resolveFilteredBannerCount(
                threads = forumRes.data.threads,
                serverTotal = forumRes.data.total,
                subjectCode = activeSubjectCode
            )
        )
    }

    private fun updateForumBanner(threadCount: Int) {
        ui = ui.copy(forumSubtitle = ForumSubjects.bannerSubtitle(threadCount, activeSubjectCode))
    }

    private fun updatePesertaBanner(studentCount: Int) {
        lastStudentCount = studentCount
        val countText = getString(R.string.peserta_ui_siswa_jumlah, studentCount)
        ui = ui.copy(
            studentCount = studentCount,
            pesertaSubtitle = teacherTexts.bannerCount(resolvedTeachers.size, countText)
        )
    }

    private fun loadClassTeachers(classId: String) {
        // Dipanggil setiap onResume, jadi pemuatan yang masih berjalan dibatalkan agar hasil lama tidak menimpa yang baru
        teachersJob?.cancel()
        teachersJob = lifecycleScope.launch {
            val sessionUser = appContainer.authRepository.session.value?.user
            val fetched = if (isTeacherRole) {
                when (val res = appContainer.classManagementRepository.classTeachers(classId)) {
                    is ApiResult.Success -> ClassTeachers.fromClassTeachers(res.data)
                    else -> null
                }
            } else {
                when (val res = appContainer.chatRepository.recentContacts()) {
                    is ApiResult.Success -> ClassTeachers.fromChatContacts(res.data, classId)
                    else -> null
                }
            }
            val finalTeachers = when {
                fetched != null -> ClassTeachers.mergeWithSessionFallback(fetched, sessionUser)
                resolvedTeachers.isEmpty() -> ClassTeachers.mergeWithSessionFallback(emptyList(), sessionUser)
                else -> return@launch
            }
            resolvedTeachers = finalTeachers
            ui = ui.copy(teacherLine = teacherTexts.pengajarLine(finalTeachers.map { it.fullName }))
            updatePesertaBanner(lastStudentCount)
        }
    }

    private fun setupDynamicMeetingSchedule(studentCount: Int) {
        ui = ui.copy(
            meetingLines = meetingLines(
                now = Date(),
                done = { getString(R.string.detail_ui_baris_selesai, it) },
                active = { getString(R.string.detail_ui_baris_aktif, it) },
                upcoming = { getString(R.string.detail_ui_baris_mendatang, it) }
            ),
            selectedMeeting = selectedMeetingIndex
        )
        loadClassModules()
    }

    private fun selectMeeting(index: Int) {
        selectedMeetingIndex = index
        ui = ui.copy(selectedMeeting = index)
        Toast.makeText(
            this,
            "Pertemuan $index Aktif: ${ui.preset.moduleTitles[index - 1]} (${ui.meetingLines[index - 1]})",
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun selectDynamicModule(module: ModuleItem) {
        selectedModuleId = module.id
        renderDynamicModules(loadedModules)
        Toast.makeText(this, "Pertemuan ${module.meetingNumber}: ${module.title}", Toast.LENGTH_SHORT).show()
    }

    /** Baris kode dan tombol bagikan hanya tampil jika server memberi kode. */
    private fun showClassCode(code: String) {
        currentKodeKelas = code
        ui = ui.copy(code = code)
    }

    private fun setupViews(kodeKelas: String, namaKelas: String, initialCount: Int) {
        val rombelName = resolvedRombelName
        val sessionUser = appContainer.authRepository.session.value?.user
        resolvedTeachers = ClassTeachers.mergeWithSessionFallback(resolvedTeachers, sessionUser)
        lastStudentCount = initialCount
        ui = DetailState(
            title = rombelName ?: "Detail $namaKelas",
            subject = namaKelas,
            teacherLine = teacherTexts.pengajarLine(resolvedTeachers.map { it.fullName }),
            preset = resolveSubjectPreset(kodeKelas, namaKelas),
            isTeacher = isTeacherRole,
            code = kodeKelas,
            forumTitle = rombelName?.let { "Ruang Diskusi $it" } ?: "Ruang Diskusi Kelas Aktif",
            forumSubtitle = getString(R.string.detail_ui_forum_memuat),
            pesertaSubtitle = teacherTexts.bannerCount(
                resolvedTeachers.size,
                getString(R.string.peserta_ui_siswa_jumlah, initialCount)
            ),
            studentCount = initialCount
        )
    }

    private fun copyClassCode() {
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = ClipData.newPlainText("Kode Kelas", currentKodeKelas)
        clipboard.setPrimaryClip(clip)
        Toast.makeText(this, "Kode Kelas $currentKodeKelas berhasil disalin!", Toast.LENGTH_SHORT).show()
    }

    private fun shareClassCode() {
        val shareIntent = Intent().apply {
            action = Intent.ACTION_SEND
            putExtra(Intent.EXTRA_TEXT, "Ayo bergabung ke kelas Kibooz $currentNamaKelas dengan kode: $currentKodeKelas")
            type = "text/plain"
        }
        startActivity(Intent.createChooser(shareIntent, "Bagikan Kode Kelas"))
    }

    private fun openVideo() {
        val intent = Intent(this, VideoPembelajaranActivity::class.java).apply {
            putExtra("NAMA_KELAS", currentNamaKelas)
            putExtra("CLASS_ID", activeClassId)
            putExtra("KODE_KELAS", currentKodeKelas)
        }
        startActivity(intent)
    }

    private fun openPesertaKelas(namaKelas: String, kodeKelas: String? = null) {
        val intent = Intent(this, PesertaKelasActivity::class.java).apply {
            putExtra("NAMA_KELAS", namaKelas)
            resolvedRombelName?.takeIf { it.isNotBlank() }?.let { putExtra(EXTRA_ROMBEL_NAME, it) }
            if (resolvedTeachers.isNotEmpty()) {
                putExtra("TEACHER_NAMES", resolvedTeachers.map { it.fullName }.toTypedArray())
            }
            resolvedTeachers.firstOrNull()?.avatarUrl?.let { putExtra("TEACHER_AVATAR_URL", it) }
            putExtra("CLASS_ID", activeClassId)
            if (kodeKelas != null) putExtra("KODE_KELAS", kodeKelas)
        }
        startActivity(intent)
    }

    private fun openForumDiskusi(kodeKelas: String? = null) {
        val classTitle = resolvedRombelName?.takeIf { it.isNotBlank() }
        val intent = Intent(this, ForumDiskusiActivity::class.java).apply {
            if (classTitle != null) {
                putExtra(EXTRA_ROMBEL_NAME, classTitle)
                putExtra("NAMA_KELAS", classTitle)
            }
            activeSubjectCode?.let { putExtra(ForumSubjects.EXTRA_MAPEL_CODE, it) }
            putExtra(ForumSubjects.EXTRA_MAPEL_NAME, currentNamaKelas)
            putExtra("CLASS_ID", activeClassId)
            if (kodeKelas != null) putExtra("KODE_KELAS", kodeKelas)
        }
        startActivity(intent)
    }

    private fun loadClassModules() {
        val classId = activeClassId?.takeIf { it.isNotBlank() }
        if (classId == null) {
            showFallbackModules()
            return
        }

        lifecycleScope.launch {
            when (val res = appContainer.moduleRepository.modules(classId)) {
                is ApiResult.Success -> {
                    loadedModules = res.data.modules
                    if (loadedModules.isNotEmpty()) {
                        renderDynamicModules(loadedModules)
                    } else {
                        showFallbackModules()
                    }
                }
                is ApiResult.Failure, is ApiResult.NetworkError -> {
                    showFallbackModules()
                }
            }
        }
    }

    private fun showFallbackModules() {
        ui = ui.copy(modules = emptyList())
    }

    private fun renderDynamicModules(modules: List<ModuleItem>) {
        if (selectedModuleId == null) selectedModuleId = defaultSelectedModule(modules)
        ui = ui.copy(modules = modules, selectedModuleId = selectedModuleId)
    }

    private fun showModuleFormDialog(existing: ModuleItem? = null) {
        val classId = activeClassId?.takeIf { it.isNotBlank() }
        if (classId == null) {
            Toast.makeText(this, "Kelas aktif belum termuat", Toast.LENGTH_SHORT).show()
            return
        }

        val density = resources.displayMetrics.density
        val pad = (18 * density).toInt()
        val font = ResourcesCompat.getFont(this, R.font.baloo2)
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad / 2, pad, pad / 2)
        }

        val nextNumber = (loadedModules.maxOfOrNull { it.meetingNumber } ?: 0) + 1
        val etMeeting = EditText(this).apply {
            hint = "Nomor Pertemuan (1-100)"
            inputType = InputType.TYPE_CLASS_NUMBER
            typeface = font
            setText((existing?.meetingNumber ?: nextNumber).toString())
        }
        val etTitle = EditText(this).apply {
            hint = "Judul Modul Pertemuan"
            typeface = font
            setText(existing?.title.orEmpty())
        }
        val etDesc = EditText(this).apply {
            hint = "Deskripsi singkat (opsional)"
            typeface = font
            setText(existing?.description.orEmpty())
        }

        val rgStatus = RadioGroup(this).apply {
            orientation = RadioGroup.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = (8 * density).toInt()
            }
        }
        val rbCompleted = RadioButton(this).apply { text = "Selesai"; typeface = font }
        val rbOngoing = RadioButton(this).apply { text = "Berlangsung"; typeface = font }
        val rbUpcoming = RadioButton(this).apply { text = "Mendatang"; typeface = font }
        rgStatus.addView(rbCompleted)
        rgStatus.addView(rbOngoing)
        rgStatus.addView(rbUpcoming)

        when (existing?.status ?: "upcoming") {
            "completed" -> rbCompleted.isChecked = true
            "ongoing" -> rbOngoing.isChecked = true
            else -> rbUpcoming.isChecked = true
        }

        container.addView(etMeeting)
        container.addView(etTitle)
        container.addView(etDesc)
        container.addView(rgStatus)

        val dialog = AlertDialog.Builder(this)
            .setTitle(if (existing == null) "Tambah Modul Pertemuan" else "Edit Modul Pertemuan")
            .setView(container)
            .setNegativeButton("Batal", null)
            .setPositiveButton("Simpan", null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val number = etMeeting.text.toString().trim().toIntOrNull()
                val title = etTitle.text.toString().trim()
                val desc = etDesc.text.toString().trim()
                val status = when {
                    rbCompleted.isChecked -> "completed"
                    rbOngoing.isChecked -> "ongoing"
                    else -> "upcoming"
                }

                if (number == null || number !in 1..100) {
                    Toast.makeText(this, "Nomor pertemuan harus antara 1 sampai 100", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                if (title.isEmpty()) {
                    Toast.makeText(this, "Judul modul tidak boleh kosong", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }

                lifecycleScope.launch {
                    val result = if (existing == null) {
                        appContainer.moduleRepository.createModule(classId, number, title, desc, status)
                    } else {
                        appContainer.moduleRepository.updateModule(classId, existing.id, number, title, desc, status)
                    }
                    when (result) {
                        is ApiResult.Success -> {
                            dialog.dismiss()
                            Toast.makeText(
                                this@DetailKelasActivity,
                                if (existing == null) "Modul pertemuan ditambahkan" else "Modul pertemuan diperbarui",
                                Toast.LENGTH_SHORT
                            ).show()
                            loadClassModules()
                        }
                        is ApiResult.Failure -> {
                            val msg = if (result.status == 404) {
                                "Endpoint modul dinamis menunggu pembaruan server."
                            } else {
                                result.message
                            }
                            Toast.makeText(this@DetailKelasActivity, msg, Toast.LENGTH_SHORT).show()
                        }
                        is ApiResult.NetworkError -> {
                            Toast.makeText(this@DetailKelasActivity, "Jaringan tidak tersedia", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
        }

        dialog.show()
    }

    private fun confirmDeleteModule(module: ModuleItem) {
        val classId = activeClassId?.takeIf { it.isNotBlank() } ?: return
        AlertDialog.Builder(this)
            .setTitle("Hapus Modul")
            .setMessage("Hapus modul Pertemuan ${module.meetingNumber}: ${module.title}?")
            .setNegativeButton("Batal", null)
            .setPositiveButton("Hapus") { _, _ ->
                lifecycleScope.launch {
                    when (val res = appContainer.moduleRepository.deleteModule(classId, module.id)) {
                        is ApiResult.Success -> {
                            Toast.makeText(this@DetailKelasActivity, "Modul dihapus", Toast.LENGTH_SHORT).show()
                            loadClassModules()
                        }
                        is ApiResult.Failure -> {
                            Toast.makeText(this@DetailKelasActivity, res.message, Toast.LENGTH_SHORT).show()
                        }
                        is ApiResult.NetworkError -> {
                            Toast.makeText(this@DetailKelasActivity, "Jaringan tidak tersedia", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
            .show()
    }

    private companion object {
        const val EXTRA_ROMBEL_NAME = "ROMBEL_NAME"
    }
}
