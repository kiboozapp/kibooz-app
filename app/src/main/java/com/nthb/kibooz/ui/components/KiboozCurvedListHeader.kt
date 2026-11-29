package com.nthb.kibooz.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nthb.kibooz.R

private val HeaderShape = RoundedCornerShape(bottomStart = 36.dp, bottomEnd = 36.dp)

/**
 * Kepala ungu setinggi 100dp dengan sudut bawah 36dp, tombol kembali di kiri, judul di tengah dan menu di kanan,
 * dipakai layar daftar peserta dan daftar video. [menuDescription] null menyembunyikan menu, dan judulnya meluas
 * sampai tepi kanan seperti batas ConstraintLayout yang hilang di layar XML.
 */
@Composable
fun KiboozCurvedListHeader(
    title: String,
    onBack: () -> Unit,
    menuDescription: String?,
    onMenu: () -> Unit
) {
    val gradient = Brush.verticalGradient(
        listOf(colorResource(R.color.kibooz_topbar_start), colorResource(R.color.kibooz_topbar_end))
    )
    Box(
        Modifier
            .fillMaxWidth()
            .background(gradient, HeaderShape)
            .statusBarsPadding()
            .height(100.dp)
    ) {
        HeaderIcon(
            R.drawable.ic_arrow_back,
            stringResource(R.string.kembali),
            Modifier.align(Alignment.TopStart).padding(start = 16.dp, top = 16.dp),
            onBack
        )
        Box(
            Modifier
                .padding(start = 64.dp, top = 16.dp, end = if (menuDescription != null) 64.dp else 8.dp)
                .height(40.dp)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (menuDescription != null) {
            HeaderIcon(
                R.drawable.ic_menu,
                menuDescription,
                Modifier.align(Alignment.TopEnd).padding(end = 16.dp, top = 16.dp),
                onMenu
            )
        }
    }
}

/** Ikon 24dp putih di area 40dp dengan riak tanpa batas, seperti `selectableItemBackgroundBorderless` di layar XML. */
@Composable
private fun HeaderIcon(@DrawableRes icon: Int, description: String, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .size(40.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = false),
                role = Role.Button,
                onClick = onClick
            )
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(icon),
            contentDescription = null,
            modifier = Modifier.size(24.dp),
            colorFilter = ColorFilter.tint(Color.White)
        )
    }
}
