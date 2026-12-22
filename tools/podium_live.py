"""Apply Podium Air's data-only controls to the pinned Android source."""
from pathlib import Path
import shutil
import textwrap


def once(source, old, new):
    if source.count(old) != 1:
        raise SystemExit(f"Live config needs one occurrence of {old!r}")
    return source.replace(old, new)


def install(app: Path):
    dest = app / "data/backup"
    for name in ["LiveConfig", "LivePolicy", "LiveAnnouncement"]:
        shutil.copyfile(Path(__file__).resolve().parents[1] / f"cloud/live/{name}.kt",
                        dest / f"{name}.kt")
    live = "com.music.bitchord.data.backup.LiveConfig"
    activity = app / "MainActivity.kt"
    s = once(activity.read_text(), "        enableEdgeToEdge()",
             f"        enableEdgeToEdge()\n        {live}.attach(this, applicationContext)")
    s = once(s, "            val liquidGlassEnabled by AppSettings.liquidGlass.collectAsStateWithLifecycle()",
             f"""            val userGlass by AppSettings.liquidGlass.collectAsStateWithLifecycle()
            val livePolicy by {live}.current.collectAsStateWithLifecycle()
            val liquidGlassEnabled = userGlass && livePolicy.liquidGlassAllowed""")
    s = once(s, "        if (showUpdateDialog && onboardingComplete) {",
             """        if (onboardingComplete && !showUpdateDialog) {
            com.music.bitchord.data.backup.LiveAnnouncement()
        }
        if (showUpdateDialog && onboardingComplete) {""")
    # BitChordApp is close to the JVM's 64 KiB bytecode ceiling in debug
    # builds. A non-inline composable gives its dialogs a separate method
    # without adding a layout node or changing their composition order.
    start = s.index("        // ---- Update available (once per launch")
    end = s.index("\n    }\n}\n\n/**\n * The addon exclusions already explained", start)
    dialogs = textwrap.indent(s[start:end], "    ")
    s = s[:start] + "        PodiumDialogs {\n" + dialogs + "        }\n" + s[end:]
    s += """

@Composable
private fun PodiumDialogs(content: @Composable () -> Unit) {
    content()
}
"""
    activity.write_text(s)
    service = app / "playback/PlaybackService.kt"
    s = once(service.read_text(), "import kotlinx.coroutines.Job\n",
             f"import kotlinx.coroutines.Job\nimport {live}\n")
    s = once(s, "    private var preferredPrefetchRequest: List<String>? = null",
             """    private var configWatch: Job? = null
    private var preferredPrefetchRequest: List<String>? = null""")
    s = once(s, "            if (isPlaying) registerCurrentPlay()",
             """            if (isPlaying && configWatch?.isActive != true) {
                configWatch = scope.launch { LiveConfig.watch(applicationContext) }
            } else if (!isPlaying) {
                configWatch?.cancel()
                configWatch = null
            }
            if (isPlaying) registerCurrentPlay()""")
    # All background lookups pass the gate. The listener's explicit command
    # still calls the original method, including the optional 2.1.1 guard.
    if s.count("lookForBetterCopy(exoPlayer)") != 3 or s.count("lookForBetterCopy(player)") != 3:
        raise SystemExit("Review automatic quality call sites before changing the source pin.")
    s = s.replace("lookForBetterCopy(exoPlayer)", "autoQualityLookup(exoPlayer)")
    s = s.replace("lookForBetterCopy(player)", "autoQualityLookup(player)")
    s = once(s, '\n        autoQualityLookup(player)\n    }',
             '\n        lookForBetterCopy(player)\n    }')
    manual = s.split("QualityUpgrade.askByHand(mediaId)")[-1].split("\n    }")[0]
    if "lookForBetterCopy(player)" not in manual:
        raise SystemExit("Manual quality retry must remain available.")
    s = once(s, "    private fun observeSettings() {", """    private fun autoQualityLookup(player: ExoPlayer) {
        if (LiveConfig.current.value.automaticQualitySearch) lookForBetterCopy(player)
    }

    private fun observeSettings() {
        scope.launch {
            LiveConfig.current.map { it.prefetchTracks }.distinctUntilChanged().drop(1).collect {
                if (!DirectSourceGate.isActive()) {
                    cancelPrefetch()
                    player?.takeIf { it.isPlaying }?.let { prefetchAround(it) }
                }
            }
        }""")
    s = once(s, "        val nextIndex = player.nextMediaItemIndex",
             """        val depth = LiveConfig.current.value.prefetchTracks.coerceAtMost(AudioCache.QUEUE_DEPTH)
        if (depth == 0) {
            if (preferredPrefetchRequest != null) cancelPrefetch()
            return
        }
        val nextIndex = player.nextMediaItemIndex""")
    s = once(s, "nextIndex + AudioCache.QUEUE_DEPTH - 1", "nextIndex + depth - 1")
    service.write_text(s)
