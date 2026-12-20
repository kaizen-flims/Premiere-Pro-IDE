# Podium Air 2.1.1 candidate — release gates

## Playback

The report is slow play/skip on YouTube Music with High/Lossless selected, including when Automix is off. Comparing BitChord v1.9.1 and v1.10.1 shows the initial buffer targets and basic read-ahead routine did not change. The existing resolver can display the quality-search badge during initial source selection; the second quality lookup can also be invoked on a track transition before audio is ready. This candidate defers that second lookup during preparation or buffering. It preserves the chosen quality ceiling, automatic quality upgrades after playback starts, prefetching, and manual upgrades while playing. It adds a source-selection timing to the already-existing first-audio timing; URLs and credentials must not enter logs.

This is a targeted mitigation, not a verified root-cause fix. Compare the actual timing records on 2.0.0, 2.1.0, and this candidate, using the same phone, network, source, quality, account, and uncached media. Use at least ten starts and ten skips, then repeat with cached tracks and local playback, on both Wi-Fi and mobile. Repeat Automix enabled and disabled. Check whether source selection or subsequent buffering takes the time, and whether upgrades interrupt audible playback. Do not publish until the reported issue is reproduced and the candidate demonstrates an improvement.

## Encore retirement

The seasonal Home entry and dedicated year experience are no longer installed in the generated Android build. The archived source stays in repository history/folder. Listening statistics, optional playlist attribution, the non-seasonal Library history, and private Cloud sync remain.

## Google provider (required operator setup)

1. Configure a Google Auth Platform OAuth client for a **Web application**. Use the PodiumAir product identity, appropriate audience, and minimal identity scopes.
2. Add this exact authorized Google redirect URI:
   `https://fzrwwoxmerbikopwitcf.supabase.co/auth/v1/callback`
3. In the PodiumAir Supabase project, enable Google under Authentication > Sign In / Providers. Store the OAuth client ID and secret there; **never put the secret in the app, repository, or chat**.
4. Allow the exact app callback URL in Supabase Authentication > URL Configuration:
   `com.podium.air://cloud-auth/callback`
5. Enable manual identity linking in the Supabase Authentication settings. Existing username users sign in with their legacy credentials, then choose Link Google account in Cloud settings. Link to their existing Auth user, not by comparing emails or creating a second user. If the chosen Google identity already belongs to another Supabase account, stop without merging or moving data.
6. After reviewing the account Edge Function change, deploy `podium-account` with its existing gateway configuration. Google account deletion verifies an authenticated user using Auth and derives the target from the validated token, not a client-supplied user ID.

Documentation: https://supabase.com/docs/guides/auth/social-sign-in/auth-google and https://supabase.com/docs/guides/auth/auth-identity-linking

## Auth verification gates

- Fresh install: name → PodiumAir account (Google) → YouTube Music (existing style). Skip Cloud keeps the app usable and sends no history to Cloud.
- Browser consent cancel/error, back, rotation/process recreation, expired callback, and callback with a wrong or repeated code.
- Google sign-in and refresh over app restart; YouTube sign-in remains independent. Reauth rejects a different Google identity.
- Existing username user: back up on 2.1.0, update without signing out, authenticate the old account and link Google. Verify same Auth UUID, same device ID, same backup row ownership and listening history. Google sign-in after reinstall can restore the same backup. Reject a Google identity owned by a different account.
- Cloud disconnect, account deletion with explicit confirmation, reauth failure, no-provider configuration, offline use, account-switch/callback races. Check RLS with two test accounts.
- Confirm no private tokens, passwords, OAuth secret, or personal listening history appear in logs.

The draft CI builds a debug APK only; it is not signed with the production key and cannot upgrade a production install. The production release and live auth configuration remain gated on these tests.
