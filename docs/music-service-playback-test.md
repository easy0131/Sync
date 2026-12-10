# Music app playback prototype

Private Android development/test branch: `codex/music-app-full-playback`.
The unchanged iTunes audio-preview version is preserved at
`backup/itunes-preview-2026-12-10` (commit `c74bd3c41e1ec039cd20dc167ad8a7142c68de7a`).

## Behavior

- Existing profile, nearby listener, onboarding and lounge playback entry points use the same `MusicServicePlayer`.
- On the first request, choose Melon, Spotify, Apple Music or YouTube Music. Change the selection in Settings → 재생할 음악 앱 선택.
- The selected app plays audio using the listener's own account/subscription; Sync sends playback commands and displays the reported state. Sync does not download, proxy, cache or redistribute full-track audio.
- Melon and Apple Music use Android MediaSession `playFromSearch`. Enable Sync notification access manually. If no active session exists, open the chosen music app, log in and play once, then return and retry.
- YouTube Music uses native MediaSession `playFromUri` with a validated, canonical YouTube song link. A source link or a previously confirmed mapping avoids searching. Otherwise the official YouTube Data API searches for up to five candidates and Sync asks the user to choose a recording. Search does not guarantee that every result is playable in YouTube Music.
- YouTube Music needs an already initialized, active MediaSession, plus login, notification access and subscription eligibility. Sync does not automatically open its activity. Completely stopped/force-stopped provider recovery is **not solved**; the user may need to initialize YouTube Music once before returning to Sync. Ordinary song selection then stays inside Sync.
- Spotify uses official App Remote 0.8.0, Auth SDK 5.0.0 and Web API catalog search. Authorization uses code + PKCE and `app-remote-control`; no client secret is embedded. Access/refresh tokens and the pending PKCE verifier are encrypted separately with Android Keystore and never sent to the Sync server.
- A non-exact or ambiguous Spotify search opens a track confirmation list. Session providers must report matching title/artist before Sync confirms playback. This is a metadata check, not an ISRC/recording identity guarantee.
- The 30-second timer is not used. Pause/resume and stop apply to the selected, confirmed track. A manual track change detaches Sync's controls without pausing that new track.
- Leaving Sync cancels pending searches and nearby-person track following; already confirmed playback can continue. Pausing also stops automatic nearby following. Logout stops the owned playback and clears the local Spotify connection.
- iTunes/other catalog metadata lookup remains in this branch. Only the audio-preview playback route is replaced.

## Developer configuration

Set the public `SPOTIFY_CLIENT_ID` in ignored `local.properties`, a Gradle property or an environment variable. Never add a Spotify client secret.
Register the actual APK signing certificate SHA-1 and Android package `com.madcamp.sync` in the Spotify developer app, plus redirect `sync-music://spotify-callback`.
The official Auth SDK owns the redirect receiver. Login and permission consent are performed by the user.

For YouTube title/artist lookup, enable **YouTube Data API v3** in the intended Google Cloud project and set `YOUTUBE_DATA_API_KEY` in ignored `local.properties`, a Gradle property or an environment variable. Restrict the key to that API and to Android package `com.madcamp.sync` plus the actual APK signing certificate SHA-1. The client supplies the package/certificate headers and keeps the key out of request URLs and logs. An APK-embedded key is not a server secret; restrictions and quotas remain necessary.

**Not yet configured or live-tested:** no YouTube key was created, no API was enabled and no billing settings were changed during this fix. New title-only requests without a saved mapping therefore show a configuration error in the current test APK. Direct-link playback and confirmed local mappings work without this search API. The current official quota documentation lists a separate default allowance of 100 `search.list` calls per project per day; this is shared by the app's users, not 100 per user. Do not enable billing or buy quota as part of local playback testing.

Only the canonical link and its expiry are cached locally, after matching title/artist and an actual playing state. Mappings expire after seven days. An error dialog can discard a saved choice and search again. Localized titles or different recordings may fail the conservative metadata match even after explicit selection.

For server-independent testing, build a debug APK and start:

```text
adb shell am start -n com.madcamp.sync/com.example.myapplication.music.playback.MusicPlaybackTestActivity
```

This activity exists only in `src/debug`. It calls the production playback implementation and shared dialogs/player bar. Its optional YouTube link field tests the same URI route without a catalog key; no test-song URLs are hardcoded in the app. It does not authenticate a Sync account or bypass production authentication. It does not verify the end-to-end two-phone presence or lounge flow.

Normal app testing still requires a running Sync backend and normal account login. The development APK used for this task points its API/WebSocket configuration at localhost; no AWS resources were started for these tests.

## Verification

Automated checks cover requested-track matching, rejecting alternate versions/wrong artists, exact provider selection, stale callbacks, stopping only confirmed owned playback, cancelling pending Spotify/YouTube choices when backgrounded, explicit result confirmation, safe YouTube URL parsing, result parsing, caching only confirmed playback, preserving a direct link through initial provider selection/retry, and OAuth state/expiry validation.

Run:

```text
gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

Integration device: Samsung SM-S921N / Android 17, tested December 10–11, 2026 (Korea).

| Service | Sync integration result |
| --- | --- |
| Apple Music 7.0.3 | 밤편지 / 아이유; duration 253 seconds; observed playback beyond 48 seconds; audible confirmation from user; pause at 64 seconds and resume at 65 seconds. |
| Spotify 9.2.8.2987, Premium | Real Web API search for 아이유 밤편지, explicit choice of the localized Through the Night / IU result, then App Remote playback; duration 253 seconds; audible confirmation from user; pause/resume at 52 seconds. Final APK smoke check also selected Dynamite / BTS from the BE album, reported 199 seconds, advanced the displayed position from 0 to 22 seconds, and paused at 24 seconds. |
| Melon 6.28.0.1 | 밤편지 / 아이유 played and audible confirmation received. Provider reports 60 seconds; user confirmed this account has no streaming subscription. Full-track playback remains unverified with a paid account. |
| YouTube Music 9.47.52, Premium | Native URI playback succeeded inside Sync. User confirmed hearing 밤편지 from the diagnostic; playback was observed beyond 151 seconds. The shared production player then played 밤편지 (253 seconds), paused/resumed at 29 seconds, advanced beyond 55 seconds, and switched to Dynamite / BTS (199 seconds), with Sync remaining foreground. Title-only catalog search awaits Google API configuration. |

YouTube Music reference comparison: the unchanged Google Media Controller Tester successfully switched to both songs on the same phone. Sync's search requests failed with native transport, structured title/artist extras and the legacy MediaControllerCompat readiness handshake. The successful fix below uses a song URI instead of provider search; reference-tool success alone was never counted as Sync success.

### YouTube Music follow-up isolation, December 11

- YouTube Music logs confirm receipt of Sync's `onPlayFromSearch()` call, followed by `SearchMediaItems failed`, `Requested entity was not found`, and `appPkg: 'com.madcamp.sync' ... result 'ERROR' ... error code '1'`.
- A temporary minimal activity inside Sync constructed a fresh native controller from the active session token. Direct `playFromSearch` and separate `prepareFromSearch` still failed, isolating the failure from `MusicServicePlayer`, its timers, Compose state and Spotify integration.
- The reference MCT succeeded with `BTS Dynamite`. Updating only its Android target to 35 and declaring YouTube Music package visibility also succeeded with `아이유 밤편지`.
- An independently identified copy of that same target-35 MCT, `com.sync.ytmcomparison` (label `Sync YTM 비교`), was installed and its notification access manually granted by the user. Its `BTS Dynamite` request failed with the same provider search error and `appPkg: 'com.sync.ytmcomparison'`. Immediately returning to the original MCT identity and repeating `BTS Dynamite` succeeded.
- This controlled comparison establishes app-identity-dependent behavior in this device/provider setup. It does not establish a documented allowlist, its exact rules, or a general result for every account/version. Renaming Sync to the reference tool's identity is not a supported integration solution.
- Sync's standard `MediaBrowser` connection was rejected. Its explicit `MEDIA_PLAY_FROM_SEARCH` activity intent opened YouTube Music's search results but did not change the playing track; it is not an automatic-playback fix.
- From Sync's own package, `playFromUri(https://music.youtube.com/watch?v=NnRjwEhFU70)` switched from Dynamite to 밤편지 while the Sync diagnostic stayed foreground. The user confirmed audible playback. The provider did not expose a media ID/URI in its metadata, so these are ordinary public song links, not extracted playback identifiers.
- The shared production player repeated this with 밤편지 and then `https://music.youtube.com/watch?v=HaEYUJ2aRHs` for Dynamite. A confirmed mapping allowed replay with the debug link field empty, without a search API key.
- Cold-start investigation: starting the installed app's public, exported, unprotected `ACTION_MEDIA_BUTTON` foreground service did create a session without opening its activity, and some requests played successfully. Repeated force-stop tests were unreliable: stale restoration states, paused requests that never started, and provider `onPlayFromUri` URL-resolution cancellation were observed. Pause/readiness waiting did not make this reliable. This experimental bootstrap was removed from the final implementation; an active, initialized provider session remains required.
- Transient blank title/artist metadata is ignored instead of incorrectly detaching the current track. Actual different-song metadata still detaches Sync without pausing the user's new song.
- The comparison apps and their notification access were removed. Both temporary diagnostic activities were removed from Sync source; only the shared production-player debug screen remains.

No test waited through an entire 253-second song. The Apple/Spotify/YouTube results demonstrate provider playback beyond the former 30-second limit, not end-to-end completion of every track. All results are for this one device/account setup.

Final packaging checks: `assembleDebug`, `testDebugUnitTest` and `lintDebug` succeeded. All **177 tests** passed with no failures, errors or skips. Android lint reported no errors, 103 warnings and one hint (the additional warnings are KTX-style suggestions). `git diff --check` passed. The final APK was installed and the shared debug activity opened. Temporary diagnostics, their logging and the unreliable cold-session bootstrap are absent from this APK. Playback evidence above was collected using the same URI route before removing that bootstrap; cold recovery is not claimed as passing.

Final debug APK SHA-256: `299EBB977BEC652072BF1A4E135F596091A3A30D0CEE4B6CE16D8D9B87D73E3E`.

The debug APK also adds a **Sync 음악 테스트** launcher icon so the user can repeat these checks without ADB or the Sync backend. The regular Sync icon still uses normal authentication.

## Limits

MediaSession search is provider-controlled and may return an unavailable song or a different recording. App updates, cold starts, regional catalogs, account entitlements and device restrictions can change behavior. This prototype does not implement synchronized group playback, streaming between phones, or iOS playback.

Public release/monetization and multi-service policy approval are outside this private test. Technical success is not provider approval. No public release or cloud provisioning is part of this change.

SDK provenance and license: `app/libs/README.md` and `app/libs/SPOTIFY-SDK-LICENSE.txt`.

Official references:
- https://developer.android.com/reference/android/media/session/MediaSessionManager
- https://developer.android.com/reference/android/media/session/MediaController.TransportControls
- https://developer.spotify.com/personal/documentation/android/tutorials/authorization
- https://developer.spotify.com/personal/documentation/web-api/concepts/authorization-code-pkce-flow
- https://developer.spotify.com/personal/documentation/web-api/reference/search
- https://developers.google.com/youtube/data/getting-started
- https://developers.google.com/youtube/data/reference/rest/v3/search/list
- https://developers.google.com/youtube/data/determine_quota_cost
