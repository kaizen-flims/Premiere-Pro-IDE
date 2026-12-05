#!/usr/bin/env python3
"""Apply Podium Air-only identity and compatibility fixes after the branding overlay."""
from pathlib import Path
import sys
import xml.etree.ElementTree as ET

project = Path(sys.argv[1]).resolve()


def replace_exact(relative, old, new, expected=1):
    path = project / relative
    data = path.read_text(encoding="utf-8")
    count = data.count(old)
    if count == 0 and data.count(new) == expected:
        return
    if count != expected:
        raise SystemExit(
            f"{relative}: expected {expected} occurrence(s) of {old!r}, found {count}"
        )
    path.write_text(data.replace(old, new), encoding="utf-8")


# Replay Year's story chrome was added after the first branding overlay.
replace_exact(
    "app/src/main/java/com/music/bitchord/ui/replay/year/ReplayYearStories.kt",
    'text = "BitChord"',
    'text = "Podium Air"',
)
replace_exact(
    "app/src/main/java/com/music/bitchord/ui/replay/year/ReplayYearStories.kt",
    "Modifier.size(width = 26.dp, height = 17.dp)",
    "Modifier.size(19.dp)",
)

# New user-owned exports use Podium Air. Old BitChord backups remain importable.
backup = "app/src/main/java/com/music/bitchord/data/stats/Backup.kt"
replace_exact(
    backup,
    '"bitchord-backup-${DateTimeFormatter.ofPattern("yyyy-MM-dd").format(',
    '"podium-air-backup-${DateTimeFormatter.ofPattern("yyyy-MM-dd").format(',
)
replace_exact(
    backup,
    """error("That doesn't look like a BitChord backup")""",
    """error("That doesn't look like a Podium Air backup")""",
)
replace_exact(
    backup,
    '"That backup was written by a newer version of BitChord"',
    '"That backup was written by a newer version of Podium Air"',
)
replace_exact(
    backup,
    'require(file.app == APP_TAG) { "That backup is from another app" }',
    'require(file.app == APP_TAG || file.app == LEGACY_APP_TAG) { "That backup is from another app" }',
)
replace_exact(
    backup,
    'private const val APP_TAG = "bitchord"',
    'private const val APP_TAG = "podium-air"\n    private const val LEGACY_APP_TAG = "bitchord"',
)

# Rebrand Drive's private preference file but migrate existing account/device
# settings, including the active device ID and sync schedule, on first launch.
drive_backup = "app/src/main/java/com/music/bitchord/data/backup/DriveBackup.kt"
replace_exact(
    drive_backup,
    '    private const val PREFS = "bitchord_drive_backup"\n',
    '    private const val PREFS = "podium_air_drive_backup"\n'
    '    private const val LEGACY_PREFS = "bitchord_drive_backup"\n'
    '    private const val PREFS_MIGRATION_DONE = "legacy_prefs_migrated"\n',
)
replace_exact(
    drive_backup,
    '        prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)\n'
    '        _settings.value = read()',
    '        val currentPrefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)\n'
    '        if (!currentPrefs.getBoolean(PREFS_MIGRATION_DONE, false)) {\n'
    '            val legacyPrefs = app.getSharedPreferences(LEGACY_PREFS, Context.MODE_PRIVATE)\n'
    '            val currentKeys = currentPrefs.all.keys\n'
    '            currentPrefs.edit(commit = true) {\n'
    '                legacyPrefs.all.forEach { (key, value) ->\n'
    '                    if (key !in currentKeys) {\n'
    '                        when (value) {\n'
    '                            is String -> putString(key, value)\n'
    '                            is Boolean -> putBoolean(key, value)\n'
    '                            is Int -> putInt(key, value)\n'
    '                            is Long -> putLong(key, value)\n'
    '                            is Float -> putFloat(key, value)\n'
    '                            is Set<*> -> putStringSet(key, value.filterIsInstance<String>().toMutableSet())\n'
    '                        }\n'
    '                    }\n'
    '                }\n'
    '                putBoolean(PREFS_MIGRATION_DONE, true)\n'
    '            }\n'
    '        }\n'
    '        prefs = currentPrefs\n'
    '        _settings.value = read()',
)

# Keep both old and new Drive preference files excluded from Android Auto
# Backup/device transfer. Drive grants and device identity remain local.
for relative, expected in [
    ("app/src/main/res/xml/backup_rules.xml", 1),
    ("app/src/main/res/xml/data_extraction_rules.xml", 2),
]:
    replace_exact(
        relative,
        'path="bitchord_drive_backup.xml" />',
        'path="bitchord_drive_backup.xml" />\n'
        '        <exclude domain="sharedpref" path="podium_air_drive_backup.xml" />',
        expected=expected,
    )
    ET.parse(project / relative)

# The old Drive filename is a read-only compatibility identifier.
replace_exact(
    "app/src/main/java/com/music/bitchord/data/backup/DriveApi.kt",
    "What BitChord asks of Google Drive",
    "What Podium Air asks of Google Drive",
)

# Rebrand app-owned diagnostics and exported Replay file names/locations.
replace_exact(
    "app/src/main/java/com/music/bitchord/data/stats/ListeningStats.kt",
    'private const val TAG = "BitChordListening"',
    'private const val TAG = "PodiumAirListening"',
)
replace_exact(
    "app/src/main/java/com/music/bitchord/ui/replay/ReplayShareSheet.kt",
    'prefix: String = "bitchord-replay"',
    'prefix: String = "podium-air-replay"',
)
replace_exact(
    "app/src/main/java/com/music/bitchord/ui/replay/ReplayShareSheet.kt",
    'Environment.DIRECTORY_PICTURES}/BitChord',
    'Environment.DIRECTORY_PICTURES}/Podium Air',
)
replace_exact(
    "shared/src/jvmSharedMain/kotlin/com/music/bitchord/data/TrackLog.kt",
    'appendLine("BitChord log — ${song.title} — ${song.artist}")',
    'appendLine("Podium Air log — ${song.title} — ${song.artist}")',
)
replace_exact(
    "app/src/main/java/com/music/bitchord/download/MediaTagger.kt",
    'private const val TAG = "BitChord"',
    'private const val TAG = "PodiumAir"',
)
replace_exact(
    "app/src/main/java/com/music/bitchord/data/OfflinePlaylists.kt",
    'DebugLog.w("BitChord",',
    'DebugLog.w("Podium Air",',
    expected=2,
)

# Rename the application class but retain the historical Kotlin namespace.
source_root = project / "app/src/main/java"
for path in source_root.rglob("*.kt"):
    data = path.read_text(encoding="utf-8")
    if "BitChordApplication" in data:
        path.write_text(data.replace("BitChordApplication", "PodiumAirApplication"), encoding="utf-8")
application_file = source_root / "com/music/bitchord/BitChordApplication.kt"
if application_file.exists():
    application_file.rename(application_file.with_name("PodiumAirApplication.kt"))
replace_exact(
    "app/src/main/AndroidManifest.xml",
    'android:name=".BitChordApplication"',
    'android:name=".PodiumAirApplication"',
)

# Give the common Google OAuth DEVELOPER_ERROR a useful diagnosis.
screen = "app/src/main/java/com/music/bitchord/ui/screens/DriveBackupScreen.kt"
replace_exact(
    screen,
    '    val available = remember { DriveAuth.available(context) }\n',
    '    val available = remember { DriveAuth.available(context) }\n'
    '    fun driveErrorMessage(error: Exception): String =\n'
    '        if (error is ApiException && error.statusCode == CommonStatusCodes.DEVELOPER_ERROR) {\n'
    '            context.getString(R.string.drive_oauth_setup_required)\n'
    '        } else {\n'
    '            error.message ?: context.getString(R.string.unknown_error)\n'
    '        }\n',
)

replace_exact(
    screen,
    'connectError = e.message ?: context.getString(R.string.unknown_error)',
    'connectError = driveErrorMessage(e)',
    expected=3,
)
strings = project / "app/src/main/res/values/strings.xml"
data = strings.read_text(encoding="utf-8")
resource = """    <string name="drive_oauth_setup_required">Google Drive setup is incomplete. Register an Android OAuth client for com.podium.air with the release signing certificate SHA-1 fingerprint.</string>\n"""
if 'name="drive_oauth_setup_required"' not in data:
    data = data.replace("</resources>", resource + "</resources>")
    strings.write_text(data, encoding="utf-8")
ET.parse(strings)

# Rebrand the add-on verification UI and diagnostics, while preserving its
# existing HTTP headers, proof context and preference aliases as wire/storage IDs.
addon = project / "app/src/main/java/com/music/bitchord/data/sources/addon/AddonAuth.kt"
addon_data = addon.read_text(encoding="utf-8")
for stable in ("X-BitChord-Token", "X-BitChord-Proof", "WWW-Authenticate: BitChord"):
    addon_data = addon_data.replace(stable, stable.replace("BitChord", "__PODIUM_PROTOCOL_BRAND__"))
addon_data = addon_data.replace("BitChord", "Podium Air")
addon_data = addon_data.replace("__PODIUM_PROTOCOL_BRAND__", "BitChord")
addon.write_text(addon_data, encoding="utf-8")

# Align the app's own theme identifiers and the instrumented package assertion.
for path in project.rglob("*.kt"):
    if path == addon:
        continue
    data = path.read_text(encoding="utf-8")
    changed = data.replace("BitChordTheme", "PodiumAirTheme").replace(
        "BitChordTypography", "PodiumAirTypography"
    )
    if changed != data:
        path.write_text(changed, encoding="utf-8")
for path in (project / "app/src/main").rglob("*.xml"):
    data = path.read_text(encoding="utf-8")
    changed = data.replace("Theme.BitChord", "Theme.PodiumAir")
    if changed != data:
        path.write_text(changed, encoding="utf-8")
replace_exact(
    "app/src/androidTest/java/com/music/bitchord/ExampleInstrumentedTest.kt",
    'assertEquals("com.music.bitchord", appContext.packageName)',
    'assertEquals("com.podium.air", appContext.packageName)',
)

# Assertions make the overlay fail closed if upstream moves these features.
replay_year = (project / "app/src/main/java/com/music/bitchord/ui/replay/year/ReplayYearStories.kt").read_text(encoding="utf-8")
backup_text = (project / backup).read_text(encoding="utf-8")
drive_text = (project / drive_backup).read_text(encoding="utf-8")
screen_text = (project / screen).read_text(encoding="utf-8")
assert 'text = "Podium Air"' in replay_year and 'text = "BitChord"' not in replay_year
assert "podium-air-backup-" in backup_text and 'APP_TAG = "podium-air"' in backup_text
assert 'LEGACY_APP_TAG = "bitchord"' in backup_text
assert "file.app == APP_TAG || file.app == LEGACY_APP_TAG" in backup_text
assert "podium_air_drive_backup" in drive_text and "LEGACY_PREFS" in drive_text
assert "PREFS_MIGRATION_DONE" in drive_text and "drive_oauth_setup_required" in screen_text
assert (source_root / "com/music/bitchord/PodiumAirApplication.kt").is_file()
assert '.PodiumAirApplication' in (project / "app/src/main/AndroidManifest.xml").read_text(encoding="utf-8")
print("Podium Air Replay Year, backup identity, Drive preference migration and OAuth diagnostics applied.")


# Implement the X-ray pill scanner in both navigation implementations.
# The red glyph is a second drawing of the icon, clipped to the pill's live
# capsule path. The base glyph remains theme-aware everywhere outside it.
def replace_once(path, source, old, new, expected=1):
    count = source.count(old)
    if count != expected:
        raise SystemExit(
            f"{path}: expected {expected} occurrence(s) of dock scanner target, found {count}"
        )
    return source.replace(old, new, expected)


# The glass bar is implemented in a vendored tab-bar component. Publish the
# live pill geometry to each tab icon through a CompositionLocal, including
# its actual spring/drag position, lifted size and animated glyph scale.
tab_bar = project / "app/src/main/java/com/music/bitchord/ui/components/floatingtabbar/FloatingTabBar.kt"
tab_data = tab_bar.read_text(encoding="utf-8")
tab_data = replace_once(
    str(tab_bar),
    tab_data,
    "import androidx.compose.runtime.CompositionLocalProvider\n",
    "import androidx.compose.runtime.CompositionLocalProvider\nimport com.music.bitchord.ui.components.TAB_ICON_SIZE\nimport androidx.compose.runtime.compositionLocalOf\n",
)
tab_data = replace_once(
    str(tab_bar),
    tab_data,
    "private val DefaultTabBarContentModifier: @Composable () -> Modifier = { Modifier }\n",
    "private val DefaultTabBarContentModifier: @Composable () -> Modifier = { Modifier }\n"
    "\n"
    "internal data class PillScanBounds(\n"
    "    val pillLeftPx: Float,\n"
    "    val pillTopPx: Float,\n"
    "    val pillRightPx: Float,\n"
    "    val pillBottomPx: Float,\n"
    "    val iconCenterXPx: Float,\n"
    "    val iconCenterYPx: Float,\n"
    "    val iconScale: Float,\n"
    ")\n"
    "\n"
    "internal val LocalPillScanBounds = compositionLocalOf<PillScanBounds?> { null }\n",
)
tab_data = replace_once(
    str(tab_bar),
    tab_data,
    "    val showPill = selectedTabIndex >= 0 && tabWidthPx > 0f\n",
    "    val showPill = selectedTabIndex >= 0 && tabWidthPx > 0f\n"
    "    val livePillCenter = pillCenterInRow(pill.position)\n"
    "    val livePillSize = pill.liveSize(restSize, liftedSize)\n"
    "    val livePillLeft = livePillCenter.x - livePillSize.width / 2f\n"
    "    val livePillTop = livePillCenter.y - livePillSize.height / 2f\n"
    "    val livePillRight = livePillCenter.x + livePillSize.width / 2f\n"
    "    val livePillBottom = livePillCenter.y + livePillSize.height / 2f\n"
    "    val scanIconSizePx = with(density) { TAB_ICON_SIZE.toPx() }\n"
    "    val scanIconCenterYPx = padTopPx + scanIconSizePx / 2f\n",
)
tab_data = replace_once(
    str(tab_bar),
    tab_data,
    "                    tabs.forEach { tab ->\n",
    "                    tabs.forEachIndexed { tabIndex, tab ->\n",
)
tab_data = replace_once(
    str(tab_bar),
    tab_data,
    "                        val iconScale by animateFloatAsState(\n"
    "                            targetValue = if (isSelected) 1.08f else 1f,\n"
    "                            animationSpec = selectionSpec,\n"
    "                            label = \"glassTabScale\"\n"
    "                        )\n"
    "                        Tab(\n",
    "                        val iconScale by animateFloatAsState(\n"
    "                            targetValue = if (isSelected) 1.08f else 1f,\n"
    "                            animationSpec = selectionSpec,\n"
    "                            label = \"glassTabScale\"\n"
    "                        )\n"
    "                        val tabCenterX = if (isRtl) {\n"
    "                            rowSize.width - (tabIndex * tabStepPx + tabWidthPx / 2f)\n"
    "                        } else {\n"
    "                            tabIndex * tabStepPx + tabWidthPx / 2f\n"
    "                        }\n"
    "                        val scanBounds = if (showPill) {\n"
    "                            PillScanBounds(\n"
    "                                pillLeftPx = livePillLeft,\n"
    "                                pillTopPx = livePillTop,\n"
    "                                pillRightPx = livePillRight,\n"
    "                                pillBottomPx = livePillBottom,\n"
    "                                iconCenterXPx = tabCenterX,\n"
    "                                iconCenterYPx = scanIconCenterYPx,\n"
    "                                iconScale = iconScale,\n"
    "                            )\n"
    "                        } else null\n"
    "                        Tab(\n",
)
tab_data = replace_once(
    str(tab_bar),
    tab_data,
    "                                    tab.icon()\n",
    "                                    CompositionLocalProvider(LocalPillScanBounds provides scanBounds) {\n"
    "                                        tab.icon()\n"
    "                                    }\n",
)
tab_bar.write_text(tab_data, encoding="utf-8")


# Shared drawing helper: map the pill's live rounded-rectangle capsule into the
# icon's local coordinates, undoing the icon's animated scale before clipping.
floating_bar = project / "app/src/main/java/com/music/bitchord/ui/components/FloatingBottomBar.kt"
bar_data = floating_bar.read_text(encoding="utf-8")
for obsolete_import in (
    "import androidx.compose.animation.animateColorAsState\n",
    "import androidx.compose.animation.core.tween\n",
):
    if obsolete_import not in bar_data:
        raise SystemExit(f"FloatingBottomBar.kt: expected import not found: {obsolete_import.strip()}")
    bar_data = bar_data.replace(obsolete_import, "", 1)
bar_data = replace_once(
    str(floating_bar),
    bar_data,
    "import androidx.compose.ui.draw.clip\n",
    "import androidx.compose.ui.draw.clip\nimport androidx.compose.ui.draw.drawWithContent\n",
)
bar_data = replace_once(
    str(floating_bar),
    bar_data,
    "import androidx.compose.ui.graphics.Color\n",
    "import androidx.compose.ui.graphics.Color\nimport androidx.compose.ui.graphics.Path\nimport androidx.compose.ui.graphics.drawscope.clipPath\n",
)
bar_data = replace_once(
    str(floating_bar),
    bar_data,
    "import dev.chrisbanes.haze.HazeState\n",
    "import com.music.bitchord.ui.components.floatingtabbar.PillScanBounds\nimport dev.chrisbanes.haze.HazeState\n",
)

helper = """
/**
 * Draw only the portion of the red icon that is physically inside the pill.
 * Bounds are expressed in the tab row's coordinates; this maps the pill path
 * into icon-local coordinates and compensates for the icon's animated scale.
 */
internal fun Modifier.pillScanOverlay(bounds: PillScanBounds): Modifier = drawWithContent {
    val scale = bounds.iconScale.coerceAtLeast(0.001f)
    val centerX = size.width / 2f
    val centerY = size.height / 2f
    val left = centerX + (bounds.pillLeftPx - bounds.iconCenterXPx) / scale
    val right = centerX + (bounds.pillRightPx - bounds.iconCenterXPx) / scale
    val top = centerY + (bounds.pillTopPx - bounds.iconCenterYPx) / scale
    val bottom = centerY + (bounds.pillBottomPx - bounds.iconCenterYPx) / scale
    if (right > left && bottom > top) {
        val radius = minOf(right - left, bottom - top) / 2f
        val capsule = Path().apply {
            moveTo(left + radius, top)
            lineTo(right - radius, top)
            quadraticTo(right, top, right, top + radius)
            lineTo(right, bottom - radius)
            quadraticTo(right, bottom, right - radius, bottom)
            lineTo(left + radius, bottom)
            quadraticTo(left, bottom, left, bottom - radius)
            lineTo(left, top + radius)
            quadraticTo(left, top, left + radius, top)
            close()
        }
        clipPath(capsule) { this@drawWithContent.drawContent() }
    }
}

"""
insert_after = "data class BottomTab(\n    val label: String,\n    val icon: ImageVector,\n)\n"
bar_data = replace_once(str(floating_bar), bar_data, insert_after, insert_after + helper)

bar_data = replace_once(
    str(floating_bar),
    bar_data,
    "    val container = MaterialTheme.colorScheme.surface\n",
    "    val container = MaterialTheme.colorScheme.surface\n"
    "    val redAccent = Color(0xFFE53935)\n",
)
bar_data = replace_once(
    str(floating_bar),
    bar_data,
    "    val lag = if (tabStepPx > 0f) {\n"
    "        (abs(pillTargetPx - animatedPillOffset) / tabStepPx).coerceIn(0f, 1f)\n"
    "    } else {\n"
    "        0f\n"
    "    }\n",
    "    val lag = if (tabStepPx > 0f) {\n"
    "        (abs(pillTargetPx - animatedPillOffset) / tabStepPx).coerceIn(0f, 1f)\n"
    "    } else {\n"
    "        0f\n"
    "    }\n"
    "    val pillScaleX = 1f + lag * STRETCH\n"
    "    val pillScaleY = 1f - lag * STRETCH * SQUASH\n"
    "    val pillWidthPx = tabWidthPx * pillScaleX\n"
    "    val pillHeightPx = rowSize.height * pillScaleY\n"
    "    val pillCenterXPx = animatedPillOffset + tabWidthPx / 2f\n"
    "    val pillCenterYPx = rowSize.height / 2f\n"
    "    val pillLeftPx = pillCenterXPx - pillWidthPx / 2f\n"
    "    val pillTopPx = pillCenterYPx - pillHeightPx / 2f\n"
    "    val iconSizePx = with(density) { TAB_ICON_SIZE.toPx() }\n"
    "    val iconCenterYPx = with(density) { TAB_VERTICAL_PADDING.toPx() } + iconSizePx / 2f\n",
)
bar_data = replace_once(
    str(floating_bar),
    bar_data,
    "            val glassTint = glassContentColor()\n"
    "            val adaptiveTint = if (useGlass) glassTint else null\n"
    "            tabs.forEachIndexed { index, tab ->\n"
    "                BottomBarItem(\n"
    "                    tab = tab,\n"
    "                    selected = index == selectedIndex,\n"
    "                    glassSpec = glassSpec,\n"
    "                    selectedTint = adaptiveTint,\n"
    "                    unselectedTint = adaptiveTint?.copy(alpha = 0.65f),\n"
    "                    onClick = { onTabSelected(index) },\n"
    "                    onActiveTabTap = onActiveTabTap,\n"
    "                    modifier = Modifier.weight(1f),\n"
    "                )\n"
    "            }\n",
    "            val glassTint = glassContentColor()\n"
    "            val iconBaseTint = if (useGlass) glassTint else MaterialTheme.colorScheme.onSurface\n"
    "            val inactiveLabelTint = if (useGlass) {\n"
    "                glassTint.copy(alpha = 0.65f)\n"
    "            } else {\n"
    "                MaterialTheme.colorScheme.onSurfaceVariant\n"
    "            }\n"
    "            tabs.forEachIndexed { index, tab ->\n"
    "                val scanBounds = if (tabWidthPx > 0f && rowSize.height > 0) {\n"
    "                    PillScanBounds(\n"
    "                        pillLeftPx = pillLeftPx,\n"
    "                        pillTopPx = pillTopPx,\n"
    "                        pillRightPx = pillLeftPx + pillWidthPx,\n"
    "                        pillBottomPx = pillTopPx + pillHeightPx,\n"
    "                        iconCenterXPx = index * tabStepPx + tabWidthPx / 2f,\n"
    "                        iconCenterYPx = iconCenterYPx,\n"
    "                        iconScale = 1f,\n"
    "                    )\n"
    "                } else null\n"
    "                val selected = index == selectedIndex\n"
    "                BottomBarItem(\n"
    "                    tab = tab,\n"
    "                    selected = selected,\n"
    "                    glassSpec = glassSpec,\n"
    "                    baseIconTint = iconBaseTint,\n"
    "                    labelTint = if (selected) redAccent else inactiveLabelTint,\n"
    "                    redAccent = redAccent,\n"
    "                    pillScanBounds = scanBounds,\n"
    "                    onClick = { onTabSelected(index) },\n"
    "                    onActiveTabTap = onActiveTabTap,\n"
    "                    modifier = Modifier.weight(1f),\n"
    "                )\n"
    "            }\n",
)
bar_data = replace_once(
    str(floating_bar),
    bar_data,
    "    /** Overrides the theme's primary/onSurfaceVariant tint — see the glass branch above. */\n"
    "    selectedTint: Color? = null,\n"
    "    unselectedTint: Color? = null,\n",
    "    /** Theme-aware glyph colour beneath the moving red scanner. */\n"
    "    baseIconTint: Color,\n"
    "    /** Labels remain independent of the pill scanner. */\n"
    "    labelTint: Color,\n"
    "    redAccent: Color,\n"
    "    pillScanBounds: PillScanBounds?,\n",
)
bar_data = replace_once(
    str(floating_bar),
    bar_data,
    "    val haptics = rememberHaptics()\n"
    "    val tint by animateColorAsState(\n"
    "        targetValue = if (selected) {\n"
    "            selectedTint ?: MaterialTheme.colorScheme.primary\n"
    "        } else {\n"
    "            unselectedTint ?: MaterialTheme.colorScheme.onSurfaceVariant\n"
    "        },\n"
    "        animationSpec = tween(200),\n"
    "        label = \"tabTint\",\n"
    "    )\n",
    "    val haptics = rememberHaptics()\n",
)
bar_data = replace_once(
    str(floating_bar),
    bar_data,
    "        Icon(\n"
    "            imageVector = tab.icon,\n"
    "            contentDescription = tab.label,\n"
    "            tint = tint,\n"
    "            modifier = Modifier\n"
    "                .size(TAB_ICON_SIZE)\n"
    "                .graphicsLayer {\n"
    "                    scaleX = scale\n"
    "                    scaleY = scale\n"
    "                },\n"
    "        )\n",
    "        Box(\n"
    "            modifier = Modifier\n"
    "                .size(TAB_ICON_SIZE)\n"
    "                .graphicsLayer {\n"
    "                    scaleX = scale\n"
    "                    scaleY = scale\n"
    "                },\n"
    "        ) {\n"
    "            Icon(\n"
    "                imageVector = tab.icon,\n"
    "                contentDescription = tab.label,\n"
    "                tint = baseIconTint,\n"
    "                modifier = Modifier.size(TAB_ICON_SIZE),\n"
    "            )\n"
    "            val currentScan = pillScanBounds?.copy(iconScale = scale)\n"
    "            if (currentScan != null) {\n"
    "                Icon(\n"
    "                    imageVector = tab.icon,\n"
    "                    contentDescription = null,\n"
    "                    tint = redAccent,\n"
    "                    modifier = Modifier.size(TAB_ICON_SIZE).pillScanOverlay(currentScan),\n"
    "                )\n"
    "            }\n"
    "        }\n",
)
bar_data = replace_once(
    str(floating_bar),
    bar_data,
    "            color = tint,\n",
    "            color = labelTint,\n",
)
floating_bar.write_text(bar_data, encoding="utf-8")


# Apply the same scanner to the liquid-glass bar. Its vendored pill motion
# publishes the exact lifted/spring position, including a live finger drag.
glass_bar = project / "app/src/main/java/com/music/bitchord/ui/components/GlassNavBar.kt"
glass_data = glass_bar.read_text(encoding="utf-8")
glass_data = replace_once(
    str(glass_bar),
    glass_data,
    "import com.music.bitchord.ui.components.floatingtabbar.FloatingTabBarScrollConnection\n",
    "import com.music.bitchord.ui.components.floatingtabbar.FloatingTabBarScrollConnection\n"
    "import com.music.bitchord.ui.components.floatingtabbar.LocalPillScanBounds\n",
)
glass_data = replace_once(
    str(glass_bar),
    glass_data,
    "    val contentColor = glassContentColor()\n"
    "    val selectedColor = contentColor\n"
    "    val unselectedColor = contentColor.copy(alpha = 0.65f)\n",
    "    val contentColor = glassContentColor()\n"
    "    val selectedColor = Color(0xFFE53935)\n"
    "    val unselectedColor = contentColor.copy(alpha = 0.65f)\n",
)
glass_data = replace_once(
    str(glass_bar),
    glass_data,
    "            indicatorColor = glassIndicatorColor(),",
    "            indicatorColor = Color(0xFFE53935).copy(alpha = 0.14f),",
)
glass_data = replace_once(
    str(glass_bar),
    glass_data,
    "            val icon = @Composable {\n"
    "                Icon(\n"
    "                    imageVector = tab.icon,\n"
    "                    contentDescription = tab.label,\n"
    "                    tint = tint,\n"
    "                    modifier = Modifier.size(TAB_ICON_SIZE),\n"
    "                )\n"
    "            }\n",
    "            val icon = @Composable {\n"
    "                val scanBounds = LocalPillScanBounds.current\n"
    "                val baseTint = if (scanBounds == null && isSelected) selectedColor else contentColor\n"
    "                Box(Modifier.size(TAB_ICON_SIZE)) {\n"
    "                    Icon(\n"
    "                        imageVector = tab.icon,\n"
    "                        contentDescription = tab.label,\n"
    "                        tint = baseTint,\n"
    "                        modifier = Modifier.size(TAB_ICON_SIZE),\n"
    "                    )\n"
    "                    if (scanBounds != null) {\n"
    "                        Icon(\n"
    "                            imageVector = tab.icon,\n"
    "                            contentDescription = null,\n"
    "                            tint = selectedColor,\n"
    "                            modifier = Modifier.size(TAB_ICON_SIZE).pillScanOverlay(scanBounds),\n"
    "                        )\n"
    "                    }\n"
    "                }\n"
    "            }\n",
)
glass_bar.write_text(glass_data, encoding="utf-8")


# Fail closed if a pinned upstream revision moves either dock or removes the
# scanner's live geometry path.
tab_result = tab_bar.read_text(encoding="utf-8")
floating_result = floating_bar.read_text(encoding="utf-8")
glass_result = glass_bar.read_text(encoding="utf-8")
assert "LocalPillScanBounds provides scanBounds" in tab_result
assert "livePillCenter = pillCenterInRow(pill.position)" in tab_result
assert "PillScanBounds" in tab_result
assert "pillScanOverlay" in floating_result and "pillScanOverlay" in glass_result
assert "clipPath(capsule)" in floating_result
assert "Color(0xFFE53935)" in glass_result
assert "LocalPillScanBounds.current" in glass_result
assert "animatedTabIndex" not in floating_result
assert "lerp(Color.White, redAccent" not in floating_result
print("Podium Air live X-ray pill scanner applied: red tracks the rendered capsule while dragging and springing; base icons adapt to light/dark mode.")
