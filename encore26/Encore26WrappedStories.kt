package com.music.bitchord.ui.replay.year

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.music.bitchord.data.stats.RankedEntry
import com.music.bitchord.data.stats.RankedSong
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlinx.coroutines.delay

private val ENCORE26_CARD_ORDER = listOf(
    YearSlide.OPENER,
    YearSlide.MINUTES,
    YearSlide.TOP_SONGS,
    YearSlide.TOP_ARTISTS,
    YearSlide.ALBUMS,
    YearSlide.CLOCK,
    YearSlide.BUSIEST_DAY,
    YearSlide.DISCOVERY,
    YearSlide.MONTHS,
    YearSlide.SUMMARY,
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ReplayYearStories(
    year: ReplayYear,
    onClose: () -> Unit,
    onShare: (YearSlide) -> Unit,
    paused: Boolean = false,
) {
    val cards = remember(year) {
        ENCORE26_CARD_ORDER.filter { it in year.slides }
            .ifEmpty { listOf(YearSlide.OPENER, YearSlide.MINUTES, YearSlide.SUMMARY) }
    }
    val pagerState = rememberPagerState(pageCount = { cards.size })
    val progress = remember { Animatable(0f) }

    LaunchedEffect(pagerState.currentPage, paused, cards.size) {
        if (paused) return@LaunchedEffect
        progress.snapTo(0f)
        progress.animateTo(1f, animationSpec = tween(durationMillis = 8_500))
        if (pagerState.currentPage < cards.lastIndex) {
            pagerState.animateScrollToPage(pagerState.currentPage + 1)
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().background(Color(0xFF08090D)),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 18.dp, end = 10.dp, top = 12.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "PODIUM ENCORE",
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 2.4.sp,
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = year.year.toString(),
                color = Color.White.copy(alpha = 0.66f),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onClose) {
                Icon(Icons.Rounded.Close, contentDescription = "Close Encore", tint = Color.White)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            cards.forEachIndexed { index, _ ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(3.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.22f)),
                ) {
                    when {
                        index < pagerState.currentPage ->
                            Box(Modifier.fillMaxSize().background(Color.White))
                        index == pagerState.currentPage ->
                            Box(
                                Modifier.fillMaxHeight()
                                    .fillMaxWidth(progress.value.coerceIn(0f, 1f))
                                    .background(Color.White),
                            )
                    }
                }
            }
        }

        HorizontalPager(
            state = pagerState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            key = { cards[it].name },
        ) { page ->
            Encore26CardContent(
                year = year,
                slide = cards[page],
                modifier = Modifier.fillMaxSize(),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "SWIPE TO EXPLORE",
                color = Color.White.copy(alpha = 0.56f),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.8.sp,
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = (pagerState.currentPage + 1).toString() + " / " + cards.size.toString(),
                color = Color.White.copy(alpha = 0.56f),
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.width(12.dp))
            IconButton(onClick = { onShare(cards[pagerState.currentPage]) }) {
                Icon(Icons.Rounded.IosShare, contentDescription = "Share this Encore card", tint = Color.White)
            }
        }
    }
}

@Composable
fun Encore26ShareCard(
    year: ReplayYear,
    slide: YearSlide,
    modifier: Modifier = Modifier,
) {
    Encore26CardContent(year = year, slide = slide, modifier = modifier)
}

@Composable
private fun Encore26CardContent(
    year: ReplayYear,
    slide: YearSlide,
    modifier: Modifier = Modifier,
) {
    val summary = year.data.summary
    val leadArtwork = summary.songs.firstOrNull()?.song?.thumbnailUrl
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .background(Color(0xFF0B0C11)),
    ) {
        if (!leadArtwork.isNullOrBlank()) {
            AsyncImage(
                model = leadArtwork,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().alpha(0.30f),
            )
        }
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to Color(0xAA08090D),
                    0.42f to Color(0xD908090D),
                    1f to Color(0xFF08090D),
                ),
            ),
        )
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "ENCORE '" + year.year.toString().takeLast(2),
                color = Color.White.copy(alpha = 0.74f),
                fontSize = 12.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 2.2.sp,
            )
            when (slide) {
                YearSlide.OPENER -> OpeningCard(year)
                YearSlide.MINUTES -> MinutesCard(year)
                YearSlide.TOP_SONGS -> TopTracksCard(summary.songs)
                YearSlide.TOP_ARTISTS -> TopEntriesCard("ARTISTS THAT STAYED", summary.artists)
                YearSlide.ALBUMS -> TopEntriesCard("ALBUMS ON REPEAT", summary.albums)
                YearSlide.CLOCK -> ClockCard(year)
                YearSlide.BUSIEST_DAY -> BiggestDayCard(year)
                YearSlide.DISCOVERY -> ListeningTypeCard(year)
                YearSlide.MONTHS -> MonthsCard(year)
                YearSlide.SUMMARY -> SummaryCard(year)
                else -> SummaryCard(year)
            }
            Text(
                text = "PODIUM AIR  •  YOUR YEAR IN MUSIC",
                color = Color.White.copy(alpha = 0.48f),
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.6.sp,
            )
        }
    }
}

@Composable
private fun OpeningCard(year: ReplayYear) {
    val summary = year.data.summary
    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Text(
            text = "YOUR YEAR,\nIN SOUND.",
            color = Color.White,
            fontSize = 42.sp,
            lineHeight = 44.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = (-1.8).sp,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            summary.songs.take(4).forEach { ranked ->
                AsyncImage(
                    model = ranked.song.thumbnailUrl,
                    contentDescription = ranked.song.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(12.dp)),
                )
            }
        }
        Text(
            text = summary.distinctSongs.toString() + " tracks  •  " +
                summary.totalPlays.toString() + " plays",
            color = Color.White.copy(alpha = 0.82f),
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun MinutesCard(year: ReplayYear) {
    val summary = year.data.summary
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("TIME WELL HEARD", color = Color.White.copy(alpha = 0.68f), fontSize = 12.sp, letterSpacing = 2.sp)
        Text(
            text = summary.hours.toString(),
            color = Color.White,
            fontSize = 88.sp,
            lineHeight = 90.sp,
            fontWeight = FontWeight.Black,
        )
        Text("HOURS LISTENED", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
        Text(
            text = summary.minutes.toString() + " total minutes across " + summary.distinctSongs.toString() + " tracks",
            color = Color.White.copy(alpha = 0.72f),
            fontSize = 13.sp,
        )
    }
}

@Composable
private fun TopTracksCard(songs: List<RankedSong>) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("YOUR TOP TRACKS", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Black)
        songs.take(5).forEachIndexed { index, ranked ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text((index + 1).toString(), color = Color.White.copy(alpha = 0.55f), fontSize = 16.sp, fontWeight = FontWeight.Bold)
                AsyncImage(
                    model = ranked.song.thumbnailUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(48.dp).clip(RoundedCornerShape(8.dp)),
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(ranked.song.title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(ranked.song.artist, color = Color.White.copy(alpha = 0.65f), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(ranked.plays.toString() + "×", color = Color.White.copy(alpha = 0.82f), fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun TopEntriesCard(title: String, entries: List<RankedEntry>) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(title, color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Black)
        entries.take(5).forEachIndexed { index, entry ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text((index + 1).toString(), color = Color.White.copy(alpha = 0.55f), fontSize = 16.sp, fontWeight = FontWeight.Bold)
                AsyncImage(
                    model = entry.artworkUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(48.dp).clip(RoundedCornerShape(8.dp)),
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(entry.title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(entry.subtitle.orEmpty(), color = Color.White.copy(alpha = 0.65f), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(entry.plays.toString() + "×", color = Color.White.copy(alpha = 0.82f), fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun ClockCard(year: ReplayYear) {
    val hours = year.data.summary.hourOfDay
    val peak = hours.withIndex().maxByOrNull { it.value }?.index
    val label = peak?.let(::hourLabel) ?: "NOT ENOUGH DATA"
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("YOUR LISTENING CLOCK", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Black)
        Text(label, color = Color.White, fontSize = 48.sp, fontWeight = FontWeight.Black)
        Text("Your most active listening hour", color = Color.White.copy(alpha = 0.70f), fontSize = 13.sp)
        Row(
            modifier = Modifier.fillMaxWidth().height(100.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            val max = hours.maxOrNull()?.coerceAtLeast(1L) ?: 1L
            hours.forEachIndexed { index, value ->
                Box(
                    modifier = Modifier.weight(1f).fillMaxHeight((value.toFloat() / max.toFloat()).coerceIn(0.04f, 1f))
                        .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                        .background(if (index == peak) Color.White else Color.White.copy(alpha = 0.30f)),
                )
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("12 AM", color = Color.White.copy(alpha = 0.55f), fontSize = 10.sp)
            Text("12 PM", color = Color.White.copy(alpha = 0.55f), fontSize = 10.sp)
            Text("11 PM", color = Color.White.copy(alpha = 0.55f), fontSize = 10.sp)
        }
    }
}

@Composable
private fun BiggestDayCard(year: ReplayYear) {
    val summary = year.data.summary
    val dateLabel = summary.busiestDay?.let { date ->
        runCatching { LocalDate.parse(date).format(DateTimeFormatter.ofPattern("d MMMM")) }.getOrDefault(date)
    } ?: "YOUR BIGGEST DAY"
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("ONE FOR THE RECORDS", color = Color.White.copy(alpha = 0.68f), fontSize = 12.sp, letterSpacing = 2.sp)
        Text(dateLabel.uppercase(Locale.getDefault()), color = Color.White, fontSize = 34.sp, lineHeight = 38.sp, fontWeight = FontWeight.Black)
        Text(
            listeningTime(summary.busiestDayMs),
            color = Color.White,
            fontSize = 46.sp,
            fontWeight = FontWeight.Black,
        )
        Text("of music on a single day", color = Color.White.copy(alpha = 0.72f), fontSize = 13.sp)
        year.data.busiestDaySong?.let { song ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AsyncImage(
                    model = song.thumbnailUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(54.dp).clip(RoundedCornerShape(10.dp)),
                )
                Column(Modifier.weight(1f)) {
                    Text("THE SOUNDTRACK", color = Color.White.copy(alpha = 0.60f), fontSize = 10.sp, letterSpacing = 1.4.sp)
                    Text(song.title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(song.artist, color = Color.White.copy(alpha = 0.68f), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun ListeningTypeCard(year: ReplayYear) {
    val label = year.personality?.name?.replace('_', ' ') ?: "ALL-DAY LISTENER"
    val supporting = when (year.personality) {
        ListeningPersonality.NIGHT_OWL -> "The late hours had your best soundtrack."
        ListeningPersonality.EARLY_BIRD -> "You found your rhythm before the day got loud."
        ListeningPersonality.GOLDEN_HOUR -> "Your listening came alive around the evening."
        ListeningPersonality.DAYTIME -> "Daylight hours carried your soundtrack."
        ListeningPersonality.ALL_DAY -> "There was no single hour for your music."
        null -> "Your listening was spread across the day."
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("YOUR LISTENING TYPE", color = Color.White.copy(alpha = 0.68f), fontSize = 12.sp, letterSpacing = 2.sp)
        Text(label, color = Color.White, fontSize = 42.sp, lineHeight = 46.sp, fontWeight = FontWeight.Black)
        Text(supporting, color = Color.White.copy(alpha = 0.76f), fontSize = 15.sp)
        Text(
            year.data.summary.distinctArtists.toString() + " artists found their way into your year.",
            color = Color.White.copy(alpha = 0.62f),
            fontSize = 12.sp,
        )
    }
}

@Composable
private fun MonthsCard(year: ReplayYear) {
    val months = year.data.monthSummaries.takeLast(12)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("TWELVE CHAPTERS", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Black)
        if (months.isEmpty()) {
            Text("Your monthly listening chapters will appear as your history grows.", color = Color.White.copy(alpha = 0.72f), fontSize = 13.sp)
        } else {
            months.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    pair.forEach { month ->
                        Column(
                            modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                                .background(Color.White.copy(alpha = 0.10f)).padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Text(month.month.month.getDisplayName(TextStyle.SHORT, Locale.getDefault()).uppercase(Locale.getDefault()),
                                color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Black)
                            Text(listeningTime(month.summary.totalMs), color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            Text(month.summary.songs.firstOrNull()?.song?.title ?: "No top track",
                                color = Color.White.copy(alpha = 0.68f), fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun SummaryCard(year: ReplayYear) {
    val summary = year.data.summary
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("AND THAT WAS YOUR", color = Color.White.copy(alpha = 0.72f), fontSize = 12.sp, letterSpacing = 2.sp)
        Text("ENCORE.", color = Color.White, fontSize = 54.sp, lineHeight = 58.sp, fontWeight = FontWeight.Black)
        Text(
            summary.hours.toString() + " hours. " + summary.totalPlays.toString() + " plays.",
            color = Color.White.copy(alpha = 0.82f),
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MetricTile("TRACKS", summary.distinctSongs.toString(), Modifier.weight(1f))
            MetricTile("ARTISTS", summary.distinctArtists.toString(), Modifier.weight(1f))
            MetricTile("ALBUMS", summary.distinctAlbums.toString(), Modifier.weight(1f))
        }
        Text("See you in the next one.", color = Color.White.copy(alpha = 0.70f), fontSize = 13.sp)
    }
}

@Composable
private fun MetricTile(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.10f)).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(value, color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Black)
        Text(label, color = Color.White.copy(alpha = 0.62f), fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
    }
}

private fun hourLabel(hour: Int): String {
    val value = hour % 24
    val display = when (value % 12) {
        0 -> 12
        else -> value % 12
    }
    return display.toString() + if (value < 12) " AM" else " PM"
}

private fun listeningTime(ms: Long): String {
    val minutes = (ms.coerceAtLeast(0L) / 60_000L)
    val hours = minutes / 60L
    val remainder = minutes % 60L
    return if (hours > 0L) hours.toString() + "h " + remainder.toString() + "m"
    else minutes.toString() + "m"
}
