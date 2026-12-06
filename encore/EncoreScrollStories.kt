package com.music.bitchord.ui.replay.year

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.music.bitchord.data.stats.RankedEntry
import com.music.bitchord.data.stats.RankedSong
import com.music.bitchord.data.stats.ReplayMonthSummary
import kotlinx.coroutines.launch
import java.time.format.TextStyle as DateTextStyle
import java.util.Locale
import kotlin.math.abs

/**
 * Encore Highlight Reel.
 *
 * Each item is a separate, full-screen 9:16 composition inside a vertical
 * snapping pager. There is no continuous tall column, timed auto-advance,
 * tap-to-next surface, or horizontal story navigation.
 */
@Composable
fun EncoreScrollStories(
    year: ReplayYear,
    onClose: () -> Unit,
    onShare: (YearSlide) -> Unit,
    onShareSelection: (List<YearSlide>) -> Unit,
) {
    val order = remember {
        listOf(
            YearSlide.OPENER,
            YearSlide.CLOCK,
            YearSlide.MINUTES,
            YearSlide.ARTIST_REVEAL,
            YearSlide.TOP_ARTISTS,
            YearSlide.MONTHS,
            YearSlide.SONG_REVEAL,
            YearSlide.TOP_SONGS,
            YearSlide.ALBUMS,
            YearSlide.DISCOVERY,
            YearSlide.SUMMARY,
        )
    }
    val slides = remember(year) {
        order.filter { slide ->
            when (slide) {
                YearSlide.OPENER, YearSlide.CLOCK, YearSlide.MINUTES,
                YearSlide.SUMMARY, YearSlide.DISCOVERY -> true
                YearSlide.ARTIST_REVEAL, YearSlide.TOP_ARTISTS ->
                    year.data.summary.artists.isNotEmpty()
                YearSlide.MONTHS -> year.data.monthSummaries.isNotEmpty()
                YearSlide.SONG_REVEAL, YearSlide.TOP_SONGS ->
                    year.data.summary.songs.isNotEmpty()
                YearSlide.ALBUMS -> year.data.summary.albums.isNotEmpty()
                else -> slide in year.slides
            }
        }
    }
    val pagerState = rememberPagerState(pageCount = { slides.size + 1 })
    val scope = rememberCoroutineScope()
    val selectedShareSlides = remember { mutableStateListOf<YearSlide>() }
    val currentSlide = slides.getOrNull(pagerState.currentPage) ?: YearSlide.OPENER

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        VerticalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
            pageSpacing = 0.dp,
            contentPadding = PaddingValues(0.dp),
            beyondViewportPageCount = 1,
            key = { page -> slides.getOrNull(page)?.name ?: "empty" },
        ) { page ->
            val distance = (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
            if (page < slides.size) {
                val slide = slides[page]
                EncoreStoryScene(
                    year = year,
                    slide = slide,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val distanceAbs = abs(distance)
                            alpha = (1f - distanceAbs * 0.34f).coerceIn(0.56f, 1f)
                            translationY = distance * size.height * 0.045f
                            scaleX = 1f - distanceAbs * 0.018f
                            scaleY = 1f - distanceAbs * 0.018f
                        },
                    active = abs(distance) < 0.5f,
                    onGetStarted = {
                        scope.launch {
                            pagerState.animateScrollToPage((page + 1).coerceAtMost(slides.size))
                        }
                    },
                )
            } else {
                EncoreSharePickerScene(
                    year = year,
                    slides = slides,
                    selected = selectedShareSlides,
                    modifier = Modifier.fillMaxSize(),
                    onShareSelection = { onShareSelection(selectedShareSlides.toList()) },
                )
            }
        }

        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StoryControl(Icons.Rounded.Close, "Close Encore", onClose)
            Spacer(Modifier.weight(1f))
            if (pagerState.currentPage < slides.size) {
                StoryControl(Icons.Rounded.IosShare, "Share this Encore card") {
                    onShare(currentSlide)
                }
            }
        }

        // Slim right-edge markers communicate the number of individual scenes,
        // like a reel's progress rail, without turning the story into a tall page.
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            (0 until slides.size + 1).forEach { index ->
                Box(
                    Modifier
                        .width(3.dp)
                        .height(if (index == pagerState.currentPage) 18.dp else 6.dp)
                        .clip(CircleShape)
                        .background(
                            if (index == pagerState.currentPage) Color.White
                            else Color.White.copy(alpha = 0.34f),
                        ),
                )
            }
        }

        Text(
            "${pagerState.currentPage + 1} / ${slides.size + 1}",
            color = Color.White.copy(alpha = 0.58f),
            fontSize = 9.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.2.sp,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 18.dp, bottom = 9.dp),
        )
    }
}

@Composable
private fun EncoreSharePickerScene(
    year: ReplayYear,
    slides: List<YearSlide>,
    selected: MutableList<YearSlide>,
    modifier: Modifier = Modifier,
    onShareSelection: () -> Unit,
) {
    Column(
        modifier = modifier
            .background(Color(0xFF28131F))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(top = 54.dp, bottom = 22.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(
            Modifier.padding(horizontal = 22.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Text("PODIUM AIR  •  ENCORE ’${year.year.toString().takeLast(2)}",
                color = Color.White.copy(alpha = 0.58f), fontSize = 9.sp,
                fontWeight = FontWeight.Bold, letterSpacing = 1.3.sp)
            Text("Share your year in music.",
                color = Color.White, fontSize = 23.sp, lineHeight = 27.sp,
                fontWeight = FontWeight.Bold)
            Text("Select up to 6 cards.",
                color = Color.White.copy(alpha = 0.65f), fontSize = 12.sp)
        }

        LazyRow(
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(9.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            itemsIndexed(slides, key = { _, slide -> slide.name }) { _, slide ->
                val isSelected = slide in selected
                Box(
                    Modifier
                        .width(126.dp)
                        .aspectRatio(9f / 16f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF33242D))
                        .clickable {
                            if (isSelected) selected.remove(slide)
                            else if (selected.size < 6) selected.add(slide)
                        },
                ) {
                    EncoreStoryScene(
                        year = year,
                        slide = slide,
                        modifier = Modifier.fillMaxSize(),
                        active = true,
                    )
                    Box(
                        Modifier.align(Alignment.TopEnd).padding(7.dp)
                            .size(22.dp).clip(CircleShape)
                            .background(if (isSelected) Color(0xFFB94B62) else Color.Black.copy(alpha = 0.55f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isSelected) {
                            Icon(Icons.Rounded.Check, contentDescription = "Selected",
                                tint = Color.White, modifier = Modifier.size(14.dp))
                        }
                    }
                    if (isSelected) {
                        Box(Modifier.fillMaxSize().border(2.dp, Color(0xFFD88B98), RoundedCornerShape(10.dp)))
                    }
                }
            }
        }

        Column(Modifier.padding(horizontal = 22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("${selected.size} of 6 selected",
                color = Color.White.copy(alpha = 0.62f), fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold)
            Row(
                Modifier.fillMaxWidth()
                    .clip(CircleShape)
                    .background(if (selected.isNotEmpty()) Color(0xFFB54A60) else Color.White.copy(alpha = 0.15f))
                    .clickable(enabled = selected.isNotEmpty(), onClick = onShareSelection)
                    .padding(vertical = 14.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.IosShare, contentDescription = null, tint = Color.White,
                    modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text("SHARE IMAGE", color = Color.White, fontSize = 11.sp,
                    fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
            }
            Text("SHARE VIDEO",
                color = Color.White.copy(alpha = 0.28f), fontSize = 10.sp,
                fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp,
                modifier = Modifier.align(Alignment.CenterHorizontally))
        }
    }
}

/**
 * One exportable story card. The same composable is used in the reel and in
 * the Share sheet's 9:16 image capture, so the exported card is the card seen.
 */
@Composable
fun EncoreStoryScene(
    year: ReplayYear,
    slide: YearSlide,
    modifier: Modifier = Modifier,
    active: Boolean = true,
    onGetStarted: (() -> Unit)? = null,
) {
    val reveal by animateFloatAsState(
        targetValue = if (active) 1f else 0.92f,
        animationSpec = tween(260),
        label = "encore-scene-reveal",
    )
    val summary = year.data.summary
    val topArtist = summary.artists.firstOrNull()
    val topSong = summary.songs.firstOrNull()
    val topAlbum = summary.albums.firstOrNull()
    val genres = summary.genres.take(5)
    val months = year.data.monthSummaries

    val background = when (slide) {
        YearSlide.OPENER -> Color(0xFF09090B)
        YearSlide.MINUTES -> Color(0xFFE9E8E6)
        YearSlide.ARTIST_REVEAL, YearSlide.TOP_ARTISTS -> Color(0xFF351014)
        YearSlide.MONTHS -> Color(0xFFE56F79)
        YearSlide.SONG_REVEAL, YearSlide.TOP_SONGS -> Color(0xFF712B9D)
        YearSlide.ALBUMS -> Color(0xFF51251E)
        YearSlide.GENRES -> Color(0xFF34261D)
        YearSlide.BUSIEST_DAY -> Color(0xFF182E43)
        YearSlide.CLOCK -> Color(0xFF182A3C)
        YearSlide.DISCOVERY -> Color(0xFF4B236A)
        YearSlide.SUMMARY -> Color(0xFF7A2633)
    }

    Box(
        modifier = modifier
            .background(background)
            .graphicsLayer {
                alpha = reveal
                scaleX = 0.985f + reveal * 0.015f
                scaleY = 0.985f + reveal * 0.015f
            },
    ) {
        when (slide) {
            YearSlide.OPENER -> EncoreOpenerScene(year, onGetStarted)
            YearSlide.MINUTES -> EncoreMinutesScene(year)
            YearSlide.ARTIST_REVEAL -> EncoreArtistRevealScene(year)
            YearSlide.TOP_ARTISTS -> EncoreTopArtistsScene(year)
            YearSlide.MONTHS -> EncoreMonthsScene(year, months)
            YearSlide.SONG_REVEAL -> EncoreSongRevealScene(year)
            YearSlide.TOP_SONGS -> EncoreTopSongsScene(year)
            YearSlide.ALBUMS -> EncoreAlbumsScene(year)
            YearSlide.GENRES -> EncoreGenresScene(year, genres)
            YearSlide.BUSIEST_DAY -> EncoreBusiestDayScene(year)
            YearSlide.CLOCK -> EncoreClockScene(year)
            YearSlide.DISCOVERY -> EncoreDiscoveryScene(year)
            YearSlide.SUMMARY -> EncoreSummaryScene(year)
        }
    }
}

@Composable
private fun EncoreOpenerScene(year: ReplayYear, onGetStarted: (() -> Unit)?) {
    val images = listOfNotNull(
        year.data.summary.artists.firstOrNull()?.artworkUrl,
        year.data.summary.songs.firstOrNull()?.song?.thumbnailUrl,
        year.data.summary.albums.firstOrNull()?.artworkUrl,
    )
    Column(
        Modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 54.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("PODIUM AIR", color = Color.White.copy(alpha = 0.7f), fontSize = 10.sp,
                fontWeight = FontWeight.Bold, letterSpacing = 2.1.sp)
            Spacer(Modifier.weight(1f))
            Text("ENCORE ’${year.year.toString().takeLast(2)}", color = Color.White,
                fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
        }
        Row(
            Modifier.fillMaxWidth().height(280.dp).clip(RoundedCornerShape(20.dp)),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            images.forEachIndexed { index, image ->
                AsyncImage(
                    model = image,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.weight(if (index == 1) 1.24f else 1f).fillMaxHeight(),
                )
            }
            if (images.isEmpty()) {
                Box(Modifier.fillMaxSize().background(Color(0xFF211F23)))
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(
                "Welcome to your",
                color = Color.White.copy(alpha = 0.76f),
                fontSize = 26.sp,
                lineHeight = 30.sp,
                fontWeight = FontWeight.Medium,
            )
            Text(
                "Encore ’${year.year.toString().takeLast(2)}",
                color = Color.White,
                fontSize = 40.sp,
                lineHeight = 42.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-1.4).sp,
            )
            Row(
                Modifier
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.12f))
                    .clickable { onGetStarted?.invoke() }
                    .padding(horizontal = 18.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("GET STARTED", color = Color.White, fontSize = 11.sp,
                    fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                Spacer(Modifier.width(8.dp))
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.White,
                    modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun EncoreMinutesScene(year: ReplayYear) {
    val summary = year.data.summary
    val minutes = summary.minutes
    val topArtist = summary.artists.firstOrNull()?.title ?: "your favourite artists"
    val genreLine = summary.genres.take(3).joinToString(", ") { it.title }
    Column(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFFE9E8E6), Color(0xFFC9C9CA))))
            .padding(horizontal = 26.dp, vertical = 62.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Text("YOUR ${year.year}", color = Color(0xFF343238), fontSize = 12.sp,
            fontWeight = FontWeight.Bold, letterSpacing = 1.7.sp)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(formatStoryNumber(minutes), color = Color(0xFF111115),
                fontSize = 64.sp, lineHeight = 67.sp,
                fontWeight = FontWeight.Black, letterSpacing = (-3).sp)
            Text("minutes of music.", color = Color(0xFF27252A),
                fontSize = 27.sp, lineHeight = 30.sp, fontWeight = FontWeight.SemiBold)
            Text(
                "That’s about ${formatStoryNumber(minutes / 365L)} minutes a day, all year long. $topArtist led the way and became your all-time favourite.",
                color = Color(0xFF39373C), fontSize = 17.sp, lineHeight = 24.sp,
                fontWeight = FontWeight.Medium,
            )
            if (genreLine.isNotBlank()) {
                Text("Your soundtrack: $genreLine.", color = Color(0xFF39373C),
                    fontSize = 15.sp, lineHeight = 21.sp)
            }
        }
        Text("PODIUM ENCORE ’${year.year.toString().takeLast(2)}",
            color = Color(0xFF47444A), fontSize = 10.sp,
            fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
    }
}

@Composable
private fun EncoreArtistRevealScene(year: ReplayYear) {
    val artist = year.data.summary.artists.firstOrNull()
    val images = listOf(
        artist?.artworkUrl,
        year.data.summary.songs.firstOrNull()?.song?.thumbnailUrl,
        year.data.summary.albums.firstOrNull()?.artworkUrl,
        year.data.summary.songs.getOrNull(1)?.song?.thumbnailUrl,
    )
    Column(
        Modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 52.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Text("TOP ARTIST", color = Color.White.copy(alpha = 0.72f), fontSize = 11.sp,
            fontWeight = FontWeight.Bold, letterSpacing = 1.8.sp)
        EncoreArtworkMosaic(images, Modifier.fillMaxWidth().weight(1f))
        Text(
            artist?.title ?: "Your top artist",
            color = Color.White, fontSize = 38.sp, lineHeight = 40.sp,
            fontWeight = FontWeight.Black, letterSpacing = (-1.4).sp,
        )
    }
}

@Composable
private fun EncoreTopArtistsScene(year: ReplayYear) {
    val summary = year.data.summary
    val artist = summary.artists.firstOrNull()
    Column(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF461019), Color(0xFF17090D))))
            .padding(horizontal = 26.dp, vertical = 62.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Text("TOP ARTIST", color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp,
            fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
        Text(
            "${artist?.title ?: "Your top artist"} rose to #1 out of ${summary.distinctArtists} artists, with ${formatStoryNumber(artist?.ms ?: 0L)} minutes of listening.",
            color = Color.White, fontSize = 29.sp, lineHeight = 36.sp,
            fontWeight = FontWeight.Medium, letterSpacing = (-0.7).sp,
        )
        Text("PODIUM ENCORE ’${year.year.toString().takeLast(2)}",
            color = Color.White.copy(alpha = 0.58f), fontSize = 9.sp,
            fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
    }
}

@Composable
private fun EncoreMonthsScene(year: ReplayYear, months: List<ReplayMonthSummary>) {
    val rows = months.take(8)
    Column(
        Modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 54.dp),
        verticalArrangement = Arrangement.spacedBy(11.dp),
    ) {
        Text("YOUR TOP ARTIST BY MONTH", color = Color.White, fontSize = 11.sp,
            fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
        Text("A year in chapters.", color = Color.White, fontSize = 28.sp,
            fontWeight = FontWeight.Black, letterSpacing = (-0.8).sp)
        rows.forEach { month ->
            val artist = month.summary.artists.firstOrNull() ?: return@forEach
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(month.month.month.getDisplayName(DateTextStyle.SHORT, Locale.getDefault()).uppercase(),
                    color = Color.White.copy(alpha = 0.75f), fontSize = 10.sp,
                    fontWeight = FontWeight.Bold, modifier = Modifier.width(42.dp))
                if (!artist.artworkUrl.isNullOrBlank()) {
                    AsyncImage(model = artist.artworkUrl, contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(36.dp).clip(CircleShape))
                } else {
                    Box(Modifier.size(36.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.14f)))
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(artist.title, color = Color.White, fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${artist.plays} plays", color = Color.White.copy(alpha = 0.52f), fontSize = 10.sp)
                }
            }
        }
        Spacer(Modifier.weight(1f))
        Text("EVERY MONTH HAD ITS OWN SOUND", color = Color.White.copy(alpha = 0.52f),
            fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
    }
}

@Composable
private fun EncoreSongRevealScene(year: ReplayYear) {
    val ranked = year.data.summary.songs.firstOrNull()
    val artist = year.data.summary.artists.firstOrNull()
    val album = year.data.summary.albums.firstOrNull()
    val images = listOf(
        ranked?.song?.thumbnailUrl,
        artist?.artworkUrl,
        album?.artworkUrl,
        year.data.summary.songs.getOrNull(1)?.song?.thumbnailUrl,
    )
    Column(
        Modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 52.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Text("TOP SONG", color = Color.White.copy(alpha = 0.78f), fontSize = 11.sp,
            fontWeight = FontWeight.Bold, letterSpacing = 1.8.sp)
        EncoreArtworkMosaic(images, Modifier.fillMaxWidth().weight(1f))
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(ranked?.song?.title ?: "Your most-played song", color = Color.White,
                fontSize = 30.sp, lineHeight = 34.sp, fontWeight = FontWeight.Black,
                letterSpacing = (-0.9).sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(ranked?.song?.artist.orEmpty(), color = Color.White.copy(alpha = 0.7f),
                fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun EncoreTopSongsScene(year: ReplayYear) {
    val summary = year.data.summary
    val top = summary.songs.firstOrNull()
    val month = top?.let { ranked ->
        year.data.monthSummaries.maxByOrNull { entry ->
            entry.summary.songs.firstOrNull { it.song.videoId == ranked.song.videoId }?.plays ?: 0
        }?.takeIf { entry ->
            (entry.summary.songs.firstOrNull { it.song.videoId == ranked.song.videoId }?.plays ?: 0) > 0
        }?.month?.month?.getDisplayName(DateTextStyle.FULL, Locale.getDefault())
    }
    val monthLine = month?.let { "It was the sound of your $it." }.orEmpty()
    Column(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF712B9D), Color(0xFF301344))))
            .padding(horizontal = 26.dp, vertical = 62.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Text("TOP SONG", color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp,
            fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
        Text(
            "“${top?.song?.title ?: "Your top song"}” had ${top?.plays ?: 0} plays, making it your most played out of ${summary.distinctSongs} songs. $monthLine",
            color = Color.White, fontSize = 27.sp, lineHeight = 35.sp,
            fontWeight = FontWeight.Medium, letterSpacing = (-0.5).sp,
        )
        Text("PODIUM ENCORE ’${year.year.toString().takeLast(2)}",
            color = Color.White.copy(alpha = 0.58f), fontSize = 9.sp,
            fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
    }
}

@Composable
private fun EncoreAlbumsScene(year: ReplayYear) {
    val summary = year.data.summary
    val album = summary.albums.firstOrNull()
    val song = summary.songs.firstOrNull()?.song
    val images = listOf(album?.artworkUrl, song?.thumbnailUrl,
        summary.songs.getOrNull(1)?.song?.thumbnailUrl, summary.albums.getOrNull(1)?.artworkUrl)
    Column(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF51251E), Color(0xFF1B0D0A))))
            .padding(horizontal = 22.dp, vertical = 52.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Text("TOP ALBUM", color = Color.White.copy(alpha = 0.72f), fontSize = 11.sp,
            fontWeight = FontWeight.Bold, letterSpacing = 1.7.sp)
        EncoreArtworkMosaic(images, Modifier.fillMaxWidth().weight(1f))
        Text(
            "${album?.title ?: "Your top album"} by ${album?.subtitle ?: "your favourite artist"} claimed the top spot out of ${summary.distinctAlbums} albums, at ${formatStoryNumber(album?.ms ?: 0L)} minutes. ${song?.title?.let { "You played “$it” on loop." }.orEmpty()}",
            color = Color.White, fontSize = 20.sp, lineHeight = 27.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun EncoreGenresScene(year: ReplayYear, genres: List<RankedEntry>) {
    Column(Modifier.fillMaxSize().padding(horizontal = 26.dp, vertical = 62.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("YOUR SOUNDTRACK", color = Color.White.copy(alpha = 0.68f), fontSize = 11.sp,
            fontWeight = FontWeight.Bold, letterSpacing = 1.8.sp)
        Spacer(Modifier.height(16.dp))
        genres.forEachIndexed { index, genre ->
            Text(
                genre.title,
                color = Color.White.copy(alpha = 1f - index * 0.11f),
                fontSize = when (index) { 0 -> 38.sp; 1 -> 31.sp; else -> 25.sp },
                lineHeight = when (index) { 0 -> 42.sp; 1 -> 35.sp; else -> 29.sp },
                fontWeight = if (index == 0) FontWeight.Black else FontWeight.SemiBold,
                letterSpacing = (-0.8).sp,
            )
        }
        Spacer(Modifier.weight(1f))
        Text("THE GENRES THAT FOLLOWED YOU THROUGH ${year.year}",
            color = Color.White.copy(alpha = 0.55f), fontSize = 9.sp,
            fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
    }
}

@Composable
private fun EncoreBusiestDayScene(year: ReplayYear) {
    val date = year.data.summary.busiestDay
    val song = year.data.busiestDaySong
    Column(Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 58.dp),
        verticalArrangement = Arrangement.SpaceBetween) {
        Text("YOUR BIGGEST LISTENING DAY", color = Color.White.copy(alpha = 0.7f),
            fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
        if (!song?.thumbnailUrl.isNullOrBlank()) {
            AsyncImage(model = song?.thumbnailUrl, contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(18.dp)))
        } else {
            Spacer(Modifier.weight(1f))
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(date ?: "Your busiest day", color = Color.White, fontSize = 31.sp,
                fontWeight = FontWeight.Black)
            Text("${formatStoryNumber(year.data.summary.busiestDayMs / 60_000)} minutes of music.",
                color = Color.White.copy(alpha = 0.82f), fontSize = 17.sp)
            Text(song?.title.orEmpty(), color = Color.White, fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun EncoreClockScene(year: ReplayYear) {
    val images = listOf(
        year.data.summary.artists.firstOrNull()?.artworkUrl,
        year.data.summary.songs.firstOrNull()?.song?.thumbnailUrl,
        year.data.summary.albums.firstOrNull()?.artworkUrl,
        year.data.summary.songs.getOrNull(1)?.song?.thumbnailUrl,
    )
    Box(Modifier.fillMaxSize().background(Color(0xFF08080A))) {
        EncoreArtworkMosaic(images, Modifier.fillMaxSize().alpha(0.58f))
        Column(
            Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 68.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("PODIUM AIR  •  ENCORE", color = Color.White.copy(alpha = 0.75f),
                fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.8.sp)
            Text(
                year.year.toString(),
                color = Color.White,
                fontSize = 104.sp,
                lineHeight = 108.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-7).sp,
            )
            Text("YOUR YEAR IN MUSIC", color = Color.White.copy(alpha = 0.78f),
                fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.7.sp)
        }
    }
}

@Composable
private fun EncoreDiscoveryScene(year: ReplayYear) {
    val summary = year.data.summary
    val images = buildList {
        add(summary.artists.firstOrNull()?.artworkUrl)
        summary.songs.take(5).forEach { add(it.song.thumbnailUrl) }
        summary.albums.take(2).forEach { add(it.artworkUrl) }
    }
    Column(
        Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 52.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Text("THE YEAR, IN YOUR OWN FRAME", color = Color.White.copy(alpha = 0.8f),
            fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
        EncoreArtworkMosaic(images, Modifier.fillMaxWidth().weight(1f))
        Text("Every play made a memory.", color = Color.White, fontSize = 28.sp,
            lineHeight = 32.sp, fontWeight = FontWeight.Black, letterSpacing = (-0.8).sp)
    }
}

@Composable
private fun EncoreSummaryScene(year: ReplayYear) {
    val summary = year.data.summary
    val artist = summary.artists.firstOrNull()
    val album = summary.albums.firstOrNull()
    val song = summary.songs.firstOrNull()?.song
    val images = listOf(artist?.artworkUrl, album?.artworkUrl, song?.thumbnailUrl,
        summary.songs.getOrNull(1)?.song?.thumbnailUrl)
    Box(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF9C3E47), Color(0xFF54202D), Color(0xFF160C15)))),
    ) {
        EncoreArtworkMosaic(images, Modifier.fillMaxSize().alpha(0.34f))
        Column(
            Modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 54.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("YOUR ${year.year}", color = Color.White, fontSize = 10.sp,
                fontWeight = FontWeight.Bold, letterSpacing = 1.8.sp)
            Text(
                "${year.year}\n${year.year}\n${year.year}",
                color = Color.White.copy(alpha = 0.11f), fontSize = 74.sp,
                lineHeight = 70.sp, fontWeight = FontWeight.Black, letterSpacing = (-4).sp,
            )
            Column(verticalArrangement = Arrangement.spacedBy(13.dp)) {
                Text("Your ${year.year}", color = Color.White, fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold)
                EncoreSummaryRow("TOP ARTIST", artist?.title, artist?.artworkUrl)
                EncoreSummaryRow("TOP ALBUM", album?.title, album?.artworkUrl)
                EncoreSummaryRow("TOP SONG", song?.title, song?.thumbnailUrl)
            }
            Text("PODIUM AIR  •  ENCORE ’${year.year.toString().takeLast(2)}",
                color = Color.White.copy(alpha = 0.7f), fontSize = 9.sp,
                fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
        }
    }
}

@Composable
private fun EncoreArtworkMosaic(images: List<String?>, modifier: Modifier = Modifier) {
    val tiles = images.filterNotNull().filter { it.isNotBlank() }.take(4)
    val fallback = Color(0xFF211F23)
    Column(
        modifier = modifier.clip(RoundedCornerShape(18.dp)),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            for (index in 0..1) {
                val url = tiles.getOrNull(index)
                Box(Modifier.weight(1f).fillMaxHeight().background(fallback)) {
                    if (url != null) {
                        AsyncImage(model = url, contentDescription = null,
                            contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    }
                }
            }
        }
        Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            for (index in 2..3) {
                val url = tiles.getOrNull(index)
                Box(Modifier.weight(1f).fillMaxHeight().background(fallback)) {
                    if (url != null) {
                        AsyncImage(model = url, contentDescription = null,
                            contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    }
                }
            }
        }
    }
}

@Composable
private fun EncoreSummaryRow(label: String, value: String?, artwork: String?) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (!artwork.isNullOrBlank()) {
            AsyncImage(model = artwork, contentDescription = null, contentScale = ContentScale.Crop,
                modifier = Modifier.size(56.dp).clip(RoundedCornerShape(7.dp)))
        } else {
            Box(Modifier.size(56.dp).clip(RoundedCornerShape(7.dp)).background(Color.White.copy(alpha = 0.12f)))
        }
        Spacer(Modifier.width(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(label, color = Color.White.copy(alpha = 0.58f), fontSize = 9.sp,
                fontWeight = FontWeight.Bold, letterSpacing = 1.3.sp)
            Text(value ?: "Not enough listening data yet", color = Color.White,
                fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun EncoreRankedRow(
    rank: Int,
    title: String,
    subtitle: String?,
    artwork: String?,
    metric: String,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(rank.toString(), color = Color.White.copy(alpha = 0.65f), fontSize = 14.sp,
            fontWeight = FontWeight.Bold, modifier = Modifier.width(25.dp))
        if (!artwork.isNullOrBlank()) {
            AsyncImage(model = artwork, contentDescription = null, contentScale = ContentScale.Crop,
                modifier = Modifier.size(48.dp).clip(RoundedCornerShape(7.dp)))
        } else {
            Box(Modifier.size(48.dp).clip(RoundedCornerShape(7.dp)).background(Color.White.copy(alpha = 0.12f)))
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle.orEmpty(), color = Color.White.copy(alpha = 0.56f), fontSize = 10.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(metric, color = Color.White.copy(alpha = 0.7f), fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun StoryControl(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    onClick: () -> Unit,
) {
    Box(
        Modifier.size(38.dp).clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.28f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = description, tint = Color.White, modifier = Modifier.size(19.dp))
    }
}

private fun formatStoryNumber(value: Long): String = "%,d".format(Locale.getDefault(), value)
