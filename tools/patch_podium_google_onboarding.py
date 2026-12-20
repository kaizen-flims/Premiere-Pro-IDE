#!/usr/bin/env python3
"""Insert the Cloud account step into the existing native onboarding flow."""
from pathlib import Path
import re
import sys
import xml.etree.ElementTree as ET

root = Path(sys.argv[1]) / "app/src/main"
app = root / "java/com/music/bitchord"

def change(s, old, new):
    if s.count(old) != 1:
        raise SystemExit(f"Onboarding overlay expected one {old!r}")
    return s.replace(old,new)

p = app / "ui/onboarding/OnboardingScreen.kt"
s = p.read_text()
s = change(s, "import androidx.compose.runtime.remember\n", """import androidx.compose.runtime.remember
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import com.music.bitchord.data.backup.CloudGoogle
import com.music.bitchord.data.backup.DriveBackup
import com.music.bitchord.ui.screens.CloudAccount
import kotlinx.coroutines.launch
""")
s = change(s, "    val focusManager = LocalFocusManager.current\n", """    val focusManager = LocalFocusManager.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val cloud by DriveBackup.settings.collectAsState()
    val cloudStatus by CloudGoogle.status.collectAsState()
    var showExistingAccount by rememberSaveable { mutableStateOf(false) }
    val cloudConnected = cloud.account != null && !cloud.needsSignIn
    val proceedToMusic: () -> Unit = {
        if (signedIn) onFinish() else page = PAGE_CONNECT
    }
    if (showExistingAccount) CloudAccount(
        current = cloud.account, deleting = false,
        onDismiss = { showExistingAccount = false },
        onDone = { showExistingAccount = false },
    )
    LaunchedEffect(page, cloudConnected) {
        if (page == PAGE_CLOUD && cloudConnected) proceedToMusic()
    }
""")
s = change(s, "    BackHandler(enabled = page == PAGE_CONNECT) { page = PAGE_NAME }", """    BackHandler(enabled = page != PAGE_NAME) {
        page = if (page == PAGE_CONNECT && !cloudConnected) PAGE_CLOUD else PAGE_NAME
    }""")
s = change(s, "val palette = cyclingMeshPalette(if (page == PAGE_NAME) WelcomeMeshPalettes else ConnectPalettes)", """val palette = cyclingMeshPalette(when (page) {
        PAGE_NAME -> WelcomeMeshPalettes
        PAGE_CLOUD -> CloudPalettes
        else -> ConnectPalettes
    })""")
s = change(s, "                            if (signedIn) onFinish() else page = PAGE_CONNECT", """                            if (cloudConnected) proceedToMusic() else page = PAGE_CLOUD""")
s = change(s, "                    else -> ConnectPage(\n                        onBack = { page = PAGE_NAME },", """                    PAGE_CLOUD -> ConnectPage(
                        onBack = { page = PAGE_NAME },
                        onSignIn = { scope.launch { CloudGoogle.start(context) } },
                        onSkip = proceedToMusic,
                        title = "Sign in to PodiumAir",
                        body = "Keep your listening history and preferences in sync across your devices. This account is separate from YouTube Music.",
                        busy = cloudStatus.busy,
                        error = cloudStatus.error,
                        onExisting = { showExistingAccount = true },
                    )
                    else -> ConnectPage(
                        onBack = { page = if (cloudConnected) PAGE_NAME else PAGE_CLOUD },""")
s = change(s, """private fun ColumnScope.ConnectPage(
    onBack: () -> Unit,
    onSignIn: () -> Unit,
    onSkip: () -> Unit,
) {""", """private fun ColumnScope.ConnectPage(
    onBack: () -> Unit,
    onSignIn: () -> Unit,
    onSkip: () -> Unit,
    title: String = stringResource(R.string.onboarding_connect_title),
    body: String = stringResource(R.string.onboarding_connect_body),
    busy: Boolean = false,
    error: String? = null,
    onExisting: (() -> Unit)? = null,
) {""")
s = change(s, "Title(stringResource(R.string.onboarding_connect_title))", "Title(title)")
s = change(s, "text = stringResource(R.string.onboarding_connect_body),", "text = body,")
s = change(s, """    PillButton(
        label = stringResource(R.string.onboarding_sign_in_google),
        onClick = onSignIn,
        primary = true,""", """    error?.let {
        Text(it, color = Color.White, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(12.dp))
    }
    PillButton(
        label = if (busy) "Signing in…" else stringResource(R.string.onboarding_sign_in_google),
        onClick = onSignIn,
        enabled = !busy,
        primary = true,""")
s = change(s, """        label = stringResource(R.string.onboarding_skip_sign_in),
        onClick = onSkip,
        primary = false,
    )
    Spacer(Modifier.height(16.dp))""", """        label = stringResource(R.string.onboarding_skip_sign_in),
        onClick = onSkip,
        enabled = !busy,
        primary = false,
    )
    if (onExisting != null) {
        Spacer(Modifier.height(8.dp))
        androidx.compose.material3.TextButton(onClick = onExisting, enabled = !busy,
            modifier = Modifier.fillMaxWidth()) {
            Text("Already have a PodiumAir username?", color = Color.White)
        }
    }
    Spacer(Modifier.height(16.dp))""")
s = change(s, "private const val PAGE_CONNECT = 1", """private const val PAGE_CLOUD = 1
private const val PAGE_CONNECT = 2

private val CloudPalettes = listOf(
    MeshPalette(listOf(Color(0xFF164C91), Color(0xFF4478F5), Color(0xFF8B54C9), Color(0xFF102647))),
    MeshPalette(listOf(Color(0xFF005B77), Color(0xFF49B7CE), Color(0xFF4A519B), Color(0xFF192644))),
)""")
p.write_text(s)

main = app / "MainActivity.kt"
s = main.read_text()
s = change(s, "        MusicLink.consume(intent)\n        setContent", """        MusicLink.consume(intent)
        com.music.bitchord.data.backup.CloudGoogle.receive(this, intent)
        setContent""")
s = change(s, "        setIntent(intent)\n        PlayerDeepLink.consume(intent)", """        setIntent(intent)
        if (com.music.bitchord.data.backup.CloudGoogle.receive(this, intent)) return
        PlayerDeepLink.consume(intent)""")
main.write_text(s)
manifest = root / "AndroidManifest.xml"
s = manifest.read_text()
# Target the MainActivity element rather than its theme. Branding has already
# renamed Theme.BitChord to Theme.PodiumAir when the production workflow runs.
pattern = re.compile(r'(<activity\s+android:name="\.MainActivity"[^>]*>)(\s*<intent-filter>)')
callback = """\n            <intent-filter>
                <action android:name="android.intent.action.VIEW" />
                <category android:name="android.intent.category.DEFAULT" />
                <category android:name="android.intent.category.BROWSABLE" />
                <data android:scheme="com.podium.air" android:host="cloud-auth" android:path="/callback" />
            </intent-filter>"""
if 'android:host="cloud-auth"' in s:
    raise SystemExit("Cloud callback already installed")
s, count = pattern.subn(lambda m: m.group(1) + callback + m.group(2), s)
if count != 1:
    raise SystemExit(f"Expected one MainActivity with intent-filter; found {count}")
ET.fromstring(s)
manifest.write_text(s)
print("Google-backed PodiumAir account step installed before the YouTube Music step.")
