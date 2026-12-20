#!/usr/bin/env python3
"""Check generated Android source contract. This is not an on-device playback test."""
from pathlib import Path
import sys
import xml.etree.ElementTree as ET
root = Path(sys.argv[1])
src = root / "app/src/main"
app = src / "java/com/music/bitchord"
home = root / "sharedUi/src/jvmSharedMain/kotlin/com/music/bitchord/ui/screens/HomeScreen.kt"
main = (app / "MainActivity.kt").read_text()
assert not any(x in main for x in ("EncoreHost", "ReplayYearHost", "replayYearBadge"))
assert "ReplayYearButton" not in home.read_text()
assert not (app / "ui/replay/year/EncoreHost.kt").exists()
assert "val playlists: List<NameEntry> = emptyList()" in (app / "data/stats/ListeningStats.kt").read_text()
onboarding = (app / "ui/onboarding/OnboardingScreen.kt").read_text()
assert onboarding.index("private const val PAGE_CLOUD = 1") < onboarding.index("private const val PAGE_CONNECT = 2")
assert "CloudGoogle.start(context)" in onboarding and "onSkip = proceedToMusic" in onboarding
assert main.count("CloudGoogle.receive(") == 2
ns = "{http://schemas.android.com/apk/res/android}"
manifest = ET.parse(src / "AndroidManifest.xml")
main_activity = next(e for e in manifest.iter("activity") if e.attrib.get(ns+"name") == ".MainActivity")
assert main_activity.attrib.get(ns+"theme") == "@style/Theme.PodiumAir"
assert main_activity.attrib.get(ns+"exported") == "true"
filters = [f for f in main_activity.findall("intent-filter") if any(
    e.attrib.get(ns+"scheme") == "com.podium.air" and
    e.attrib.get(ns+"host") == "cloud-auth" and
    e.attrib.get(ns+"path") == "/callback" for e in f.findall("data"))]
assert len(filters) == 1
assert {e.attrib.get(ns+"name") for e in filters[0].findall("category")} == {
    "android.intent.category.DEFAULT", "android.intent.category.BROWSABLE"}
assert {e.attrib.get(ns+"name") for e in filters[0].findall("action")} == {"android.intent.action.VIEW"}
auth = (app / "data/backup/CloudAuth.kt").read_text()
assert 'TOKEN + "pkce"' in auth and 'expectedId == null || expectedId == id' in auth
assert 'identity.getValue("id")' in auth
oauth = (app / "data/backup/CloudGoogle.kt").read_text()
assert "code_challenge_method" in oauth and '"s256"' in oauth and "SecureRandom" in oauth
assert "identities/authorize" in oauth and "CloudAuth.userId" in oauth and "skip_http_redirect" in oauth
backup = (app / "data/backup/DriveBackup.kt").read_text()
assert 'check(_settings.value.account == previous)' in backup
assert "session.account to _settings.value.needsDevice" in backup
assert "identity = " not in backup[backup.index("suspend fun completeGoogle"):backup.index("suspend fun deleteGoogleAccount")]
service = (app / "playback/PlaybackService.kt").read_text()
fn = service[service.index("private fun lookForBetterCopy"):service.index("private fun upgradeQualityNow")]
assert fn.index("if (!player.isPlaying || player.playbackState != Player.STATE_READY) return") < fn.index("upgradeJob = scope.launch")
assert "TIMING source selection:" in service and "TIMING first audio:" in service
assert "START_PLAYBACK_MS = 500" in service
print("Candidate source contract passed: seasonal UI retired, Google account precedes music login, PKCE/account binding, startup priority.")
