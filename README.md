# Podium Air Android Build Station

This repository is the Android build station for **Podium Air**. It fetches the pinned BitChord v1.10.1 Android source, verifies the complete Replay Year implementation, copies only the Android app and required shared modules, applies the Podium Air branding overlay, and builds a signed universal APK.

## Replay Year build

BitChord v1.10.1 includes the complete Replay Year experience: yearly listening statistics, animated story slides, soundtrack, sharing, the Home-screen entry point, and localized strings. The workflow checks the Replay Year source files before branding and compilation.

The build produces **Podium Air 2.1.0** (version code 5), with Replay Year included.

## Run a build

The build workflow in this repository is reusable (workflow_call), not manually dispatched. Start it from the official [Podium-Air repository](https://github.com/kaizen-flims/Podium-Air):

1. Open **Actions → Build Podium Air Android → Run workflow**.
2. Download the Podium-Air-v2.1.0 artifact from the completed run.

The official repository passes the release-signing credentials into this build station. The keystore and passwords must remain in the official repository's Actions secrets and must never be committed here.

## Required Actions secrets in the official Podium-Air repository

- PODIUM_AIR_KEYSTORE_BASE64: Base64-encoded existing Podium Air release keystore.
- PODIUM_AIR_KEYSTORE_PASSWORD
- PODIUM_AIR_KEY_ALIAS
- PODIUM_AIR_KEY_PASSWORD

The official workflow maps these to the reusable build station's PODIUM_RELEASE_* secrets. The build intentionally stops if the existing release-signing credentials are missing. An unsigned or differently signed APK would not be a valid update for existing Podium Air installations.

## Output

The Podium-Air-v2.1.0 artifact contains Podium-Air-v2.1.0.apk, the universal APK. This workflow does not create a GitHub Release or publish the APK automatically.

## Branding assets

- branding/legacy_icon.png: launcher icon, maintained by the repository owner.
- branding/PodiumAir black.svg: black in-app mark.
- branding/PodiumAir white.svg: white in-app mark.

The Android application ID is com.podium.air; its internal Kotlin namespace remains com.music.bitchord to avoid an unnecessary package-wide source refactor. Version name: 2.1.0. Version code: 5.

## Upstream and licensing

The Android application is based on Kushagra Singh's BitChord v1.10.1, licensed under GPL-3.0. Upstream source and attribution are retained during the build. See UPSTREAM_NOTICE.md.