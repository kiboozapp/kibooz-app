package com.nthb.kibooz.ui.camera

import android.graphics.Rect
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.nthb.kibooz.R
import com.nthb.kibooz.ml.FrameSize
import com.nthb.kibooz.ui.common.FaceOverlayView
import com.nthb.kibooz.ui.common.OverlayFace
import com.nthb.kibooz.ui.theme.KiboozTheme

/** Yang digambar di atas kamera dan di kartu bawah: wajah pada frame terakhir, jumlah yang sudah dipilih dan hasil siap tinjau. */
internal data class MoodScanDisplay(
    /** Null sampai frame pertama tiba. Selama itu tidak ada wajah yang digambar. */
    val frame: FrameSize? = null,
    val faces: List<OverlayFace> = emptyList(),
    val matched: Int = 0,
    val reviewCount: Int = 0
)

/**
 * Layar pemindai mood: preview kamera dengan lapisan wajah, petunjuk, dan kartu bawah berisi status deteksi dan tombol
 * tinjau. Dialog persetujuan, pilihan kelas dan pilihan siswa diatur oleh activity, layar ini hanya menampilkan
 * [display].
 *
 * [cameraPreview] diisi PreviewView milik activity. Di `@Preview` diisi kotak gelap.
 */
@Composable
internal fun CameraScanMoodScreen(
    display: MoodScanDisplay,
    /** Null selama izin belum diketahui: panel izin belum tampil dan tombol tinjau tetap aktif. */
    permission: CameraPermissionState?,
    lowLight: Boolean,
    placeholderModel: Boolean,
    flashOn: Boolean,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onFlash: () -> Unit,
    onReview: () -> Unit,
    onPermissionAction: () -> Unit,
    onFace: (trackingId: Int) -> Unit,
    cameraPreview: @Composable () -> Unit
) {
    val cameraGranted = permission == CameraPermissionState.GRANTED

    Column(Modifier.fillMaxSize().background(ScanBackground)) {
        ScanTopBar(
            title = stringResource(R.string.mood_pemindai_judul),
            flashOn = flashOn,
            onBack = onBack,
            onFlash = onFlash
        )
        Box(Modifier.weight(1f).fillMaxWidth()) {
            Viewport(display, lowLight, placeholderModel, onFace, cameraPreview)
            if (permission != null && !cameraGranted) {
                CameraPermissionPanel(
                    state = permission,
                    reason = stringResource(R.string.izin_kamera_mood),
                    onAction = onPermissionAction
                )
            }
            SnackbarHost(snackbarHostState, Modifier.align(Alignment.BottomCenter))
        }
        BottomControls(display, enabled = permission == null || cameraGranted, onReview = onReview)
    }
}

@Composable
private fun Viewport(
    display: MoodScanDisplay,
    lowLight: Boolean,
    placeholderModel: Boolean,
    onFace: (Int) -> Unit,
    cameraPreview: @Composable () -> Unit
) {
    // FILL_CENTER memperbesar gambar kamera melebihi areanya. AndroidView tidak memotong isinya sendiri, jadi tanpa
    // clipToBounds kelebihan itu menimpa bilah atas
    Box(Modifier.fillMaxSize().clipToBounds()) {
        cameraPreview()
        FaceOverlay(display, onFace)

        if (lowLight) {
            ScanTag(
                text = stringResource(R.string.mood_cahaya_rendah),
                background = Color(0xCCE53935),
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 16.dp)
            )
        }
        if (placeholderModel) {
            ScanTag(
                text = stringResource(R.string.model_contoh_banner),
                background = Color(0xCCF57C00),
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 52.dp),
                fontSize = 12,
                horizontalPadding = 12,
                verticalPadding = 4
            )
        }
        ScanTag(
            text = stringResource(R.string.mood_arahkan_kelompok),
            background = Color(0x99000000),
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp),
            fontSize = 12,
            bold = false
        )
    }
}

/** Kotak, lencana emosi dan nama siswa digambar oleh [FaceOverlayView], yang juga menangani ketukan pada wajah. */
@Composable
private fun FaceOverlay(display: MoodScanDisplay, onFace: (Int) -> Unit) {
    val currentOnFace by rememberUpdatedState(onFace)
    AndroidView(
        factory = { context ->
            FaceOverlayView(context).also { view -> view.onFaceTapped = { trackingId -> currentOnFace(trackingId) } }
        },
        modifier = Modifier.fillMaxSize(),
        update = { view -> display.frame?.let { view.setFaces(it.width, it.height, display.faces) } }
    )
}

@Composable
private fun BottomControls(display: MoodScanDisplay, enabled: Boolean, onReview: () -> Unit) {
    val status = if (display.faces.isEmpty()) {
        stringResource(R.string.mood_status_mencari)
    } else {
        stringResource(R.string.mood_status_wajah, display.faces.size, display.matched)
    }
    val reviewLabel = if (display.reviewCount == 0) {
        stringResource(R.string.mood_tinjau_kosong)
    } else {
        stringResource(R.string.mood_tinjau, display.reviewCount)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colorResource(R.color.kibooz_white), RoundedCornerShape(24.dp))
            .navigationBarsPadding()
            .padding(start = 24.dp, top = 20.dp, end = 24.dp, bottom = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = status,
            modifier = Modifier.fillMaxWidth(),
            color = colorResource(R.color.kibooz_text_dark),
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        ScanButton(
            text = reviewLabel,
            onClick = onReview,
            modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
            enabled = enabled
        )
    }
}

@Preview(widthDp = 360, heightDp = 740)
@Composable
private fun CameraScanMoodFacesPreview() {
    KiboozTheme {
        CameraScanMoodScreen(
            display = MoodScanDisplay(
                frame = FrameSize(720, 1280),
                faces = listOf(
                    OverlayFace(1, Rect(120, 300, 360, 540), "Senang 86%", "Amelia"),
                    OverlayFace(2, Rect(400, 420, 620, 640), null, null)
                ),
                matched = 1,
                reviewCount = 1
            ),
            permission = CameraPermissionState.GRANTED,
            lowLight = true,
            placeholderModel = true,
            flashOn = false,
            snackbarHostState = remember { SnackbarHostState() },
            onBack = {},
            onFlash = {},
            onReview = {},
            onPermissionAction = {},
            onFace = {},
            cameraPreview = { CameraPlaceholder() }
        )
    }
}

@Preview(widthDp = 360, heightDp = 740)
@Composable
private fun CameraScanMoodSearchingPreview() {
    KiboozTheme {
        CameraScanMoodScreen(
            display = MoodScanDisplay(),
            permission = CameraPermissionState.GRANTED,
            lowLight = false,
            placeholderModel = false,
            flashOn = true,
            snackbarHostState = remember { SnackbarHostState() },
            onBack = {},
            onFlash = {},
            onReview = {},
            onPermissionAction = {},
            onFace = {},
            cameraPreview = { CameraPlaceholder() }
        )
    }
}

@Preview(widthDp = 360, heightDp = 740)
@Composable
private fun CameraScanMoodPermissionPreview() {
    KiboozTheme {
        CameraScanMoodScreen(
            display = MoodScanDisplay(),
            permission = CameraPermissionState.BLOCKED,
            lowLight = false,
            placeholderModel = false,
            flashOn = false,
            snackbarHostState = remember { SnackbarHostState() },
            onBack = {},
            onFlash = {},
            onReview = {},
            onPermissionAction = {},
            onFace = {},
            cameraPreview = { CameraPlaceholder() }
        )
    }
}
