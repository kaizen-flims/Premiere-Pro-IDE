# Podium Air Android Build Station

This repository provides the reusable Android build workflow for **Podium Air**. The application source of truth lives in [kaizen-flims/Podium-Air](https://github.com/kaizen-flims/Podium-Air). The build station checks out the exact commit that triggered the caller workflow and builds that source directly.

## Development builds

The official [Podium-Air build workflow](https://github.com/kaizen-flims/Podium-Air/actions/workflows/build-android.yml) calls this reusable workflow.

Every run produces a **Dev Debug universal APK** using:

```bash
./gradlew --no-daemon --stacktrace :app:assembleDevDebug
```

The dev flavor uses application ID `com.podium.air.dev`, so it installs alongside the production app instead of replacing it. It is a real debuggable build, signed with Android's standard debug key. No production keystore or release-signing secrets are required.

## Development loop

1. Make and commit code changes in the Podium Air workstation repository.
2. Run **Actions → Build Podium Air Android → Run workflow** in the official Podium-Air repository, selecting the branch containing the changes.
3. Download the `Podium-Air-Dev-Debug` artifact.
4. Install it beside the production app, test, inspect logs and repeat.

The workflow checks out the exact caller commit SHA, so the APK corresponds to the source revision selected for that run.

## Build environment

- Ubuntu 24.04
- Temurin JDK 17
- Android SDK Platform 37.0
- Android Build Tools 37.0.0
- CMake 3.22.1
- Android NDK 27.2.12479018

Optional Last.fm credentials can be supplied as repository Actions variables/secrets named `LASTFM_API_KEY` and `LASTFM_SECRET`. Without them, the app still builds; Last.fm-dependent features simply have no configured credentials.

## Output

The workflow uploads `Podium-Air-Dev-Debug.apk` as the `Podium-Air-Dev-Debug` artifact for 14 days. It does not create a GitHub Release or publish a production APK.
