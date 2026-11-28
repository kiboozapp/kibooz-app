package com.nthb.kibooz.ui.guru

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nthb.kibooz.R
import com.nthb.kibooz.data.remote.ClassMoveRequest
import com.nthb.kibooz.data.remote.OutageKind
import com.nthb.kibooz.ui.components.ConnectionStatusCard
import com.nthb.kibooz.ui.components.CurvedHeaderSubtitle
import com.nthb.kibooz.ui.components.KiboozCurvedHeader
import com.nthb.kibooz.ui.components.outlinedCard
import com.nthb.kibooz.ui.theme.KiboozTheme
import com.nthb.kibooz.util.TimeFormat

private val ErrorShape = RoundedCornerShape(16.dp)
private val PillShape = RoundedCornerShape(24.dp)
private val ActionShape = RoundedCornerShape(23.dp)

// Tombol 46dp di layar XML punya inset 4dp atas dan bawah, jadi pilnya 38dp dalam area sentuh 46dp
private val ActionSlot = 46.dp
private val ActionPill = 38.dp

private val EmptyIconColor = Color(0xFFC5BCEB)

/** Yang tampil di badan layar. Hanya satu keadaan yang menyala, kecuali daftar yang ikut tampil bersama galat. */
internal data class PermintaanPindahBody(
    val loading: Boolean,
    val outage: Boolean,
    val error: Boolean,
    val empty: Boolean,
    val list: Boolean
)

/**
 * Memutuskan badan layar dari state. Galat hanya tampil bila belum ada daftar, sebagai kartu gangguan bila server
 * tidak terjangkau dan sebagai kotak galat bila tidak.
 */
internal fun permintaanPindahBody(state: PermintaanPindahState): PermintaanPindahBody {
    val hasError = state.loadError != null && state.requests.isEmpty()
    return PermintaanPindahBody(
        loading = state.loading && state.requests.isEmpty(),
        outage = hasError && state.outage != null,
        error = hasError && state.outage == null,
        empty = !state.loading && !hasError && state.requests.isEmpty(),
        list = state.requests.isNotEmpty()
    )
}

/** Yang dilakukan layar, yaitu kembali, memuat ulang, serta menerima atau menolak satu pengajuan. */
internal data class PermintaanPindahActions(
    val onBack: () -> Unit,
    val onRetry: () -> Unit,
    val onAccept: (ClassMoveRequest) -> Unit,
    val onReject: (ClassMoveRequest) -> Unit
)

/**
 * Persetujuan pengajuan pindah kelas bagi Guru. Tampilannya sama dengan layar XML, dan semua keputusan tetap di
 * [PermintaanPindahKelasViewModel]. Selagi satu keputusan dikirim, tombol semua kartu nonaktif.
 */
@Composable
internal fun PermintaanPindahKelasScreen(
    subtitle: String,
    state: PermintaanPindahState,
    snackbarHostState: SnackbarHostState,
    actions: PermintaanPindahActions
) {
    val body = permintaanPindahBody(state)
    Box(Modifier.fillMaxSize().background(colorResource(R.color.kibooz_background))) {
        Column(Modifier.fillMaxSize().navigationBarsPadding()) {
            KiboozCurvedHeader(bottomPadding = 26.dp, topPadding = 18.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        painter = painterResource(R.drawable.ic_arrow_back),
                        contentDescription = stringResource(R.string.kembali),
                        modifier = Modifier.size(28.dp).clickable(role = Role.Button, onClick = actions.onBack),
                        tint = Color.White
                    )
                    Text(
                        text = stringResource(R.string.guru_pindah_judul),
                        modifier = Modifier.weight(1f).padding(start = 12.dp).semantics { heading() },
                        color = Color.White,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = subtitle,
                    modifier = Modifier.padding(top = 6.dp),
                    color = CurvedHeaderSubtitle,
                    fontSize = 13.sp
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 18.dp, top = 18.dp, end = 18.dp, bottom = 32.dp)
            ) {
                if (body.loading) Loading()
                if (body.outage) state.outage?.let { ConnectionStatusCard(it, actions.onRetry) }
                if (body.error) state.loadError?.let { LoadError(it, actions.onRetry) }
                if (body.empty) EmptyState()
                state.requests.forEach { request ->
                    key(request.id) { RequestCard(request, enabled = state.busyRequestId == null, actions) }
                }
            }
        }
        SnackbarHost(snackbarHostState, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
    }
}

@Composable
private fun Loading() {
    Box(Modifier.fillMaxWidth().padding(top = 40.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(Modifier.size(48.dp), color = colorResource(R.color.kibooz_primary_purple))
    }
}

@Composable
private fun LoadError(@StringRes message: Int, onRetry: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colorResource(R.color.kibooz_outage_surface), ErrorShape)
            .border(1.dp, colorResource(R.color.kibooz_outage_border), ErrorShape)
            .padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = stringResource(message),
            modifier = Modifier.fillMaxWidth(),
            color = colorResource(R.color.kibooz_text_primary),
            fontSize = 14.sp,
            textAlign = TextAlign.Center
        )
        Button(
            onClick = onRetry,
            modifier = Modifier.padding(top = 12.dp).height(48.dp),
            shape = PillShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = colorResource(R.color.kibooz_primary_purple),
                contentColor = Color.White
            )
        ) {
            Text(stringResource(R.string.coba_lagi), fontSize = 14.sp)
        }
    }
}

@Composable
private fun EmptyState() {
    Column(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, top = 36.dp, end = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_class),
            contentDescription = null,
            modifier = Modifier.size(76.dp),
            tint = EmptyIconColor
        )
        Text(
            text = stringResource(R.string.guru_pindah_kosong_judul),
            modifier = Modifier.padding(top = 12.dp),
            color = colorResource(R.color.kibooz_text_dark),
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = stringResource(R.string.guru_pindah_kosong_isi),
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            color = colorResource(R.color.kibooz_text_secondary),
            fontSize = 13.sp,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun RequestCard(request: ClassMoveRequest, enabled: Boolean, actions: PermintaanPindahActions) {
    val time = remember(request.requestedAt) { TimeFormat.localDateTime(request.requestedAt) ?: request.requestedAt }
    Column(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp)
            .outlinedCard(18.dp, 2.dp, Color.White, colorResource(R.color.kibooz_border))
            .padding(16.dp)
    ) {
        Text(
            text = request.studentName,
            modifier = Modifier.fillMaxWidth(),
            color = colorResource(R.color.kibooz_text_dark),
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = stringResource(R.string.guru_pindah_diajukan, time),
            modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
            color = colorResource(R.color.kibooz_text_secondary),
            fontSize = 13.sp
        )
        CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides ActionSlot) {
            Row(Modifier.padding(top = 12.dp)) {
                RejectButton(enabled, Modifier.weight(1f).padding(end = 6.dp)) { actions.onReject(request) }
                AcceptButton(enabled, Modifier.weight(1f).padding(start = 6.dp)) { actions.onAccept(request) }
            }
        }
    }
}

/** Tampilannya sama saat nonaktif, seperti di layar XML yang memakai warna polos. */
@Composable
private fun RejectButton(enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val red = colorResource(R.color.kibooz_red_danger)
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.minimumInteractiveComponentSize().height(ActionPill),
        enabled = enabled,
        shape = ActionShape,
        border = BorderStroke(1.dp, red),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = red, disabledContentColor = red)
    ) {
        Text(stringResource(R.string.guru_pindah_tolak), fontSize = 14.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun AcceptButton(enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val purple = colorResource(R.color.kibooz_primary_purple)
    Button(
        onClick = onClick,
        modifier = modifier.minimumInteractiveComponentSize().height(ActionPill),
        enabled = enabled,
        shape = ActionShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = purple,
            contentColor = Color.White,
            disabledContainerColor = purple,
            disabledContentColor = Color.White
        )
    ) {
        Text(stringResource(R.string.guru_pindah_terima), fontSize = 14.sp, fontWeight = FontWeight.Bold)
    }
}

private val NoActions = PermintaanPindahActions({}, {}, {}, {})
private val SampleRequest = ClassMoveRequest("r1", "s1", "Rani Pratama", "2026-11-25T07:05:00Z")
private const val SAMPLE_SUBTITLE = "Tinjau pengajuan masuk ke kelas 1A"

@Preview(showBackground = true, heightDp = 640)
@Composable
private fun PermintaanPindahListPreview() {
    KiboozTheme {
        PermintaanPindahKelasScreen(
            subtitle = SAMPLE_SUBTITLE,
            state = PermintaanPindahState(loading = false, requests = listOf(SampleRequest)),
            snackbarHostState = SnackbarHostState(),
            actions = NoActions
        )
    }
}

@Preview(showBackground = true, heightDp = 640)
@Composable
private fun PermintaanPindahEmptyPreview() {
    KiboozTheme {
        PermintaanPindahKelasScreen(
            subtitle = SAMPLE_SUBTITLE,
            state = PermintaanPindahState(loading = false),
            snackbarHostState = SnackbarHostState(),
            actions = NoActions
        )
    }
}

@Preview(showBackground = true, heightDp = 640)
@Composable
private fun PermintaanPindahOutagePreview() {
    KiboozTheme {
        PermintaanPindahKelasScreen(
            subtitle = SAMPLE_SUBTITLE,
            state = PermintaanPindahState(loading = false, loadError = R.string.error_network, outage = OutageKind.OFFLINE),
            snackbarHostState = SnackbarHostState(),
            actions = NoActions
        )
    }
}
