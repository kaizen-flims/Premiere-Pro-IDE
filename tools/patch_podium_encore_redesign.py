#!/usr/bin/env python3
"""Install the dedicated Encore landing and scroll-driven Replay UI."""
from pathlib import Path
import base64
import shutil
import sys

project = Path(sys.argv[1]).resolve()
root = Path(__file__).resolve().parents[1]

# Decode the supplied Encore poster. It is stored as text chunks in Git because
# the workshop contents API accepts text files; Android receives the real WebP.
poster_parts = [
    root / "encore/Encore26.webp.b64",
    root / "encore/Encore26.rest.b64",
    root / "encore/Encore26.tail.b64",
]
encoded_poster = "".join(path.read_text(encoding="ascii").strip() for path in poster_parts)
poster_bytes = base64.b64decode(encoded_poster, validate=True)
if poster_bytes[:4] != b"RIFF" or poster_bytes[8:12] != b"WEBP":
    raise SystemExit("Encore poster payload is not a valid WebP image.")
poster_target = project / "sharedUi/src/commonMain/composeResources/drawable/encore_26.webp"
poster_target.parent.mkdir(parents=True, exist_ok=True)
poster_target.write_bytes(poster_bytes)
print(f"Installed supplied Encore poster artwork ({len(poster_bytes)} bytes).")

# Preserve the yearly statistics API and add real per-month summaries so Encore
# can build Apple Replay-style monthly artist/song/album shelves from listening data.
stats_file = project / "app/src/main/java/com/music/bitchord/data/stats/ListeningStats.kt"
stats = stats_file.read_text(encoding="utf-8")

data_anchor = """    val busiestDaySong: Song?,
)"""
data_replacement = """    val busiestDaySong: Song?,
    val monthSummaries: List<ReplayMonthSummary> = emptyList(),
)

data class ReplayMonthSummary(val month: YearMonth, val summary: ReplaySummary)"""
if data_anchor not in stats:
    raise SystemExit("ReplayYearData anchor did not match the pinned upstream source.")
stats = stats.replace(data_anchor, data_replacement, 1)

list_anchor = """        val monthTops = ArrayList<ReplayMonthTop>()
        months.forEach { month ->"""
list_replacement = """        val monthTops = ArrayList<ReplayMonthTop>()
        val monthSummaries = ArrayList<ReplayMonthSummary>()
        months.forEach { month ->"""
if list_anchor not in stats:
    raise SystemExit("Monthly Replay collection anchor did not match the pinned upstream source.")
stats = stats.replace(list_anchor, list_replacement, 1)

summary_anchor = """            val single = MergedBucket().apply { buckets.forEach(::add) }
            single.toSummary(ReplayPeriod.THIS_YEAR, today).songs.firstOrNull()
                ?.let { monthTops += ReplayMonthTop(month, it) }"""
summary_replacement = """            val single = MergedBucket().apply { buckets.forEach(::add) }
            val monthSummary = single.toSummary(ReplayPeriod.THIS_YEAR, today)
            monthSummary.songs.firstOrNull()?.let { monthTops += ReplayMonthTop(month, it) }
            if (!monthSummary.isEmpty) monthSummaries += ReplayMonthSummary(month, monthSummary)"""
if summary_anchor not in stats:
    raise SystemExit("Monthly Replay summary anchor did not match the pinned upstream source.")
stats = stats.replace(summary_anchor, summary_replacement, 1)

return_anchor = "ReplayYearData(year, summary, dayMs, monthTops, busiestDaySong)"
return_replacement = "ReplayYearData(year, summary, dayMs, monthTops, busiestDaySong, monthSummaries)"
if return_anchor not in stats:
    raise SystemExit("ReplayYearData construction anchor did not match the pinned upstream source.")
stats = stats.replace(return_anchor, return_replacement, 1)
stats_file.write_text(stats, encoding="utf-8")

files = {
    "encore/EncoreHomeCard.kt": "sharedUi/src/jvmSharedMain/kotlin/com/music/bitchord/ui/screens/EncoreHomeCard.kt",
    "encore/EncoreLandingPage.kt": "app/src/main/java/com/music/bitchord/ui/replay/year/EncoreLandingPage.kt",
    "encore/EncoreScrollStories.kt": "app/src/main/java/com/music/bitchord/ui/replay/year/EncoreScrollStories.kt",
    "encore/ReplayYearHost.kt": "app/src/main/java/com/music/bitchord/ui/replay/year/ReplayYearHost.kt",
    "encore/EncoreShareSelectionSheet.kt": "app/src/main/java/com/music/bitchord/ui/replay/year/EncoreShareSelectionSheet.kt",
}
for source, target in files.items():
    src = root / source
    dst = project / target
    if not src.is_file():
        raise SystemExit(f"Encore redesign source is missing: {src}")
    dst.parent.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(src, dst)

share_file = project / "app/src/main/java/com/music/bitchord/ui/replay/year/ReplayYearShareSheet.kt"
share_source = share_file.read_text(encoding="utf-8")
if "YearCardStill(" in share_source:
    share_source = share_source.replace("YearCardStill(", "EncoreStoryScene(", 1)
elif "EncoreStoryScene(" not in share_source:
    raise SystemExit("Could not locate the Replay share-card renderer to replace.")
share_file.write_text(share_source, encoding="utf-8")

# The export preview must draw the same 9:16 Encore scene as the reel.
if "YearCardStill(" in share_source:
    raise SystemExit("Legacy BitChord story renderer remains in Encore share preview.")
if "EncoreStoryScene(" not in share_source:
    raise SystemExit("Encore share preview is not wired to EncoreStoryScene.")

host = (project / files["encore/ReplayYearHost.kt"]).read_text(encoding="utf-8")
stories = (project / files["encore/EncoreScrollStories.kt"]).read_text(encoding="utf-8")
card = (project / files["encore/EncoreHomeCard.kt"]).read_text(encoding="utf-8")
assert "EncoreLandingPage(" in host and "EncoreScrollStories(" in host
assert (project / files["encore/EncoreShareSelectionSheet.kt"]).is_file()
assert "VerticalPager(" in stories and "rememberPagerState" in stories
assert "LazyColumn" not in stories and ".verticalScroll(" not in stories
assert "detectTapGestures" not in stories and "detectHorizontalDragGestures" not in stories
assert "Res.drawable.encore_26" in card
assert poster_target.is_file() and poster_target.read_bytes() == poster_bytes
assert "EncoreStoryScene(" in share_file.read_text(encoding="utf-8")
assert "monthSummaries" in stats_file.read_text(encoding="utf-8")
landing_source = (project / files["encore/EncoreLandingPage.kt"]).read_text(encoding="utf-8")
assert 'Text("ENCORE"' in landing_source
assert "Your Top Artists by Month" in landing_source
print("Podium Encore poster asset, landing dashboard, vertical story reel and share-card renderer applied.")
