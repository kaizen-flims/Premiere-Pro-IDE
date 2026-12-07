#!/usr/bin/env python3
"""Replace the legacy Replay Year presentation with the Podium-native Encore 26 Wrapped port."""
from pathlib import Path
import shutil
import sys
import xml.etree.ElementTree as ET

project = Path(sys.argv[1]).resolve()
root = Path(__file__).resolve().parents[1]

def replace_exact(relative: str, old: str, new: str, expected: int = 1) -> None:
    path = project / relative
    data = path.read_text(encoding="utf-8")
    if old not in data and data.count(new) == expected:
        return
    count = data.count(old)
    if count != expected:
        raise SystemExit(f"{relative}: expected {expected} occurrence(s) of {old!r}, found {count}")
    path.write_text(data.replace(old, new), encoding="utf-8")

# Add monthly summaries to Podium's existing monthly JSON-bucket aggregation.
# This is the data adapter: no SimpMusic database or analytics repository is used.
stats_file = project / "app/src/main/java/com/music/bitchord/data/stats/ListeningStats.kt"
stats = stats_file.read_text(encoding="utf-8")
data_anchor = """    val busiestDaySong: Song?,
)"""
data_replacement = """    val busiestDaySong: Song?,
    val monthSummaries: List<ReplayMonthSummary> = emptyList(),
)

data class ReplayMonthSummary(val month: YearMonth, val summary: ReplaySummary)"""
if data_anchor in stats:
    stats = stats.replace(data_anchor, data_replacement, 1)
elif "val monthSummaries: List<ReplayMonthSummary>" not in stats:
    raise SystemExit("ReplayYearData model anchor did not match.")
list_anchor = """        val monthTops = ArrayList<ReplayMonthTop>()
        months.forEach { month ->"""
list_replacement = """        val monthTops = ArrayList<ReplayMonthTop>()
        val monthSummaries = ArrayList<ReplayMonthSummary>()
        months.forEach { month ->"""
if list_anchor in stats:
    stats = stats.replace(list_anchor, list_replacement, 1)
elif "val monthSummaries = ArrayList<ReplayMonthSummary>()" not in stats:
    raise SystemExit("Monthly aggregation anchor did not match.")
summary_anchor = """            val single = MergedBucket().apply { buckets.forEach(::add) }
            single.toSummary(ReplayPeriod.THIS_YEAR, today).songs.firstOrNull()
                ?.let { monthTops += ReplayMonthTop(month, it) }"""
summary_replacement = """            val single = MergedBucket().apply { buckets.forEach(::add) }
            val monthSummary = single.toSummary(ReplayPeriod.THIS_YEAR, today)
            monthSummary.songs.firstOrNull()?.let { monthTops += ReplayMonthTop(month, it) }
            if (!monthSummary.isEmpty) monthSummaries += ReplayMonthSummary(month, monthSummary)"""
if summary_anchor in stats:
    stats = stats.replace(summary_anchor, summary_replacement, 1)
elif "monthSummaries += ReplayMonthSummary(month, monthSummary)" not in stats:
    raise SystemExit("Monthly summary calculation anchor did not match.")
return_anchor = "ReplayYearData(year, summary, dayMs, monthTops, busiestDaySong)"
return_replacement = "ReplayYearData(year, summary, dayMs, monthTops, busiestDaySong, monthSummaries)"
if return_anchor in stats:
    stats = stats.replace(return_anchor, return_replacement, 1)
elif "ReplayYearData(year, summary, dayMs, monthTops, busiestDaySong, monthSummaries)" not in stats:
    raise SystemExit("ReplayYearData construction anchor did not match.")
stats_file.write_text(stats, encoding="utf-8")

# Replace the story renderer and its home entry card with the Wrapped-style port.
story_src = root / "encore26/Encore26WrappedStories.kt"
story_dst = project / "app/src/main/java/com/music/bitchord/ui/replay/year/ReplayYearStories.kt"
card_src = root / "encore26/EncoreHomeCard.kt"
card_dst = project / "sharedUi/src/jvmSharedMain/kotlin/com/music/bitchord/ui/screens/EncoreHomeCard.kt"
for src, dst in [(story_src, story_dst), (card_src, card_dst)]:
    if not src.is_file():
        raise SystemExit(f"Missing Encore 26 source: {src}")
    dst.parent.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(src, dst)

# Keep only the small data contract from the old Home pill; remove its obsolete animated button.
badge_src = root / "encore26/ReplayYearBadge.kt"
badge_dst = project / "sharedUi/src/jvmSharedMain/kotlin/com/music/bitchord/ui/screens/ReplayYearBadge.kt"
if not badge_src.is_file():
    raise SystemExit(f"Missing Encore badge model: {badge_src}")
shutil.copyfile(badge_src, badge_dst)
legacy_button = project / "sharedUi/src/jvmSharedMain/kotlin/com/music/bitchord/ui/screens/ReplayYearButton.kt"
if legacy_button.exists():
    legacy_button.unlink()

# These files belong only to the superseded animated Replay-year reel.
for obsolete in ["ReplayYearAudio.kt", "ReplayYearMotion.kt", "ReplayYearSlides.kt"]:
    path = project / "app/src/main/java/com/music/bitchord/ui/replay/year" / obsolete
    if path.exists():
        path.unlink()

home = "sharedUi/src/jvmSharedMain/kotlin/com/music/bitchord/ui/screens/HomeScreen.kt"
replace_exact(home,
"""            if (title != null) {
                item { HomeTitle(title, replayYear) }
            }
""",
"""            if (title != null) {
                item { HomeTitle(title) }
            }
            if (replayYear != null) {
                item {
                    EncoreHomeCard(
                        badge = replayYear,
                        modifier = Modifier.padding(start = PAGE_GUTTER, end = PAGE_GUTTER, bottom = 18.dp),
                    )
                }
            }
""")
replace_exact(home,
"""    /** The Replay year story's button beside the wordmark, or null for none. See [ReplayYearButton]. */
    replayYear: ReplayYearBadge? = null,
""",
"""    /** The annual Podium Encore entry card, or null when this year has no listening data. */
    replayYear: ReplayYearBadge? = null,
""")
replace_exact(home,
"""private fun HomeTitle(
    title: String,
    replayYear: ReplayYearBadge? = null,
    modifier: Modifier = Modifier,
)""",
"""private fun HomeTitle(
    title: String,
    modifier: Modifier = Modifier,
)""")
replace_exact(home,
"""        // The wordmark, and the year story's button right after it when there
        // is a year to tell. Sized off the wordmark so the two keep their
        // proportion under the system font scale.
""",
"""        // Keep the wordmark independent from the annual Encore entry card.
""")
replace_exact(home,
"""            if (replayYear != null) {
                Spacer(Modifier.width(14.dp))
                ReplayYearButton(replayYear, height = logoHeight * 0.68f)
            }
""", "")

# The share sheet captures the same card renderer that the reel displays.
share = "app/src/main/java/com/music/bitchord/ui/replay/year/ReplayYearShareSheet.kt"
replace_exact(share, "YearCardStill(", "Encore26ShareCard(")
for old, new in [
    ("R.string.share_my_replay", "R.string.encore_share_title"),
    ("R.string.replay_share_card_description", "R.string.encore_share_card_description"),
    ("R.string.your_replay", "R.string.encore_preview_description"),
    ('fileName = "replay-year.png"', 'fileName = "podium-encore-" + year.year + ".png"'),
    ("R.string.share_your_replay", "R.string.encore_share_chooser"),
]:
    data = (project / share).read_text(encoding="utf-8")
    if old in data:
        (project / share).write_text(data.replace(old, new), encoding="utf-8")
    elif new not in data:
        raise SystemExit(f"{share}: missing share-label anchor {old!r}")

strings = project / "app/src/main/res/values/strings.xml"
data = strings.read_text(encoding="utf-8")
for old, new in [
    ('<string name="replay_year_open">Open your Replay %1$s</string>', '<string name="replay_year_open">Open Encore %1$s</string>'),
    ('<string name="replay_year_building">Building your year…</string>', '<string name="replay_year_building">Preparing your Encore…</string>'),
    ('<string name="replay_year_summary_title">Your %1$s</string>', '<string name="replay_year_summary_title">Your %1$s Encore</string>'),
]:
    if old in data:
        data = data.replace(old, new, 1)
    elif new not in data:
        raise SystemExit(f"strings.xml: missing expected Encore string {old!r}")
extra = """    <string name="encore_share_title">Share your Encore</string>
    <string name="encore_share_card_description">Save or share this moment from your year in music.</string>
    <string name="encore_preview_description">Encore story card preview</string>
    <string name="encore_share_chooser">Share your Encore</string>
"""
if 'name="encore_share_title"' not in data:
    data = data.replace("</resources>", extra + "</resources>")
ET.fromstring(data)
strings.write_text(data, encoding="utf-8")

home_text = (project / home).read_text(encoding="utf-8")
story_text = story_dst.read_text(encoding="utf-8")
share_text = (project / share).read_text(encoding="utf-8")
assert "EncoreHomeCard(" in home_text
assert "HomeTitle(title, replayYear)" not in home_text
assert "HorizontalPager(" in story_text and "rememberPagerState" in story_text
assert "Encore26ShareCard(" in share_text
assert "monthSummaries" in stats_file.read_text(encoding="utf-8")
print("Podium-native Encore 26 Wrapped cards, monthly aggregation, home entry and matching share renderer installed.")
