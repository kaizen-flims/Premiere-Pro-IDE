"""Apply the YouTube Music policy after the other Android overlays."""
from pathlib import Path
import shutil
import sys
from podium_live import once
from podium_fast_media import region


def install(project):
    app = project / "app/src/main/java/com/music/bitchord"
    shared = project / "sharedUi/src/jvmSharedMain/kotlin/com/music/bitchord"
    sources = app / "data/sources"
    shutil.copyfile(Path(__file__).resolve().parents[1] / "playback/StreamingPolicy.kt",
                    sources / "StreamingPolicy.kt")

    # Explicit source rows and downloads still use their own lists. For a
    # YouTube queue entry the only optional alternatives are external addons.
    path = sources / "SourceResolver.kt"
    s = path.read_text()
    s = region(s, "        val ceiling = AppSettings.effectiveAudioQuality", "    /**\n     * What to ask a source for on behalf", """        return StreamingPolicy.request(AppSettings.effectiveAudioQuality, canSubstituteForYouTube())
    }

    private fun youtubeSources(): List<MusicSource> {
        val quality = AppSettings.effectiveAudioQuality
        return SourceRegistry.activeForPlayback().filter {
            StreamingPolicy.allowedForYouTube(it.kind, quality)
        }
    }

""")
    i = s.index("    suspend fun substituteForYouTube(")
    j = s.index("    suspend fun forDownload(", i)
    part = s[i:j]
    if part.count("SourceRegistry.activeForPlayback()") != 5:
        raise SystemExit("Review YouTube playback routes on this upstream version")
    s = s[:i] + part.replace("SourceRegistry.activeForPlayback()", "youtubeSources()") + s[j:]
    s = once(s, "        SourceRegistry.activeForPlayback().indexOfFirst { it.kind == SourceKind.YOUTUBE } > 0",
             """        AppSettings.effectiveAudioQuality == AudioQuality.LOSSLESS &&
            StreamingPolicy.configured(SourceRegistry.configs.value) &&
            youtubeSources().indexOfFirst { it.kind == SourceKind.YOUTUBE } > 0""")
    s = region(s, "        // Every source gets asked, whether or not it can serve lossless",
               "        val (source, chosen) = bestAcross(", """        if (request !is StreamRequest.Lossless) return null
""")
    path.write_text(s)

    path = sources / "SourceRegistry.kt"
    s = once(path.read_text(), """        val kind = configId?.let { config(it)?.kind } ?: return true
        return ceiling.permits(kind)""", """        if (configId == null) return true
        val source = config(configId) ?: return false
        if (!source.enabled || !source.isComplete || !ceiling.permits(source.kind)) return false
        return !source.kind.isUserAdded || active().any { it.configId == configId }""")
    path.write_text(s)

    path = app / "playback/PlaybackService.kt"
    s = once(path.read_text(), "    private fun upgradeQualityNow() {", """    private fun upgradeQualityNow() {
        if (!SourceResolver.canSubstituteForYouTube()) return""")
    s = once(s, "    private fun autoQualityLookup(player: ExoPlayer) {",
             """    private fun autoQualityLookup(player: ExoPlayer) {
        if (!SourceResolver.canSubstituteForYouTube()) return""")
    s = once(s, """                AppSettings.streamCeilingOverride,
            ) { _, _, _, _ -> AppSettings.effectiveAudioQuality }""", """                AppSettings.streamCeilingOverride,
                SourceRegistry.configs,
            ) { _, _, _, _, configs ->
                StreamingPolicy.quality(AppSettings.effectiveAudioQuality, StreamingPolicy.configured(configs))
            }""")
    s = once(s, "import com.music.bitchord.data.sources.SourceKind\n",
             "import com.music.bitchord.data.sources.SourceKind\nimport com.music.bitchord.data.sources.StreamingPolicy\n")
    s = once(s, "            var previous = AppSettings.effectiveAudioQuality",
             """            var previous = StreamingPolicy.quality(AppSettings.effectiveAudioQuality,
                StreamingPolicy.configured(SourceRegistry.configs.value))""")
    s = once(s, "val permitted = { stream: SourceStream -> SourceRegistry.permitsForPlayback(stream.sourceConfigId) }",
             "val permitted = { stream: SourceStream -> SourceRegistry.permitsForPlayback(stream.sourceConfigId, ceiling) }")
    path.write_text(s)

    path = app / "playback/AudioCache.kt"
    s = once(path.read_text(), "origin == Origin.YOUTUBE.name || origin == Origin.JIOSAAVN.name",
             "origin == Origin.YOUTUBE.name")
    path.write_text(s)

    # A buffering state says nothing about quality. Only show the search
    # status for this song while an actual lookup is running under playback.
    path = shared / "ui/player/PlayerControls.kt"
    s = region(path.read_text(), "    val wifiQuality by PlayerSettings.audioQualityWifi",
               "    val racingLossless by NerdStats.racingLossless", """    val nerdStats by NerdStats.current.collectAsStateWithLifecycle()
""")
    s = once(s, """        isLoading = isLoading,
        stillRacing = song.videoId in racingLossless,
        losslessRequested = effectiveQuality == AudioQuality.LOSSLESS,""",
             "        stillRacing = !isLoading && song.videoId in racingLossless,")
    s = once(s, """    isLoading: Boolean,
    stillRacing: Boolean,
    losslessRequested: Boolean,""", "    stillRacing: Boolean,")
    s = region(s, "        // Still resolving — either the player itself is buffering",
               "            text = stringResource(Res.string.upgrading_quality),",
               """        stillRacing && nerdStats?.isLossless != true -> LosslessLabel(
""")
    path.write_text(s.replace("import com.music.bitchord.data.settings.AudioQuality\n", ""))

    path = app / "ui/components/SongActionsMenu.kt"
    s = once(path.read_text(), "        if (onRollbackToOriginal != null || onUpgradeQuality != null || onToggleAudioVersion != null) {",
             """        val upgrade = onUpgradeQuality?.takeIf {
            com.music.bitchord.data.sources.SourceResolver.canSubstituteForYouTube()
        }
        if (onRollbackToOriginal != null || upgrade != null || onToggleAudioVersion != null) {""")
    s = once(s, "(onRollbackToOriginal ?: onUpgradeQuality)?.let", "(onRollbackToOriginal ?: upgrade)?.let")
    path.write_text(s)

    path = app / "ui/screens/SettingsSheet.kt"
    s = once(path.read_text(), "import com.music.bitchord.data.settings.AudioQuality\n",
             """import com.music.bitchord.data.settings.AudioQuality
import com.music.bitchord.data.sources.StreamingPolicy
import com.music.bitchord.data.sources.SourceRegistry
""")
    s = once(s, "    val directSourceStream by AppSettings.directSourceStream.collectAsStateWithLifecycle()",
             """    val directSourceStream by AppSettings.directSourceStream.collectAsStateWithLifecycle()
    val streamConfigs by SourceRegistry.configs.collectAsStateWithLifecycle()
    val hasAddon = StreamingPolicy.configured(streamConfigs)""")
    s = once(s, '                row(directSourceTitle, "addon",', '                if (hasAddon) row(directSourceTitle, "addon",')
    for name in ("wifiQuality", "cellularQuality"):
        s = once(s, f"value = {name}.localizedLabel(),", f"value = StreamingPolicy.quality({name}, hasAddon).localizedLabel(),")
    s = once(s, "        AudioQuality.MEDIUM -> R.string.medium", "        AudioQuality.MEDIUM -> R.string.podium_original")
    s = once(s, "        AudioQuality.LOSSLESS -> R.string.lossless", "        AudioQuality.LOSSLESS -> R.string.podium_external")
    s = region(s, "                ChoiceGroup(\n                    // Best first — the option",
               "                ) { quality ->", """                val configs by SourceRegistry.configs.collectAsStateWithLifecycle()
                val hasAddon = StreamingPolicy.configured(configs)
                ChoiceGroup(
                    options = StreamingPolicy.options(hasAddon),
                    selected = StreamingPolicy.quality(if (wifi) wifiQuality else cellularQuality, hasAddon),
                    label = { it.localizedLabel() },
                    detail = { when (it) {
                        AudioQuality.MEDIUM -> stringResource(R.string.podium_original_detail)
                        AudioQuality.LOSSLESS -> stringResource(R.string.podium_external_detail)
                        else -> stringResource(R.string.quality_hourly, it.detail, it.hourly)
                    } },
                    footer = stringResource(R.string.podium_stream_footer),
""")
    path.write_text(s)
    path = app / "ui/screens/SourcesScreen.kt"
    s = once(path.read_text(), "val anyLosslessSource = configs.any { it.enabled && it.isComplete && it.kind.canServeLossless }",
             "val anyLosslessSource = com.music.bitchord.data.sources.StreamingPolicy.configured(configs)")
    s = once(s, "append(stringResource(R.string.sources_order_footer))", "append(stringResource(R.string.podium_stream_footer))")
    s = once(s, "if (cappedByQuality) {", "if (cappedByQuality && anyLosslessSource) {")
    s = once(s, """                } else if (!anyLosslessSource) {
                    append("\\n\\n")
                    append(stringResource(R.string.sources_no_lossless))
                }""", "                }")
    path.write_text(s)
    res = project / "app/src/main/res/values/podium_streaming.xml"
    res.write_text("""<resources>
    <string name="podium_original">YouTube Music</string>
    <string name="podium_original_detail">Play the original stream available to your account.</string>
    <string name="podium_external">Lossless via add-ons</string>
    <string name="podium_external_detail">Use a matching higher-quality recording when an enabled add-on provides one.</string>
    <string name="podium_stream_footer">YouTube Music plays at its original quality by default. Lossless streaming requires an external add-on and a matching lossless recording.</string>
</resources>
""")


if __name__ == "__main__":
    install(Path(sys.argv[1]).resolve())
