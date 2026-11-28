package com.nthb.kibooz.ui.components

import android.content.Context
import android.os.Build
import android.view.accessibility.AccessibilityManager
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import kotlinx.coroutines.withTimeoutOrNull

/** Lama tayang Snackbar Material untuk LENGTH_SHORT dan LENGTH_LONG. Compose memakai 4 dan 10 detik, jadi kita ukur sendiri. */
const val SNACKBAR_SHORT_MILLIS = 1500L
const val SNACKBAR_LONG_MILLIS = 2750L

/**
 * Tampilkan pesan yang hilang sendiri setelah [millis], seperti Snackbar Material di layar XML. Lamanya diperpanjang
 * oleh pengaturan "Waktu untuk bertindak" Android. Hasilnya null bila pesan hilang karena waktunya habis.
 */
suspend fun SnackbarHostState.showTimed(
    context: Context,
    message: String,
    millis: Long,
    actionLabel: String? = null
): SnackbarResult? = withTimeoutOrNull(recommendedMillis(context, millis, actionLabel != null)) {
    showSnackbar(message = message, actionLabel = actionLabel, duration = SnackbarDuration.Indefinite)
}

private fun recommendedMillis(context: Context, millis: Long, withAction: Boolean): Long {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return millis
    val manager = context.getSystemService(AccessibilityManager::class.java) ?: return millis
    val flags = if (withAction) {
        AccessibilityManager.FLAG_CONTENT_TEXT or AccessibilityManager.FLAG_CONTENT_CONTROLS
    } else {
        AccessibilityManager.FLAG_CONTENT_TEXT
    }
    return manager.getRecommendedTimeoutMillis(millis.toInt(), flags).toLong()
}
