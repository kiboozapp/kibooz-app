package com.nthb.kibooz.ui.wali

import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nthb.kibooz.R
import com.nthb.kibooz.ui.components.KiboozWaliScaffold
import com.nthb.kibooz.ui.components.WaliTab
import com.nthb.kibooz.ui.theme.KiboozTheme

private val HeaderShape = RoundedCornerShape(bottomStart = 36.dp, bottomEnd = 36.dp)
private val PillShape = RoundedCornerShape(20.dp)
private val SearchShape = RoundedCornerShape(24.dp)
private val BannerShape = RoundedCornerShape(14.dp)
private val SubjectShape = RoundedCornerShape(20.dp)
private val SubtitleColor = Color(0xFFE0DBF5)

/** Tinggi kartu tema belajar dan jarak 6dp di sekelilingnya, seperti GridLayout di layar XML. */
private val SubjectHeight = 190.dp
private val SubjectMargin = 6.dp

/** Satu kartu tema belajar. [code] dan [apiName] dikirim ke layar detail, [keywords] dipakai pencarian. */
internal data class WaliSubject(
    val code: String,
    val apiName: String,
    @StringRes val label: Int,
    @DrawableRes val image: Int,
    @ColorRes val color: Int,
    val keywords: String
)

internal val WaliSubjects = listOf(
    WaliSubject(
        "SENI-A1",
        "Seni & Kreativitas",
        R.string.ruang_wali_mapel_seni,
        R.drawable.img_mapel_seni,
        R.color.mapel_seni,
        "seni kreativitas menggambar warna melipat"
    ),
    WaliSubject(
        "BHS-A1",
        "Bahasa & Komunikasi",
        R.string.ruang_wali_mapel_bahasa,
        R.drawable.img_mapel_bahasa,
        R.color.mapel_bahasa,
        "bahasa komunikasi huruf eja membaca kata"
    ),
    WaliSubject(
        "LOG-A1",
        "Berpikir & Logika",
        R.string.ruang_wali_mapel_logika,
        R.drawable.img_mapel_logika,
        R.color.mapel_logika,
        "berpikir logika hitung angka matematika geometri pola"
    ),
    WaliSubject(
        "MOT-A1",
        "Belajar Fisik Motorik",
        R.string.ruang_wali_mapel_motorik,
        R.drawable.img_mapel_motorik,
        R.color.mapel_motorik,
        "belajar fisik motorik senam lompat origami jalan"
    ),
    WaliSubject(
        "AGM-A1",
        "Nilai Agama & Moral",
        R.string.ruang_wali_mapel_agama,
        R.drawable.img_mapel_agama,
        R.color.mapel_agama,
        "nilai agama moral doa bersyukur ibadah adab"
    ),
    WaliSubject(
        "SOS-A1",
        "Sosial & Emotional",
        R.string.ruang_wali_mapel_sosial,
        R.drawable.img_mapel_sosial,
        R.color.mapel_sosial,
        "sosial emotional emosi senang sedih maaf terima kasih"
    )
)

/** Kartu cocok bila [query] kosong, ada di kata kunci, atau semua kata di dalamnya ada di kata kunci. */
internal fun subjectMatches(query: String, keywords: String): Boolean =
    query.isEmpty() || keywords.contains(query) || query.split(" ").all { keywords.contains(it) }

/** Banner pengajuan pindah kelas yang menunggu, dengan [cancelEnabled] mati selama pembatalan dikirim. */
internal data class PendingMoveBanner(val className: String, val cancelEnabled: Boolean)

/** Yang dilakukan layar, yaitu kembali, ajukan pindah, batalkan pengajuan, buka tema, tab bawah dan tombol scan. */
internal data class RuangKelasWaliActions(
    val onBack: () -> Unit,
    val onJoin: () -> Unit,
    val onCancelMove: () -> Unit,
    val onSubject: (WaliSubject) -> Unit,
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
                SearchField(query) { query = it }
                SubjectGrid(query.trim().lowercase(), actions.onSubject)
            }
        }
    }
}

@Composable
private fun Header(subtitle: String?, onBack: () -> Unit, onJoin: () -> Unit) {
    val gradient = Brush.verticalGradient(
        listOf(colorResource(R.color.kibooz_topbar_start), colorResource(R.color.kibooz_topbar_end))
    )
    Column(
        Modifier
            .fillMaxWidth()
            .background(gradient, HeaderShape)
            .statusBarsPadding()
            .padding(start = 20.dp, top = 20.dp, end = 20.dp, bottom = 36.dp)
    ) {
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
            color = SubtitleColor,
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

@Composable
private fun SearchField(query: String, onQuery: (String) -> Unit) {
    val hint = stringResource(R.string.ruang_wali_cari_hint)
    val muted = colorResource(R.color.kibooz_text_muted)
    val textStyle = MaterialTheme.typography.bodyLarge.copy(
        color = colorResource(R.color.kibooz_text_dark),
        fontSize = 14.sp
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .shadow(2.dp, SearchShape)
            .background(Color.White, SearchShape)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_search),
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = muted
        )
        BasicTextField(
            value = query,
            onValueChange = onQuery,
            modifier = Modifier.weight(1f).fillMaxHeight().padding(start = 10.dp).semantics { contentDescription = hint },
            textStyle = textStyle,
            singleLine = true,
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            decorationBox = { innerField ->
                Box(Modifier.fillMaxHeight(), contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) Text(hint, color = muted, style = textStyle)
                    innerField()
                }
            }
        )
    }
}

/**
 * Dua kolom kartu. Kartu yang tidak cocok dengan pencarian hilang dan sisanya naik mengisi kolom. Kartu terakhir yang
 * sendirian di baris tetap separuh lebar, kecuali bila hanya satu kartu yang tersisa, yang memenuhi lebar seperti GridLayout.
 */
@Composable
private fun SubjectGrid(query: String, onSubject: (WaliSubject) -> Unit) {
    val shown = WaliSubjects.filter { subjectMatches(query, it.keywords) }
    Column(Modifier.fillMaxWidth().padding(top = 16.dp)) {
        shown.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(SubjectMargin),
                horizontalArrangement = Arrangement.spacedBy(SubjectMargin * 2)
            ) {
                pair.forEach { subject -> SubjectCard(subject, Modifier.weight(1f)) { onSubject(subject) } }
                if (pair.size == 1 && shown.size > 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun SubjectCard(subject: WaliSubject, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier = modifier
            .height(SubjectHeight)
            .shadow(4.dp, SubjectShape)
            .clip(SubjectShape)
            .background(colorResource(subject.color))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Image(
            painter = painterResource(subject.image),
            contentDescription = null,
            modifier = Modifier.size(86.dp),
            contentScale = ContentScale.Fit
        )
        Text(
            text = stringResource(subject.label),
            modifier = Modifier.padding(top = 10.dp),
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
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
