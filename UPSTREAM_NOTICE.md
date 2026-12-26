# Upstream source and attribution

Podium Air Android **2.3.0** is built from the Android portion of **BitChord v1.12** by **Kushagra Singh and the BitChord contributors**.

The signed candidate uses the Android and Wear OS modules from commit [115cde8](https://github.com/TeamBitChord/BitChord/tree/115cde8e55dd189baed086b0a4f4f2ac4cf13348). The complete source checkout, native sources, licenses, modifications and build steps are specified in [.github/workflows/build-android.yml](.github/workflows/build-android.yml). The on-device models retain the upstream integrity checks and download from the matching v1.12 release.

- Upstream repository: https://github.com/TeamBitChord/BitChord
- Upstream release: https://github.com/TeamBitChord/BitChord/releases/tag/v1.12
- License: GNU General Public License v3.0 (GPL-3.0)

The previous **Podium Encore 26** presentation was a native Android port of the Wrapped-style card flow and presentation architecture in **SimpMusic** by **maxrave-dev**.

- Reference repository: https://github.com/maxrave-dev/SimpMusic
- Reference implementation: https://github.com/maxrave-dev/SimpMusic/tree/dev/composeApp/src/commonMain/kotlin/com/maxrave/simpmusic/ui/screen/home/wrapped
- License: GNU General Public License v3.0 (GPL-3.0)

The 2.1.16 presentation replaces that port with a new Kotlin and Compose implementation. The UI references Apple Music Replay. No Apple services are required for Encore. The data layer uses the upstream monthly listening aggregates, audio playback helpers and artwork cache. The SimpMusic attribution and license remain here for the earlier version.

The build workflow fetches the pinned BitChord release source and retains its original license and source notices. Podium Air branding changes are applied as a separate overlay: app identity strings, backup export identity, PodiumAir Cloud, release-update destination, launcher icon, and in-app logo assets. Stable package namespace and old backup/import identifiers are retained where needed for compatibility.

Podium Air is an independent rebrand and is not affiliated with or endorsed by the upstream BitChord or SimpMusic authors.

The dock uses BitChord’s native integration of Kyant0/backdrop (Apache-2.0) and Echo Music (GPL-3.0). Their notices remain in the source. The separate bar and selection settings, material choices and customization ranges draw on [#SWAG’s navigation editor](https://github.com/kaizen-flims/SWAG/tree/06533fc/app/composeApp/src/commonMain/kotlin/com/nuvio/app/features/settings). The new implementation uses Podium Air’s Android settings store and original dock.
