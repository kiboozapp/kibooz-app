package com.nthb.kibooz.ui.components

import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nthb.kibooz.R

private val SubjectShape = RoundedCornerShape(20.dp)
private val SearchShape = RoundedCornerShape(24.dp)

private val HeaderShape = RoundedCornerShape(bottomStart = 36.dp, bottomEnd = 36.dp)

/** Warna keterangan di bawah judul kepala ungu. */
internal val CurvedHeaderSubtitle = Color(0xFFE0DBF5)

/**
 * Kepala ungu bergradasi dengan sudut bawah 36dp, seperti kepala melengkung di layar XML dulu. Isinya disusun ke bawah, dan
 * [bottomPadding] dan [topPadding] menyesuaikan tinggi tiap layar.
 */
@Composable
fun KiboozCurvedHeader(bottomPadding: Dp, topPadding: Dp = 20.dp, content: @Composable ColumnScope.() -> Unit) {
    val gradient = Brush.verticalGradient(
        listOf(colorResource(R.color.kibooz_topbar_start), colorResource(R.color.kibooz_topbar_end))
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(gradient, HeaderShape)
            .statusBarsPadding()
            .padding(start = 20.dp, top = topPadding, end = 20.dp, bottom = bottomPadding),
        content = content
    )
}

/** Tinggi kartu tema belajar dan jarak 6dp di sekelilingnya, seperti GridLayout di layar XML. */
private val SubjectHeight = 190.dp
private val SubjectMargin = 6.dp

/** Satu kartu tema belajar. [code] dan [apiName] dikirim ke layar detail, [keywords] dipakai pencarian. */
internal data class LearningSubject(
    val code: String,
    val apiName: String,
    @StringRes val label: Int,
    @DrawableRes val image: Int,
    @ColorRes val color: Int,
    val keywords: String
)

internal val LearningSubjects = listOf(
    LearningSubject(
        "SENI-A1",
        "Seni & Kreativitas",
        R.string.ruang_wali_mapel_seni,
        R.drawable.img_mapel_seni,
        R.color.mapel_seni,
        "seni kreativitas menggambar warna melipat"
    ),
    LearningSubject(
        "BHS-A1",
        "Bahasa & Komunikasi",
        R.string.ruang_wali_mapel_bahasa,
        R.drawable.img_mapel_bahasa,
        R.color.mapel_bahasa,
        "bahasa komunikasi huruf eja membaca kata"
    ),
    LearningSubject(
        "LOG-A1",
        "Berpikir & Logika",
        R.string.ruang_wali_mapel_logika,
        R.drawable.img_mapel_logika,
        R.color.mapel_logika,
        "berpikir logika hitung angka matematika geometri pola"
    ),
    LearningSubject(
        "MOT-A1",
        "Belajar Fisik Motorik",
        R.string.ruang_wali_mapel_motorik,
        R.drawable.img_mapel_motorik,
        R.color.mapel_motorik,
        "belajar fisik motorik senam lompat origami jalan"
    ),
    LearningSubject(
        "AGM-A1",
        "Nilai Agama & Moral",
        R.string.ruang_wali_mapel_agama,
        R.drawable.img_mapel_agama,
        R.color.mapel_agama,
        "nilai agama moral doa bersyukur ibadah adab"
    ),
    LearningSubject(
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

@Composable
internal fun SubjectSearchField(query: String, onQuery: (String) -> Unit) {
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
internal fun SubjectGrid(query: String, onSubject: (LearningSubject) -> Unit) {
    val shown = LearningSubjects.filter { subjectMatches(query, it.keywords) }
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
private fun SubjectCard(subject: LearningSubject, modifier: Modifier, onClick: () -> Unit) {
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
