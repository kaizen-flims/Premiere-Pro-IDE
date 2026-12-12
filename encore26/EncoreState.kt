package com.music.bitchord.ui.replay.year

import androidx.compose.runtime.*
import androidx.compose.ui.geometry.Rect
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.stats.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

internal class EncoreState {
    var home by mutableStateOf<ReplayYearData?>(null)
    var years by mutableStateOf(emptyList<Int>())
    var opened by mutableStateOf(false)
    var origin = Rect.Zero
    var phase = 0f
    val card: @Composable () -> Unit = {
        home?.let { EncoreHome(this, it) }
    }
}

@Composable
internal fun rememberEncore(active: Boolean): EncoreState {
    val state = remember { EncoreState() }
    val revision by ListeningStats.peerRevision.collectAsState()
    LaunchedEffect(active, state.opened, revision) {
        if (!active || state.opened) return@LaunchedEffect
        // Freeze while viewing the dashboard. Refresh after a return to Home
        // and occasionally while the player continues beneath the feed.
        do {
            val years = withContext(Dispatchers.IO) {
                ListeningStats.allMonths().map { it.year }.distinct().sortedDescending()
            }
            val latest = years.firstOrNull() ?: LocalDate.now().year
            state.years = years.ifEmpty { listOf(latest) }
            state.home = ListeningStats.year(latest)
            delay(90_000L)
        } while (true)
    }
    return state
}

internal fun Long.countText(): String = String.format(Locale.US, "%,d", this)
internal fun Long.minutesText() = when {
    this in 1L..59_999L -> "less than a minute"
    this / 60_000L == 1L -> "1 minute"
    else -> (this / 60_000L).countText() + " minutes"
}
internal fun Int.playsText() = if (this == 1) "1 play" else "${toLong().countText()} plays"
internal fun Int.shortYear() = "’" + toString().takeLast(2)
internal val YearMonth.shortName: String get() = format(DateTimeFormatter.ofPattern("MMM", Locale.US))
internal val ReplaySummary.caption: String get() {
    val names = artists.take(4).map { it.title }
    if (names.isEmpty()) return "Your year in music"
    return names.joinToString(", ") + if (artists.size > 4) ", and more" else ""
}

internal data class Milestone(val minutes: Long, val day: LocalDate)

// Only dated listening can establish the date on which a ring filled.
internal fun milestones(days: Map<String, Long>): List<Milestone> {
    val rows = mutableListOf<Milestone>()
    var total = 0L
    var target = 100L
    for ((key, ms) in days.toSortedMap()) {
        val date = runCatching { LocalDate.parse(key) }.getOrNull() ?: continue
        total += ms.coerceAtLeast(0)
        while (target <= total / 60_000 && target <= 525_000) {
            rows += Milestone(target, date)
            target = when (target) {
                100L -> 500L
                500L -> 1_000L
                1_000L -> 2_500L
                else -> target + 2_500L
            }
        }
    }
    return rows.asReversed()
}

internal enum class Moment(val durationMs: Long, val title: String, val tone: Int) {
    YEAR(7100, "Your year", 0xff898989.toInt()),
    ARTIST(5700, "Top Artist", 0xff4a1815.toInt()),
    MONTHS(5200, "Top Artist by Month", 0xffe57768.toInt()),
    SONG(7300, "Top Song", 0xffa93778.toInt()),
    ALBUM(6000, "Top Album", 0xff833d34.toInt()),
    RECAP(9300, "Your highlights", 0xff71362c.toInt()),
    OUTRO(3700, "Share your year", 0xffff8323.toInt())
}

internal class Highlights(val year: ReplayYearData, val month: YearMonth?) {
    val stats = month?.let { year.monthSummaries[it] } ?: year.summary
    val label = month?.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.US)) ?: year.year.toString()
    val months = year.monthSummaries.entries.mapNotNull { (date, summary) ->
        summary.artists.firstOrNull()?.let { date.shortName to it }
    }
    val milestones = milestones(year.dayMs)
    val artist = stats.artists.firstOrNull()
    val song = stats.songs.firstOrNull()
    val album = stats.albums.firstOrNull()
    val scenes = buildList {
        add(Moment.YEAR)
        if (artist != null) add(Moment.ARTIST)
        if (month == null && months.isNotEmpty()) add(Moment.MONTHS)
        if (song != null) add(Moment.SONG)
        if (album != null) add(Moment.ALBUM)
        add(Moment.RECAP)
        add(Moment.OUTRO)
    }
    val cards = scenes.dropLast(1)
    val covers = stats.songs.take(7).mapNotNull { it.song.thumbnailUrl }
    val portraits = stats.artists.take(5).mapNotNull { it.artworkUrl }
    val albums = stats.albums.take(5).mapNotNull { it.artworkUrl }
    val images = (covers + portraits + albums + months.mapNotNull { it.second.artworkUrl }).distinct()
    private val daily = stats.minutes / (month?.lengthOfMonth() ?: java.time.Year.of(year.year).length())
    val listeningLine = "You listened for ${stats.totalMs.minutesText()}." +
        if (daily > 0) " That’s ${(daily * 60_000L).minutesText()} a day." else ""
    val queue = stats.songs.map { it.song }
    fun clip(scene: Moment): Song? {
        val candidate = when (scene) {
            Moment.ARTIST -> queue.find { ListeningStats.primaryArtist(it.artist) == artist?.title }
            Moment.ALBUM -> queue.find { it.albumName == album?.title }
            Moment.SONG, Moment.RECAP -> song?.song
            else -> queue.getOrNull(scene.ordinal + 1)
        }
        return candidate ?: song?.song
    }
}

internal const val OPEN_MS = 2_500

// The backdrop fills first. The header and dashboard settle in overlapping
// windows of the same reversible clock, with no hard cut between phases.
internal fun openingStep(time: Float, start: Float, end: Float): Float {
    val x = ((time - start) / (end - start)).coerceIn(0f, 1f)
    return x*x*(3f-2f*x)
}

internal fun dashboardReveal(time: Float) = openingStep(time,.56f,1f)

internal fun revealFrame(current: Float, deltaNs: Long, scene: Moment): Float =
    (current + deltaNs.coerceIn(0L,100_000_000L)/1_000_000f/scene.durationMs).coerceIn(0f,1f)

// Relative stage positions, shared by the pager and the export renderer.
internal fun rowReveal(t: Float, index: Int, count: Int): Float {
    val start = if (count <= 1) 0f else .46f * index / (count-1)
    return openingStep(t,start,start+.52f)
}

internal fun pageScale(offset: Float): Float =
    1f-.048f*openingStep(kotlin.math.abs(offset),0f,1f)
