package com.nthb.kibooz.ui.guru

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.ui.graphics.Color
import com.nthb.kibooz.R
import com.nthb.kibooz.data.remote.ClassSummary
import com.nthb.kibooz.data.remote.ModuleItem
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val IndonesianLocale: Locale = Locale.forLanguageTag("id-ID")

private const val STATUS_COMPLETED = "completed"
private const val STATUS_ONGOING = "ongoing"

/** Ikon, deskripsi dan empat judul pertemuan bawaan satu mapel. */
internal data class SubjectPreset(
    @DrawableRes val iconRes: Int,
    val description: String,
    val moduleTitles: List<String>
)

/** Mapel dikenali dari awalan kode kelas atau dari kata kunci pada nama kelas. Selain itu dianggap Seni. */
internal fun resolveSubjectPreset(kodeKelas: String, namaKelas: String): SubjectPreset {
    val matches: (String, List<String>) -> Boolean = { prefix, keywords ->
        kodeKelas.startsWith(prefix) || keywords.any { namaKelas.contains(it, ignoreCase = true) }
    }
    return when {
        matches("BHS", listOf("Bahasa")) -> SubjectPreset(
            R.drawable.img_mapel_bahasa,
            "Mengenalkan kosakata baru, bercerita bergambar, dan melatih kepercayaan diri anak dalam berkomunikasi.",
            listOf(
                "Pertemuan 1: Mengenal Huruf Vokal & Konsonan",
                "Pertemuan 2: Bercerita Bergambar Bersama Teman",
                "Pertemuan 3: Mengeja Kata Sederhana",
                "Pertemuan 4: Menyanyi Lagu Kata Ajaib"
            )
        )
        matches("LOG", listOf("Logika", "Berpikir")) -> SubjectPreset(
            R.drawable.img_mapel_logika,
            "Mengasah kemampuan berpikir kritis melalui pengenalan pola, berhitung benda, dan perbandingan ukuran.",
            listOf(
                "Pertemuan 1: Mengenal Pola Bentuk Geometri",
                "Pertemuan 2: Menghitung Benda 1 sampai 10",
                "Pertemuan 3: Membandingkan Ukuran Besar & Kecil",
                "Pertemuan 4: Teka-Teki Warna & Urutan"
            )
        )
        matches("MOT", listOf("Motorik", "Fisik")) -> SubjectPreset(
            R.drawable.img_mapel_motorik,
            "Melatih koordinasi gerak kasar dan halus anak lewat senam ceria, permainan ketangkasan, dan origami.",
            listOf(
                "Pertemuan 1: Gerak Jalan Seimbang & Senam Ceria",
                "Pertemuan 2: Melipat Kertas Origami Hewan",
                "Pertemuan 3: Menangkap & Melempar Bola Karet",
                "Pertemuan 4: Meronce Manik-Manik & Tali Sepatu"
            )
        )
        matches("AGM", listOf("Agama", "Moral")) -> SubjectPreset(
            R.drawable.img_mapel_agama,
            "Menanamkan akhlak mulia, kebiasaan berdoa harian, berbagi bersama sahabat, dan rasa syukur setiap hari.",
            listOf(
                "Pertemuan 1: Mengenal Doa Harian & Bersyukur",
                "Pertemuan 2: Berbagi Bekal dengan Sahabat",
                "Pertemuan 3: Menghormati Orang Tua & Guru",
                "Pertemuan 4: Menjaga Kebersihan Tempat Ibadah"
            )
        )
        matches("SOS", listOf("Sosial", "Emotional", "Emosional")) -> SubjectPreset(
            R.drawable.img_mapel_sosial,
            "Membantu anak mengenali dan mengelola emosi, bekerja sama dalam kelompok, serta bersikap sopan santun.",
            listOf(
                "Pertemuan 1: Mengenali Perasaan Bahagia & Sedih",
                "Pertemuan 2: Mengungkapkan Keinginan dengan Sopan",
                "Pertemuan 3: Bekerja Sama dalam Permainan Kelompok",
                "Pertemuan 4: Mengucapkan Maaf dan Terima Kasih"
            )
        )
        else -> SubjectPreset(
            R.drawable.img_mapel_seni,
            "Aktivitas menggambar emosi, mewarnai suasana hati, dan kerajinan daur ulang kreatif untuk mengenalkan emosi si kecil.",
            listOf(
                "Pertemuan 1: Mengenal Warna Emosiku",
                "Pertemuan 2: Menggambar Ekspresi Senang & Sedih",
                "Pertemuan 3: Kolase Kertas Daur Ulang",
                "Pertemuan 4: Pameran Karya Seni Bersama"
            )
        )
    }
}

/**
 * Empat baris status pertemuan bawaan, berurutan dari pertemuan 1 sampai 4. Pertemuan 3 jatuh hari ini, pertemuan 2
 * dan 1 selesai 7 dan 14 hari lalu, dan pertemuan 4 terjadwal 7 hari lagi.
 */
internal fun meetingLines(
    now: Date,
    done: (String) -> String,
    active: (String) -> String,
    upcoming: (String) -> String
): List<String> {
    val format = SimpleDateFormat("d MMM yyyy", IndonesianLocale)
    val calendar = Calendar.getInstance().apply { time = now }
    val today = format.format(calendar.time)
    calendar.add(Calendar.DAY_OF_YEAR, -7)
    val week = format.format(calendar.time)
    calendar.add(Calendar.DAY_OF_YEAR, -7)
    val fortnight = format.format(calendar.time)
    calendar.time = now
    calendar.add(Calendar.DAY_OF_YEAR, 7)
    val ahead = format.format(calendar.time)
    return listOf(done(fortnight), done(week), active(today), upcoming(ahead))
}

/** Label dan warna status satu modul dari server. Hanya modul yang sedang berlangsung dicetak tebal. */
internal data class ModuleStatusStyle(@StringRes val label: Int, val color: Color?, val bold: Boolean)

/** [color] null berarti ungu tema, yang diambil dari sumber warna saat digambar. */
internal fun moduleStatusStyle(status: String): ModuleStatusStyle = when (status) {
    STATUS_COMPLETED -> ModuleStatusStyle(R.string.detail_ui_status_selesai, Color(0xFF4CAF50), false)
    STATUS_ONGOING -> ModuleStatusStyle(R.string.detail_ui_status_berlangsung, null, true)
    else -> ModuleStatusStyle(R.string.detail_ui_status_mendatang, Color(0xFF75718E), false)
}

/** Teks status satu modul, dengan tanggal bila ada. */
internal fun moduleStatusLine(label: String, date: String?): String = if (date != null) "$label • $date" else label

/** Modul yang terpilih sejak awal. Modul yang sedang berlangsung dahulu, bila tidak ada maka yang pertama. */
internal fun defaultSelectedModule(modules: List<ModuleItem>): String? =
    modules.firstOrNull { it.status == STATUS_ONGOING }?.id ?: modules.firstOrNull()?.id

/** Modul yang sedang berlangsung selalu tampil terpilih, di samping modul yang diketuk. */
internal fun isModuleSelected(module: ModuleItem, selectedId: String?): Boolean =
    module.id == selectedId || module.status == STATUS_ONGOING

/**
 * Kelas milik guru yang sedang dibuka. Bila id ada, hanya id yang dicocokkan, supaya kode atau nama kelas lain tidak
 * menggantikannya. Tanpa id, kode gabung dicoba dulu, lalu nama. Tidak ada kelas pertama sebagai cadangan, karena itu
 * menampilkan data kelas lain. Null berarti kelas tidak ditemukan.
 */
internal fun matchTeacherClass(classes: List<ClassSummary>, classId: String?, joinCode: String, className: String): ClassSummary? {
    if (!classId.isNullOrBlank()) return classes.firstOrNull { it.id == classId }
    return classes.firstOrNull { it.joinCode.isNotBlank() && it.joinCode.equals(joinCode, ignoreCase = true) }
        ?: classes.firstOrNull { it.name.equals(className, ignoreCase = true) }
}
