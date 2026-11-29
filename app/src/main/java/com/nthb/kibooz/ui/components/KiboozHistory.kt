package com.nthb.kibooz.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nthb.kibooz.R

private val BadgeShape = RoundedCornerShape(10.dp)
private val TimeColor = Color(0xFF75718E)
private val TitleColor = Color(0xFF242038)
private val DetailColor = Color(0xFF57536E)

/**
 * Kepala ungu bergradasi dengan tombol kembali, judul dan satu baris subjudul, dipakai layar riwayat Guru dan Wali
 * dan layar permintaan pindah kelas Guru. Tinggi kepala menyesuaikan lewat [topPadding], [bottomPadding] dan [titleSize].
 */
@Composable
fun KiboozCurvedTitleHeader(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    titleSize: TextUnit,
    topPadding: Dp,
    bottomPadding: Dp
) {
    KiboozCurvedHeader(bottomPadding = bottomPadding, topPadding = topPadding) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                painter = painterResource(R.drawable.ic_arrow_back),
                contentDescription = stringResource(R.string.kembali),
                modifier = Modifier.size(28.dp).clickable(role = Role.Button, onClick = onBack),
                tint = Color.White
            )
            Text(
                text = title,
                modifier = Modifier.weight(1f).padding(start = 12.dp).semantics { heading() },
                color = Color.White,
                fontSize = titleSize,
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
}

/**
 * Satu catatan di linimasa riwayat, dengan lencana jenis, waktu, judul dan keterangan. Pemanggil yang memilih
 * warna lencana dan menyusun [detail], dan keterangan null tidak digambar.
 */
@Composable
fun HistoryEventCard(
    badgeLabel: String,
    badgeText: Color,
    badgeBackground: Color,
    time: String,
    title: String,
    detail: String?
) {
    Column(
        Modifier
            .padding(bottom = 10.dp)
            .fillMaxWidth()
            .outlinedCard(16.dp, 2.dp, Color.White, MaterialTheme.colorScheme.outlineVariant)
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = badgeLabel,
                modifier = Modifier.background(badgeBackground, BadgeShape).padding(horizontal = 9.dp, vertical = 3.dp),
                color = badgeText,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = time,
                modifier = Modifier.weight(1f),
                color = TimeColor,
                fontSize = 11.sp,
                textAlign = TextAlign.End
            )
        }
        Text(
            text = title,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            color = TitleColor,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold
        )
        if (detail != null) {
            Text(
                text = detail,
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                color = DetailColor,
                fontSize = 12.sp
            )
        }
    }
}
