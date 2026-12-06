package com.music.bitchord.ui.replay.year

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.lerp
import coil3.compose.AsyncImage
import com.music.bitchord.data.stats.RankedEntry
import com.music.bitchord.data.stats.RankedSong
import com.music.bitchord.data.stats.ReplayMonthSummary
import java.time.format.TextStyle as DateTextStyle
import java.util.Locale

/**
 * The Encore library page: a real listening dashboard with a highlighted
 * Replay entry, ranked shelves, monthly listening and milestones.
 * The scroll composition follows the Apple Music Replay reference recording.
 */
@Composable
fun EncoreLandingPage(
    year: ReplayYear,
    onClose: () -> Unit,
    onEnterReplay: () -> Unit,
    playOpeningTransition: Boolean = true,
) {
    val opening = remember(year.year) { Animatable(if (playOpeningTransition) 0f else 1f) }
    LaunchedEffect(year.year, playOpeningTransition) {
        if (playOpeningTransition) {
            opening.snapTo(0f)
            opening.animateTo(1f, tween(1_180, easing = FastOutSlowInEasing))
        } else {
            opening.snapTo(1f)
        }
    }
    val revealPage = ((opening.value - 0.68f) / 0.32f).coerceIn(0f, 1f)
    val summary = year.data.summary
    val months = year.data.monthTops
    val monthly = year.data.monthSummaries

    BoxWithConstraints(
        modifier = Modifier.fillMaxSize().background(Color(0xFF09090B)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .alpha(revealPage)
                .verticalScroll(rememberScrollState()),
        ) {
        Row(
            Modifier.fillMaxWidth().padding(start = 22.dp, end = 18.dp, top = 18.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Replay", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Box(
                Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.10f))
                    .border(1.dp, Color.White.copy(alpha = 0.12f), CircleShape)
                    .padding(horizontal = 12.dp, vertical = 7.dp),
            ) {
                Text(year.year.toString(), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(10.dp))
            Box(
                Modifier.size(36.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.09f))
                    .clickable(onClick = onClose),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Close, contentDescription = "Close Encore", tint = Color.White, modifier = Modifier.size(19.dp))
            }
        }

        // Month labels are data-driven. A horizontal strip gives the page the
        // same compact time-navigation rhythm as the reference Replay page.
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 22.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            itemsIndexed(months, key = { _, entry -> entry.month.toString() }) { index, entry ->
                val selected = index == months.lastIndex
                Text(
                    entry.month.month.getDisplayName(DateTextStyle.SHORT, Locale.getDefault()),
                    color = if (selected) Color.White else Color.White.copy(alpha = 0.43f),
                    fontSize = 12.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            }
        }

        EncoreHighlightCard(year = year, onClick = onEnterReplay)

        if (summary.artists.isNotEmpty()) {
            EncoreShelfTitle("Your Top Artists of ${year.year}")
            LazyRow(
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 22.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                itemsIndexed(summary.artists.take(10), key = { index, item -> "${index}-${item.title}" }) { index, artist ->
                    EncoreArtistCard(index + 1, artist)
                }
            }
            Spacer(Modifier.height(26.dp))
        }

        if (summary.songs.isNotEmpty()) {
            EncoreShelfTitle("Your Top Songs of ${year.year}")
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 22.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                EncoreSongColumn(summary.songs.take(5), 1, Modifier.weight(1f))
                EncoreSongColumn(summary.songs.drop(5).take(5), 6, Modifier.weight(1f))
            }
            Spacer(Modifier.height(28.dp))
        }

        if (summary.albums.isNotEmpty()) {
            EncoreShelfTitle("Your Top Albums of ${year.year}")
            LazyRow(
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 22.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                itemsIndexed(summary.albums.take(10), key = { index, item -> "${index}-${item.title}" }) { index, album ->
                    EncoreAlbumCard(index + 1, album)
                }
            }
            Spacer(Modifier.height(28.dp))
        }

        if (summary.genres.isNotEmpty()) {
            EncoreShelfTitle("Your Top Genres of ${year.year}")
            EncoreGenrePanel(summary.genres.take(5))
            Spacer(Modifier.height(28.dp))
        }

        if (monthly.isNotEmpty()) {
            EncoreShelfTitle("Your Top Artists by Month")
            LazyRow(
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 22.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                itemsIndexed(monthly, key = { _, entry -> entry.month.toString() }) { _, entry ->
                    EncoreMonthlyArtistCard(entry)
                }
            }
            Spacer(Modifier.height(28.dp))

            EncoreShelfTitle("Your Top Songs by Month")
            LazyRow(
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 22.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                itemsIndexed(monthly, key = { _, entry -> entry.month.toString() }) { _, entry ->
                    EncoreMonthlySongCard(entry)
                }
            }
            Spacer(Modifier.height(28.dp))

            EncoreShelfTitle("Your Top Albums by Month")
            LazyRow(
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 22.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                itemsIndexed(monthly, key = { _, entry -> entry.month.toString() }) { _, entry ->
                    EncoreMonthlyAlbumCard(entry)
                }
            }
            Spacer(Modifier.height(28.dp))
        } else if (months.isNotEmpty()) {
            EncoreShelfTitle("Your Top Songs by Month")
            LazyRow(
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 22.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                itemsIndexed(months, key = { _, entry -> entry.month.toString() }) { _, entry ->
                    EncoreMonthCard(entry)
                }
            }
            Spacer(Modifier.height(28.dp))
        }

        EncoreShelfTitle("Your Milestones")
        EncoreMilestones(summary.minutes)
        Spacer(Modifier.height(30.dp))

        EncoreShelfTitle("Replay Your Top Songs of ${year.year}")
        EncoreYearPoster(
            year = year,
            minutes = summary.minutes,
            artists = summary.artists.take(3).map { it.title },
        )
        Spacer(Modifier.height(34.dp))
        Text(
            "Your year in music, collected in Encore.",
            color = Color.White.copy(alpha = 0.35f),
            fontSize = 11.sp,
            modifier = Modifier.align(Alignment.CenterHorizontally).padding(bottom = 30.dp),
        )
        }

        if (opening.value < 0.999f) {
            EncoreOpeningMorph(
                year = year,
                progress = opening.value,
                modifier = Modifier.fillMaxSize().alpha(1f - revealPage),
            )
        }
    }
}

@Composable
private fun EncoreOpeningMorph(
    year: ReplayYear,
    progress: Float,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier) {
        val p = progress.coerceIn(0f, 1f)
        val compactWidth = maxWidth - 48.dp
        val compactHeight = compactWidth / 1.72f
        val width = lerp(compactWidth, maxWidth, p)
        val height = lerp(compactHeight, maxHeight, p)
        val top = lerp(maxHeight * 0.168f, 0.dp, p)
        val corner = lerp(28.dp, 0.dp, p)

        Box(
            Modifier
                .align(Alignment.TopCenter)
                .offset(y = top)
                .size(width = width, height = height)
                .clip(RoundedCornerShape(corner))
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFFFFA51A), Color(0xFFFF8814), Color(0xFFB85A12)),
                    ),
                ),
        ) {
            val artwork = year.data.summary.songs.firstOrNull()?.song?.thumbnailUrl
            if (!artwork.isNullOrBlank()) {
                AsyncImage(
                    model = artwork,
                    contentDescription = null,
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(0.48f)
                        .align(Alignment.Center)
                        .alpha(1f - p),
                )
            }

            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Black.copy(alpha = 0.25f * (1f - p)),
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.56f * (1f - p)),
                        ),
                    ),
                ),
            )
            Box(
                Modifier.fillMaxHeight().fillMaxWidth(0.27f)
                    .background(Color.White.copy(alpha = 0.14f * (1f - p))),
            )
            Box(
                Modifier.fillMaxHeight().fillMaxWidth(0.27f).align(Alignment.CenterEnd)
                    .background(Color.White.copy(alpha = 0.34f * (1f - p))),
            )

            Text(
                "PODIUM AIR",
                modifier = Modifier.align(Alignment.TopStart).padding(start = 22.dp, top = 18.dp)
                    .alpha(1f - p),
                color = Color.White.copy(alpha = 0.88f),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp,
            )
            Text(
                "ENCORE",
                modifier = Modifier.align(Alignment.TopStart)
                    .offset(x = 22.dp, y = lerp(height * 0.31f, 62.dp, p)),
                color = Color.White,
                fontSize = lerp(32.sp, 38.sp, p),
                fontWeight = FontWeight.Black,
                letterSpacing = (-1.8).sp,
                maxLines = 1,
            )
            Text(
                "’${year.year.toString().takeLast(2)}",
                modifier = Modifier.align(Alignment.Center).alpha(1f - p),
                color = Color.White.copy(alpha = 0.96f),
                fontSize = 128.sp,
                lineHeight = 128.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-8).sp,
            )
            Text(
                "’${year.year.toString().takeLast(2)}",
                modifier = Modifier.align(Alignment.TopEnd).padding(top = 22.dp, end = 22.dp)
                    .alpha(p),
                color = Color.White,
                fontSize = 25.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-1).sp,
            )
            Text(
                "YOUR YEAR IN MUSIC",
                modifier = Modifier.align(Alignment.BottomStart).padding(start = 22.dp, bottom = 22.dp)
                    .alpha(1f - p),
                color = Color.White.copy(alpha = 0.90f),
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.8.sp,
            )
            EncoreLightTrail(Modifier.fillMaxSize().alpha(p))
        }
    }
}

@Composable
private fun EncoreLightTrail(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val path = Path().apply {
            moveTo(size.width * 0.28f, size.height * 0.37f)
            cubicTo(
                size.width * 0.57f, size.height * 0.38f,
                size.width * 0.77f, size.height * 0.40f,
                size.width * 1.03f, size.height * 0.17f,
            )
        }
        drawPath(
            path = path,
            color = Color(0xFFFF3C55).copy(alpha = 0.40f),
            style = Stroke(width = 20.dp.toPx(), cap = StrokeCap.Round),
        )
        drawPath(
            path = path,
            color = Color.White.copy(alpha = 0.82f),
            style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round),
        )
    }
}

@Composable
private fun EncoreHighlightCard(year: ReplayYear, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 12.dp).aspectRatio(1.62f)
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFFFFB12B), Color(0xFFFF901A), Color(0xFFE85A32), Color(0xFF8E283D)),
                ),
            )
            .clickable(onClick = onClick),
    ) {
        EncoreSwoosh(Modifier.fillMaxSize())
        Column(
            Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                "Replay your year in music.",
                color = Color.White,
                fontSize = 24.sp,
                lineHeight = 27.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.6).sp,
                modifier = Modifier.width(235.dp),
            )
            Row(
                Modifier.clip(CircleShape).background(Color.Black.copy(alpha = 0.23f))
                    .border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape)
                    .padding(horizontal = 13.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(3.dp))
                Text("Highlight Reel", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        Text(
            year.year.toString(),
            color = Color.White.copy(alpha = 0.7f),
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.align(Alignment.BottomEnd).padding(18.dp),
        )
    }
}

@Composable
private fun EncoreSwoosh(modifier: Modifier = Modifier) {
    androidx.compose.foundation.Canvas(modifier) {
        val path = androidx.compose.ui.graphics.Path().apply {
            moveTo(size.width * 0.32f, size.height * 0.74f)
            cubicTo(size.width * 0.57f, size.height * 0.78f, size.width * 0.83f, size.height * 0.63f, size.width * 1.04f, size.height * 0.08f)
        }
        drawPath(path, Color(0xFFFF3A57).copy(alpha = 0.52f), style = androidx.compose.ui.graphics.drawscope.Stroke(width = 17.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round))
        drawPath(path, Color.White.copy(alpha = 0.85f), style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round))
    }
}

@Composable
private fun EncoreShelfTitle(title: String) {
    Text(
        title,
        color = Color.White,
        fontSize = 15.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 22.dp, end = 22.dp, top = 6.dp, bottom = 11.dp),
    )
}

@Composable
private fun EncoreArtistCard(rank: Int, artist: RankedEntry) {
    Column(Modifier.width(142.dp)) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(0.92f).clip(RoundedCornerShape(13.dp))
                .background(Color(0xFF202026)),
        ) {
            if (!artist.artworkUrl.isNullOrBlank()) {
                AsyncImage(
                    model = artist.artworkUrl,
                    contentDescription = artist.title,
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Box(
                Modifier.align(Alignment.TopStart).padding(9.dp)
                    .clip(RoundedCornerShape(6.dp)).background(Color.Black.copy(alpha = 0.56f))
                    .padding(horizontal = 7.dp, vertical = 3.dp),
            ) {
                Text(rank.toString(), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Black)
            }
        }
        Text(artist.title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 8.dp))
        Text("${formatEncoreMinutes(artist.ms)} minutes", color = Color.White.copy(alpha = 0.52f),
            fontSize = 11.sp, maxLines = 1)
    }
}

@Composable
private fun EncoreAlbumCard(rank: Int, album: RankedEntry) {
    Column(Modifier.width(132.dp)) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF202026)),
        ) {
            if (!album.artworkUrl.isNullOrBlank()) {
                AsyncImage(model = album.artworkUrl, contentDescription = album.title,
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop, modifier = Modifier.fillMaxSize())
            }
            Box(
                Modifier.align(Alignment.TopStart).padding(7.dp)
                    .clip(RoundedCornerShape(5.dp)).background(Color.Black.copy(alpha = 0.52f))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            ) { Text(rank.toString(), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
        }
        Text(album.title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 7.dp))
        Text(album.subtitle.orEmpty(), color = Color.White.copy(alpha = 0.48f),
            fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun EncoreSongColumn(songs: List<RankedSong>, firstRank: Int, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        songs.forEachIndexed { index, ranked ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text((firstRank + index).toString(), color = Color.White.copy(alpha = 0.48f),
                    fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(17.dp))
                AsyncImage(
                    model = ranked.song.thumbnailUrl,
                    contentDescription = null,
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    modifier = Modifier.size(39.dp).clip(RoundedCornerShape(6.dp)).background(Color(0xFF25252A)),
                )
                Spacer(Modifier.width(7.dp))
                Column(Modifier.weight(1f)) {
                    Text(ranked.song.title, color = Color.White, fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${ranked.song.artist} · ${ranked.plays} plays",
                        color = Color.White.copy(alpha = 0.48f),
                        fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun EncoreGenrePanel(genres: List<RankedEntry>) {
    Box(
        Modifier.fillMaxWidth().padding(horizontal = 22.dp).clip(RoundedCornerShape(16.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF613A22), Color(0xFF24202A), Color(0xFF15151A))))
            .padding(18.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            genres.forEachIndexed { index, genre ->
                Text(
                    genre.title,
                    color = Color.White.copy(alpha = 1f - index * 0.11f),
                    fontSize = if (index == 0) 23.sp else 18.sp,
                    fontWeight = if (index == 0) FontWeight.Bold else FontWeight.Medium,
                )
            }
        }
    }
}

@Composable
private fun EncoreMonthlyArtistCard(entry: ReplayMonthSummary) {
    val artist = entry.summary.artists.firstOrNull() ?: return
    Column(Modifier.width(144.dp)) {
        Text(entry.month.month.getDisplayName(DateTextStyle.FULL, Locale.getDefault()),
            color = Color.White.copy(alpha = 0.66f), fontSize = 11.sp,
            fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 7.dp))
        Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(50))
            .background(Color(0xFF202026))) {
            if (!artist.artworkUrl.isNullOrBlank()) {
                AsyncImage(model = artist.artworkUrl, contentDescription = artist.title,
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop, modifier = Modifier.fillMaxSize())
            }
        }
        Text(artist.title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 7.dp))
        Text("${formatEncoreMinutes(artist.ms)} minutes", color = Color.White.copy(alpha = 0.48f),
            fontSize = 10.sp, maxLines = 1)
    }
}

@Composable
private fun EncoreMonthlySongCard(entry: ReplayMonthSummary) {
    val song = entry.summary.songs.firstOrNull() ?: return
    Column(Modifier.width(144.dp)) {
        Text(entry.month.month.getDisplayName(DateTextStyle.FULL, Locale.getDefault()),
            color = Color.White.copy(alpha = 0.66f), fontSize = 11.sp,
            fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 7.dp))
        AsyncImage(model = song.song.thumbnailUrl, contentDescription = null,
            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
            modifier = Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF202026)))
        Text(song.song.title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 7.dp))
        Text("${song.plays} plays", color = Color.White.copy(alpha = 0.48f), fontSize = 10.sp)
    }
}

@Composable
private fun EncoreMonthlyAlbumCard(entry: ReplayMonthSummary) {
    val album = entry.summary.albums.firstOrNull() ?: return
    Column(Modifier.width(144.dp)) {
        Text(entry.month.month.getDisplayName(DateTextStyle.FULL, Locale.getDefault()),
            color = Color.White.copy(alpha = 0.66f), fontSize = 11.sp,
            fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 7.dp))
        AsyncImage(model = album.artworkUrl, contentDescription = album.title,
            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
            modifier = Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF202026)))
        Text(album.title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 7.dp))
        Text(album.subtitle.orEmpty(), color = Color.White.copy(alpha = 0.48f), fontSize = 10.sp,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun EncoreMonthCard(entry: com.music.bitchord.data.stats.ReplayMonthTop) {
    Column(Modifier.width(144.dp)) {
        Text(
            entry.month.month.getDisplayName(DateTextStyle.FULL, Locale.getDefault()),
            color = Color.White.copy(alpha = 0.66f),
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 7.dp),
        )
        AsyncImage(
            model = entry.song.song.thumbnailUrl,
            contentDescription = null,
            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
            modifier = Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF202026)),
        )
        Text(entry.song.song.title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 7.dp))
        Text(entry.song.song.artist, color = Color.White.copy(alpha = 0.48f), fontSize = 10.sp,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun EncoreMilestones(minutes: Long) {
    val thresholds = listOf(500L, 1_000L, 2_500L, 5_000L, 7_500L, 10_000L).filter { it <= minutes }.takeLast(5)
    if (thresholds.isEmpty()) {
        Text("Your listening story is just getting started.", color = Color.White.copy(alpha = 0.56f),
            fontSize = 12.sp, modifier = Modifier.padding(horizontal = 22.dp))
    } else {
        LazyRow(
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 22.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            itemsIndexed(thresholds) { _, value ->
                Column(Modifier.width(112.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier.size(92.dp).clip(CircleShape)
                            .background(Brush.linearGradient(listOf(Color(0xFF193C79), Color(0xFF51318A), Color(0xFF102E62))))
                            .border(2.dp, Color(0xFF80A4FF).copy(alpha = 0.64f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(formatEncoreNumber(value), color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Black)
                    }
                    Text("Minutes listened", color = Color.White, fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
                    Text("Milestone reached", color = Color.White.copy(alpha = 0.45f), fontSize = 9.sp)
                }
            }
        }
    }
}

@Composable
private fun EncoreYearPoster(year: ReplayYear, minutes: Long, artists: List<String>) {
    val shape = RoundedCornerShape(18.dp)
    Box(
        Modifier.fillMaxWidth().padding(horizontal = 22.dp).height(204.dp).clip(shape)
            .background(Brush.linearGradient(listOf(Color(0xFFFFB027), Color(0xFFFF7A23), Color(0xFFE44146), Color(0xFF9A2758)))),
    ) {
        EncoreSwoosh(Modifier.fillMaxSize())
        Column(
            Modifier.fillMaxSize().padding(20.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("Replay", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Medium)
            Text("’${year.year.toString().takeLast(2)}", color = Color.White, fontSize = 88.sp,
                lineHeight = 88.sp, fontWeight = FontWeight.Black, letterSpacing = (-5).sp)
            Text(
                listOfNotNull(artists.take(3).takeIf { it.isNotEmpty() }?.joinToString(", "),
                    "${formatEncoreMinutes(minutes)} minutes listened").joinToString(" · "),
                color = Color.White.copy(alpha = 0.80f), fontSize = 10.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun formatEncoreMinutes(value: Long): String = "%,d".format(Locale.getDefault(), value)
private fun formatEncoreNumber(value: Long): String =
    if (value >= 1_000L) "%.1fk".format(Locale.getDefault(), value / 1_000f).replace(".0k", "k")
    else value.toString()
