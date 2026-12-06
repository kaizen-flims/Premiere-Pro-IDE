#!/usr/bin/env python3
"""Apply the Podium Encore annual-story experience to the Android source tree."""
from pathlib import Path
import sys
import xml.etree.ElementTree as ET

project = Path(sys.argv[1]).resolve()

def replace_exact(relative: str, old: str, new: str, expected: int = 1) -> None:
    path = project / relative
    data = path.read_text(encoding="utf-8")
    if old not in data and data.count(new) == expected:
        return
    count = data.count(old)
    if count != expected:
        raise SystemExit(f"{relative}: expected {expected} occurrence(s) of {old!r}, found {count}")
    path.write_text(data.replace(old, new), encoding="utf-8")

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
                item(key = "podium-encore") {
                    EncoreHomeCard(
                        badge = replayYear,
                        modifier = Modifier.padding(horizontal = PAGE_GUTTER, bottom = 18.dp),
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

card_path = project / "sharedUi/src/jvmSharedMain/kotlin/com/music/bitchord/ui/screens/EncoreHomeCard.kt"
card_path.parent.mkdir(parents=True, exist_ok=True)
card_source = r'''package com.music.bitchord.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.matchParentSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage

/** The full-width front door to Podium Encore, backed by the listener's top-track artwork. */
@Composable
fun EncoreHomeCard(badge: ReplayYearBadge, modifier: Modifier = Modifier) {
    val haptics = LocalHapticFeedback.current
    val shape = RoundedCornerShape(28.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(232.dp)
            .clip(shape)
            .background(Color(0xFF17131B))
            .border(1.dp, Color.White.copy(alpha = 0.22f), shape)
            .clickable(role = Role.Button) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                badge.onOpen()
            }
            .semantics { contentDescription = badge.contentDescription },
    ) {
        badge.artworkUrl?.takeIf { it.isNotBlank() }?.let { artwork ->
            AsyncImage(
                model = artwork,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
        }
        Box(
            Modifier.matchParentSize().background(
                Brush.verticalGradient(
                    0f to Color.Black.copy(alpha = 0.18f),
                    0.46f to Color.Black.copy(alpha = 0.40f),
                    1f to Color.Black.copy(alpha = 0.92f),
                ),
            ),
        )
        Box(
            Modifier.matchParentSize().background(
                Brush.horizontalGradient(listOf(Color.Black.copy(alpha = 0.48f), Color.Transparent)),
            ),
        )
        Column(
            modifier = Modifier.fillMaxSize().padding(22.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "PODIUM AIR",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 2.sp,
                        color = Color.White.copy(alpha = 0.92f),
                    ),
                )
                Spacer(Modifier.weight(1f))
                Text(
                    badge.year.toString(),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                        color = Color.White,
                    ),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    "ENCORE",
                    style = MaterialTheme.typography.displayMedium.copy(
                        fontWeight = FontWeight.Black,
                        letterSpacing = (-2).sp,
                        color = Color.White,
                    ),
                    maxLines = 1,
                    softWrap = false,
                )
                Text(
                    "YOUR YEAR IN MUSIC",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 2.sp,
                        color = Color.White.copy(alpha = 0.86f),
                    ),
                )
            }
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.17f))
                    .border(1.dp, Color.White.copy(alpha = 0.28f), CircleShape)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "ENTER ENCORE",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                        color = Color.White,
                    ),
                )
                Spacer(Modifier.width(8.dp))
                Icon(Icons.Rounded.ArrowForward, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
            }
        }
    }
}
'''
if card_path.exists():
    if card_path.read_text(encoding="utf-8") != card_source:
        raise SystemExit("EncoreHomeCard.kt already exists with different contents; refusing to overwrite.")
else:
    card_path.write_text(card_source, encoding="utf-8")

stories = "app/src/main/java/com/music/bitchord/ui/replay/year/ReplayYearStories.kt"
replace_exact(stories,
    'contentDescription = stringResource(R.string.share_my_replay),',
    'contentDescription = stringResource(R.string.encore_share_title),')
replace_exact(stories, 'text = "Replay ${year % 100}",', 'text = "ENCORE $year",')
replace_exact(stories, 'text = "Podium Air",', 'text = "PODIUM AIR",')

share = "app/src/main/java/com/music/bitchord/ui/replay/year/ReplayYearShareSheet.kt"
for old, new in [
    ("R.string.share_my_replay", "R.string.encore_share_title"),
    ("R.string.replay_share_card_description", "R.string.encore_share_card_description"),
    ("R.string.your_replay", "R.string.encore_preview_description"),
    ('fileName = "replay-year.png"', 'fileName = "podium-encore-" + year.year + ".png"'),
    ("R.string.share_your_replay", "R.string.encore_share_chooser"),
]:
    replace_exact(share, old, new)

strings = project / "app/src/main/res/values/strings.xml"
data = strings.read_text(encoding="utf-8")
for old, new in [
    ('<string name="replay_year_open">Open your Replay %1$s</string>',
     '<string name="replay_year_open">Enter Encore %1$s</string>'),
    ('<string name="replay_year_building">Building your year…</string>',
     '<string name="replay_year_building">Preparing your Encore…</string>'),
    ('<string name="replay_year_summary_title">Your %1$s</string>',
     '<string name="replay_year_summary_title">Your %1$s Encore</string>'),
]:
    if old in data:
        data = data.replace(old, new, 1)
    elif new not in data:
        raise SystemExit(f"strings.xml: missing expected Encore string target {old!r}")

data = data.replace(
    '<string name="replay_year_opener_end">in Podium Air</string>',
    '<string name="replay_year_opener_end">on Podium Air</string>',
    1,
)
data = data.replace(
    '<string name="replay_year_opener_end">in BitChord</string>',
    '<string name="replay_year_opener_end">on Podium Air</string>',
    1,
)
extra = """    <string name="encore_share_title">Share your Encore</string>
    <string name="encore_share_card_description">Save or share this moment from your year in music.</string>
    <string name="encore_preview_description">Encore story card preview</string>
    <string name="encore_share_chooser">Share your Encore</string>
"""
if 'name="encore_share_title"' not in data:
    data = data.replace("</resources>", extra + "</resources>")
strings.write_text(data, encoding="utf-8")
ET.parse(strings)

home_text = (project / home).read_text(encoding="utf-8")
story_text = (project / stories).read_text(encoding="utf-8")
share_text = (project / share).read_text(encoding="utf-8")
assert "EncoreHomeCard(" in home_text
assert 'item(key = "podium-encore")' in home_text
assert "HomeTitle(title, replayYear)" not in home_text
assert 'text = "ENCORE $year"' in story_text
assert "R.string.encore_share_title" in story_text
assert "podium-encore-" in share_text
assert 'name="replay_year_open">Enter Encore %1$s' in data
assert 'name="encore_share_chooser"' in data
assert card_path.is_file()
print("Podium Encore 2026 Home card, story identity and share exports applied.")
