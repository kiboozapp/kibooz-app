package com.nthb.kibooz.ui.guru

import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.painter.Painter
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.nthb.kibooz.R
import com.nthb.kibooz.data.remote.ClassStudent
import com.nthb.kibooz.data.remote.DailyMoodDistribution
import com.nthb.kibooz.data.remote.MonthlyCount
import com.nthb.kibooz.data.remote.WeeklyPoint
import com.nthb.kibooz.ml.Emotion
import com.nthb.kibooz.ui.common.DonutMoodChartView
import com.nthb.kibooz.ui.common.MonthlyBarChartView
import com.nthb.kibooz.ui.common.MoodChartMath
import com.nthb.kibooz.ui.common.WeeklyLineChartView
import com.nthb.kibooz.ui.common.displayName
import com.nthb.kibooz.ui.common.emoji
import com.nthb.kibooz.ui.components.ClassSwitcherCard
import com.nthb.kibooz.ui.components.GuruTab
import com.nthb.kibooz.ui.components.KiboozGuruScaffold
import com.nthb.kibooz.ui.components.KiboozTopBar
import com.nthb.kibooz.ui.components.plainCard
import com.nthb.kibooz.ui.theme.KiboozTheme
import kotlin.math.roundToInt

private val ChartCardWidth = 320.dp
private val ChartCardHeight = 220.dp
private val PillShape = RoundedCornerShape(14.dp)
private val FieldShape = RoundedCornerShape(16.dp)
private val TableShape = RoundedCornerShape(16.dp)

/** Titik warna di depan tiap baris legenda donat, berurutan seperti di layar XML. */
private val LegendDots = listOf(
    Emotion.SENANG to "🟡",
    Emotion.BINGUNG to "🟠",
    Emotion.SEDIH to "🔵",
    Emotion.MARAH to "🔴"
)

/** Yang dilakukan layar ini. [onSlice] dipanggil saat satu irisan donat disentuh. */
internal data class StatistikMoodActions(
    val onBack: () -> Unit,
    val onTab: (GuruTab) -> Unit,
    val onScan: () -> Unit,
    val onPickClass: () -> Unit,
    val onSlice: (Emotion, Float) -> Unit
)

/** Isi tabel siswa. Pesan kosong tidak tampil selagi daftar masih dimuat. */
internal sealed interface StudentTable {
    data class Rows(val students: List<ClassStudent>) : StudentTable
    data class Empty(@StringRes val message: Int) : StudentTable
    data object Hidden : StudentTable
}

/** Menyaring siswa dengan nama yang diketik. Yang kosong dibedakan, belum ada siswa di kelas atau tidak ada yang cocok. */
internal fun studentTable(students: List<ClassStudent>, query: String, loading: Boolean): StudentTable {
    val shown = students.filter { it.fullName.contains(query.trim(), ignoreCase = true) }
    return when {
        shown.isNotEmpty() -> StudentTable.Rows(shown)
        loading -> StudentTable.Hidden
        else -> StudentTable.Empty(
            if (students.isEmpty()) R.string.stat_belum_ada_siswa else R.string.stat_siswa_tidak_ditemukan
        )
    }
}

/** Satu baris legenda, misalnya "🟡 Senang (45%)". */
internal fun legendText(dot: String, emotion: Emotion, percentages: Map<Emotion, Float>): String =
    "$dot ${emotion.displayName()} (${percentages.getValue(emotion).roundToInt()}%)"

/**
 * Statistik mood kelas untuk Guru. Tampilannya sama dengan layar XML, dan semua data tetap dari [MoodStatsViewModel].
 * Tiga grafik tetap `View` yang sama dengan sebelumnya, yang dibungkus `AndroidView`.
 */
@Composable
internal fun StatistikMoodScreen(
    state: MoodStatsState,
    snackbarHostState: SnackbarHostState,
    actions: StatistikMoodActions
) {
    var query by rememberSaveable { mutableStateOf("") }
    KiboozGuruScaffold(selected = GuruTab.STATS, onTab = actions.onTab, onScan = actions.onScan) {
        Box(Modifier.fillMaxSize().background(colorResource(R.color.kibooz_background))) {
            Column(Modifier.fillMaxSize()) {
                KiboozTopBar(title = stringResource(R.string.stat_judul), onBack = actions.onBack)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 48.dp)
                ) {
                    ClassSwitcher(state, actions.onPickClass)
                    ChartRow(state, actions.onSlice)
                    ScanHeader(actions.onScan)
                    SearchField(query) { query = it }
                    StudentTableCard(studentTable(state.students, query, state.loading))
                }
            }
            SnackbarHost(snackbarHostState, Modifier.align(Alignment.BottomCenter))
        }
    }
}

@Composable
private fun ClassSwitcher(state: MoodStatsState, onClick: () -> Unit) {
    val activeClass = resolveSelectedClass(state.classes, state.selectedClassId)
    val fallbackName = state.className
    val label = when {
        activeClass != null -> stringResource(R.string.guru_kelas_ringkas, activeClass.name, activeClass.totalStudents)
        !fallbackName.isNullOrBlank() -> fallbackName
        else -> return
    }
    ClassSwitcherCard(label = label, canSwitch = state.classes.size > 1, onClick = onClick)
}

@Composable
private fun ChartRow(state: MoodStatsState, onSlice: (Emotion, Float) -> Unit) {
    Row(
        Modifier
            .padding(top = 4.dp)
            .horizontalScroll(rememberScrollState())
            .padding(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 12.dp)
    ) {
        ChartCard(R.string.stat_kartu_hari_ini, Modifier.padding(end = 14.dp)) { TodayCard(state.today, onSlice) }
        ChartCard(R.string.stat_kartu_mingguan, Modifier.padding(end = 14.dp)) { WeeklyChart(state.weekly) }
        ChartCard(R.string.stat_kartu_bulanan) { MonthlyChart(state.monthly) }
    }
}

@Composable
private fun ChartCard(@StringRes title: Int, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.size(ChartCardWidth, ChartCardHeight).plainCard(radius = 24.dp, elevation = 4.dp).padding(16.dp)) {
        Text(
            text = stringResource(title),
            color = colorResource(R.color.kibooz_text_primary),
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold
        )
        content()
    }
}

@Composable
private fun ColumnScope.TodayCard(today: DailyMoodDistribution?, onSlice: (Emotion, Float) -> Unit) {
    // Tanpa data hari ini, donat dan legendanya tampil kosong, bukan hilang
    val distribution = today ?: remember { DailyMoodDistribution(0, 0, 0, 0) }
    val percentages = remember(distribution) { MoodChartMath.percentages(distribution) }
    Row(Modifier.weight(1f).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        AndroidView(
            factory = { context -> DonutMoodChartView(context) },
            update = { view ->
                view.onSliceSelected = onSlice
                if (view.tag != distribution) {
                    view.tag = distribution
                    view.setDistribution(distribution)
                }
            },
            modifier = Modifier.size(120.dp)
        )
        Column(Modifier.padding(start = 16.dp)) {
            LegendDots.forEachIndexed { index, (emotion, dot) ->
                Text(
                    text = legendText(dot, emotion, percentages),
                    modifier = Modifier.padding(top = if (index == 0) 0.dp else 4.dp),
                    color = colorResource(R.color.kibooz_text_primary),
                    fontSize = 12.sp
                )
            }
        }
    }
}

@Composable
private fun ColumnScope.WeeklyChart(points: List<WeeklyPoint>) {
    AndroidView(
        factory = { context -> WeeklyLineChartView(context) },
        update = { view ->
            if (view.tag != points) {
                view.tag = points
                view.setData(points)
            }
        },
        modifier = Modifier.weight(1f).fillMaxWidth().padding(top = 8.dp)
    )
}

@Composable
private fun ColumnScope.MonthlyChart(counts: List<MonthlyCount>) {
    AndroidView(
        factory = { context -> MonthlyBarChartView(context) },
        update = { view ->
            if (view.tag != counts) {
                view.tag = counts
                view.setData(counts)
            }
        },
        modifier = Modifier.weight(1f).fillMaxWidth().padding(top = 8.dp)
    )
}

@Composable
private fun ScanHeader(onScan: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 20.dp, top = 12.dp, end = 20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(R.string.stat_hasil_scan),
            modifier = Modifier.weight(1f),
            color = colorResource(R.color.kibooz_text_primary),
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold
        )
        Row(
            modifier = Modifier
                .clip(PillShape)
                .background(colorResource(R.color.kibooz_lavender))
                .clickable(role = Role.Button, onClick = onScan)
                .padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(painter = painterResource(R.drawable.ic_refresh), contentDescription = null, modifier = Modifier.size(14.dp))
            Text(
                text = stringResource(R.string.stat_scan_ulang),
                modifier = Modifier.padding(start = 4.dp),
                color = colorResource(R.color.kibooz_primary_purple),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun SearchField(query: String, onQuery: (String) -> Unit) {
    val hint = stringResource(R.string.stat_cari_siswa)
    val muted = colorResource(R.color.kibooz_text_muted)
    val textStyle = MaterialTheme.typography.bodyLarge.copy(
        color = colorResource(R.color.kibooz_text_primary),
        fontSize = 13.sp
    )
    Row(
        modifier = Modifier
            .padding(start = 20.dp, top = 16.dp, end = 20.dp)
            .fillMaxWidth()
            .height(48.dp)
            .background(Color.White, FieldShape)
            .border(1.5.dp, colorResource(R.color.kibooz_border), FieldShape)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Image(painter = painterResource(R.drawable.ic_search), contentDescription = null, modifier = Modifier.size(20.dp))
        BasicTextField(
            value = query,
            onValueChange = onQuery,
            modifier = Modifier.weight(1f).fillMaxHeight().padding(start = 8.dp).semantics { contentDescription = hint },
            textStyle = textStyle,
            singleLine = true,
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            decorationBox = { innerField ->
                Box(Modifier.fillMaxHeight(), contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) Text(hint, color = muted, style = textStyle)
                    innerField()
                }
            }
        )
    }
}

@Composable
private fun StudentTableCard(table: StudentTable) {
    Column(
        Modifier
            .padding(start = 20.dp, top = 16.dp, end = 20.dp, bottom = 8.dp)
            .fillMaxWidth()
            .plainCard(radius = 16.dp, elevation = 4.dp)
            .clip(TableShape)
    ) {
        TableHeader()
        when (table) {
            is StudentTable.Rows -> {
                // Satu gambar untuk semua baris, supaya tiap baris tidak mengurai berkas yang sama sendiri
                val avatar = painterResource(R.drawable.img_avatar_siswa)
                table.students.forEachIndexed { index, student -> StudentRow(index + 1, student, avatar) }
            }
            is StudentTable.Empty -> EmptyRow(table.message)
            StudentTable.Hidden -> Unit
        }
    }
}

@Composable
private fun TableHeader() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .background(colorResource(R.color.kibooz_primary_purple))
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        HeaderCell(R.string.stat_kolom_no, Modifier.width(32.dp))
        HeaderCell(R.string.stat_kolom_foto, Modifier.width(48.dp))
        HeaderCell(R.string.stat_kolom_nama, Modifier.weight(1f))
        HeaderCell(R.string.stat_kolom_mood, Modifier.width(120.dp), TextAlign.Center)
    }
}

@Composable
private fun HeaderCell(@StringRes text: Int, modifier: Modifier, align: TextAlign = TextAlign.Start) {
    Text(
        text = stringResource(text),
        modifier = modifier,
        color = Color.White,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        textAlign = align
    )
}

@Composable
private fun StudentRow(number: Int, student: ClassStudent, avatar: Painter) {
    val mood = student.todayMood?.let { "${it.emoji()} ${it.displayName()}" } ?: stringResource(R.string.mood_belum_dicatat)
    Column {
        Row(
            modifier = Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RowText(number.toString(), Modifier.width(32.dp))
            Image(
                painter = avatar,
                contentDescription = null,
                modifier = Modifier.size(32.dp).clip(CircleShape),
                contentScale = ContentScale.Crop
            )
            RowText(student.fullName, Modifier.weight(1f).padding(start = 16.dp), ellipsize = true)
            RowText(mood, Modifier.width(120.dp), TextAlign.Center)
        }
        RowDivider()
    }
}

@Composable
private fun EmptyRow(@StringRes message: Int) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RowText(stringResource(message), Modifier.weight(1f), TextAlign.Center, ellipsize = true)
        }
        RowDivider()
    }
}

@Composable
private fun RowText(
    text: String,
    modifier: Modifier,
    align: TextAlign = TextAlign.Start,
    ellipsize: Boolean = false
) {
    Text(
        text = text,
        modifier = modifier,
        color = colorResource(R.color.kibooz_text_primary),
        fontSize = 13.sp,
        textAlign = align,
        maxLines = if (ellipsize) 1 else Int.MAX_VALUE,
        overflow = if (ellipsize) TextOverflow.Ellipsis else TextOverflow.Clip
    )
}

@Composable
private fun RowDivider() {
    Box(Modifier.fillMaxWidth().height(1.dp).background(colorResource(R.color.kibooz_border)))
}

private val NoActions = StatistikMoodActions({}, {}, {}, {}, { _, _ -> })

private val SampleStudents = listOf(
    ClassStudent("s1", "Rani Pratama", "0012345678", null, 120, 400, 1, Emotion.SENANG),
    ClassStudent("s2", "Budi Santoso", "0012345679", null, 90, 380, 2, null)
)

@Preview(showBackground = true, heightDp = 900)
@Composable
private fun StatistikMoodPreview() {
    KiboozTheme {
        StatistikMoodScreen(
            state = MoodStatsState(
                loading = false,
                className = "Kelas 1A",
                today = DailyMoodDistribution(senang = 6, sedih = 1, marah = 0, bingung = 2),
                weekly = listOf(WeeklyPoint("Senin", 60), WeeklyPoint("Selasa", 72)),
                monthly = listOf(MonthlyCount(Emotion.SENANG, 12), MonthlyCount(Emotion.SEDIH, 3)),
                students = SampleStudents
            ),
            snackbarHostState = SnackbarHostState(),
            actions = NoActions
        )
    }
}

@Preview(showBackground = true, heightDp = 900)
@Composable
private fun StatistikMoodEmptyPreview() {
    KiboozTheme {
        StatistikMoodScreen(
            state = MoodStatsState(loading = false, className = "Kelas 1A"),
            snackbarHostState = SnackbarHostState(),
            actions = NoActions
        )
    }
}
