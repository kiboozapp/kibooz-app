package com.nthb.kibooz.ui.guru

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nthb.kibooz.R
import com.nthb.kibooz.ui.components.CurvedHeaderSubtitle
import com.nthb.kibooz.ui.components.KiboozCurvedHeader
import com.nthb.kibooz.ui.components.LearningSubject
import com.nthb.kibooz.ui.components.SubjectGrid
import com.nthb.kibooz.ui.components.SubjectSearchField
import com.nthb.kibooz.ui.theme.KiboozTheme

private val PillShape = RoundedCornerShape(20.dp)

/** Yang dilakukan layar, yaitu kembali, menyalin kode kelas dan membuka sebuah tema. */
internal data class TemaKelasGuruActions(
    val onBack: () -> Unit,
    val onCopyCode: () -> Unit,
    val onSubject: (LearningSubject) -> Unit
)

/**
 * Layar perantara untuk Guru setelah memilih sebuah kelas, dengan enam tema belajar yang bisa dicari sebelum masuk ke
 * detail kelas. Tampilannya sama dengan layar XML. Kode kelas hanya tampil bila ada, dan mengetuknya menyalinnya.
 */
@Composable
internal fun TemaKelasGuruScreen(title: String, joinCode: String, subtitle: String, actions: TemaKelasGuruActions) {
    var query by rememberSaveable { mutableStateOf("") }
    Column(
        Modifier
            .fillMaxSize()
            .background(colorResource(R.color.kibooz_background))
            .imePadding()
            .navigationBarsPadding()
    ) {
        KiboozCurvedHeader(bottomPadding = 32.dp) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painter = painterResource(R.drawable.ic_arrow_back),
                    contentDescription = stringResource(R.string.kembali),
                    modifier = Modifier.size(28.dp).clickable(role = Role.Button, onClick = actions.onBack),
                    tint = Color.White
                )
                Text(
                    text = title,
                    // Margin kanan hanya ada selagi tombol kode kelas tampil, seperti constraint ke tombol yang GONE di layar XML
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 12.dp, end = if (joinCode.isBlank()) 0.dp else 10.dp)
                        .semantics { heading() },
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (joinCode.isNotBlank()) CodePill(joinCode, actions.onCopyCode)
            }
            Text(
                text = subtitle,
                modifier = Modifier.padding(top = 8.dp),
                color = CurvedHeaderSubtitle,
                fontSize = 13.sp
            )
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 28.dp)
        ) {
            SubjectSearchField(query) { query = it }
            SubjectGrid(query.trim().lowercase(), actions.onSubject)
        }
    }
}

/** Kode kelas dalam tombol putih bersudut bulat. */
@Composable
private fun CodePill(code: String, onClick: () -> Unit) {
    Text(
        text = code,
        modifier = Modifier
            .shadow(3.dp, PillShape)
            .background(Color.White, PillShape)
            .clip(PillShape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        color = colorResource(R.color.kibooz_primary_purple),
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold
    )
}

private val NoActions = TemaKelasGuruActions({}, {}, {})

@Preview(showBackground = true, heightDp = 800)
@Composable
private fun TemaKelasGuruPreview() {
    KiboozTheme {
        TemaKelasGuruScreen("Kelas 1A", "ABC12345", "TK-A • 12 Siswa Terdaftar • 6 Tema Pembelajaran", NoActions)
    }
}

@Preview(showBackground = true, heightDp = 400)
@Composable
private fun TemaKelasGuruNoCodePreview() {
    KiboozTheme {
        TemaKelasGuruScreen("Kelas 1A", "", "TK-A • 0 Siswa Terdaftar • 6 Tema Pembelajaran", NoActions)
    }
}
