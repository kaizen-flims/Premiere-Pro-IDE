package com.music.bitchord.ui.replay.year

import com.music.bitchord.data.model.Song
import com.music.bitchord.data.stats.*
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class EncoreTest {
    private val artist = RankedEntry("First",null,"art",null,123456L,3)
    private val song = RankedSong(Song("test","Top song","First","cover"),123456L,3)
    private val base = ReplaySummary(period=ReplayPeriod.THIS_YEAR,label="2026",totalMs=song.ms,totalPlays=3,
        songs=listOf(song),artists=listOf(artist),albums=emptyList(),genres=emptyList(),hourOfDay=emptyList(),
        busiestDay=null,busiestDayMs=0L,distinctSongs=1,distinctArtists=1,distinctAlbums=0,since="2026-05")
    private val may = YearMonth.of(2026,5)
    private val month = base.copy(label="2026-05",totalMs=60_000L)
    private val year = ReplayYearData(2026,base,emptyMap(),listOf(ReplayMonthTop(may,song)),null,mapOf(may to month))

    @Test fun legacyHistoryAndNewPlaylistRowsRoundTrip() {
        val old = Json.decodeFromString(StoredBucket.serializer(),"""{"month":"2026-05","days":{"4":72000}}""")
        assertTrue(old.playlists.isEmpty())
        val extended = old.copy(playlists=listOf(NameEntry("Mix",ms=72_000L,id="VLPLmix")))
        val decoded = Json.decodeFromString(StoredBucket.serializer(),Json.encodeToString(StoredBucket.serializer(),extended))
        assertEquals(old.days,decoded.days)
        assertEquals(extended.playlists,decoded.playlists)
    }

    @Test fun thresholdUsesFirstDatedCrossingInChronologicalOrder() {
        val rings = milestones(mapOf("2026-05-04" to 400L*60_000, "2026-05-03" to 100L*60_000,
            "malformed" to 10_000L*60_000,"2026-05-02" to -1000L))
        assertEquals(listOf(500L,100L),rings.map { it.minutes })
        assertEquals(LocalDate.of(2026,5,3),rings.last().day)
        assertEquals(LocalDate.of(2026,5,4),rings.first().day)
        assertTrue(milestones(emptyMap()).isEmpty())
    }

    @Test fun missingSectionsAreSkippedAndMonthlyDataIsScoped() {
        val annual = Highlights(year,null)
        val monthly = Highlights(year,may)
        assertSame(month,monthly.stats)
        assertSame(base,annual.stats)
        assertTrue(Moment.MONTHS in annual.scenes)
        assertFalse(Moment.MONTHS in monthly.scenes)
        assertFalse(Moment.ALBUM in annual.scenes)
        assertFalse(Moment.OUTRO in annual.cards)
        assertEquals("First",annual.stats.caption)
        assertEquals("’26",year.year.shortYear())
    }

    @Test fun completeHistoryHasSevenScenesAndSixShareCards() {
        val full = base.copy(albums=listOf(artist),artists=(1..5).map { artist.copy(title="Artist $it") })
        val h = Highlights(year.copy(summary=full),null)
        assertEquals(Moment.entries.toList(),h.scenes)
        assertEquals(6,h.cards.size)
        assertEquals("Artist 1, Artist 2, Artist 3, Artist 4, and more",h.stats.caption)
        assertEquals(song.song,h.clip(Moment.SONG))
    }
}
