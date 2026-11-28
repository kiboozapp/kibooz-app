package com.nthb.kibooz.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nthb.kibooz.R

private val SwitcherShape = RoundedCornerShape(16.dp)
private val PillShape = RoundedCornerShape(14.dp)

/**
 * Kartu kelas yang sedang dipilih di layar Guru. Hanya bisa diketuk, dan menampilkan pil "Ganti kelas", bila
 * [canSwitch], yaitu saat Guru punya lebih dari satu kelas. Pemanggil yang memilih [label] dan membuka pemilih kelas.
 */
@Composable
fun ClassSwitcherCard(label: String, canSwitch: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .padding(start = 20.dp, top = 14.dp, end = 20.dp)
            .fillMaxWidth()
            .outlinedCard(16.dp, 2.dp, Color.White, Color(0xFFE8E4F8))
            .clip(SwitcherShape)
            .then(if (canSwitch) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Image(
            painter = painterResource(R.drawable.ic_class),
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            colorFilter = ColorFilter.tint(colorResource(R.color.kibooz_primary_purple))
        )
        Text(
            text = label,
            modifier = Modifier.weight(1f).padding(start = 10.dp, end = 8.dp),
            color = colorResource(R.color.kibooz_text_primary),
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (canSwitch) {
            Text(
                text = stringResource(R.string.guru_ganti_kelas_pill),
                modifier = Modifier
                    .background(colorResource(R.color.kibooz_lavender), PillShape)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                color = colorResource(R.color.kibooz_primary_purple),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
