package com.nthb.kibooz.ui.camera

import android.content.Intent
import android.os.Bundle
import android.util.Size
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.annotation.StringRes
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.nthb.kibooz.R
import com.nthb.kibooz.appContainer
import com.nthb.kibooz.ml.ClassifierProvider
import com.nthb.kibooz.ml.FrameSize
import com.nthb.kibooz.ml.MoodAnalysisAnalyzer
import com.nthb.kibooz.ml.TrackedFace
import com.nthb.kibooz.ml.isScanAllowed
import com.nthb.kibooz.model.ScannedStudentMood
import com.nthb.kibooz.ui.common.OverlayFace
import com.nthb.kibooz.ui.common.badgeText
import com.nthb.kibooz.ui.theme.KiboozTheme
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class CameraScanMoodActivity : AppCompatActivity() {

    // Null sampai onCreate lolos gerbang model. Gerbang itu bisa menutup layar sebelum helper dibuat
    private var cameraPermission: CameraPermissionHelper? = null

    // TextureView dan bukan SurfaceView bawaan, karena hanya TextureView yang ikut terpotong oleh clipToBounds di layar
    private val previewView by lazy {
        PreviewView(this).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    private val analysisExecutor = Executors.newSingleThreadExecutor()
    private val session = MoodScanSession()
    private val viewModel: CameraScanMoodViewModel by viewModels {
        CameraScanMoodViewModel.Factory(appContainer.classRepository)
    }

    private var camera: Camera? = null
    private var analyzer: MoodAnalysisAnalyzer? = null
    private var consentDialog: AlertDialog? = null
    private var classDialog: AlertDialog? = null
    private var consentAccepted = false

    // Keadaan tampilan yang bukan milik ViewModel: izin, cahaya, senter dan wajah pada frame terakhir
    // Izin null selama belum diketahui, supaya panel izin tidak muncul di belakang dialog izin sistem
    private var permission by mutableStateOf<CameraPermissionState?>(null)
    private var lowLight by mutableStateOf(false)
    private var flashOn by mutableStateOf(false)
    private var display by mutableStateOf(MoodScanDisplay())

    private val snackbarHostState = SnackbarHostState()
    private var errorJob: Job? = null

    private var lastFrame: FrameSize? = null
    private var lastFaces: List<TrackedFace> = emptyList()

    private val analysisListener = object : MoodAnalysisAnalyzer.Listener {
        // Dipanggil dari thread analyzer, jadi pindahkan ke thread utama sebelum menyentuh tampilan
        override fun onFaces(frame: FrameSize, faces: List<TrackedFace>) {
            runOnUiThread { if (!isDestroyed) showFaces(frame, faces) }
        }

        override fun onLowLight(isLow: Boolean) {
            runOnUiThread { if (!isDestroyed) lowLight = isLow }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Model emosi yang terpasang masih pengganti sementara (lihat ModelConfig.placeholder), jadi hasilnya tidak
        // boleh sampai ke pengguna sungguhan. Gerbang ini otomatis terbuka saat berkas model sungguhan terpasang
        // dengan placeholder=false. Modelnya dimuat sebentar hanya untuk memeriksa itu, lalu dimuat lagi di startCamera
        val placeholder = ClassifierProvider.emotion(this)?.use { it.isPlaceholder }
        if (placeholder == null || !isScanAllowed(placeholder)) {
            Toast.makeText(this, R.string.mood_belum_tersedia, Toast.LENGTH_LONG).show()
            finish()
            return
        }

        consentAccepted = savedInstanceState?.getBoolean(STATE_CONSENT_ACCEPTED) ?: false

        val permissionHelper = CameraPermissionHelper(this) { newState ->
            permission = newState
            if (newState == CameraPermissionState.GRANTED && consentAccepted) startCamera()
        }
        cameraPermission = permissionHelper

        setContent {
            KiboozTheme {
                CameraScanMoodScreen(
                    display = display,
                    permission = permission,
                    lowLight = lowLight,
                    placeholderModel = placeholder,
                    flashOn = flashOn,
                    snackbarHostState = snackbarHostState,
                    onBack = ::finish,
                    onFlash = ::toggleFlash,
                    onReview = ::onReviewClicked,
                    onPermissionAction = permissionHelper::requestOrOpenSettings,
                    onFace = ::showStudentPicker,
                    cameraPreview = { AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize()) }
                )
            }
        }

        viewModel.start(intent.getStringExtra(EXTRA_CLASS_ID))
        observeScanState()

        if (consentAccepted) permissionHelper.start() else showConsent(permissionHelper)
    }

    override fun onResume() {
        super.onResume()
        cameraPermission?.onResume()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(STATE_CONSENT_ACCEPTED, consentAccepted)
    }

    override fun onDestroy() {
        consentDialog?.dismiss()
        classDialog?.dismiss()

        // Tutup analyzer di thread-nya sendiri setelah frame yang sedang diproses selesai
        analyzer?.let { analysisExecutor.execute { it.close() } }
        analysisExecutor.shutdown()

        super.onDestroy()
    }

    private fun showConsent(permissionHelper: CameraPermissionHelper) {
        consentDialog = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.konsen_mood_judul)
            .setMessage(R.string.konsen_mood_pesan)
            .setCancelable(false)
            .setPositiveButton(R.string.konsen_mood_mulai) { _, _ ->
                consentAccepted = true
                permissionHelper.start()
                showClassChoiceIfNeeded()
            }
            .setNegativeButton(R.string.konsen_batal) { _, _ -> finish() }
            .show()
    }

    private fun startCamera() {
        if (camera != null) return

        val providerFuture = ProcessCameraProvider.getInstance(this)
        providerFuture.addListener({
            val provider = try {
                providerFuture.get()
            } catch (e: ExecutionException) {
                showCameraError()
                return@addListener
            }

            // Preview dan analisis sama-sama 16:9 sekitar 720p, supaya kotak wajah sejajar dengan gambar
            val resolution = ResolutionSelector.Builder()
                .setAspectRatioStrategy(AspectRatioStrategy.RATIO_16_9_FALLBACK_AUTO_STRATEGY)
                .setResolutionStrategy(
                    ResolutionStrategy(Size(1280, 720), ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER)
                )
                .build()

            val preview = Preview.Builder().setResolutionSelector(resolution).build()
                .also { it.setSurfaceProvider(previewView.surfaceProvider) }

            val classifier = ClassifierProvider.emotion(this)
            if (classifier == null) {
                showCameraError()
                return@addListener
            }

            val moodAnalyzer = MoodAnalysisAnalyzer(classifier, analysisListener)
            val analysis = ImageAnalysis.Builder()
                .setResolutionSelector(resolution)
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_YUV_420_888)
                .build()
                .also { it.setAnalyzer(analysisExecutor, moodAnalyzer) }

            try {
                provider.unbindAll()
                camera = provider.bindToLifecycle(this, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
                analyzer = moodAnalyzer
            } catch (e: IllegalStateException) {
                analysisExecutor.execute { moodAnalyzer.close() }
                showCameraError()
            } catch (e: IllegalArgumentException) { // skipcq: KT-W1064
                analysisExecutor.execute { moodAnalyzer.close() }
                showCameraError()
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun showCameraError() {
        Toast.makeText(this, R.string.mood_kamera_gagal, Toast.LENGTH_LONG).show()
    }

    private fun showFaces(frame: FrameSize, faces: List<TrackedFace>) {
        session.onFaces(faces.map { FaceReading(it.trackingId, it.emotion, FaceBox(it.box.left, it.box.top, it.box.right, it.box.bottom)) })
        lastFrame = frame
        lastFaces = faces
        render()
    }

    /**
     * Jumlah di tombol adalah siswa yang sudah dipasangkan ke wajah dan labelnya sudah diterima. Wajah baru digambar
     * setelah frame pertama tiba.
     */
    private fun render() {
        val frame = lastFrame
        display = MoodScanDisplay(
            frame = frame,
            faces = if (frame == null) {
                emptyList()
            } else {
                lastFaces.map {
                    OverlayFace(it.trackingId, it.box, it.emotion?.badgeText(), session.studentAt(it.trackingId)?.name)
                }
            },
            matched = if (frame == null) 0 else lastFaces.count { session.studentAt(it.trackingId) != null },
            reviewCount = session.results().size
        )
    }

    private fun observeScanState() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect { state ->
                    dismissError()
                    state.error?.let { showLoadError(it) }
                    showClassChoiceIfNeeded()
                }
            }
        }
    }

    /** Galat memuat tetap tampil sampai pengguna menekan Coba lagi. Snackbar baru menggantikan yang lama. */
    private fun showLoadError(@StringRes messageRes: Int) {
        val message = getString(messageRes)
        errorJob = lifecycleScope.launch {
            val result = snackbarHostState.showSnackbar(
                message = message,
                actionLabel = getString(R.string.review_coba_lagi),
                duration = SnackbarDuration.Indefinite
            )
            if (result == SnackbarResult.ActionPerformed) viewModel.retry()
        }
    }

    private fun dismissError() {
        errorJob?.cancel()
        errorJob = null
    }

    /** Guru yang mengajar beberapa kelas memilih satu. Baru ditampilkan setelah persetujuan agar dialognya tidak bertumpuk. */
    private fun showClassChoiceIfNeeded() {
        val choices = viewModel.state.value.classChoices
        if (choices.isEmpty() || !consentAccepted || classDialog?.isShowing == true) return

        classDialog = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.kelas_pilih_judul)
            .setCancelable(false)
            .setItems(choices.map { "${it.name} • ${it.gradeLevel}" }.toTypedArray()) { _, which ->
                viewModel.selectClass(choices[which].id)
            }
            .setNegativeButton(R.string.konsen_batal) { _, _ -> finish() }
            .show()
    }

    private fun showStudentPicker(trackingId: Int) {
        val current = session.studentAt(trackingId)
        val students = viewModel.state.value.students

        if (students.isEmpty()) {
            val state = viewModel.state.value
            val message = when {
                state.loading -> R.string.siswa_memuat
                state.error != null -> state.error
                state.classId == null -> R.string.review_kelas_belum_dipilih
                else -> R.string.siswa_kelas_kosong
            }
            Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
            return
        }

        StudentPickerDialog.show(
            this,
            students,
            isTaken = { student -> session.isAssigned(student.id) && student.id != current?.id },
            onPick = { student ->
                if (!session.assign(trackingId, student)) {
                    Toast.makeText(this, R.string.mood_siswa_sudah_dipilih, Toast.LENGTH_SHORT).show()
                }
                render()
            }
        )
    }

    private fun toggleFlash() {
        val activeCamera = camera
        if (activeCamera == null || !activeCamera.cameraInfo.hasFlashUnit()) {
            Toast.makeText(this, R.string.mood_senter_tidak_ada, Toast.LENGTH_SHORT).show()
            return
        }

        flashOn = !flashOn
        activeCamera.cameraControl.enableTorch(flashOn)
    }

    private fun onReviewClicked() {
        val state = viewModel.state.value
        val classId = state.classId
        if (classId.isNullOrBlank()) {
            val msg = when {
                state.loading -> R.string.siswa_memuat
                state.error != null -> state.error
                else -> R.string.review_kelas_belum_dipilih
            }
            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
            return
        }

        val results = session.results()
        val scannedList = if (results.isNotEmpty()) {
            ArrayList(results.map { mood ->
                ScannedStudentMood(
                    id = mood.student.id,
                    studentName = mood.student.name,
                    avatarRes = R.drawable.img_avatar_siswa,
                    currentMood = mood.emotion.emotion.name,
                    confidenceScore = mood.emotion.confidence,
                    teacherNotes = "",
                    isConfirmed = mood.confirmed,
                    source = mood.source
                )
            })
        } else if (state.students.isNotEmpty()) {
            // Fallback otomatis saat pengujian tanpa deteksi wajah fisik: muat seluruh siswa kelas terdaftar
            buildFallbackScannedMoods(state.students, R.drawable.img_avatar_siswa)
        } else {
            when {
                state.loading -> Toast.makeText(this, R.string.siswa_memuat, Toast.LENGTH_SHORT).show()
                state.error != null -> Toast.makeText(this, state.error, Toast.LENGTH_LONG).show()
                else -> MaterialAlertDialogBuilder(this)
                    .setTitle(R.string.siswa_kelas_kosong)
                    .setMessage("Kelas ini belum memiliki siswa terdaftar. Minta orang tua bergabung memakai kode kelas sebelum menyimpan presensi mood.")
                    .setPositiveButton("Mengerti", null)
                    .show()
            }
            return
        }

        val intent = Intent(this, ReviewScanMoodActivity::class.java)
            .putExtra(ReviewScanMoodActivity.EXTRA_STUDENTS, scannedList)
            .putExtra(ReviewScanMoodActivity.EXTRA_CLASS_ID, classId)
        startActivity(intent)
        finish()
    }

    companion object {
        /** Kelas yang dipindai. Opsional: tanpa ini layar menanyakan daftar kelas Guru ke server. */
        const val EXTRA_CLASS_ID = "EXTRA_CLASS_ID"

        private const val STATE_CONSENT_ACCEPTED = "consent_accepted"
    }
}
