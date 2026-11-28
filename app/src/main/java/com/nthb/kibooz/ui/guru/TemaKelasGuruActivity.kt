package com.nthb.kibooz.ui.guru

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import com.nthb.kibooz.R
import com.nthb.kibooz.ui.components.LearningSubject
import com.nthb.kibooz.ui.theme.KiboozTheme
import com.nthb.kibooz.util.ClassCode

/**
 * Layar perantara untuk peran Guru setelah memilih sebuah kelas rombel dari RuangKelasGuruActivity.
 * Menampilkan 6 bidang pembelajaran tematik di dalam kelas tersebut sebelum masuk ke DetailKelasActivity.
 */
class TemaKelasGuruActivity : AppCompatActivity() {

    private var classId: String? = null
    private var joinCode: String = ""
    private var className: String = "Kelas"
    private var gradeLevel: String = "TK-A"
    private var totalStudents: Int = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        classId = intent.getStringExtra("CLASS_ID")
        val rawCode = intent.getStringExtra("KODE_KELAS").orEmpty()
        joinCode = ClassCode.fromServer(rawCode)
        className = intent.getStringExtra("NAMA_KELAS") ?: "Kelas"
        gradeLevel = intent.getStringExtra("GRADE_LEVEL") ?: "TK-A"
        totalStudents = intent.getIntExtra("TOTAL_STUDENTS", 0)

        setContent {
            KiboozTheme {
                TemaKelasGuruScreen(
                    title = className,
                    joinCode = joinCode,
                    subtitle = getString(R.string.tema_guru_subjudul, gradeLevel, totalStudents),
                    actions = TemaKelasGuruActions(
                        onBack = ::finish,
                        onCopyCode = ::copyCode,
                        onSubject = ::openDetailKelas
                    )
                )
            }
        }
    }

    private fun copyCode() {
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(getString(R.string.tema_guru_kode_label), joinCode))
        Toast.makeText(this, getString(R.string.tema_guru_kode_disalin, joinCode), Toast.LENGTH_SHORT).show()
    }

    private fun openDetailKelas(subject: LearningSubject) {
        val intent = Intent(this, DetailKelasActivity::class.java).apply {
            putExtra("KODE_KELAS", joinCode)
            putExtra("MAPEL_CODE", subject.code)
            putExtra("NAMA_KELAS", subject.apiName)
            putExtra("ROMBEL_NAME", className)
            putExtra("CLASS_ID", classId)
            putExtra("TOTAL_STUDENTS", totalStudents)
        }
        startActivity(intent)
    }
}
