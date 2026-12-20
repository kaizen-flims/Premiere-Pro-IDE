#!/usr/bin/env python3
"""Prioritize first audio; keep quality upgrading available after playback starts."""
from pathlib import Path
import sys

path = Path(sys.argv[1]) / "app/src/main/java/com/music/bitchord/playback/PlaybackService.kt"
s = path.read_text()
def replace(old, new):
    global s
    if s.count(old) != 1:
        raise SystemExit(f"Playback overlay expected one {old!r}")
    s = s.replace(old, new)

# Upstream invokes this on a transition even before the new track's decoder is
# ready. Defer the second quality lookup until playback is actually audible;
# the already-existing onIsPlayingChanged callback and progress sampler retry.
# The explicit manual command is still available once the current song plays.
replace("    private fun lookForBetterCopy(player: ExoPlayer) {\n        val item",
        """    private fun lookForBetterCopy(player: ExoPlayer) {
        // Do not start a second network/decoder job while the primary player
        // is preparing or buffering. onIsPlayingChanged will reconsider it.
        if (!player.isPlaying || player.playbackState != Player.STATE_READY) return
        val item""")

# Distinguish initial source selection latency from media preparation and
# the existing TIMING first audio log. Do not log URLs, headers or tokens.
replace("            val won = runBlocking(about) {\n                resolveWithModulePriority(",
        """            val selectionStartedAt = SystemClock.elapsedRealtime()
            val won = runBlocking(about) {
                resolveWithModulePriority(""")
replace("            when (won) {\n                is Resolved.Module -> {",
        """            TrackLog.d(
                "BitChord",
                "TIMING source selection: ${SystemClock.elapsedRealtime() - selectionStartedAt}ms",
                about = videoId,
            )
            when (won) {
                is Resolved.Module -> {""")
path.write_text(s)
print("PodiumAir playback startup guard and source-selection timing installed.")
