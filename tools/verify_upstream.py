"""Check the finished Android tree before Gradle builds the signed candidate."""
from pathlib import Path
import sys

source, android = map(Path, sys.argv[1:])
app = Path("app/src/main/java/com/music/bitchord")
shared = Path("shared/src/jvmSharedMain/kotlin/com/music/bitchord")
ui = Path("sharedUi/src/jvmSharedMain/kotlin/com/music/bitchord")

# Changes to these modules must come from the pinned source, including the
# device fallback and the same sliders that run on the upstream player.
for rel in [
    app / "playback/KaraokeProcessor.kt",
    app / "playback/karaoke/KaraokeDevice.kt",
    app / "playback/karaoke/KaraokeMasks.kt",
    app / "playback/karaoke/TrackMasks.kt",
    app / "playback/SmartTrackBuffer.kt",
    app / "playback/SmartBufferFetcher.kt",
    app / "playback/SmartBufferProtocol.kt",
    shared / "playback/karaoke/StemSeparator.kt",
    ui / "ui/player/KaraokeControl.kt",
]:
    if (source / rel).read_bytes() != (android / rel).read_bytes():
        raise SystemExit(f"Unexpected changes to upstream {rel}")


def require(path, *markers):
    text = (android / path).read_text()
    for marker in markers:
        if marker not in text:
            raise SystemExit(f"Missing {marker!r} in {path}")


for module in ("app", "wearos"):
    require(f"{module}/build.gradle.kts", 'applicationId = "com.podium.air"', 'extra["podiumVersionCode"]')
require(app / "data/AppUpdateChecker.kt", 'RELEASE_REPO = "kaizen-flims/Podium-Air"')
require(app / "playback/smart/AutomixModels.kt", "/TeamBitChord/BitChord/releases/download/v1.12/model_")
require(app / "playback/PlaybackService.kt", "syncKaraoke()", "SmartTrackBuffer.recordResolvedStream(")
require(app / "ui/screens/SettingsSheet.kt", "KaraokeAlert.asking", "smartTrackBufferingTitle", "lockScreenPlayerTitle", "GlassEditor(")
require(app / "ui/player/AndroidLyricsShareSheet.kt", "exportProgress = progress", "shareStyleBackdrop(localStyle")
require(ui / "ui/screens/HomeScreen.kt", "HomeLogoCenterFromContent", "speed_dial", "encoreCard")
require("app/src/main/AndroidManifest.xml", ".ui.lockscreen.LockScreenActivity", ".PodiumAirApplication")
require(app / "ui/components/IosMenu.kt", "geometry.bounds(f)", "menuPanel = true", "MenuMask(", "motion.step(open, dt)")
require(app / "MainActivity.kt", "accountOrigin = avatarBounds", "anchor = accountOrigin")
require(app / "ui/components/GlassDynamics.kt", "class MenuDynamics", "class ButtonDynamics")
require("app/src/main/assets/licenses/liquid-glass.txt", "MIT License")
require(app / "ui/components/ControlGlass.kt", "LocalRippleConfiguration provides null", "AppSettings.glassOptions", "style.refracts")
require(app / "ui/MainViewModel.kt", "TopPicks.artistPicks(it.picks)")
require(ui / "ui/player/NowPlayingScreen.kt", "fadeWithSlide = lyricsOpen", "SlidingPlayerDeck(")
require(app / "ui/screens/SettingsSheet.kt", "output_precision", "automix", "preferUsbDac")
for path, marker in (
    (ui / "ui/player/PlayerControls.kt", "PressCircle("),
    (ui / "ui/player/PlayerControls.kt", "ripple("),
    (ui / "ui/player/PlayerSkipMotion.kt", "fun Modifier.playerPressCircle"),
    (app / "ui/components/ControlGlass.kt", "drawOutline("),
    (app / "ui/screens/SettingsSheet.kt", "AudioSuite("),
    (Path("app/src/main/AndroidManifest.xml"), "android.permission.RECORD_AUDIO"),
    (ui / "ui/screens/HomeScreen.kt", "SantaCap"),
    (ui / "ui/player/NowPlayingScreen.kt", "LYRICS_CONTROLS_IDLE_MS"),
):
    if marker in (android / path).read_text():
        raise SystemExit(f"Unexpected {marker} in {path}")
print("Verified v1.12 Karaoke, buffering, lock screen, Home, lyric sharing and app identities.")
