package com.nthb.kibooz.ui.wali

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nthb.kibooz.R
import com.nthb.kibooz.ui.components.CurvedHeaderSubtitle
import com.nthb.kibooz.ui.components.KiboozCurvedHeader
import com.nthb.kibooz.ui.components.KiboozWaliScaffold
import com.nthb.kibooz.ui.components.LearningSubject
import com.nthb.kibooz.ui.components.SubjectGrid
import com.nthb.kibooz.ui.components.SubjectSearchField
import com.nthb.kibooz.ui.components.WaliTab
import com.nthb.kibooz.ui.theme.KiboozTheme

private val PillShape = RoundedCornerShape(20.dp)
private val BannerShape = RoundedCornerShape(14.dp)

/** Banner pengajuan pindah kelas yang menunggu, dengan [cancelEnabled] mati selama pembatalan dikirim. */
internal data class PendingMoveBanner(val className: String, val cancelEnabled: Boolean)

/** Yang dilakukan layar, yaitu kembali, ajukan pindah, batalkan pengajuan, buka tema, tab bawah dan tombol scan. */
internal data class RuangKelasWaliActions(
    val onBack: () -> Unit,
    val onJoin: () -> Unit,
    val onCancelMove: () -> Unit,
    val onSubject: (LearningSubject) -> Unit,
    val onTab: (WaliTab) -> Unit,
    val onScan: () -> Unit
)

/**
 * Ruang kelas Wali: enam tema belajar yang bisa dicari, dan banner bila ada pengajuan pindah kelas yang menunggu.
 * Tampilannya sama dengan layar XML. [subtitle] kosong sebelum nama kelas anak dimuat.
 */
@Composable
internal fun RuangKelasWaliScreen(subtitle: String?, pending: PendingMoveBanner?, actions: RuangKelasWaliActions) {
    var query by rememberSaveable { mutableStateOf("") }
    KiboozWaliScaffold(selected = null, onTab = actions.onTab, onScan = actions.onScan, modifier = Modifier.imePadding()) {
        Column(Modifier.fillMaxSize().background(colorResource(R.color.kibooz_background))) {
            Header(subtitle, actions.onBack, actions.onJoin)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 24.dp)
            ) {
                pending?.let { PendingBanner(it, actions.onCancelMove) }
                SubjectSearchField(query) { query = it }
                SubjectGrid(query.trim().lowercase(), actions.onSubject)
            }
        }
    }
}

@Composable
private fun Header(subtitle: String?, onBack: () -> Unit, onJoin: () -> Unit) {
    KiboozCurvedHeader(bottomPadding = 36.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                painter = painterResource(R.drawable.ic_arrow_back),
                contentDescription = stringResource(R.string.kembali),
                modifier = Modifier.size(28.dp).clickable(role = Role.Button, onClick = onBack),
                tint = Color.White
            )
            Text(
                text = stringResource(R.string.ruang_wali_judul),
                modifier = Modifier.weight(1f).padding(start = 12.dp).semantics { heading() },
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )
            JoinPill(onJoin)
        }
        Text(
            text = subtitle ?: stringResource(R.string.ruang_wali_subjudul),
            modifier = Modifier.padding(top = 8.dp),
            color = CurvedHeaderSubtitle,
            fontSize = 13.sp
        )
    }
}

/** Tombol putih bersudut bulat untuk mengajukan pindah kelas. */
@Composable
private fun JoinPill(onClick: () -> Unit) {
    val purple = colorResource(R.color.kibooz_primary_purple)
    Row(
        modifier = Modifier
            .shadow(3.dp, PillShape)
            .background(Color.White, PillShape)
            .clip(PillShape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(R.string.pindah_kelas_tombol),
            color = purple,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )
        Icon(
            painter = painterResource(R.drawable.ic_join_class),
            contentDescription = null,
            modifier = Modifier.padding(start = 6.dp).size(18.dp),
            tint = purple
        )
    }
}

@Composable
private fun PendingBanner(pending: PendingMoveBanner, onCancel: () -> Unit) {
    val red = colorResource(R.color.kibooz_red_danger)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 14.dp)
            .background(colorResource(R.color.pindah_banner_fill), BannerShape)
            .border(1.dp, colorResource(R.color.pindah_banner_stroke), BannerShape)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(R.string.pindah_kelas_pending_info, pending.className),
            modifier = Modifier.weight(1f),
            color = colorResource(R.color.pindah_banner_text),
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )
        // Tombol 36dp tanpa tambahan area sentuh, sama dengan MaterialButton di layar XML
        CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
            TextButton(
                onClick = onCancel,
                modifier = Modifier.height(36.dp),
                enabled = pending.cancelEnabled,
                colors = ButtonDefaults.textButtonColors(contentColor = red, disabledContentColor = red),
                contentPadding = PaddingValues(horizontal = 8.dp)
            ) {
                Text(stringResource(R.string.pindah_kelas_batalkan), fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

private val NoActions = RuangKelasWaliActions({}, {}, {}, {}, {}, {})

@Preview(showBackground = true, heightDp = 900)
@Composable
private fun RuangKelasWaliPreview() {
    KiboozTheme {
        RuangKelasWaliScreen(subtitle = null, pending = null, actions = NoActions)
    }
}

@Preview(showBackground = true, heightDp = 900)
@Composable
private fun RuangKelasWaliPendingPreview() {
    KiboozTheme {
        RuangKelasWaliScreen(
            subtitle = null,
            pending = PendingMoveBanner(className = "Kelas 2A", cancelEnabled = true),
            actions = NoActions
        )
    }
}
