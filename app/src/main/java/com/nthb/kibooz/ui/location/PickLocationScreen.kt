package com.nthb.kibooz.ui.location

import android.view.View
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.nthb.kibooz.R
import com.nthb.kibooz.ui.components.KiboozTopBar
import com.nthb.kibooz.ui.components.outlinedCard
import com.nthb.kibooz.ui.theme.KiboozTheme

private val SearchBarShape = RoundedCornerShape(18.dp)
private val SheetShape = RoundedCornerShape(topStart = 36.dp, topEnd = 36.dp)
private val SheetShadowSpread = 14.dp

/**
 * Isi layar pemilih lokasi. [address] null berarti alamat sedang dicari dan yang tampil teks "Mencari detail
 * alamat". [results] kosong menyembunyikan daftar saran.
 */
internal data class PickLocationState(
    val searchText: String = "",
    val searching: Boolean = false,
    val results: List<LocationSearchCandidate> = emptyList(),
    val reversing: Boolean = false,
    val address: String? = null,
    val coordinates: String = ""
)

/** Yang bisa dilakukan pengguna di layar ini. */
internal data class PickLocationActions(
    val onBack: () -> Unit,
    val onSearchText: (String) -> Unit,
    val onSearch: () -> Unit,
    val onClear: () -> Unit,
    val onPickResult: (LocationSearchCandidate) -> Unit,
    val onMyLocation: () -> Unit,
    val onUse: () -> Unit
)

/** Hasil pencarian nama tempat. Satu hasil langsung dipilih, beberapa hasil ditawarkan lewat daftar. */
internal sealed interface SearchOutcome {
    data object NotFound : SearchOutcome
    data class Single(val match: LocationSearchCandidate) : SearchOutcome
    data class Many(val matches: List<LocationSearchCandidate>) : SearchOutcome
}

internal fun searchOutcome(results: List<LocationSearchCandidate>): SearchOutcome = when (results.size) {
    0 -> SearchOutcome.NotFound
    1 -> SearchOutcome.Single(results.first())
    else -> SearchOutcome.Many(results)
}

/** Alamat yang dikembalikan ke pemanggil. Alamat kosong diganti koordinat, lalu dipotong ke batas panjang form. */
internal fun pickedAddress(current: String, latitude: Double, longitude: Double): String {
    val resolved = current.trim().ifEmpty { LocationAddressFormatter.formatCoordinates(latitude, longitude) }
    return LocationAddressFormatter.clampAddress(resolved)
}

/**
 * Pemilih lokasi di atas peta OpenStreetMap. [map] dibuat dan dikelola activity, karena siklus hidupnya (resume,
 * pause, detach) dan arah kameranya diatur dari sana.
 */
@Composable
internal fun PickLocationScreen(state: PickLocationState, map: View, actions: PickLocationActions) {
    Column(Modifier.fillMaxSize()) {
        KiboozTopBar(title = stringResource(R.string.lokasi_peta_judul), onBack = actions.onBack)
        Box(Modifier.weight(1f).fillMaxWidth()) {
            AndroidView(factory = { map }, modifier = Modifier.fillMaxSize())
            // Titik bayangan pin di tengah peta. Ujung bawah pin sejajar dengannya
            Box(
                Modifier
                    .align(Alignment.Center)
                    .size(10.dp)
                    .alpha(0.4f)
                    .background(colorResource(R.color.kibooz_yellow_accent), CircleShape)
            )
            Image(
                painter = painterResource(R.drawable.ic_map_pin_marker),
                contentDescription = stringResource(R.string.lokasi_peta_judul),
                modifier = Modifier.align(Alignment.Center).size(44.dp).offset(y = (-20).dp)
            )
            Column(Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(start = 14.dp, top = 12.dp, end = 14.dp)) {
                SearchBar(state, actions)
                if (state.results.isNotEmpty()) SearchResults(state.results, actions.onPickResult)
            }
            ExtendedFloatingActionButton(
                onClick = actions.onMyLocation,
                modifier = Modifier.align(Alignment.BottomEnd).padding(end = 14.dp, bottom = 14.dp),
                containerColor = Color.White,
                contentColor = colorResource(R.color.kibooz_primary_purple),
                icon = { Icon(painterResource(R.drawable.ic_my_location), contentDescription = null) },
                text = { Text(stringResource(R.string.lokasi_gps_tombol), fontSize = 13.sp, fontWeight = FontWeight.Bold) }
            )
        }
        AddressSheet(state, actions)
    }
}

@Composable
private fun SearchBar(state: PickLocationState, actions: PickLocationActions) {
    val purple = colorResource(R.color.kibooz_primary_purple)
    val muted = colorResource(R.color.kibooz_text_muted)
    val textStyle = MaterialTheme.typography.bodyLarge.copy(
        color = colorResource(R.color.kibooz_text_dark),
        fontSize = 13.sp
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .outlinedCard(18.dp, 6.dp, Color.White, colorResource(R.color.kibooz_border))
            .padding(start = 12.dp, top = 4.dp, end = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_search),
            contentDescription = stringResource(R.string.lokasi_cari_tombol),
            modifier = Modifier.size(20.dp),
            tint = colorResource(R.color.kibooz_text_secondary)
        )
        val hint = stringResource(R.string.lokasi_cari_hint)
        BasicTextField(
            value = state.searchText,
            onValueChange = actions.onSearchText,
            // Petunjuk jadi nama kolom bagi pembaca layar, juga saat kolomnya sudah terisi seperti hint di EditText
            modifier = Modifier.weight(1f).height(42.dp).semantics { contentDescription = hint },
            textStyle = textStyle,
            singleLine = true,
            cursorBrush = SolidColor(purple),
            // EditText di layar XML tidak mengoreksi otomatis nama sekolah atau jalan
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { actions.onSearch() }),
            decorationBox = { inner ->
                Box(Modifier.padding(horizontal = 10.dp), contentAlignment = Alignment.CenterStart) {
                    if (state.searchText.isEmpty()) Text(hint, color = muted, style = textStyle)
                    inner()
                }
            }
        )
        if (state.searchText.isNotEmpty()) {
            Box(
                Modifier
                    .padding(end = 2.dp)
                    .size(28.dp)
                    .clickable(role = Role.Button, onClick = actions.onClear),
                contentAlignment = Alignment.Center
            ) {
                Text("✕", color = muted, fontSize = 14.sp, textAlign = TextAlign.Center)
            }
        }
        if (state.searching) {
            CircularProgressIndicator(
                modifier = Modifier.padding(end = 6.dp).size(18.dp),
                color = purple,
                strokeWidth = 2.dp
            )
        }
        TextButton(
            onClick = actions.onSearch,
            modifier = Modifier.height(38.dp).widthIn(min = 56.dp),
            enabled = !state.searching,
            colors = ButtonDefaults.textButtonColors(contentColor = purple, disabledContentColor = purple)
        ) {
            Text(stringResource(R.string.lokasi_cari_tombol), fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun SearchResults(results: List<LocationSearchCandidate>, onPick: (LocationSearchCandidate) -> Unit) {
    val border = colorResource(R.color.kibooz_border)
    // Garis pemisah selebar satu piksel layar dibulatkan ke bawah, seperti `density.toInt()` di layar XML
    val dividerHeight = with(LocalDensity.current) { density.toInt().coerceAtLeast(1).toDp() }
    Column(
        Modifier
            .padding(top = 6.dp)
            .fillMaxWidth()
            .outlinedCard(16.dp, 6.dp, Color.White, border)
            .padding(vertical = 4.dp)
    ) {
        results.forEachIndexed { index, candidate ->
            // Daftar di layar XML memakai simple_list_item_2 tanpa latar, jadi ketukannya tanpa riak
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 64.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.Button
                    ) { onPick(candidate) }
                    .padding(horizontal = 16.dp)
            ) {
                Text(
                    text = candidate.title,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    color = colorResource(R.color.kibooz_text_dark),
                    fontSize = 14.sp
                )
                Text(
                    text = candidate.address,
                    modifier = Modifier.fillMaxWidth(),
                    color = colorResource(R.color.kibooz_text_secondary),
                    fontSize = 12.sp,
                    // Di layar XML alamat yang lebih dari dua baris terpotong tanpa tanda elipsis
                    maxLines = 2
                )
            }
            if (index < results.lastIndex) {
                Box(Modifier.fillMaxWidth().height(dividerHeight).background(border))
            }
        }
    }
}

@Composable
private fun AddressSheet(state: PickLocationState, actions: PickLocationActions) {
    Column(
        Modifier
            .fillMaxWidth()
            .shadowSheet()
            .navigationBarsPadding()
            .padding(start = 20.dp, top = 16.dp, end = 20.dp, bottom = 18.dp)
    ) {
        Text(
            text = stringResource(R.string.lokasi_petunjuk_geser),
            color = colorResource(R.color.kibooz_text_secondary),
            fontSize = 12.sp
        )
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.Top) {
            Image(
                painter = painterResource(R.drawable.ic_location),
                contentDescription = stringResource(R.string.lokasi_peta_judul),
                modifier = Modifier.padding(top = 2.dp).size(22.dp)
            )
            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                Text(
                    text = state.address ?: stringResource(R.string.lokasi_memuat_alamat),
                    modifier = Modifier.fillMaxWidth(),
                    color = colorResource(R.color.kibooz_text_dark),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = state.coordinates,
                    modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                    color = colorResource(R.color.kibooz_text_muted),
                    fontSize = 11.sp
                )
            }
            if (state.reversing) {
                CircularProgressIndicator(
                    modifier = Modifier.padding(start = 8.dp).size(20.dp),
                    color = colorResource(R.color.kibooz_primary_purple),
                    strokeWidth = 2.dp
                )
            }
        }
        Button(
            onClick = actions.onUse,
            modifier = Modifier.fillMaxWidth().padding(top = 14.dp).height(50.dp),
            shape = RoundedCornerShape(25.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = colorResource(R.color.kibooz_primary_purple),
                contentColor = Color.White
            )
        ) {
            Text(stringResource(R.string.lokasi_gunakan), fontSize = 15.sp, fontWeight = FontWeight.Bold)
        }
    }
}

/** Latar kartu bawah, putih dengan sudut atas 36dp dan bayangan 14dp seperti `MaterialCardView` di layar XML. */
private fun Modifier.shadowSheet(): Modifier =
    this.shadow(SheetShadowSpread, SheetShape).background(Color.White, SheetShape)

private val PreviewResults = listOf(
    LocationSearchCandidate("SDN Contoh 1", "Jl. Contoh No. 1, Kota Malang, Jawa Timur", -7.96662, 112.63263),
    LocationSearchCandidate("SDN Contoh 2", "Jl. Contoh No. 2, Kota Malang, Jawa Timur", -7.97, 112.64)
)

private val NoActions = PickLocationActions({}, {}, {}, {}, {}, {}, {})

@Preview(showBackground = true, heightDp = 800)
@Composable
private fun PickLocationPreview() {
    KiboozTheme {
        PickLocationScreen(
            state = PickLocationState(
                searchText = "SDN Contoh",
                results = PreviewResults,
                address = "Jl. Contoh No. 1, Kota Malang, Jawa Timur",
                coordinates = "Titik peta: -7.96662, 112.63263"
            ),
            map = View(LocalContext.current),
            actions = NoActions
        )
    }
}
