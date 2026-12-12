package com.music.bitchord.ui.replay.year

import com.music.bitchord.data.model.Song
import com.music.bitchord.data.backup.CloudApi
import com.music.bitchord.ui.components.PodiumCurve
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

    @Test fun shortListeningHistoryKeepsUsefulUnits() {
        assertEquals("1 play",1.playsText())
        assertEquals("less than a minute",20_000L.minutesText())
        assertEquals("You listened for 1 minute.",Highlights(year,may).listeningLine)
        assertEquals("You listened for 2 minutes.",Highlights(year,null).listeningLine)
    }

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

    @Test fun twoAndAHalfSecondOpeningFillsBeforeDashboard() {
        assertEquals(2500,OPEN_MS)
        assertEquals(0f,dashboardReveal(.56f),0f)
        assertEquals(1f,openingStep(.56f,0f,.56f),0f)
        assertEquals(1f,dashboardReveal(1f),0f)
        val frames = (0..500).map { dashboardReveal(it/500f) }
        assertTrue(frames.zipWithNext().all { (a,b) -> b >= a && b-a < .01f })
    }

    @Test fun allReelPagesHoldTheirReadableFrameIndefinitely() {
        Moment.entries.forEach { scene ->
            var frame = 0f
            repeat(1200) { frame = revealFrame(frame, 16_666_667L,scene) }
            assertEquals(1f,frame,0f)
            assertEquals(1f,revealFrame(frame, 3600_000_000_000L,scene),0f)
        }
    }

    @Test fun playlistsSurviveDeviceHandoffAndMerge() {
        val initial = StoredBucket(month="2026-12", playlists=listOf(NameEntry("Mix",ms=3_000L,id="PL123")))
        val total = BucketMath.plus(initial,initial)
        assertEquals(6_000L,total.playlists.single().ms)
        assertEquals(initial.playlists,BucketMath.minus(total,initial).playlists)
    }

    @Test fun privateFileNamesCannotEscapePeerFolders() {
        val id = "98fde032-55c8-42da-ba11-135b5a882f91"
        assertEquals("2026-12",CloudApi.properties("replay-$id-2026-12.json.gz")["month"])
        assertEquals(id,CloudApi.properties("device-$id.json.gz")["deviceId"])
        listOf("device-../secret.json.gz","device-$id-2026-12.json.gz","replay-$id-2026-13.json.gz",
            "replay-$id.json.gz","replay-$id-2026-01.json.gz/..").forEach {
            assertTrue(runCatching { CloudApi.properties(it) }.isFailure)
        }
    }

    @Test fun highlightsLandBeforeStillExports() {
        for (count in 1..12) {
            val started = (0 until count).map { rowReveal(.4f,it,count) }
            assertTrue(started.zipWithNext().all { (a,b) -> a>=b })
            for (i in 0 until count) {
                assertEquals(0f,rowReveal(0f,i,count),0f)
                assertEquals(1f,rowReveal(1f,i,count),0f)
            }
        }
    }

    @Test fun swipeDepthReturnsToIdentityInBothDirections() {
        assertEquals(1f,pageScale(0f),0f)
        assertEquals(pageScale(-.4f),pageScale(.4f),.00001f)
        assertTrue(pageScale(9f) > .9f)
    }

    @Test fun kitEventsAndOriginalDialogCurve() {
        val dock = com.music.bitchord.ui.components.KitSpec("dock",listOf("Home","Library"),0f)
        assertTrue(dock.accepts(1f))
        for (n in listOf(-1f,.3f,2f,Float.NaN,Float.POSITIVE_INFINITY)) assertFalse(dock.accepts(n))
        assertTrue(dock.copy(kind="range").accepts(.4f))
        assertFalse(dock.copy(kind="switch").accepts(.4f))
        assertEquals(0f,PodiumCurve.dialog(0f),0f)
        assertEquals(1.094f,PodiumCurve.dialog(.4f),.0001f)
        assertEquals(1f,PodiumCurve.dialog(1f),0f)
    }

    @Test fun glassEdgesSettleWithoutChangingTheirBounds() {
        assertEquals(0f,PodiumCurve.bell(0f),0f)
        assertEquals(0f,PodiumCurve.bell(1f),0f)
        assertEquals(1f,PodiumCurve.bell(.5f),0f)
        val path = (0..100).map { PodiumCurve.travel(it/100f) }
        assertEquals(1f,path.last(),0f)
        assertTrue(path.zipWithNext().all { (a,b) -> a < b })
        assertTrue(PodiumCurve.press(48f,48f,1f) > PodiumCurve.press(400f,48f,1f))
        assertTrue(PodiumCurve.press(48f,48f,1f) in 1.01f..1.081f)
        assertEquals(1f,PodiumCurve.press(400f,48f,0f),0f)
    }
}
