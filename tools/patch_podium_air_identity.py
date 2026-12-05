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


# Restore Podium Air's signature red navigation accent. The standard floating
# bar derives each tab's tint from the pill's *drawn* position, not selectedIndex,
# so colour follows both the spring animation and a live horizontal drag.
def replace_once(path, source, old, new, expected=1):
    count = source.count(old)
    if count != expected:
        raise SystemExit(
            f"{path}: expected {expected} occurrence(s) of chromatic-dock target, found {count}"
        )
    return source.replace(old, new, expected)

floating_bar = project / "app/src/main/java/com/music/bitchord/ui/components/FloatingBottomBar.kt"
bar_data = floating_bar.read_text(encoding="utf-8")
bar_data = replace_once(
    str(floating_bar),
    bar_data,
    "import androidx.compose.ui.graphics.Color\n",
    "import androidx.compose.ui.graphics.Color\nimport androidx.compose.ui.graphics.lerp\n",
)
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
    "\n"
    "    // Track the pill's rendered position so adjacent tabs cross-fade through red.\n"
    "    val animatedTabIndex = if (tabStepPx > 0f && tabs.isNotEmpty()) {\n"
    "        (animatedPillOffset / tabStepPx).coerceIn(0f, tabs.lastIndex.toFloat())\n"
    "    } else {\n"
    "        selectedIndex.toFloat()\n"
    "    }\n",
)
bar_data = replace_once(
    str(floating_bar),
    bar_data,
    ".background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),",
    ".background(redAccent.copy(alpha = 0.14f)),",
)
bar_data = replace_once(
    str(floating_bar),
    bar_data,
    "            val glassTint = glassContentColor()\n"
    "            val adaptiveTint = if (useGlass) glassTint else null\n"
    "            tabs.forEachIndexed { index, tab ->\n",
    "            tabs.forEachIndexed { index, tab ->\n"
    "                val redProgress = (1f - abs(animatedTabIndex - index)).coerceIn(0f, 1f)\n"
    "                val tint = lerp(Color.White, redAccent, redProgress)\n",
)
bar_data = replace_once(
    str(floating_bar),
    bar_data,
    "                    selectedTint = adaptiveTint,\n"
    "                    unselectedTint = adaptiveTint?.copy(alpha = 0.65f),\n",
    "                    tint = tint,\n",
)
bar_data = replace_once(
    str(floating_bar),
    bar_data,
    "    /** Overrides the theme's primary/onSurfaceVariant tint — see the glass branch above. */\n"
    "    selectedTint: Color? = null,\n"
    "    unselectedTint: Color? = null,\n",
    "    /** Colour interpolated from the selection pill's rendered position. */\n"
    "    tint: Color,\n",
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
floating_bar.write_text(bar_data, encoding="utf-8")

# The liquid-glass variant uses the same red/white palette and a spring colour
# transition. Its selection pill retains the red-tinted translucent lens.
glass_bar = project / "app/src/main/java/com/music/bitchord/ui/components/GlassNavBar.kt"
glass_data = glass_bar.read_text(encoding="utf-8")
glass_data = replace_once(
    str(glass_bar),
    glass_data,
    "import androidx.compose.animation.AnimatedVisibilityScope\n",
    "import androidx.compose.animation.AnimatedVisibilityScope\n"
    "import androidx.compose.animation.animateColorAsState\n",
)
glass_data = replace_once(
    str(glass_bar),
    glass_data,
    "    val contentColor = glassContentColor()\n"
    "    val selectedColor = contentColor\n"
    "    val unselectedColor = contentColor.copy(alpha = 0.65f)\n",
    "    val contentColor = glassContentColor()\n"
    "    val selectedColor = Color(0xFFE53935)\n"
    "    val unselectedColor = Color.White\n",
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
    "            val isSelected = index == selectedIndex\n",
    "            val isSelected = index == selectedIndex\n"
    "            val tint = if (isSelected) selectedColor else unselectedColor\n",
)
glass_data = replace_once(
    str(glass_bar),
    glass_data,
    "            val icon = @Composable {\\n",
    "            val icon = @Composable {\\n"
    "                val tint by animateColorAsState(\\n"
    "                    targetValue = if (isSelected) selectedColor else unselectedColor,\\n"
    "                    animationSpec = spring<Color>(dampingRatio = 0.72f, stiffness = 320f),\\n"
    "                    label = \\"glassNavIconTint\\",\\n"
    "                )\\n",
)
glass_data = replace_once(
    str(glass_bar),
    glass_data,
    "            val title = @Composable {\\n",
    "            val title = @Composable {\\n"
    "                val tint by animateColorAsState(\\n"
    "                    targetValue = if (isSelected) selectedColor else unselectedColor,\\n"
    "                    animationSpec = spring<Color>(dampingRatio = 0.72f, stiffness = 320f),\\n"
    "                    label = \\"glassNavTitleTint\\",\\n"
    "                )\\n",
)
glass_bar.write_text(glass_data, encoding="utf-8")

# Fail the build if upstream moves either dock implementation or the accent
# interpolation is accidentally removed from the workshop overlay.
floating_result = floating_bar.read_text(encoding="utf-8")
glass_result = glass_bar.read_text(encoding="utf-8")
assert "animatedTabIndex" in floating_result
assert "lerp(Color.White, redAccent, redProgress)" in floating_result
assert "redAccent.copy(alpha = 0.14f)" in floating_result
assert "Color(0xFFE53935)" in glass_result
assert "glassNavTabTint" in glass_result
assert "Color.White" in glass_result
print("Podium Air Chromatic Dock red/white selection accents applied.")
