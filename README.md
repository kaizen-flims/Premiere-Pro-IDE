# Podium Air Android Build Station

This repository is the reusable Android build station for **Podium Air**. The official workflow lives in [kaizen-flims/Podium-Air](https://github.com/kaizen-flims/Podium-Air/actions/workflows/build-android.yml) and calls this repository's reusable workflow.

## Release-test workflow

1. Implement the app-specific overlay and build changes here.
2. The Podium Air repository calls `.github/workflows/build-android.yml` in this repository.
3. The reusable workflow checks out the pinned **BitChord v1.12** Android source, applies the Podium Air identity and compatibility overlays, then installs **Encore 26** and **PodiumAir Cloud**.
4. It builds and verifies one signed universal production APK.
5. The caller workflow in **Podium-Air** uploads the signed APK artifact for device testing.

The signed-candidate caller produces a signed APK for testing. Only the separate release caller publishes a GitHub Release. The existing Podium Air signing key is supplied by the caller repository's Actions secrets.

## Android 2.3.0

The [v1.12 source](https://github.com/TeamBitChord/BitChord/tree/115cde8e55dd189baed086b0a4f4f2ac4cf13348) includes the v1.11 and v1.11.1 changes. The Android build includes the paired Wear OS app. The existing Podium Air Cloud, live controls, playback preferences and custom glass remain in the overlays.

Enable Karaoke in Settings → Playback. In Lyrics, tap the mic and adjust vocals. The first use downloads a verified model. A device check selects the four-part mixer or vocals only. Automix pauses during Karaoke. Smart track buffering and the lock screen player remain opt-in.

## Encore 26

The Home card opens a native Compose dashboard with a shared title transition, year and month charts, listening milestones, a manually paged vertical Highlight Reel and selectable PNG or silent H.264 exports. The reel plays available track clips using the app's existing audio decks. The selected period stays fixed while the reel is running.

The overlay in `encore26/` reads Podium Air's listening history. Older monthly JSON files default to an empty playlist list. Future samples count playlist listening only when the player identifies an explicit playlist context. Genres depend on available artist metadata. The ordinary Library Replay, backups, signing identity and app package are retained.

See [UPSTREAM_NOTICE.md](UPSTREAM_NOTICE.md) for upstream attribution and license information.

## Build environment

- Ubuntu 24.04
- Temurin JDK 17
- Android SDK Platform 37.0
- CMake 3.22.1
- Android NDK 27.2.12479018

## Output

The reusable workflow verifies the package ID, version name/code and APK signature, then uploads `Podium-Air-v2.3.0.apk` as a 14-day workflow artifact. It does not create a public release or publish a production tag.

## PodiumAir Cloud

Open Settings → Backup and Restore → PodiumAir Cloud. Create an account or sign in with a username and password. Save both in a password manager. These accounts have no email recovery. The app can also delete the account after password confirmation. Existing Drive files stay in Drive. First sync uses the local history on this phone.

The overlay replaces Google Drive authorization and transport. The worker and navigation class names remain stable for upgrades. Each device uploads compressed monthly listening data and a manifest with selected playback and appearance settings. The per-account cap is 20 MiB of compressed data, 512 files and 4 MiB per file. Backups are access-controlled by Supabase Auth and row-level security. The server can read them. Credentials, network preferences and music downloads are outside the backup. The app keeps the refresh token in a Keystore-encrypted file excluded from Android backups.

The SQL migration and registration function live in `supabase/`. For an independent deployment use your own project URL and publishable key in CloudApi and the registration function. Configure the function for pre-login requests with its own public client key check and registration limits. The function limits administrative account creation to a synthetic username domain. Account deletion requires fresh password authentication. Only the function may use the server-side service role.

## Native Liquid Glass

Version 2.1.16 uses the original Compose dock with Kyant backdrop, native lens and Podium Air’s red selection effect. The build applies `tools/patch_podium_glass.py` after the other Android overlays. No browser assets are needed for the dock.

Settings → Liquid Glass has a tappable dock preview. Dock, Lens, Controls and Motion each reset independently. The master switch, performance mode and progressive blur retain their existing preferences. The editor saves bounded values locally in `podium_glass_v1`. Android 12 supports blur and Android 13 adds refraction. Reduce dynamic blur and Reduce animation override costly effects.

Horizontal transitions follow the order of the five tabs, mirror in RTL and reverse on back. Slides also work with glass off. Encore keeps its 2.5-second opening, manual paging and local listening history.
