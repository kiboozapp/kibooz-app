package com.nthb.kibooz.ui.chat

import android.view.Gravity
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.VideoView
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.nthb.kibooz.R
import com.nthb.kibooz.ui.theme.KiboozTheme

/** Yang tampil di layar lampiran. Foto dan video hanya salah satu, dan galat menggantikan pemuat. */
internal data class ChatMediaUi(
    @StringRes val title: Int = R.string.chat_pratinjau_foto,
    val showPhoto: Boolean = false,
    val showVideo: Boolean = false,
    val loading: Boolean = true,
    @StringRes val error: Int? = null
)

/**
 * Satu foto atau video lampiran chat dalam layar penuh di atas latar hitam. Foto dan video memakai View bawaan
 * ([onPhotoView] dan [onVideoView] menerimanya), karena pemuat foto dan pemutar videonya bekerja pada View.
 */
@Composable
internal fun ChatMediaScreen(
    ui: ChatMediaUi,
    onBack: () -> Unit,
    onPhotoView: (ImageView) -> Unit,
    onVideoView: (VideoView) -> Unit
) {
    Column(Modifier.fillMaxSize().background(Color.Black).navigationBarsPadding()) {
        TopBar(ui.title, onBack)
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (ui.showPhoto) PhotoView(onPhotoView)
            if (ui.showVideo) VideoHost(onVideoView)
            if (ui.loading) {
                val description = stringResource(R.string.chat_media_membuka)
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center).semantics { contentDescription = description },
                    color = Color.White
                )
            }
            // Wadahnya selalu ada, supaya TalkBack membacakan pesan galat saat ia muncul pertama kali
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth()
                    .semantics { liveRegion = LiveRegionMode.Polite }
            ) {
                ui.error?.let {
                    Text(
                        text = stringResource(it),
                        modifier = Modifier.fillMaxWidth().padding(24.dp),
                        color = Color.White,
                        fontSize = 15.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun TopBar(@StringRes title: Int, onBack: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().statusBarsPadding().height(56.dp).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
            Icon(
                painter = painterResource(R.drawable.ic_arrow_back),
                contentDescription = stringResource(R.string.kembali),
                modifier = Modifier.size(26.dp),
                tint = Color.White
            )
        }
        Text(
            text = stringResource(title),
            modifier = Modifier.padding(start = 8.dp).semantics { heading() },
            color = Color.White,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

/**
 * VideoView di dalam FrameLayout yang memusatkannya. VideoView mengecilkan dirinya ke rasio video, dan Compose
 * menaruh View langsung memenuhi ruangnya, jadi tanpa FrameLayout ini video akan melar.
 */
@Composable
private fun VideoHost(onVideoView: (VideoView) -> Unit) {
    AndroidView(
        factory = { context ->
            val video = VideoView(context)
            FrameLayout(context).apply {
                addView(video, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT, Gravity.CENTER))
                post { onVideoView(video) }
            }
        },
        modifier = Modifier.fillMaxSize()
    )
}

@Composable
private fun PhotoView(onPhotoView: (ImageView) -> Unit) {
    val description = stringResource(R.string.chat_pratinjau_foto)
    AndroidView(
        factory = { context ->
            ImageView(context).apply {
                scaleType = ImageView.ScaleType.FIT_CENTER
                contentDescription = description
            }.also { view -> view.post { onPhotoView(view) } }
        },
        modifier = Modifier.fillMaxSize()
    )
}

@Preview(showBackground = true, heightDp = 640)
@Composable
private fun ChatMediaLoadingPreview() {
    KiboozTheme {
        ChatMediaScreen(ChatMediaUi(showPhoto = true), onBack = {}, onPhotoView = {}, onVideoView = {})
    }
}

@Preview(showBackground = true, heightDp = 640)
@Composable
private fun ChatMediaErrorPreview() {
    KiboozTheme {
        ChatMediaScreen(
            ChatMediaUi(title = R.string.chat_pratinjau_video, loading = false, error = R.string.chat_video_gagal),
            onBack = {},
            onPhotoView = {},
            onVideoView = {}
        )
    }
}
