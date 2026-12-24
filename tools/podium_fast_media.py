"""Install after the live controls on the pinned Android checkout."""
from pathlib import Path
import shutil
from podium_live import once


def region(text, start, end, body):
    left = text.index(start)
    return text[:left] + body + text[text.index(end, left):]


def install(app: Path):
    player = app / "playback"
    shutil.copyfile(Path(__file__).resolve().parents[1] / "playback/FastMedia.kt", player / "FastMedia.kt")
    service = player / "PlaybackService.kt"
    s = service.read_text()
    # Cached network choices use the same post-start upgrade path as disk hits.
    s = region(s, "                // Read-ahead can pin JioSaavn", "                return@Resolver dataSpec.buildUpon()", "")
    s = region(s, "                if (QualityUpgrade.couldStillUpgrade(videoId, dataSpec.uri)) {",
               "                return@Resolver dataSpec.buildUpon()", "")
    s = region(s, "    /**\n     * Resolves a YouTube-queued track by racing", "    private suspend fun resolveWithModulePriority(",
               "    /** Start the original first. Only a stalled or failed request needs rescue. */\n")
    s = region(s, "        NerdStats.onLosslessRaceStart(videoId)\n        // Both legs",
               "    /**\n     * Direct Source Stream's resolve:", """        val io = Dispatchers.IO + TrackLog.about(videoId)
        val primary = scope.async(io) {
            runCatching<Resolved> {
                Resolved.YouTube(withTimeout(RESOLVE_TIMEOUT_MS) { StreamResolver.resolve(videoId) })
            }
        }
        val rescue = scope.async(io, start = kotlinx.coroutines.CoroutineStart.LAZY) {
            try {
                withTimeoutOrNull(SUBSTITUTE_TIMEOUT_MS) {
                    SourceResolver.substituteForYouTube(target)?.let { Resolved.Module(it) }
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                null
            }
        }
        return FastMedia.firstPlayable<Resolved>(primary, rescue)
    }

""")
    # Preserve fatal playback errors, retries, pinned originals and Direct Source.
    s = once(s, "            val won = runBlocking(about) {", """            val selectionStart = SystemClock.elapsedRealtime()
            val won = runBlocking(about) {""")
    s = once(s, "            when (won) {\n                is Resolved.Module -> {", """            TrackLog.d("BitChord", "TIMING stream selection: ${SystemClock.elapsedRealtime() - selectionStart}ms", about = videoId)
            when (won) {
                is Resolved.Module -> {""")
    s = region(s, "                // A module could have served this and didn't", "                is Resolved.YouTube -> {", "")
    s = once(s, "        if (LiveConfig.current.value.automaticQualitySearch) lookForBetterCopy(player)",
             """        if (FastMedia.shouldSearch(LiveConfig.current.value.automaticQualitySearch,
                player.isPlaying, player.playbackState == Player.STATE_READY)) lookForBetterCopy(player)""")
    s = once(s, "    private fun lookForBetterCopy(player: ExoPlayer) {",
             "    private fun lookForBetterCopy(player: ExoPlayer, manual: Boolean = false) {")
    s = once(s, "\n        lookForBetterCopy(player)\n    }", "\n        lookForBetterCopy(player, manual = true)\n    }")
    s = once(s, "            if (!QualityUpgrade.isPending(mediaId) &&", """            if (player.currentMediaItem?.mediaId != mediaId) return@launch
            if (!manual && !FastMedia.shouldSearch(LiveConfig.current.value.automaticQualitySearch,
                    player.isPlaying, player.playbackState == Player.STATE_READY)) return@launch
            if (!QualityUpgrade.isPending(mediaId) &&""")
    s = once(s, """            val better = withContext(Dispatchers.IO) {
                QualityUpgrade.lookAgain(mediaId, playingSeconds)
            } ?: return@launch
            try {
                swapIn(mediaId, better)""", """            try {
                val better = withTimeoutOrNull(FastMedia.SEARCH_MS) {
                    withContext(Dispatchers.IO) { QualityUpgrade.lookAgain(mediaId, playingSeconds) }
                }
                if (better == null) {
                    QualityUpgrade.finishSearch(mediaId)
                    return@launch
                }
                if (!manual && !LiveConfig.current.value.automaticQualitySearch) return@launch
                swapIn(mediaId, better)
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (error: Exception) {
                QualityUpgrade.finishSearch(mediaId)
                TrackLog.w("BitChord", "Optional upgrade failed: ${error.javaClass.simpleName}", about = mediaId)""")
    s = region(s, "            // Not fatal, just slower than intended", "            // Read before the swap overwrites",
               """            // A seek can leave the proven buffer while the second decoder warms.
            if (!player.isPlaying || !FastMedia.safeLanding(at.position, now.position, warmedThrough)) {
                QualityUpgrade.shelve(mediaId, stream)
                return@withContext
            }

""")
    service.write_text(s)

    upgrade = player / "QualityUpgrade.kt"
    s = upgrade.read_text()
    s = once(s, "    internal fun hasAnsweredFor(mediaId: String): Boolean = mediaId in asked",
             """    internal fun hasAnsweredFor(mediaId: String): Boolean = mediaId in asked

    // Timeouts are a settled miss for this play, never a reason to start
    // another search on each progress tick. Manual retry clears asked.
    fun finishSearch(mediaId: String) {
        pending.remove(mediaId)?.inFlight?.cancel()
        followUps.remove(mediaId)?.inFlight?.cancel()
        asked += mediaId
        NerdStats.onLosslessRaceEnd(mediaId)
    }""")
    upgrade.write_text(s)

    cache = player / "AudioCache.kt"
    s = region(cache.read_text(), "            val target = upcoming.firstOrNull { it.mediaId == next }?.target",
               "                if (cacheBytes) {", """            val pinnedToYouTube = OriginalVersion.isPinned(next)
            scope.launch {
                // Warm the next original URL without a speculative addon search.
                val cacheBytes = !substitutable && !pinnedToYouTube
""")
    s = region(s, "                        // A track already pinned to another source", "                        runCatching { StreamResolver.resolve(id) }", "")
    s = once(s, "                    delay(PREFETCH_DELAY_MS)\n                    for (id in videoIds.take",
             "                    delay(500L)\n                    for (id in videoIds.take")
    cache.write_text(s)

    sources = app / "data/sources/SourceResolver.kt"
    s = once(sources.read_text(), "import kotlinx.coroutines.Deferred",
             "import kotlinx.coroutines.Deferred\nimport com.music.bitchord.playback.FastMedia")
    s = once(s, "            driftSec = upgradeSlackSec(),\n        ) { candidate, stream ->",
             """            driftSec = upgradeSlackSec(),
            timeoutMs = FastMedia.SEARCH_MS - 250L,
        ) { candidate, stream ->""")
    # Time-limited lookups need quick backend responses. Keep the outer
    # aggregation and the artist, length, format and file checks intact.
    s = once(s, "                        waitForAll,\n                        strictLength,",
             "                        waitForAll && timeoutMs == null,\n                        strictLength,")
    s = region(s, "        // Every bit-exact source asked at once", "        val bitExactRuns = bitExact.map",
               "        // First verified lossless result wins. Simultaneous replies use rank order.\n")
    s = once(s, "                    waitForAll = true,\n                    strictLength = strictLength,",
             "                    waitForAll = budgetMs == null,\n                    strictLength = strictLength,")
    s = region(s, "            for ((source, run) in bitExactRuns) {", "                if (stream.format.isLossless == true || stream.format.isDolbyAtmos) {",
               """            val waiting = bitExactRuns.toMutableList()
            while (waiting.isNotEmpty()) {
                val (source, stream) = FastMedia.nextReady(waiting, until?.let { remainingMs(it) }) ?: break
                if (stream == null) continue
""")
    sources.write_text(s)

    downloads = app / "download/Downloads.kt"
    s = once(downloads.read_text(), "import android.os.SystemClock",
             "import android.os.SystemClock\nimport com.music.bitchord.playback.FastMedia")
    s = region(s, "        val row = SourceRegistry.parseTrackKey(track.videoId)\n        row?.let",
               "        val requireM4a = AppSettings.exportDownloads.value\n        val stream = StreamResolver.resolveForDownload", """        val row = SourceRegistry.parseTrackKey(track.videoId)
        val started = SystemClock.elapsedRealtime()
        if (row != null) {
            // Source-only IDs are not YouTube IDs. Keep the same export and
            // permission checks, and share the deadline with alternate sources.
            val own = withTimeoutOrNull(FastMedia.DOWNLOAD_MS / 2) {
                fromRow(track, row.first, row.second, quality)?.let { sourceRoute(context, track, it) }
            }
            if (own != null) return own
            val left = FastMedia.DOWNLOAD_MS - (SystemClock.elapsedRealtime() - started)
            withTimeoutOrNull(left) {
                fromSources(track, quality, (left - 350L).coerceAtLeast(1L))?.let { sourceRoute(context, track, it) }
            }?.let { return it }
            val name = SourceRegistry.config(row.first)?.displayName ?: "its source"
            error("Couldn't download this song from $name — check that it's still connected")
        }
        // Start resolving both URLs, never two file transfers. A slow provider
        // cannot extend the wait through coroutineScope's implicit join.
        val fallback = enqueueScope.async {
            runCatching { originalRoute(track, quality) }
        }
        val preferred = enqueueScope.async {
            fromSources(track, quality)?.let { sourceRoute(context, track, it) }
        }
        return FastMedia.download(preferred, fallback)
    }

    private suspend fun originalRoute(track: Song, quality: DownloadQuality): Route {
""")
    s = once(s, "    private suspend fun fromSources(track: Song, quality: DownloadQuality): Kept? {",
             """    private suspend fun fromSources(
        track: Song, quality: DownloadQuality, budgetMs: Long = FastMedia.DOWNLOAD_MS - 350L,
    ): Kept? {""")
    s = once(s, "withTimeoutOrNull(SOURCE_LOOKUP_MS + LOOKUP_BACKSTOP_MS)", "withTimeoutOrNull(budgetMs + 300L)")
    s = once(s, "                budgetMs = SOURCE_LOOKUP_MS,", "                budgetMs = budgetMs,")
    s = region(s, "    /**\n     * How long the source lookup may hold a download", "    private const val LOOKUP_BACKSTOP_MS = 15_000L\n",
               "").replace("    private const val LOOKUP_BACKSTOP_MS = 15_000L\n", "")
    s = s.replace("[SOURCE_LOOKUP_MS]", "[FastMedia.DOWNLOAD_MS]")
    s = once(s, "            val plan = prepare(context, song)", """            val started = SystemClock.elapsedRealtime()
            val plan = prepare(context, song)
            val prepared = SystemClock.elapsedRealtime()
            Log.d(TAG, "TIMING download preparation: ${prepared - started}ms")""")
    s = once(s, "            transfer(context, song, plan)", """            transfer(context, song, plan)
            Log.d(TAG, "TIMING download transfer and tagging: ${SystemClock.elapsedRealtime() - prepared}ms")""")
    s = once(s, "                    var checkedAt = 0L", """                    var checkedAt = 0L
                    var lastReport = 0L
                    val openedAt = SystemClock.elapsedRealtime()""")
    s = region(s, "                    route.write(sink) { written, total ->",
               "                        // The length is known here", """                    route.write(sink) { written, total ->
                        val now = SystemClock.elapsedRealtime()
                        if (lastReport == 0L || written >= total || now - lastReport >= 100L) {
                            if (lastReport == 0L) Log.d(TAG, "TIMING download first bytes: ${now - openedAt}ms")
                            lastReport = now
                            val fraction = written.toFloat() / total
                            _active.update { it + (id to DownloadState.Running(fraction)) }
                            DownloadSession.running(id, fraction)
                        }
""")
    downloads.write_text(s)
