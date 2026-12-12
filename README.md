# Podium Air Android Build Station

This repository is the reusable Android build station for **Podium Air**. The official workflow lives in [kaizen-flims/Podium-Air](https://github.com/kaizen-flims/Podium-Air/actions/workflows/build-android.yml) and calls this repository's reusable workflow.

## Release-test workflow

1. Implement the app-specific overlay and build changes here.
2. The Podium Air repository calls `.github/workflows/build-android.yml` in this repository.
3. The reusable workflow checks out the pinned **BitChord v1.10.1** Android source, applies the Podium Air identity and compatibility overlays, then installs **Encore 26** and **PodiumAir Cloud**.
4. It builds and verifies one signed universal production APK.
5. The caller workflow in **Podium-Air** uploads the signed APK artifact for device testing.

The workflow is deliberately a signed release build, not a debug APK. It does not publish a GitHub Release automatically. The existing Podium Air signing key is supplied by the caller repository's Actions secrets.

## Encore 26

The Home card opens a native Compose dashboard with a shared title transition, year and month charts, listening milestones, a manually paged vertical Highlight Reel and selectable PNG or silent H.264 exports. The reel plays available track clips using the app's existing audio decks. The selected period stays fixed while the reel is running.

The overlay in `encore26/` reads Podium Air's listening history. Older monthly JSON files default to an empty playlist list. Future samples count playlist listening only when the player identifies an explicit playlist context. Genres depend on available artist metadata. The ordinary Library Replay, backups, signing identity and app package are retained.

See [UPSTREAM_NOTICE.md](UPSTREAM_NOTICE.md) for upstream attribution and license information.

## Build environment

- Ubuntu 24.04
- Temurin JDK 17
- Node 24 and npm with the checked-in lockfile
- Android SDK Platform 37.0
- CMake 3.22.1
- Android NDK 27.2.12479018

## Output

The reusable workflow verifies the package ID, version name/code and APK signature, then uploads `Podium-Air-v2.1.15.apk` as a 14-day workflow artifact. It does not create a public release or publish a production tag.

## PodiumAir Cloud

Open Settings → Backup and Restore → PodiumAir Cloud. Create an account or sign in with a username and password. Save both in a password manager. These accounts have no email recovery. The app can also delete the account after password confirmation. Existing Drive files stay in Drive. First sync uses the local history on this phone.

The overlay replaces Google Drive authorization and transport. The worker and navigation class names remain stable for upgrades. Each device uploads compressed monthly listening data and a manifest with selected playback and appearance settings. The per-account cap is 20 MiB of compressed data, 512 files and 4 MiB per file. Backups are access-controlled by Supabase Auth and row-level security. The server can read them. Credentials, network preferences and music downloads are outside the backup. The app keeps the refresh token in a Keystore-encrypted file excluded from Android backups.

The SQL migration and registration function live in `supabase/`. For an independent deployment use your own project URL and publishable key in CloudApi and the registration function. Configure the function for pre-login requests with its own public client key check and registration limits. The function limits administrative account creation to a synthetic username domain. Account deletion requires fresh password authentication. Only the function may use the server-side service role.

## Liquid Glass UI on Android

Version 2.1.15 uses [Liquid Glass UI](https://liquidglass.onemorethink.dev/docs) by Bilal Gürşen. The workflow checks out [the original kit](https://github.com/bilalgursen/liquid-glass/tree/ce60ac1563d41a28db965233eeb793e6608b7774/src/components/liquid-glass). Run `bash webglass/build.sh kit-source android` before applying `tools/patch_podium_glass.py`. The script verifies the Git tree, copies the components unchanged into a temporary build, runs npm ci with scripts disabled, then packages the bundle, CSS and licenses under the APK's glass assets. Signing credentials are configured separately after bundling.

- React renders the expanded five-tab dock lens, Encore action button, onboarding and ranking buttons, eligible segmented controls, the glass preference switch and settings sliders. The local WebView accepts only a self-contained packaged page with a hash-verified script. It receives public control labels, selection, theme and range metadata. Kotlin validates the returned index or value and owns the action. Account fields, history and artwork stay with the Android code.
- A WebGL canvas sees its own DOM. Android 13+ uses a separate RenderEffect on the live Compose backdrop for the dock base, floating controls, in-window menus, dialogs and Encore glass. `glass/Lens.agsl` adapts the kit's rounded single-body shading, dispersion, mirror and rim light. Menu springs and dialog samples come from the same revision. Nested scenes, window edges, text rasterisation and Android clipping can differ from the browser.
- Player windows retain their own artwork or video frost source. Separate Android windows, static controls, text fields, chips and cards use local highlights. System dialogs retain platform behavior.
- Glass defaults on for Android 12 and later unless the listener already saved a choice. Android 12 uses backdrop blur. The Kotlin controls remain available when WebGL2 fails or is unavailable, performance mode is on, motion or blur is reduced, layout runs right to left, or text is enlarged beyond 118%. Long and disabled segments keep native scrolling and accessibility.
- Encore opens over 2.5 seconds. Manual paging, returning to a finished page and exporting a settled card all preserve the same listening snapshot. The clip montage, album artwork and lines of the recap have staggered timing. The final page waits for a share gesture.
