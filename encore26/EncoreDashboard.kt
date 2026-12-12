package com.music.bitchord.ui.replay.year

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import coil3.compose.AsyncImage
import com.music.bitchord.R
import com.music.bitchord.ui.components.liquidGlass
import com.music.bitchord.ui.components.backdrop.backdrops.LayerBackdrop
import com.music.bitchord.ui.components.backdrop.backdrops.layerBackdrop
import com.music.bitchord.ui.components.backdrop.backdrops.rememberLayerBackdrop
import com.music.bitchord.data.model.artworkAt
import com.music.bitchord.data.stats.ListeningStats
import com.music.bitchord.data.stats.RankedEntry
import com.music.bitchord.data.stats.ReplayYearData
import kotlinx.coroutines.launch
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

internal val ink = Color(0xff1f1f1f)
internal val sub = Color.White.copy(alpha = .66f)
internal val glass = Color.Black.copy(alpha = .34f)
internal val face = FontFamily(Font(R.font.sf_pro_display_regular),
    Font(R.font.sf_pro_display_semibold, FontWeight.SemiBold),
    Font(R.font.sf_pro_display_bold, FontWeight.Bold))
private val rounded = RoundedCornerShape(12.dp)

// Only read a sibling's recorded pixels. The feed isn't the backdrop of a reel.
@Composable
internal fun rememberEncoreLens(): LayerBackdrop? {
    val material = LocalPodiumMaterial.current
    val low by com.music.bitchord.data.settings.AppSettings.glassPerformance.collectAsState()
    return if (material.blur && !low) rememberLayerBackdrop() else null
}

internal fun Modifier.recordEncore(source: LayerBackdrop?): Modifier =
    if (source == null) this else layerBackdrop(source)

@Composable
internal fun Modifier.encoreLens(source: LayerBackdrop? = null): Modifier =
    if (source != null) clip(CircleShape).liquidGlass(CircleShape,glass,source)
    else clip(CircleShape).podiumFill(CircleShape,glass,0f)


@Composable
internal fun Label(str: String, size: Float, modifier: Modifier = Modifier, color: Color = Color.White,
                   bold: Boolean = true, lines: Int = 1, center: Boolean = false) {
    Text(str, modifier, color = color, fontFamily = face, fontSize = size.sp,
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
        maxLines = lines, overflow = TextOverflow.Ellipsis, lineHeight = (size*1.16f).sp,
        textAlign = if (center) TextAlign.Center else TextAlign.Start)
}

@Composable
private fun Cover(url: String?, modifier: Modifier) {
    Box(modifier.background(Color(0xff343234)), contentAlignment = Alignment.Center) {
        if (url.isNullOrEmpty()) Icon(Icons.Rounded.MusicNote, null, Modifier.fillMaxSize(.4f), tint = sub)
        else AsyncImage(url.artworkAt(540), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
}

@Composable
internal fun EncoreDashboard(
    highlights: Highlights, years: List<Int>, onYear: (ReplayYearData) -> Unit,
    onMonth: (YearMonth?) -> Unit, onReel: () -> Unit, onShare: () -> Unit,
    onPlay: (Int) -> Unit, onBack: () -> Unit
) {
    val h = highlights
    val year = h.year.year
    val stats = h.stats
    var expanded by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    BoxWithConstraints(Modifier.fillMaxSize().background(ink)) {
        val w = maxWidth
        val gutter = w*.059f
        val heading = (w.value*.041f).coerceIn(16f, 24f)
        val title = (w.value*.079f).coerceIn(24f, 50f)
        val glowSource = rememberEncoreLens()
        Canvas(Modifier.fillMaxWidth().height(w*.72f).recordEncore(glowSource).background(ink)) {
            drawRect(Brush.radialGradient(listOf(Color(0xffec8e13), Color(0xa1f6a600), Color.Transparent),
                Offset(size.width*.86f, 0f), size.width*.61f))
        }
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            Row(Modifier.fillMaxWidth().height(w*.25f).padding(horizontal = gutter),
                verticalAlignment = Alignment.CenterVertically) {
                // Header letters and logo are drawn in the window overlay.
                Spacer(Modifier.weight(1f).height(48.dp)
                    .semantics { contentDescription = "Encore $year" }
                    .clickable(onClickLabel = "Back", onClick = onBack))
                Box {
                    Row(Modifier.encoreLens(glowSource).clickable { expanded = true }
                        .height(w*.084f).padding(horizontal = w*.03f), verticalAlignment = Alignment.CenterVertically) {
                        Label(year.toString(), heading)
                        Icon(Icons.Rounded.ExpandMore, null, Modifier.size(w*.05f), tint = Color.White)
                    }
                    DropdownMenu(expanded, { expanded = false }) {
                        years.forEach { option ->
                            DropdownMenuItem(text = { Text(option.toString()) }, onClick = {
                                expanded = false
                                if (!loading) scope.launch {
                                    loading = true
                                    try { onYear(ListeningStats.year(option)) } finally { loading = false }
                                }
                            })
                        }
                    }
                }
                Spacer(Modifier.width(w*.027f))
                Box(Modifier.size(w*.084f).encoreLens(glowSource)
                    .clickable(enabled = !stats.isEmpty, onClickLabel = "Share Encore", onClick = onShare),
                    contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.IosShare, "Share Encore", Modifier.size(w*.047f), tint = Color.White)
                }
            }
            key(year) {
                LazyRow(Modifier.fillMaxWidth().height(w*.112f), contentPadding = PaddingValues(horizontal = gutter),
                    horizontalArrangement = Arrangement.spacedBy(w*.045f), verticalAlignment = Alignment.CenterVertically) {
                    items(listOf<YearMonth?>(null) + h.year.monthSummaries.keys) { m ->
                        Label(m?.shortName ?: year.toString(), heading,
                            Modifier.clip(CircleShape).clickable { onMonth(m) }
                                .then(if (h.month == m) Modifier.podiumFill(CircleShape,glass) else Modifier)
                                .padding(horizontal = 10.dp,vertical = 8.dp),
                            if (h.month == m) Color.White else sub)
                    }
                }
            }
            if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            key(year, h.month) {
                LazyColumn(Modifier.fillMaxSize().podiumEnter(PodiumOpen.Page), contentPadding = PaddingValues(top = w*.064f, bottom = 54.dp)) {
                    item {
                        val native: @Composable () -> Unit = {
                            val phase = amberPhase()
                            val hero = rememberEncoreLens()
                            Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(rounded)
                                .clickable(enabled = !stats.isEmpty, onClick = onReel), contentAlignment = Alignment.Center) {
                                Canvas(Modifier.matchParentSize().recordEncore(hero)) {
                                    drawContext.canvas.nativeCanvas.amber(size.width, size.height, phase.value, false)
                                }
                                Column(Modifier.padding(horizontal = w*.055f), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Label(when {
                                        stats.isEmpty -> "Play music to start your Encore."
                                        h.month == null -> "Encore your year in music."
                                        else -> "Encore your month in music."
                                    }, title, lines = 3, center = true)
                                    if (!stats.isEmpty) {
                                        Spacer(Modifier.height(w*.044f))
                                        Row(Modifier.podiumTouch().encoreLens(hero)
                                            .padding(horizontal = w*.045f, vertical = w*.014f),
                                            verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Rounded.PlayArrow, null, Modifier.size(w*.043f), tint = Color.White)
                                            Spacer(Modifier.width(4.dp))
                                            Label("Highlight Reel", heading)
                                        }
                                    }
                                }
                            }
                        }
                        val bounds = Modifier.padding(horizontal = gutter).fillMaxWidth().aspectRatio(1f).clip(rounded)
                        if (stats.isEmpty) Box(bounds) { native() }
                        else KitControl(KitSpec("hero", listOf(
                            if (h.month == null) "Encore your year in music." else "Encore your month in music.",
                            "Highlight Reel"), 0f), bounds, { onReel() }, native)
                    }
                    if (stats.isEmpty) return@LazyColumn
                    if (stats.artists.isNotEmpty()) item {
                        Chart("Your Top Artists of ${h.label}", stats.artists, w, true)
                    }
                    item { SongChart(h, w, false, onPlay) }
                    if (stats.albums.isNotEmpty()) item { Chart("Your Top Albums of ${h.label}", stats.albums, w) }
                    if (stats.playlists.isNotEmpty()) item { Chart("Your Top Playlists of ${h.label}", stats.playlists, w) }
                    if (stats.genres.isNotEmpty()) item {
                        Heading("Your Top Genres of ${h.label}", w)
                        Column(Modifier.padding(horizontal = gutter).fillMaxWidth().clip(rounded)
                            .background(Brush.linearGradient(listOf(Color(0xffef891a), Color(0xff832a23),
                                Color(0xff292929), Color(0xff282828), Color(0xff805516))))
                            .padding(w*.045f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            stats.genres.take(5).forEachIndexed { i, genre ->
                                Label(genre.title, title, color = Color.White.copy(alpha = 1f-i*.13f))
                            }
                        }
                    }
                    if (h.month == null) {
                        val artists = h.months.map { (label, row) -> row.copy(subtitle = label) }
                        if (artists.isNotEmpty()) item { Chart("Your Top Artists by Month", artists, w, monthly = true, circles = true) }
                        if (h.year.monthTops.isNotEmpty()) item { SongChart(h, w, true, onPlay) }
                        val albums = h.year.monthSummaries.mapNotNull { (m, s) ->
                            s.albums.firstOrNull()?.copy(subtitle = m.shortName)
                        }
                        if (albums.isNotEmpty()) item { Chart("Your Top Albums by Month", albums, w, monthly = true) }
                        if (h.milestones.isNotEmpty()) item {
                            Heading("Your Milestones", w)
                            LazyRow(contentPadding = PaddingValues(horizontal = gutter),
                                horizontalArrangement = Arrangement.spacedBy(w*.026f)) {
                                items(h.milestones) { ring -> MilestoneCard(ring, w) }
                            }
                        }
                    }
                    item {
                        Heading("Encore Your Top Songs of ${h.label}", w)
                        val phase = amberPhase()
                        val res = androidx.compose.ui.platform.LocalContext.current.resources
                        val bold = remember { res.getFont(R.font.sf_pro_display_semibold) }
                        val regular = remember { res.getFont(R.font.sf_pro_display_regular) }
                        val caption = stats.caption
                        Canvas(Modifier.padding(horizontal = gutter).fillMaxWidth().aspectRatio(.75f).clip(RoundedCornerShape(3))
                            .clickable(onClickLabel = "Play top songs") { onPlay(0) }) {
                            val c = drawContext.canvas.nativeCanvas
                            c.amber(size.width, size.height, phase.value, true)
                            c.lettering(android.graphics.RectF(0f,0f,size.width,size.height),size.width,0f,0f,
                                year,bold,regular,caption)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Heading(text: String, w: Dp, show: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().then(if (show != null) Modifier.clickable(onClick = show) else Modifier)
        .padding(start = w*.059f, end = w*.059f, top = w*.08f, bottom = w*.032f),
        verticalAlignment = Alignment.CenterVertically) {
        Label(text, (w.value*.041f).coerceIn(16f,24f), Modifier.weight(1f, false), lines = 2)
        if (show != null) Icon(Icons.Rounded.ChevronRight, null, Modifier.size(20.dp), tint = sub)
    }
}

@Composable
private fun Chart(title: String, rows: List<RankedEntry>, w: Dp, artists: Boolean = false,
                  monthly: Boolean = false, circles: Boolean = false) {
    var all by remember { mutableStateOf(false) }
    Heading(title, w) { all = true }
    LazyRow(contentPadding = PaddingValues(horizontal = w*.059f), horizontalArrangement = Arrangement.spacedBy(w*.026f)) {
        items(rows.size.coerceAtMost(if (monthly) 12 else 10)) { i ->
            val entry = rows[i]
            Column(Modifier.width(w * if (artists) .462f else .337f).clickable { all = true },
                horizontalAlignment = if (circles) Alignment.CenterHorizontally else Alignment.Start) {
                if (artists) {
                    Box(Modifier.fillMaxWidth().aspectRatio(.75f).podiumFacet(RoundedCornerShape(10),false).clip(RoundedCornerShape(10))) {
                        Cover(entry.artworkUrl, Modifier.matchParentSize())
                        Box(Modifier.matchParentSize().background(Brush.verticalGradient(
                            listOf(glass,Color.Transparent,Color.Transparent,Color.Black.copy(.92f)))))
                        Label((i+1).toString(), w.value*.10f, Modifier.padding(start = 10.dp, top = 6.dp))
                        Column(Modifier.align(Alignment.BottomCenter).padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            Label(entry.title, 15f, lines = 2, center = true)
                            Label(entry.ms.minutesText(), 12f, color = sub)
                        }
                    }
                } else {
                    Cover(entry.artworkUrl, Modifier.fillMaxWidth().aspectRatio(1f).clip(if (circles) CircleShape else rounded))
                    Spacer(Modifier.height(6.dp))
                    Label(if (monthly) entry.subtitle.orEmpty().uppercase() else (i+1).toString(), 13f, color = if (monthly) sub else Color.White)
                    Label(entry.title, 14f, lines = 2, center = circles)
                    if (!monthly) Label(entry.ms.minutesText(), 12f, color = sub, bold = false)
                }
            }
        }
    }
    if (all) Ranking(title, rows, { all = false }, monthly)
}

@Composable
private fun Ranking(title: String, rows: List<RankedEntry>, dismiss: () -> Unit,
                    monthly: Boolean = false, play: ((Int) -> Unit)? = null) {
    Dialog(onDismissRequest = dismiss) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(.8f).podiumEnter().clip(rounded).podiumFill(rounded,ink,.03f).padding(14.dp)) {
            Label(title, 21f, lines = 2)
            LazyColumn(Modifier.weight(1f)) {
                items(rows.size) { i ->
                    val r = rows[i]
                    Row(Modifier.fillMaxWidth().clickable(enabled = play != null) { dismiss(); play?.invoke(i) }
                        .padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                        Label(if (monthly) r.subtitle.orEmpty() else (i+1).toString(), 13f, Modifier.width(34.dp))
                        Cover(r.artworkUrl, Modifier.size(42.dp).clip(rounded))
                        Column(Modifier.padding(start = 10.dp)) {
                            Label(r.title, 15f)
                            Label(if (play != null) r.plays.playsText() else r.ms.minutesText(), 13f, color = sub)
                        }
                    }
                }
            }
            KitControl(KitSpec("button",listOf("Done"),1f),Modifier.fillMaxWidth().height(56.dp),{ dismiss() }) {
                TextButton(dismiss) { Label("Done", 15f) }
            }
        }
    }
}

@Composable
private fun SongChart(h: Highlights, w: Dp, monthly: Boolean, onPlay: (Int) -> Unit) {
    val title = if (monthly) "Your Top Songs by Month" else "Your Top Songs of ${h.label}"
    var all by remember { mutableStateOf(false) }
    val rows = remember(h, monthly) {
        if (monthly) h.year.monthTops.map { it.song } else h.stats.songs
    }
    fun play(i: Int) {
        val index = if (monthly) h.queue.indexOfFirst { it.videoId == rows[i].song.videoId } else i
        if (index >= 0) onPlay(index)
    }
    Heading(title, w) { all = true }
    val groups = rows.indices.take(if (monthly) 12 else 20).chunked(if (monthly) 3 else 5)
    LazyRow(contentPadding = PaddingValues(horizontal = w*.059f)) {
        items(groups) { group ->
            Column(Modifier.width(w*.65f)) {
                for (i in group) {
                    val row = rows[i]
                    Row(Modifier.fillMaxWidth().clickable { play(i) }.padding(vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Cover(row.song.thumbnailUrl, Modifier.size(w*.098f).clip(RoundedCornerShape(5.dp)))
                        if (!monthly) Label((i+1).toString(), 14f, Modifier.padding(horizontal = 8.dp))
                        Column(Modifier.padding(start = 4.dp, end = 12.dp)) {
                            if (monthly) Label(h.year.monthTops[i].month.shortName.uppercase(), 11f, color = sub)
                            Label(row.song.title, 14f)
                            if (!monthly) Label("${row.song.artist} · ${row.plays.playsText()}", 12f, color = sub, bold = false)
                        }
                    }
                }
            }
        }
    }
    if (all) Ranking(title, rows.mapIndexed { i, r ->
        RankedEntry(r.song.title, if (monthly) h.year.monthTops[i].month.shortName else null,
            r.song.thumbnailUrl, null, r.ms, r.plays)
    }, { all = false }, monthly, ::play)
}

@Composable
private fun MilestoneCard(ring: Milestone, w: Dp) {
    Column(Modifier.width(w*.46f).clip(rounded).podiumFill(rounded,Color(0xff191919))
        .border(1.dp, Color(0xff313131), rounded).padding(vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        val hue = ((ring.minutes/2500*73+210)%360).toFloat()
        val accent = Color.hsv(hue, .6f, 1f)
        Box(Modifier.size(w*.36f), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val r = size.width*.44f
                val brush = Brush.sweepGradient(listOf(accent,Color.White,Color(0xff4148e0),accent))
                drawCircle(Brush.radialGradient(listOf(Color.Black, Color(0xff12152a),accent.copy(.6f))), r)
                drawCircle(brush, r, style = Stroke(r*.075f))
                repeat(48) { i ->
                    val a = Math.PI*i/24
                    val v = Offset(kotlin.math.cos(a).toFloat(), kotlin.math.sin(a).toFloat())
                    drawLine(accent.copy(.45f), center + v*(r*.74f), center + v*(r*.92f), r*.025f)
                }
            }
            Label(ring.minutes.countText(), 21f, color = accent)
        }
        Label("Minutes Listened", 14f)
        Label("Reached " + ring.day.format(DateTimeFormatter.ofPattern("MMMM d", Locale.US)), 12f, color = sub)
    }
}
