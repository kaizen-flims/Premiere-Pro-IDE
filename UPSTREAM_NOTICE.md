# Upstream source and attribution

Podium Air Android **2.1.11** is built from the Android portion of **BitChord v1.10.1** by **Kushagra Singh**.

- Upstream repository: https://github.com/kushagrasinghx/BitChord
- Upstream release: https://github.com/kushagrasinghx/BitChord/releases/tag/v1.10.1
- License: GNU General Public License v3.0 (GPL-3.0)

The previous **Podium Encore 26** presentation was a native Android port of the Wrapped-style card flow and presentation architecture in **SimpMusic** by **maxrave-dev**.

- Reference repository: https://github.com/maxrave-dev/SimpMusic
- Reference implementation: https://github.com/maxrave-dev/SimpMusic/tree/dev/composeApp/src/commonMain/kotlin/com/maxrave/simpmusic/ui/screen/home/wrapped
- License: GNU General Public License v3.0 (GPL-3.0)

The 2.1.11 presentation replaces that port with a new Kotlin and Compose implementation. The UI references Apple Music Replay. No Apple services are required for Encore. The data layer uses the upstream monthly listening aggregates, audio playback helpers and artwork cache. The SimpMusic attribution and license remain here for the earlier version.

The build workflow fetches the pinned BitChord release source and retains its original license and source notices. Podium Air branding changes are applied as a separate overlay: app identity strings, backup export identity, Drive preference migration, release-update destination, launcher icon, and in-app logo assets. Stable package namespace and old backup/import identifiers are retained where needed for compatibility.

Podium Air is an independent rebrand and is not affiliated with or endorsed by the upstream BitChord or SimpMusic authors.
