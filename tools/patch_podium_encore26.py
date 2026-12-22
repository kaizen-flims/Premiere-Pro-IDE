#!/usr/bin/env python3
"""Install the Android-only Encore experience on the branded BitChord v1.10.1 tree."""
import shutil
import sys
from pathlib import Path

root = Path(__file__).resolve().parents[1]
project = Path(sys.argv[1]).resolve()
app = project / "app/src/main/java/com/music/bitchord"
shared = project / "sharedUi/src/jvmSharedMain/kotlin/com/music/bitchord/ui/screens"
year = app / "ui/replay/year"


def change(text, old, new):
    if text.count(old) != 1:
        raise SystemExit(f"Expected one upstream anchor {old!r}, found {text.count(old)}")
    return text.replace(old, new)


def section(text, start, end, replacement):
    left = text.index(start)
    right = text.index(end, left)
    return change(text, text[left:right], replacement)


# Keep storage, peer sync and backup code. Add one optional monthly field for
# attributed playlist plays. Previously stored months decode with an empty list.
stats = app / "data/stats/ListeningStats.kt"
data = stats.read_text()
for anchor, extra in [
    ("    val busiestDaySong: Song?,", "    val monthSummaries: Map<YearMonth, ReplaySummary> = emptyMap(),"),
    ("        val monthTops = ArrayList<ReplayMonthTop>()", "        val monthSummaries = linkedMapOf<YearMonth, ReplaySummary>()"),
    ("    val albums: List<NameEntry> = emptyList(),", "    val playlists: List<NameEntry> = emptyList(),"),
    ("        val albums: MutableMap<String, NameEntry>,", "        val playlists: MutableMap<String, NameEntry>,"),
    ("        bucket.albums.trimTo(MAX_NAMES) { it.ms }", "        bucket.playlists.trimTo(MAX_NAMES) { it.ms }"),
    ("            albums = albums.map { (key, entry) -> entry.copy(key = key) },",
     "            playlists = playlists.values.map { it.copy() },"),
    ("                albums = stored.albums.mergedBy(LinkedHashMap()) { albumKey(it.id, it.name, it.sub.orEmpty()) },",
     "                playlists = stored.playlists.associateByTo(LinkedHashMap()) { it.id ?: it.name },"),
    ("        val albums = HashMap<String, NameEntry>()", "        val playlists = HashMap<String, NameEntry>()"),
    ("    val distinctAlbums: Int,", "    val playlists: List<RankedEntry> = emptyList(),"),
    ("                albums = rankedAlbums,", """                playlists = playlists.values.sortedByDescending { it.ms }.map {
                    RankedEntry(it.name, null, it.art, it.id, it.ms, it.plays)
                },"""),
    ("            if (countsAsPlay) track.plays++", """
            // Count only explicit playlist context. An album, radio track or
            // queued insertion cannot be credited to a playlist by membership.
            val source = song.playbackSourceId.orEmpty()
            val name = song.playbackSource.orEmpty()
            if (song.queueTier == com.music.bitchord.data.model.QueueTier.CONTEXT &&
                song.playbackSourceType == com.music.bitchord.data.model.PlaybackSourceType.BROWSE &&
                name.isNotBlank() && !source.startsWith("VLOLAK") &&
                (source.startsWith("VL") || source.startsWith("PL") || source.startsWith("local:playlist:"))
            ) {
                val row = bucket.playlists.getOrPut(source) {
                    NameEntry(name = name, id = source, art = song.thumbnailUrl)
                }
                row.ms += playedMs
                if (countsAsPlay) row.plays++
                if (row.art == null) row.art = song.thumbnailUrl
            }"""),
    ("        fun add(bucket: StoredBucket) {", """            bucket.playlists.forEach { row ->
                playlists.merge(row.id ?: row.name, row.copy()) { a, b -> a.also { it.absorb(b) } }
            }"""),
]:
    data = change(data, anchor, anchor + "\n" + extra)
data = section(data, "            // A month on its own,", "        }\n        val summary = merged", """            val monthly = MergedBucket().apply { buckets.forEach(::add) }
                .toSummary(ReplayPeriod.THIS_YEAR, today).copy(label = month.toString())
            if (!monthly.isEmpty) {
                monthSummaries[month] = monthly
                monthTops += ReplayMonthTop(month, monthly.songs.first())
            }
""")
data = change(data, "ReplayYearData(year, summary, dayMs, monthTops, busiestDaySong)",
              "ReplayYearData(year, summary, dayMs, monthTops, busiestDaySong, monthSummaries)")
stats.write_text(data)

# A composable slot keeps Android graphics, history and player dependencies
# out of sharedUi. The ordinary Library Replay and its share sheet stay intact.
home = shared / "HomeScreen.kt"
data = section(home.read_text(), "    /** The Replay year story's button", "    replayYear: ReplayYearBadge? = null,",
               "    /** Optional Android annual listening card. */\n")
data = change(data, "    replayYear: ReplayYearBadge? = null,\n    modifier: Modifier = Modifier,\n) {\n    val style = MaterialTheme.typography.displayLarge",
              "    modifier: Modifier = Modifier,\n) {\n    val style = MaterialTheme.typography.displayLarge")
data = change(data, "    replayYear: ReplayYearBadge? = null,", "    encoreCard: (@Composable () -> Unit)? = null,")
data = change(data, "                item { HomeTitle(title, replayYear) }\n            }",
              """                item { HomeTitle(title) }
            }
            if (encoreCard != null) item(key = "encore-home") { encoreCard() }""")
data = section(data, "        // The wordmark, and the year story", "        Row(", "")
data = section(data, "            if (replayYear != null) {", "        }\n        // \"Listen now\"", "")
home.write_text(data)
(shared / "ReplayYearButton.kt").unlink()

main = app / "MainActivity.kt"
data = section(main.read_text(), "    // The Replay year story, opened from its button", "    var showSpotifyCanvasAuth", "")
data = section(data, "    // The year the Home button offers.", "    val replayCards = remember", """    val encore = if (com.music.bitchord.data.backup.LiveConfig.current.collectAsStateWithLifecycle().value.encoreEnabled) {
        com.music.bitchord.ui.replay.year.rememberEncore(selectedTab == TAB_HOME)
    } else null
""")
data = change(data, "replayYear = replayYearBadge,", "encoreCard = encore?.card,")
data = section(data, "        // ---- Replay year story ----", "        // ---- Track menu ----", """        if (encore != null) com.music.bitchord.ui.replay.year.EncoreHost(
            encore,
            pauseMusic = { controller?.pause() },
            play = { songs, index ->
                playFrom(songs, index, QueueSource("Encore", PlaybackSourceType.REPLAY))
            },
        )

""")
main.write_text(data)

# Keep upstream's native audio decks and best-part helpers. No old UI remains.
for part in ("Host", "Slides", "Stories", "ShareSheet"):
    (year / f"ReplayYear{part}.kt").unlink()
for name in ("EncoreState", "EncoreHome", "EncoreDashboard", "EncoreReel", "EncoreRenderer", "EncoreExport"):
    shutil.copyfile(root / f"encore26/{name}.kt", year / f"{name}.kt")
print("Encore installed with local year, month and attributed playlist summaries.")
