# Google Drive sync setup for Podium Air

Podium Air requests the Google Drive drive.appdata scope through Google Play services' Identity AuthorizationClient. Its Drive calls use the Drive v3 REST API. This flow does not use Firebase and does not need a google-services.json file.

## Required Google Cloud configuration

1. Open the Google Cloud project intended for Podium Air and enable the Google Drive API.
2. Configure the OAuth consent screen. While the app is in Testing, add the Google accounts that will test Drive sync as test users.
3. Create an OAuth client of type Android with:
   - Package name: com.podium.air
   - SHA-1 certificate fingerprint: the value printed in the Podium Air Actions build log under Configure existing Podium Air release signing.
4. Make sure every Podium Air device is built with the same OAuth project and the same release application identity. The Android OAuth client must match the installed package and signing certificate exactly.
5. Install the signed Podium Air APK, open Settings → Backup and Restore → Google Drive backup, connect the Google account, choose this phone's device identity, and press Sync now.

Google documents the app-specific Drive folder at https://developers.google.com/drive/api/guides/appdata. Android OAuth clients are registered against the app's package name and signing-certificate SHA-1 fingerprint; see https://developers.google.com/android/guides/client-auth.

## Diagnosing sign-in

If sign-in returns DEVELOPER_ERROR, the APK is not registered with a matching Android OAuth client, the wrong Cloud project is being used, or the consent configuration is incomplete. Podium Air now displays an actionable setup message for that status rather than a generic error.

The build prints only the SHA-1 certificate fingerprint. It does not print the keystore, passwords, alias secrets or private key.

## Compatibility notes

- The app migrates the previous bitchord_drive_backup local preference file to podium_air_drive_backup on first launch. Existing account selection, device identity and sync schedule are carried forward.
- Both old and new Drive preference files stay excluded from Android Auto Backup/device transfer because the Drive authorization grant belongs to the current install.
- New manual exports are named podium-air-backup-YYYY-MM-DD.json and use the podium-air backup tag. Existing bitchord backup files remain importable.
- The historical bitchord-backup.json.gz Drive filename is retained only as a read-compatibility identifier. The new multi-device Replay sync writes partitioned replay-… and device-… files instead.
- Access to an older app's hidden Drive folder depends on the Google Cloud project that owns that app-data space. A newly created, unrelated Cloud project may not see data stored by another app/project.
