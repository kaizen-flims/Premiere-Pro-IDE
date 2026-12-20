#!/usr/bin/env python3
"""Replace upstream Drive transport, consent and strings. Keep worker class names for existing installs."""
from pathlib import Path
import re
import shutil
import sys
import xml.etree.ElementTree as ET

project = Path(sys.argv[1]).resolve()
root = Path(__file__).resolve().parents[1] / "cloud"
src = project / "app/src/main"
app = src / "java/com/music/bitchord"
backup = app / "data/backup"
screens = app / "ui/screens"


def section(s, start, end, body):
    left = s.index(start)
    return s[:left] + body + s[s.index(end, left):]


def change(s, old, new):
    if s.count(old) != 1:
        raise SystemExit(f"Cloud overlay expected one {old!r}")
    return s.replace(old, new)


for name in ["Api", "Auth"]:
    (backup / f"Drive{name}.kt").unlink()
    shutil.copyfile(root / f"Cloud{name}.kt", backup / f"Cloud{name}.kt")
shutil.copyfile(root / "CloudAccount.kt", screens / "CloudAccount.kt")
shutil.copyfile(root / "CloudGoogle.kt", backup / "CloudGoogle.kt")
gradle = project / "app/build.gradle.kts"
gradle.write_text(section(gradle.read_text(), "    // ---- Google Drive backup:", "    // Opens the watch app", ""))

path = backup / "DriveBackup.kt"
s = path.read_text().replace("import android.content.Intent", """import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.NonCancellable""")
s = change(s, '"bitchord_drive_backup"', '"podium_air_cloud"')
s = change(s, "        _settings.value = read()", """        _settings.value = read()
        // Drive credentials are never Cloud credentials. Keep on-device months.
        if (_settings.value.account == null) {
            PeerListening.clear()
            ReplaySync.clearSynced(app)
        }""")
s = section(s, "    // ---- Account", "    // ---- Devices", """    // Account transitions are serialized with uploads, restores and deletions.
    suspend fun signIn(context: Context, username: String, password: String, create: Boolean) {
        val app = context.applicationContext
        val first = running.withLock {
            val existing = _settings.value.account
            check(existing == null || existing == username)
            val token = CloudAuth.login(app,username,password,create)
            val found = ReplaySync.devices(token)
            save { it.copy(account = username, accountName = null, needsSignIn = false, lastError = null) }
            _devices.value = Devices.Loaded(found)
            _settings.value.needsDevice && found.isEmpty()
        }
        if (first) chooseNewDevice(app)
    }

    // A linked identity must resolve to the same Auth UUID. Preserve device
    // identity and RLS ownership; no backup rows need to be copied or renamed.
    suspend fun completeGoogle(context: Context, previous: String?, expected: String?,
                               code: String, verifier: String) {
        val app = context.applicationContext
        val (connectedAccount, first) = running.withLock {
            check(_settings.value.account == previous) { "Account changed during sign-in." }
            val session = CloudAuth.exchangeGoogle(app,code,verifier,expected)
            save { it.copy(account = session.account, accountName = session.displayName,
                needsSignIn = false, lastError = null) }
            session.account to _settings.value.needsDevice
        }
        // Cloud/device discovery should not block the onboarding transition.
        scope.launch {
            refreshDevices(app)
            val found = _devices.value
            if (first && _settings.value.account == connectedAccount && found is Devices.Loaded && found.list.isEmpty()) chooseNewDevice(app)
        }
    }

    suspend fun deleteGoogleAccount(context: Context) {
        running.withLock {
            val account = requireNotNull(_settings.value.account)
            CloudAuth.removeGoogle(context,account)
            leave(context.applicationContext)
        }
    }

    private suspend fun leave(context: Context): String? = withContext(Dispatchers.IO + NonCancellable) {
        val token = CloudAuth.forget(context)
        prefs.edit { remove(KEY_LAST_PULL) }
        save {
            Settings(frequency = it.frequency, overCellular = it.overCellular,
                identity = DeviceIdentity(installId = UUID.randomUUID().toString()))
        }
        _devices.value = Devices.Unknown
        _result.value = null
        ReplaySync.clearSynced(context)
        PeerListening.clear()
        ListeningStats.peersChanged()
        token
    }

    fun disconnect(context: Context) {
        val app = context.applicationContext
        scope.launch {
            val token = running.withLock { leave(app) }
            // Sign-out always works offline. Revoke only this session when reachable.
            if (token != null) runCatching {
                CloudApi.request("/auth/v1/logout?scope=local",token,kotlinx.serialization.json.JsonObject(emptyMap()))
            }
        }
    }

    suspend fun deleteAccount(context: Context, username: String, password: String) {
        running.withLock {
            check(username == _settings.value.account)
            CloudAuth.remove(username,password)
            leave(context.applicationContext)
        }
    }

""")
s = section(s, "    /**\n     * Runs [block] with a token", '    /** "Google Pixel 8"', """    private suspend fun <T> withToken(context: Context, block: suspend (String) -> T): T {
        val account = _settings.value.account ?: throw NeedsSignIn()
        try {
            val first = CloudAuth.token(context,account)
            return try {
                block(first)
            } catch (_: CloudApi.Unauthorized) {
                block(CloudAuth.token(context,account,first))
            }
        } catch (e: NeedsSignIn) {
            save { if (it.account == account) it.copy(needsSignIn = true) else it }
            throw e
        }
    }

""")
s = s.replace("DriveApi.DriveError", "CloudApi.CloudError")
s = s.replace("if (s.account == null) return RunOutcome.NeedsSignIn", "if (s.account == null || s.needsSignIn) return RunOutcome.NeedsSignIn")
s = change(s, "        if (_settings.value.account == null) {\n            _devices", """        val account = _settings.value.account
        if (account == null) {
            _devices""")
s = s.replace("_devices.value = try {", "val result = try {")
s = change(s, "            Devices.Failed(e.message ?: e.javaClass.simpleName)\n        }",
           """            Devices.Failed(e.message ?: e.javaClass.simpleName)
        }
        if (_settings.value.account == account) _devices.value = result""")
s = s.replace("Google account", "PodiumAir account").replace("Google Drive", "PodiumAir Cloud")
path.write_text(s)

path = backup / "ReplaySync.kt"
s = path.read_text().replace("DriveApi", "CloudApi").replace(".DriveFile", ".CloudFile").replace(".md5", ".digest")
s = re.sub(r"^ +(?:properties = mapOf|existingId = ).*\n", "", s, flags=re.M)
s = change(s, "    private const val KIND =", """    // Keep login, networking, third-party account and device preferences local.
    private val syncedKeys = setOf("audio_quality_wifi","audio_quality_cellular","audio_quality_download",
        "crossfade_seconds","skip_silence","loudness_normalization","playback_speed","theme_mode","app_font",
        "autoplay","reduce_animation","hide_lyrics_preview","liquid_glass","progressive_blur","animated_canvas",
        "player_theme","full_bleed_artwork","lyrics_blur")
    private const val KIND =""")
s = s.replace("AppSettings.exportPrefs().mapNotNull", "AppSettings.exportPrefs().filterKeys { it in syncedKeys }.mapNotNull")
s = change(s, "AppSettings.importPrefs(manifest.settings.mapValues { it.value.decoded() })",
           """val incoming = manifest.settings.filterKeys { it in syncedKeys }.mapValues { it.value.decoded() }
        AppSettings.importPrefs((AppSettings.exportPrefs() - syncedKeys) + incoming)""")
s = change(s, "gunzip(CloudApi.download(token, file.id)).decodeToString())", """gunzip(CloudApi.download(token, file.id)).decodeToString()).also { manifest ->
            check(manifest.schema == DeviceManifest.SCHEMA && manifest.deviceId == file.properties[DEVICE_ID])
            check(manifest.months.keys.all { it.matches(Regex("[0-9]{4}-(0[1-9]|1[0-2])")) })
        }""")
s = s.replace("runCatching { readManifest(token, file) }.getOrNull() ?: return@mapNotNull null", "readManifest(token, file)")
s = s.replace("runCatching { readManifest(token, it) }.getOrNull()", "readManifest(token, it)")
s = change(s, "            val plan = SyncPlanner.pull(", """            check(files.keys.containsAll(device.manifest.months.keys)) { "Incomplete cloud backup. Retry sync." }
            val plan = SyncPlanner.pull(""")
s = section(s,"                // Parsed before it is kept:", "            }\n            plan.drop", """                check(BucketMath.hash(bytes) == device.manifest.months[month] &&
                    BucketMath.decode(bytes).month == month) { "Cloud month changed. Retry sync." }
                PeerListening.putMonth(device.deviceId, device.name, device.updatedAt, month, bytes, file.digest)
                downloaded++
                changed = true
""")
s = change(s, "val months = manifest.months.keys.filter { it in files }.sorted()", """check(files.keys.containsAll(manifest.months.keys)) { "Incomplete backup. Sync the original device first." }
        val months = manifest.months.keys.sorted()""")
s = change(s, "month to BucketMath.decode(bytes)", """check(BucketMath.hash(bytes) == manifest.months[month]) { "Backup changed. Retry restore." }
            month to BucketMath.decode(bytes).also { check(it.month == month) }""")
s = change(s, "GZIPInputStream(bytes.inputStream()).use { it.readBytes() }", """GZIPInputStream(bytes.inputStream()).use { stream ->
        val result = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        while (true) {
            val n = stream.read(buf)
            if (n < 0) break
            check(result.size() + n <= 24 * 1024 * 1024) { "Cloud file too large." }
            result.write(buf,0,n)
        }
        result.toByteArray()
    }""")
assert "DriveApi" not in s and "existingId =" not in s
path.write_text(s.replace("Google Drive","PodiumAir Cloud"))

path = app / "data/stats/BucketMath.kt"
s = change(path.read_text(), "        val albums = LinkedHashMap", """        val playlists = LinkedHashMap<String, NameEntry>()
        (a.playlists + b.playlists).forEach { entry ->
            playlists.merge(entry.id ?: entry.name, entry.deepCopy()) { x,y -> x.also { it.absorb(y) } }
        }
        val albums = LinkedHashMap""")
s = s.replace("            albums = albums.values.toList(),", "            albums = albums.values.toList(),\n            playlists = playlists.values.toList(),")
s = s.replace("        val oldAlbums =", "        val oldPlaylists = b.playlists.associateBy { it.id ?: it.name }\n        val oldAlbums =")
s = s.replace("            albums = a.albums.", "            playlists = a.playlists.mapNotNull { it.minus(oldPlaylists[it.id ?: it.name]) },\n            albums = a.albums.")
path.write_text(s)

path = screens / "DriveBackupScreen.kt"
s = re.sub(r"^import (android.app.Activity|androidx.activity[.].*|com.google.android.gms[.].*|.*[.]DriveAuth)\n", "", path.read_text(), flags=re.M)
s = section(s, "    val available = remember", "    // The device list", """    var afterSignIn by remember { mutableStateOf<(() -> Unit)?>(null) }
    var deleting by remember { mutableStateOf(false) }
    val afterConnect: () -> Unit = {
        if (DriveBackup.settings.value.needsDevice) onOpenDevices()
    }
    fun signIn(then: () -> Unit) { afterSignIn = then }
    if (afterSignIn != null || deleting) {
        CloudAccount(settings.account, deleting, onDismiss = {
            afterSignIn = null
            deleting = false
        }, onDone = {
            val then = afterSignIn
            afterSignIn = null
            deleting = false
            then?.invoke()
        })
    }

""")
s = section(s, "        if (!available)", "        // ---- Last sync", "")
s = change(s, "        // ---- Last sync", """        if (!connected) {
            SettingsGroup(topSpacing = 0.dp, header = stringResource(R.string.drive_account_header),
                footer = stringResource(R.string.drive_backup_footer)) {
                SettingsRow(icon = SfIcons.Person, title = stringResource(R.string.drive_connect),
                    subtitle = stringResource(R.string.drive_connect_subtitle), onClick = { signIn(afterConnect) })
            }
            return@Column
        }

        // ---- Last sync""")
s = change(s, "            footer = connectError?.let { stringResource(R.string.drive_connect_failed, it) },\n","")
s = section(s,"                account == null -> SettingsRow(", "                settings.needsSignIn", "                account == null -> Unit\n")
s = change(s,"        Spacer(Modifier.height(32.dp))","""        SettingsGroup {
            if (settings.needsSignIn) {
                SettingsRow(icon = SfIcons.Person, title = stringResource(R.string.disconnect),
                    enabled = !running, onClick = onConfirmDisconnect)
                RowDivider()
            }
            SettingsRow(icon = SfIcons.Warning, title = "Delete PodiumAir account",
                enabled = !running, onClick = { deleting = true })
        }
        Spacer(Modifier.height(32.dp))""")
s = s.replace("Google Drive backup", "PodiumAir Cloud")
s = s.replace("title = account,\n", "title = settings.accountName ?: account,\n")
s = s.replace("subtitle = account.takeIf { settings.accountName != null },", "subtitle = if (account.startsWith(\"google:\")) null else account.takeIf { settings.accountName != null },")
s = change(s, "            SettingsRow(icon = SfIcons.Warning, title = \"Delete PodiumAir account\",", """            if (settings.account?.startsWith("google:") == false && !settings.needsSignIn) {
                val linkStatus by com.music.bitchord.data.backup.CloudGoogle.status.collectAsStateWithLifecycle()
                SettingsRow(icon = SfIcons.Person, title = "Link Google account",
                    subtitle = "Keep your existing listening history and backups",
                    enabled = !running && !linkStatus.busy, onClick = { scope.launch {
                        com.music.bitchord.data.backup.CloudGoogle.start(context, link = true)
                    } })
                linkStatus.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                RowDivider()
            }
            SettingsRow(icon = SfIcons.Warning, title = "Delete PodiumAir account",""")
assert not any(t in s for t in ("DriveAuth","connectError","Google Drive","!available"))
path.write_text(s)

# Drop only obsolete translated entries so every locale falls back to the
# correct account and provider labels. Retain localized schedule and progress.
strings = {
    "backup_title": "PodiumAir Cloud",
    "backup_unavailable": "PodiumAir Cloud is unavailable.",
    "account_header": "PodiumAir account",
    "connect": "Sign in with Google",
    "connect_subtitle": "Sync listening history across your devices",
    "sign_in_again_subtitle": "Sign in again to resume PodiumAir Cloud.",
    "backup_footer": "Signing in backs up listening history, device name and selected playback and appearance settings to Supabase. Music files and sign-ins stay on this phone. You can remove backups or delete your account here.",
    "restore_connect_first": "Sign in to PodiumAir first",
    "disconnect_confirm_title": "Sign out of PodiumAir Cloud?",
    "choose_device_subtitle": "Back up as a new device or restore from PodiumAir Cloud",
    "remove_confirm_body": "This permanently deletes the device backup from PodiumAir Cloud and removes its listening from your synced totals.",
    "delete_mine_body": "This deletes the cloud backup and turns off automatic sync. Local listening stays here. Sync now creates a new backup.",
    "restore_as_subtitle": "Pick a device in PodiumAir Cloud",
    "disconnect_confirm_body": "Sync stops. Backups stay in PodiumAir Cloud. Listening from other devices is removed from this phone until you sync again.",
    "backup_row_subtitle": "Back up your listening history and selected settings",
    "restore_as_footer": "This phone takes over the selected backup, including its listening history and selected settings.",
    "restore_confirm_body": "This phone becomes %1$s. Its listening history and selected settings are restored. It will sync as %1$s. Sign-ins stay local.",
}
for path in (src / "res").glob("values*/strings.xml"):
    default = path.parent.name == "values"
    s = path.read_text()
    for name, text in strings.items():
        tag = f'<string name="drive_{name}">'
        s, count = re.subn(fr'<string name="drive_{name}"[^>]*>.*?</string>',
                           tag + text + "</string>" if default else "", s, flags=re.S)
        if default and count != 1:
            raise SystemExit(f"Missing or duplicate string {name}")
    s = s.replace("Google Drive", "PodiumAir Cloud")
    path.write_text(s)
    ET.parse(path)
for path in [src / "res/xml/backup_rules.xml", src / "res/xml/data_extraction_rules.xml"]:
    s = path.read_text().replace('path="bitchord_drive_backup.xml" />',
        'path="bitchord_drive_backup.xml" />\n'
        '        <exclude domain="sharedpref" path="podium_air_drive_backup.xml" />\n'
        '        <exclude domain="sharedpref" path="podium_air_cloud.xml" />')
    assert "podium_air_cloud.xml" in s
    path.write_text(s)
    ET.parse(path)
print("PodiumAir Cloud installed with Supabase Auth and private device sync.")
