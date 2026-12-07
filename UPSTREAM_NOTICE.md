# Upstream source and attribution

Podium Air Android **2.1.10** is built from the Android portion of **BitChord v1.10.1** by **Kushagra Singh**.

- Upstream repository: https://github.com/kushagrasinghx/BitChord
- Upstream release: https://github.com/kushagrasinghx/BitChord/releases/tag/v1.10.1
- License: GNU General Public License v3.0 (GPL-3.0)

The annual **Podium Encore 26** story is a native Android port of the Wrapped-style card flow and presentation architecture in **SimpMusic** by **maxrave-dev**.

- Reference repository: https://github.com/maxrave-dev/SimpMusic
- Reference implementation: https://github.com/maxrave-dev/SimpMusic/tree/dev/composeApp/src/commonMain/kotlin/com/maxrave/simpmusic/ui/screen/home/wrapped
- License: GNU General Public License v3.0 (GPL-3.0)

The SimpMusic data/repository layer is not used. Encore reads Podium Air's own `ListeningStats` monthly JSON buckets and its `ReplaySummary`/year aggregation, with a Podium-specific adapter for tracks, artists, albums, listening time, hour-of-day, biggest-day and month summaries. The card UI and navigation are adapted to the Android Compose app and branded as Podium Encore 26.

The build workflow fetches the pinned BitChord release source and retains its original license and source notices. Podium Air branding changes are applied as a separate overlay: app identity strings, backup export identity, Drive preference migration, release-update destination, launcher icon, and in-app logo assets. Stable package namespace and old backup/import identifiers are retained where needed for compatibility.

Podium Air is an independent rebrand and is not affiliated with or endorsed by the upstream BitChord or SimpMusic authors.
