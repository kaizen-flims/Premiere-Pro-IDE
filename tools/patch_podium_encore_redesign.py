#!/usr/bin/env python3
"""Install the dedicated Encore landing and scroll-driven Replay UI."""
from pathlib import Path
import shutil
import sys

project = Path(sys.argv[1]).resolve()
root = Path(__file__).resolve().parents[1]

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
}
for source, target in files.items():
    src = root / source
    dst = project / target
    if not src.is_file():
        raise SystemExit(f"Encore redesign source is missing: {src}")
    dst.parent.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(src, dst)

host = (project / files["encore/ReplayYearHost.kt"]).read_text(encoding="utf-8")
stories = (project / files["encore/EncoreScrollStories.kt"]).read_text(encoding="utf-8")
card = (project / files["encore/EncoreHomeCard.kt"]).read_text(encoding="utf-8")
assert "EncoreLandingPage(" in host and "EncoreScrollStories(" in host
assert "itemsIndexed(slides" in stories and "LazyColumn" in stories
assert "detectTapGestures" not in stories and "detectHorizontalDragGestures" not in stories
assert ".aspectRatio(1.72f)" in card
assert "monthSummaries" in stats_file.read_text(encoding="utf-8")
assert "Your Top Artists by Month" in (project / files["encore/EncoreLandingPage.kt"]).read_text(encoding="utf-8")
print("Podium Encore landing page, monthly statistics and scroll-driven Replay UI applied.")
