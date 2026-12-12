# Podium Air Android Build Station

This repository is the reusable Android build station for **Podium Air**. The official workflow lives in [kaizen-flims/Podium-Air](https://github.com/kaizen-flims/Podium-Air/actions/workflows/build-android.yml) and calls this repository's reusable workflow.

## Release-test workflow

1. Implement the app-specific overlay and build changes here.
2. The Podium Air repository calls `.github/workflows/build-android.yml` in this repository.
3. The reusable workflow checks out the pinned **BitChord v1.10.1** Android source, applies the Podium Air identity and compatibility overlays, then installs the Podium-native **Encore 26** experience.
4. It builds and verifies one signed universal production APK.
5. The caller workflow in **Podium-Air** uploads the signed APK artifact for device testing.

The workflow is deliberately a signed release build, not a debug APK. It does not publish a GitHub Release automatically. The existing Podium Air signing key is supplied by the caller repository's Actions secrets.

## Encore 26

The Home card opens a native Compose dashboard with a shared title transition, year and month charts, listening milestones, an animated vertical Highlight Reel and selectable PNG or silent H.264 exports. The reel plays available track clips using the app's existing audio decks. The selected period stays fixed while the reel is running.

The overlay in `encore26/` reads Podium Air's listening history. Older monthly JSON files default to an empty playlist list. Future samples count playlist listening only when the player identifies an explicit playlist context. Genres depend on available artist metadata. The ordinary Library Replay, backups, signing identity and app package are retained.

See [UPSTREAM_NOTICE.md](UPSTREAM_NOTICE.md) for upstream attribution and license information.

## Build environment

- Ubuntu 24.04
- Temurin JDK 17
- Android SDK Platform 37.0
- CMake 3.22.1
- Android NDK 27.2.12479018

## Output

The reusable workflow verifies the package ID, version name/code and APK signature, then uploads `Podium-Air-v2.1.11.apk` as a 14-day workflow artifact. It does not create a public release or publish a production tag.
