# Podium Air live controls

These settings take effect in Android builds containing the live controls. Older installations need one signed update. New code or additional controls still require an app release.

## Change a setting

In the PodiumAir Supabase dashboard, open **Table Editor → public → podium_live_config**. Edit the existing row with ID 1 and save. Only project administrators with database access should publish changes. Anyone can read this row, including signed-out listeners. Keep secrets and personal data out of it.

| Column | Default | Effect |
| --- | --- | --- |
| prefetch_tracks | 2 | Set to 0, 1 or 2 to cap how many upcoming tracks the ordinary queue prepares. Direct Source uses a separate playback window. |
| automatic_quality_search | true | Set to false to pause new automatic searches for a better copy. Existing jobs can finish. Manual requests and the listener's quality preferences remain available. |
| liquid_glass_allowed | true | Set to false to suspend Liquid Glass on the main app surface. Set back to true to respect the user's saved preference. |
| announcement | empty | Enter one line of plain text, up to 320 characters. Clear the field to withdraw the notice. The app remembers the most recently dismissed message on each device. Use different wording for a new notice. |

The app checks on first use and roughly every two minutes while visible or playing. It shares a single refresh schedule across the activity and playback service. It never waits for a config response to start a song. On network failure, cached controls can remain active for up to 24 hours from the saved timestamp. Announcements require a successful fetch and appear after onboarding and the update prompt. A message may reach a listener on their next launch.

## Restore defaults

Use the SQL editor to reset just this row. Leave the table and the ID in place.

```sql
update public.podium_live_config
set prefetch_tracks = 2, automatic_quality_search = true,
    liquid_glass_allowed = true, announcement = ''
where id = 1;
```

## Test before distribution

1. Run **Verify Podium Air live controls**. The dev debug APK installs separately from production. The workflow reads the public endpoint and never signs a production build.
2. Use a staging project or a local mock for non-default settings. Verify that queue read-ahead stops at zero, manual upgrades remain available and the glass switch preserves the user's preference.
3. Dismiss a notice, rotate, and restart. The same message should stay dismissed. Check that airplane mode allows playback with downloaded files and no old notice.
4. Merge after device testing. Bump the signed build's version code and release tag in both build and distribution repositories before running the public release workflow. Reusing an existing tag skips publication.

The migration is already applied to PodiumAir. Apply it only on a fresh environment. The public client reads the config independently of account backups and requires no service key.
