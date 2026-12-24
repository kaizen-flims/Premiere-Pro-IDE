# Podium Air playback and download candidate

Install the dedicated Android test app beside the official app. It reads the development configuration. Match the public app’s streaming quality, enabled providers and download settings for a useful comparison.

## Playback

1. Play an uncached song and then skip several tracks on the same network. Compare time to first sound with the stable app. A failed or stalled primary source can still need a backup.
2. Use a known higher-quality alternative. Check that the original plays while the automatic search runs, and that the song continues at the current time when the new audio is ready. The five-second search limit excludes decoder validation and prebuffering.
3. Seek forward and backward while a replacement is buffering. The player must keep the working stream if the new buffer no longer covers the current position. Skip during a search and check that the previous track cannot replace the new one.
4. Try a downloaded file, a manually selected original, Direct Source mode and a manual quality retry. The regular automatic search must respect the cloud setting and never override pinned originals.

## Downloads

1. With Lossless selected, compare a track with a fast verified FLAC provider against one with an unavailable provider. The optional quality search has a ten-second deadline. Resolving the fallback URL, transferring the file and writing tags can still take longer.
2. Check the saved codec, file completeness and offline playback. Repeat with a playlist and cancel one transfer. A dedicated source ID must never be sent to the YouTube resolver.
3. Compare preparation, first bytes and transfer timing in the app logs. Do not share any credentials, cookies or private stream URLs.

This test build makes no production configuration changes. Device measurements are required to quantify improvement.
