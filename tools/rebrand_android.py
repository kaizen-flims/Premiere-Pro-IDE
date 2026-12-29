#!/usr/bin/env python3
"""Apply the Podium Air 2.4.1-preview branding overlay to the pinned Android source."""
from pathlib import Path
import re
import shutil
import sys

project = Path(sys.argv[1]).resolve()
branding = Path(sys.argv[2]).resolve()

settings = project / "settings.gradle.kts"
settings.write_text("""pluginManagement {
    repositories {
        google()
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        mavenCentral()
        maven("https://jitpack.io")
    }
}
rootProject.name = "Podium Air Android"
include(":shared", ":sharedUi", ":app", ":wearos")
""", encoding="utf-8")

root_gradle = project / "build.gradle.kts"
data = root_gradle.read_text(encoding="utf-8")
for old, new in [
    ('extra["bitchordVersionCode"] = 48', 'extra["podiumVersionCode"] = 35'),
    ('extra["bitchordVersionName"] = "1.12"', 'extra["podiumVersionName"] = "2.4.1-preview"'),
    ('extra["bitchordBetaSuffix"] = ""', 'extra["podiumBetaSuffix"] = ""'),
]:
    if old not in data:
        raise SystemExit(f"Expected version setting not found: {old}")
    data = data.replace(old, new)
root_gradle.write_text(data, encoding="utf-8")

app_gradle = project / "app/build.gradle.kts"
data = app_gradle.read_text(encoding="utf-8")
for old, new in [
    ('rootProject.extra["bitchordBetaSuffix"]', 'rootProject.extra["podiumBetaSuffix"]'),
    ('rootProject.extra["bitchordVersionCode"]', 'rootProject.extra["podiumVersionCode"]'),
    ('rootProject.extra["bitchordVersionName"]', 'rootProject.extra["podiumVersionName"]'),
    ('applicationId = "com.music.bitchord"', 'applicationId = "com.podium.air"'),
    ('applicationId = "com.dev.bitchord"', 'applicationId = "com.dev.podium.air"'),
]:
    if old not in data:
        raise SystemExit(f"Expected app Gradle setting not found: {old}")
    data = data.replace(old, new)

# The updater asset prefix is a build-config string. Match the declaration
# structurally so formatting/escaping changes upstream cannot break branding.
data, prefix_count = re.subn(
    r'(?m)^\s*buildConfigField\("String",\s*"UPDATE_APK_PREFIX",.*\)$',
    lambda _: r'        buildConfigField("String", "UPDATE_APK_PREFIX", "\"Podium-Air-\"")',
    data,
)
if prefix_count != 1:
    raise SystemExit(f"Expected exactly one UPDATE_APK_PREFIX declaration, found {prefix_count}")
# Keep v1.12's Kotlin 2.4.21 and bundled watch app. The Wear data layer
# requires both applications to share their package ID and signing identity.
wear = project / "wearos/build.gradle.kts"
watch = wear.read_text()
for old, new in [
    ('rootProject.extra["bitchord', 'rootProject.extra["podium'),
    ('applicationId = "com.music.bitchord"', 'applicationId = "com.podium.air"'),
    ('applicationId = "com.dev.bitchord"', 'applicationId = "com.dev.podium.air"'),
    ('"app_name", "BitChord', '"app_name", "Podium Air'),
]:
    if old not in watch:
        raise SystemExit(f"Missing Wear build setting: {old}")
    watch = watch.replace(old, new)
wear.write_text(watch)
# Confirm the app module retains the same JVM target without suppressing
# Kotlin metadata compatibility checks.
kotlin_block = """kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}"""
if kotlin_block not in data:
    raise SystemExit("Expected app Kotlin compiler options block not found.")
app_gradle.write_text(data, encoding="utf-8")

# Replace brand mentions in XML text nodes only. Avoid rewriting markup,
# attributes, or whitespace around tags. Keep Music/BitChord as the existing
# public storage folder so local files and downloads remain in place.
import xml.etree.ElementTree as ET

for base in [project / "app/src/main/res", project / "sharedUi/src/commonMain/composeResources", project / "wearos/src/main/res"]:
    if not base.exists():
        continue
    for xml in base.glob("values*/strings.xml"):
        data = xml.read_text(encoding="utf-8")
        # Preserve the existing public storage-folder name only. Do not skip
        # the entire strings.xml file: it also contains app_name, which must
        # become Podium Air for Android's installer and launcher labels.
        storage_pattern = re.compile(
            r'(<string\s+name="saved_to_bitchord_folder"[^>]*>)(.*?)(</string>)',
            re.DOTALL,
        )
        storage_match = storage_pattern.search(data)
        storage_text = storage_match.group(2) if storage_match else None
        if storage_match:
            data = storage_pattern.sub(r"\1__PODIUM_STORAGE_LABEL_PRESERVED__\3", data, count=1)
        data = re.sub(
            r'(?<=>)([^<]*[Bb]it[Cc]hord[^<]*)(?=<)',
            lambda m: re.sub(
                r'(?i)(?<![A-Za-z0-9._/:-])BitChord(?![A-Za-z0-9._/:-])',
                "Podium Air",
                m.group(1),
            ),
            data,
        )
        if storage_text is not None:
            data = data.replace("__PODIUM_STORAGE_LABEL_PRESERVED__", storage_text, 1)
        # Validate the transformed resource immediately so malformed XML is
        # caught here with its exact file path, before Gradle resource tasks.
        try:
            ET.fromstring(data)
        except ET.ParseError as exc:
            raise SystemExit(f"Invalid XML after branding in {xml}: {exc}")
        xml.write_text(data, encoding="utf-8")

# Use the supplied white Podium Air SVG as the canonical in-app logo.
white_svg_path = branding / "PodiumAir white.svg"
white_svg = white_svg_path.read_text(encoding="utf-8")
path_match = re.search(r'<path[^>]*\bd="([^"]+)"', white_svg)
if not path_match:
    raise SystemExit("Could not read path data from the supplied white SVG.")
path_data = path_match.group(1)

shared_drawables = project / "sharedUi/src/commonMain/composeResources/drawable"
shared_drawables.mkdir(parents=True, exist_ok=True)
vector_xml = f'''<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="32dp"
    android:height="32dp"
    android:viewportWidth="1024"
    android:viewportHeight="1024">
    <path
        android:fillColor="#FFFFFFFF"
        android:pathData="{path_data}"/>
</vector>
'''
for rel in [
    "app/src/main/res/drawable/ic_logo.xml",
    "sharedUi/src/commonMain/composeResources/drawable/ic_logo.xml",
]:
    (project / rel).write_text(vector_xml, encoding="utf-8")

replacements = {
    # Keep first-use model downloads compatible if upstream replaces its latest assets.
    "app/src/main/java/com/music/bitchord/playback/smart/AutomixModels.kt": [
        ("https://github.com/TeamBitChord/BitChord/releases/latest/download/model_",
         "https://github.com/TeamBitChord/BitChord/releases/download/v1.12/model_"),
    ],
    "app/src/main/java/com/music/bitchord/data/AppUpdateChecker.kt": [
        ('private const val RELEASE_REPO = "TeamBitChord/BitChord"',
         'private const val RELEASE_REPO = "kaizen-flims/Podium-Air"'),
        ('"bitchord-${info.version}.apk"', '"podium-air-${info.version}.apk"'),
    ],
    "app/src/main/java/com/music/bitchord/BitChordApplication.kt": [
        ("BitChord/${BuildConfig.VERSION_NAME} (Android; +https://github.com/TeamBitChord/BitChord)",
         "Podium Air/${BuildConfig.VERSION_NAME} (Android; +https://github.com/kaizen-flims/Podium-Air)"),
    ],
    "app/src/main/java/com/music/bitchord/data/discord/DiscordRPC.kt": [
        ("https://github.com/TeamBitChord/BitChord", "https://github.com/kaizen-flims/Podium-Air"),
    ],
    "app/src/main/java/com/music/bitchord/data/scrobbling/LastFM.kt": [
        ("BitChord (https://github.com/TeamBitChord/BitChord)",
         "Podium Air (https://github.com/kaizen-flims/Podium-Air)"),
    ],
    "app/src/main/java/com/music/bitchord/ui/screens/SettingsSheet.kt": [
        ("https://github.com/TeamBitChord/BitChord", "https://github.com/kaizen-flims/Podium-Air"),
        ('append("bitchord $version  ")', 'append("Podium Air $version  ")'),
    ],
    "app/src/main/java/com/music/bitchord/ui/player/LyricsShareCard.kt": [
        ('private const val BRAND = "BitChord"', 'private const val BRAND = "Podium Air"'),
    ],
    "app/src/main/java/com/music/bitchord/ui/replay/ReplayPoster.kt": [
        ('canvas.drawText("BitChord", POSTER_W - MARGIN, 132f, brand)',
         'canvas.drawText("Podium Air", POSTER_W - MARGIN, 132f, brand)'),
        ('brand.measureText("BitChord")', 'brand.measureText("Podium Air")'),
    ],
    "app/src/main/java/com/music/bitchord/ui/replay/ReplayStories.kt": [
        ('text = "BitChord"', 'text = "Podium Air"'),
        ("Modifier.size(width = 26.dp, height = 17.dp)", "Modifier.size(19.dp)"),
    ],
    "app/src/main/java/com/music/bitchord/ui/onboarding/OnboardingScreen.kt": [
        ("Modifier.size(width = 46.dp, height = 30.dp)", "Modifier.size(34.dp)"),
    ],
    "sharedUi/src/jvmSharedMain/kotlin/com/music/bitchord/ui/replay/ReplayCard.kt": [
        ("Modifier.size(width = 34.dp, height = 22.dp)", "Modifier.size(25.dp)"),
    ],
    "sharedUi/src/jvmSharedMain/kotlin/com/music/bitchord/ui/screens/TopPicksShelf.kt": [
        (".aspectRatio(730f / 484f)", ".aspectRatio(1f)"),
        (".height(15.dp)", ".height(17.dp)"),
        (".height(11.dp)", ".height(13.dp)"),
    ],
    "sharedUi/src/jvmSharedMain/kotlin/com/music/bitchord/ui/screens/HomeScreen.kt": [
        ("private const val LOGO_ASPECT = 730f / 484f", "private const val LOGO_ASPECT = 1f"),
        ("private const val LOGO_TO_FONT = 0.9f", "private const val LOGO_TO_FONT = 1.5f"),
    ],
    "app/src/main/java/com/music/bitchord/ui/replay/ReplayPoster.kt": [
        ("private const val LOGO_W = 66f", "private const val LOGO_W = 50f"),
        ("private const val LOGO_H = 44f", "private const val LOGO_H = 50f"),
    ],
    "app/src/main/java/com/music/bitchord/wear/WatchInstaller.kt": [
        ('private const val TAG = "BitChordWear"', 'private const val TAG = "PodiumAirWear"'),
        ('X500Name("CN=BitChord")', 'X500Name("CN=Podium Air")'),
        ('override fun getDeviceName(): String = "BitChord"',
         'override fun getDeviceName(): String = "Podium Air"'),
    ],
}
for rel, pairs in replacements.items():
    path = project / rel
    data = path.read_text(encoding="utf-8")
    for old, new in pairs:
        if old not in data:
            raise SystemExit(f"Expected branding target not found in {rel}: {old}")
        data = data.replace(old, new)
    path.write_text(data, encoding="utf-8")


# No startup animation is installed. The standalone ReactDrops animation remains
# outside the Android app and can be used in promotional material.

settings_sheet = project / "app/src/main/java/com/music/bitchord/ui/screens/SettingsSheet.kt"
data = settings_sheet.read_text(encoding="utf-8")

# Keep the settings footer focused on the project: remove upstream Developer
# and Discord links, while retaining GitHub and the Podium Air website.
developer_credit = """                append("  ")
                withLink(LinkAnnotation.Url("https://github.com/kushagrasinghx", linkStyles)) {
                    append("Developer")
                }
"""
discord_credit = """                append("  ")
                withLink(LinkAnnotation.Url("https://discord.gg/pDdKfrdHY6", linkStyles)) {
                    append("Discord")
                }
"""
for credit in (developer_credit, discord_credit):
    if credit not in data:
        raise SystemExit("Could not locate the expected Developer/Discord settings credit link.")
    data = data.replace(credit, "", 1)

old_website = 'LinkAnnotation.Url("https://bitchord.kushagrasingh.in/", linkStyles)'
if old_website not in data:
    raise SystemExit("Could not locate the expected settings Website link.")
data = data.replace(
    old_website,
    'LinkAnnotation.Url("https://podium-air-website.pages.dev/", linkStyles)',
    1,
)
data = data.replace("import com.music.bitchord.AppIcon\n", "")
# Remove the complete App Icons row by its stable neighboring section boundary.
# The row's internal layout changes frequently, so don't regex-match its UI tree.
app_icon_start = data.find("            val appIconTitle = stringResource(R.string.app_icon)")
language_section = data.find("\n        }\n\n        if (shows(SettingsCategory.LANGUAGE))", app_icon_start)
if app_icon_start < 0 or language_section < 0:
    raise SystemExit("Could not locate App Icons row boundaries in Miscellaneous settings.")
data = data[:app_icon_start] + data[language_section:]
footer_marker = 'append("\\n~YouTube Music & Listen Together Backend")'
if footer_marker not in data:
    raise SystemExit("Expected Settings footer backend credit not found.")
data = data.replace(
    footer_marker,
    footer_marker + '\n                append("\\nMade with ❤️ by Prem")',
    1,
)
account_card_marker = """                text = account?.email?.takeIf { it.isNotBlank() }
                    ?: stringResource(
                        if (signedIn) R.string.youtube_music_account else R.string.tap_to_sign_in_google,
                    ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (!signedIn) {"""
account_card_replacement = """                text = account?.email?.takeIf { it.isNotBlank() }
                    ?: stringResource(
                        if (signedIn) R.string.youtube_music_account else R.string.tap_to_sign_in_google,
                    ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Made with ❤️ by Prem",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (!signedIn) {"""
if account_card_marker not in data:
    raise SystemExit("Could not find AccountCard identity panel insertion point.")
data = data.replace(account_card_marker, account_card_replacement, 1)
settings_sheet.write_text(data, encoding="utf-8")

legacy = branding / "legacy_icon.png"
if not legacy.is_file():
    raise SystemExit("Missing branding/legacy_icon.png. Upload the Legacy icon before running this workflow.")
icon_dir = project / "app/src/main/res/drawable-nodpi"
icon_dir.mkdir(parents=True, exist_ok=True)

# The supplied launcher PNG can contain large transparent margins. Android
# preserves those margins when it rasterizes a bitmap drawable as an app icon,
# making the artwork look tiny on the home screen. Trim only transparent
# pixels, then center the artwork on a square canvas with a small safety margin.
try:
    from PIL import Image
except ImportError as exc:
    raise SystemExit("Pillow is required to normalize the launcher icon.") from exc

with Image.open(legacy) as source:
    icon = source.convert("RGBA")
    alpha = icon.getchannel("A")
    bounds = alpha.getbbox()
    if bounds is None:
        raise SystemExit("Legacy icon is fully transparent.")
    artwork = icon.crop(bounds)
    side = max(artwork.width, artwork.height)
    canvas_size = max(1024, side)
    margin = round(canvas_size * 0.035)
    available = canvas_size - margin * 2
    scale = min(available / artwork.width, available / artwork.height)
    resized = artwork.resize(
        (max(1, round(artwork.width * scale)), max(1, round(artwork.height * scale))),
        Image.Resampling.LANCZOS,
    )
    canvas = Image.new("RGBA", (canvas_size, canvas_size), (0, 0, 0, 0))
    position = ((canvas_size - resized.width) // 2, (canvas_size - resized.height) // 2)
    canvas.alpha_composite(resized, position)
    canvas.save(icon_dir / "legacy_icon.png", optimize=True)
print(f"Launcher icon normalized: trimmed transparent padding from {icon.size[0]}x{icon.size[1]} to {canvas_size}x{canvas_size}")

watch_res = project / "wearos/src/main/res/drawable-nodpi"
watch_res.mkdir(parents=True, exist_ok=True)
shutil.copy2(icon_dir / "legacy_icon.png", watch_res / "legacy_icon.png")
watch_manifest = project / "wearos/src/main/AndroidManifest.xml"
watch_manifest.write_text(watch_manifest.read_text().replace("@mipmap/ic_launcher", "@drawable/legacy_icon"))

manifest = project / "app/src/main/AndroidManifest.xml"
data = manifest.read_text(encoding="utf-8")
data = data.replace('@mipmap/ic_launcher_round', '@drawable/legacy_icon')
data = data.replace('@mipmap/ic_launcher', '@drawable/legacy_icon')
# The home-screen launcher entry is an activity-alias and carries its own
# icon attribute. Point that alias at the same Legacy icon as the application
# itself, otherwise the launcher keeps showing BitChord's old adaptive icon.
alias_pattern = re.compile(
    r'(<activity-alias\s+android:name="\.LauncherDefault".*?</activity-alias>)',
    re.DOTALL,
)
data, alias_count = alias_pattern.subn(
    lambda m: m.group(1).replace('@mipmap/ic_launcher', '@drawable/legacy_icon'),
    data,
)
if alias_count != 1:
    raise SystemExit(f"Expected exactly one LauncherDefault alias, found {alias_count}")
data, removed_alias_count = re.subn(
    r'\s*<activity-alias\s+android:name="\.Launcher(?!Default)[^"]+".*?</activity-alias>',
    "",
    data,
    flags=re.DOTALL,
)
if removed_alias_count < 1:
    raise SystemExit("Expected to remove the obsolete launcher icon aliases.")
manifest.write_text(data, encoding="utf-8")

app_icon = project / "app/src/main/java/com/music/bitchord/AppIcon.kt"
if app_icon.exists():
    app_icon.unlink()

shutil.copy2(branding / "PodiumAir black.svg", project / "app/src/main/assets/Logo.svg")
white_svg = (branding / "PodiumAir white.svg").read_text(encoding="utf-8")
shutil.copy2(branding / "PodiumAir white.svg", project / "app/src/main/assets/LogoTransparent.svg")
path_match = re.search(r'<path[^>]*\bd="([^"]+)"', white_svg)
if not path_match:
    raise SystemExit("Could not read path data from the supplied white SVG.")
path_data = path_match.group(1)
notification = project / "app/src/main/res/drawable/ic_notification_logo.xml"
notification.write_text(f'''<!-- Podium Air notification mark. Android renders this as a white silhouette. -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="24dp"
    android:height="24dp"
    android:viewportWidth="24"
    android:viewportHeight="24">
    <group android:scaleX="0.0234375" android:scaleY="0.0234375">
        <path android:fillColor="#FFFFFFFF" android:pathData="{path_data}"/>
    </group>
</vector>
''', encoding="utf-8")

assert 'applicationId = "com.podium.air"' in app_gradle.read_text(encoding="utf-8")
assert 'extra["podiumVersionCode"] = 35' in root_gradle.read_text(encoding="utf-8")
assert 'extra["podiumVersionName"] = "2.4.1-preview"' in root_gradle.read_text(encoding="utf-8")
assert (icon_dir / "legacy_icon.png").is_file()
assert (shared_drawables / "ic_logo.xml").is_file()
assert "Podium Air $version" in (project / "app/src/main/java/com/music/bitchord/ui/screens/SettingsSheet.kt").read_text(encoding="utf-8")
lyrics_card_result = (project / "app/src/main/java/com/music/bitchord/ui/player/LyricsShareCard.kt").read_text(encoding="utf-8")
assert 'private const val BRAND = "Podium Air"' in lyrics_card_result
assert 'private const val BRAND = "BitChord"' not in lyrics_card_result
assert "Made with ❤️ by Prem" in (project / "app/src/main/java/com/music/bitchord/ui/screens/SettingsSheet.kt").read_text(encoding="utf-8")
replay_host = project / "app/src/main/java/com/music/bitchord/ui/replay/year/ReplayYearHost.kt"
replay_model = project / "app/src/main/java/com/music/bitchord/ui/replay/year/ReplayYearModel.kt"
replay_home = (project / "sharedUi/src/jvmSharedMain/kotlin/com/music/bitchord/ui/screens/HomeScreen.kt").read_text(encoding="utf-8")
replay_main = (project / "app/src/main/java/com/music/bitchord/MainActivity.kt").read_text(encoding="utf-8")
assert replay_host.is_file() and replay_model.is_file()
assert "ReplayYearButton" in replay_home
assert "ReplayYearHost" in replay_main
assert "replay_year_open" in (project / "app/src/main/res/values/strings.xml").read_text(encoding="utf-8")

settings_result = (project / "app/src/main/java/com/music/bitchord/ui/screens/SettingsSheet.kt").read_text(encoding="utf-8")
assert "appIconTitle" not in settings_result
assert "com.music.bitchord.AppIcon" not in settings_result
manifest_result = manifest.read_text(encoding="utf-8")
assert 'android:name=".LauncherDefault"' in manifest_result
assert not re.search(r'android:name="\.Launcher(?!Default)', manifest_result)
assert 'RELEASE_REPO = "kaizen-flims/Podium-Air"' in (project / "app/src/main/java/com/music/bitchord/data/AppUpdateChecker.kt").read_text(encoding="utf-8")
print("Podium Air Android branding applied and verified.")
