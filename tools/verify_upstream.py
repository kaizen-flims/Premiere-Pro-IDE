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
require(ui / "ui/screens/HomeScreen.kt", "capTap", "speed_dial", "encoreCard")
require("app/src/main/AndroidManifest.xml", ".ui.lockscreen.LockScreenActivity", ".PodiumAirApplication")
print("Verified v1.12 Karaoke, buffering, lock screen, Home, lyric sharing and app identities.")
