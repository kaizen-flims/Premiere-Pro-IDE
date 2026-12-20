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
s = change(s, "import com.music.bitchord.data.settings.AppSettings\n", """import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.settings.AppFont
import com.music.bitchord.data.settings.AudioQuality
import com.music.bitchord.data.settings.DownloadQuality
import com.music.bitchord.data.settings.EqualizerMode
import com.music.bitchord.data.settings.GlassPreferences
import com.music.bitchord.data.settings.LibrarySort
import com.music.bitchord.data.settings.LibraryViewType
import com.music.bitchord.data.settings.LocalMusicSort
import com.music.bitchord.data.settings.PlayerTheme
import com.music.bitchord.data.settings.ThemeMode
import com.music.bitchord.playback.EqLayout
""")
s = change(s, "object ReplaySync {", """// Only deliberately enumerated, portable settings can leave this device.
// A new preference is local by default until reviewed; credential, identity,
// filesystem, third-party service, network and hardware settings never enter
// the backup policy just because they share the AppSettings preference file.
internal object CloudPreferences {
    private val booleanKeys = setOf(
        "smart_fade_enabled", "automix_art_transition", "automix_mini_art_transition",
        "sleep_timer_fade_out", "skip_silence", "loudness_normalization",
        "loudness_off_on_speaker", "equalizer_enabled", "equalizer_focused",
        "autoplay", "shuffle_enabled", "show_nerd_stats", "show_best_part",
        "show_listen_together_button", "reduce_animation", "stop_on_task_removed",
        "hide_volume_bar", "hide_status_bar_in_player", "hide_song_status",
        "hide_lyrics_preview", "lyrics_card_logo", "show_queue_history",
        "swipe_to_play_next", "dont_repeat_suggestions", "prefer_music_only",
        "hide_recents", "hide_home_videos", "hide_top_picks", "hide_home_moods",
        "square_video_thumbnails", "smart_version_alignment", "reduce_dynamic_blur",
        "disable_blend_effects", "liquid_glass", "glass_performance",
        "progressive_blur", "lyrics_blur", "animated_canvas",
        "disable_spotify_canvas", "spotify_canvas_auto_hide", "prioritize_spotify_canvas",
        "full_bleed_artwork", "full_bleed_detail_artwork", "show_total_duration",
        "synced_lyrics", "prioritize_syllable_sync", "replay_genres", "filter_non_music_audio",
    )
    private val enumKeys = mapOf(
        "audio_quality_wifi" to AudioQuality.entries.map { it.name }.toSet(),
        "audio_quality_cellular" to AudioQuality.entries.map { it.name }.toSet(),
        "audio_quality_download" to DownloadQuality.entries.map { it.name }.toSet(),
        "theme_mode" to ThemeMode.entries.map { it.name }.toSet(),
        "app_font" to AppFont.entries.map { it.name }.toSet(),
        "equalizer_mode" to EqualizerMode.entries.map { it.name }.toSet(),
        "player_theme" to PlayerTheme.entries.map { it.name }.toSet(),
        "local_music_sort" to LocalMusicSort.entries.map { it.name }.toSet(),
        "downloaded_music_sort" to LocalMusicSort.entries.map { it.name }.toSet(),
        "library_sort" to LibrarySort.entries.map { it.name }.toSet(),
        "local_music_view_type" to LibraryViewType.entries.map { it.name }.toSet(),
        "downloaded_music_view_type" to LibraryViewType.entries.map { it.name }.toSet(),
    )
    private val integerRanges = mapOf(
        "crossfade_seconds" to 0..12,
        "upgrade_length_slack_seconds" to 0..10,
        "equalizer_tone_x" to -EqLayout.TONE_STEPS..EqLayout.TONE_STEPS,
        "equalizer_tone_y" to -EqLayout.TONE_STEPS..EqLayout.TONE_STEPS,
        "repeat_mode" to 0..2,
        "lyrics_offset_ms" to -5000..5000,
    )
    private val glassJson = Json { ignoreUnknownKeys = true }

    private fun clean(key: String, value: Any?): Any? = when {
        key in booleanKeys -> value as? Boolean
        key in enumKeys -> (value as? String)?.takeIf { it in enumKeys.getValue(key) }
        key in integerRanges -> (value as? Int)?.takeIf { it in integerRanges.getValue(key) }
        key == "playback_speed" -> (value as? Float)?.takeIf { it.isFinite() && it in 0.25f..4f }
        key == "equalizer_balance" -> (value as? Float)?.takeIf { it.isFinite() && it in -1f..1f }
        key == "translation_language" -> (value as? String)?.takeIf {
            it.length <= 64 && it.all { ch -> ch.isLetterOrDigit() || ch == '-' || ch == '_' || ch == ' ' }
        }
        key == "equalizer_bands" -> (value as? String)?.takeIf { raw ->
            raw.length <= 256 && raw.split(',').let { parts ->
                parts.size == EqLayout.MANUAL_COUNT && parts.all { part ->
                    part.toFloatOrNull()?.let { it.isFinite() && it in -EqLayout.MANUAL_RANGE_DB..EqLayout.MANUAL_RANGE_DB } == true
                }
            }
        }
        key == "podium_glass_v1" -> (value as? String)?.takeIf { it.length in 1..4096 }?.let { raw ->
            runCatching { glassJson.decodeFromString(GlassPreferences.serializer(), raw).bounded().encode() }.getOrNull()
        }
        else -> null
    }

    fun snapshot(values: Map<String, Any?>): Map<String, Backup.PrefValue> =
        values.mapNotNull { (key, value) ->
            Backup.PrefValue.of(clean(key, value))?.let { key to it }
        }.toMap()

    // Old or partial backups may not have new customization keys. Restore
    // only the valid keys actually present; never erase missing preferences.
    fun restore(values: Map<String, Backup.PrefValue>): Map<String, Any?> =
        values.mapNotNull { (key, value) -> clean(key, value.decoded())?.let { key to it } }.toMap()
}

object ReplaySync {""")
s = change(s, "AppSettings.exportPrefs().mapNotNull { (k, v) -> Backup.PrefValue.of(v)?.let { k to it } }.toMap()",
           "CloudPreferences.snapshot(AppSettings.exportPrefs())")
s = change(s, "AppSettings.importPrefs(manifest.settings.mapValues { it.value.decoded() })",
           "AppSettings.mergeCloudPrefs(CloudPreferences.restore(manifest.settings))")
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

# Replace only valid incoming preferences; unlike the local full-file import,
# restoring a partial cloud backup must not clear anything it did not contain.
settings_path = app / "data/settings/AppSettings.kt"
settings_text = change(settings_path.read_text(), "    /**\n     * Replaces the preference file with [values] and re-reads it.", """    /** Apply only the validated settings present in a cloud backup. */\n    internal fun mergeCloudPrefs(values: Map<String, Any?>) {
        if (!this::prefs.isInitialized) return
        prefs.edit().apply {
            values.filterKeys { it !in SECRETS && it !in DEVICE_LOCAL }.forEach { (key, value) ->
                when (value) {
                    is Boolean -> putBoolean(key, value)
                    is Int -> putInt(key, value)
                    is Long -> putLong(key, value)
                    is Float -> putFloat(key, value)
                    is String -> putString(key, value)
                    else -> Unit
                }
            }
        }.apply()
        reload()
    }

    /**\n     * Replaces the preference file with [values] and re-reads it.""")
settings_path.write_text(settings_text)

# Unit tests target the actual Kotlin snapshot/restore policy in the patched app.
cloud_test = project / "app/src/test/java/com/music/bitchord/data/backup/CloudPreferencesTest.kt"
cloud_test.parent.mkdir(parents=True, exist_ok=True)
cloud_test.write_text("""package com.music.bitchord.data.backup

import com.music.bitchord.data.settings.DockLayout
import com.music.bitchord.data.settings.GlassOptics
import com.music.bitchord.data.settings.GlassPreferences
import com.music.bitchord.data.stats.Backup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CloudPreferencesTest {
    @Test fun userCustomizationsRoundTripWithoutPrivateData() {
        val customGlass = GlassPreferences(
            layout = DockLayout.Compact, top = true, accent = 0x104050,
            bar = GlassOptics(tint = 73, radius = 25), slideMs = 510,
        ).encode()
        val expected = mapOf(
            "podium_glass_v1" to customGlass,
            "theme_mode" to "LIGHT",
            "audio_quality_wifi" to "HIGH",
            "crossfade_seconds" to 7,
            "smart_fade_enabled" to true,
            "automix_art_transition" to true,
            "equalizer_enabled" to true,
            "equalizer_balance" to -0.5f,
            "equalizer_bands" to "1.0,2.0,3.0,0.0,-1.0,-2.0,-3.0",
            "hide_home_videos" to true,
            "lyrics_offset_ms" to 450,
            "translation_language" to "hi",
        )
        val privateValues = mapOf(
            "lastfm_session_key" to "fake-secret",
            "spotify_spdc_token" to "fake-secret",
            "webdav_url" to "https://internal.example",
            "local_music_folder_uri" to "content://fake",
            "onboarding_complete" to true,
            "downloaded_tracks" to "fake-file-list",
            "usb_allow_fixed_volume" to true,
            "signature_api_url" to "https://internal.example",
            "wifi_only_downloads" to false,
        )
        val snapshot = CloudPreferences.snapshot(expected + privateValues)
        assertEquals(expected.keys, snapshot.keys)
        assertEquals(expected, CloudPreferences.restore(snapshot))
    }

    @Test fun legacyBackupRestoresOnlyPresentKeys() {
        val saved = mapOf("theme_mode" to requireNotNull(Backup.PrefValue.of("DARK")))
        assertEquals(mapOf("theme_mode" to "DARK"), CloudPreferences.restore(saved))
        assertTrue(CloudPreferences.restore(emptyMap()).isEmpty())
    }

    @Test fun invalidTypesRangesGlassAndUnreviewedKeysAreIgnored() {
        val malformed = mapOf(
            "autoplay" to "true", "theme_mode" to "UNKNOWN",
            "crossfade_seconds" to -42, "playback_speed" to Float.NaN,
            "podium_glass_v1" to "not-json", "equalizer_balance" to 8f,
            "equalizer_bands" to "1,NaN,2,3,4,5,6",
            "signature_api_url" to "https://internal.example",
            "lyrics_blur" to false,
        ).mapValues { requireNotNull(Backup.PrefValue.of(it.value)) }
        assertEquals(mapOf("lyrics_blur" to false), CloudPreferences.restore(malformed))
    }
}
""")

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
    "connect_subtitle": "Back up listening history and custom settings",
    "sign_in_again_subtitle": "Sign in again to resume PodiumAir Cloud.",
    "backup_footer": "Signing in backs up listening history, device name and customized playback, appearance, Liquid Glass, equalizer and lyrics settings to Supabase. Music files and sign-ins stay on this phone. You can remove backups or delete your account here.",
    "restore_connect_first": "Sign in to PodiumAir first",
    "disconnect_confirm_title": "Sign out of PodiumAir Cloud?",
    "choose_device_subtitle": "Back up as a new device or restore from PodiumAir Cloud",
    "remove_confirm_body": "This permanently deletes the device backup from PodiumAir Cloud and removes its listening from your synced totals.",
    "delete_mine_body": "This deletes the cloud backup and turns off automatic sync. Local listening stays here. Sync now creates a new backup.",
    "restore_as_subtitle": "Pick a device in PodiumAir Cloud",
    "disconnect_confirm_body": "Sync stops. Backups stay in PodiumAir Cloud. Listening from other devices is removed from this phone until you sync again.",
    "backup_row_subtitle": "Back up your listening history and customized settings",
    "restore_as_footer": "This phone takes over the selected backup, including its listening history and customized settings.",
    "restore_confirm_body": "This phone becomes %1$s. Its listening history and customized settings are restored. It will sync as %1$s. Sign-ins stay local.",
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
