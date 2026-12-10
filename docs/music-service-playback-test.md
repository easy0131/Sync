# Music app playback prototype

Private Android development/test branch: `codex/music-app-full-playback`.
The unchanged iTunes audio-preview version is preserved at
`backup/itunes-preview-2026-12-10` (commit `c74bd3c41e1ec039cd20dc167ad8a7142c68de7a`).

## Behavior

- Existing profile, nearby listener, onboarding and lounge playback entry points use the same `MusicServicePlayer`.
- On the first request, choose Melon, Spotify, Apple Music or YouTube Music. Change the selection in Settings → 재생할 음악 앱 선택.
- The selected app plays audio using the listener's own account/subscription; Sync sends playback commands and displays the reported state. Sync does not download, proxy, cache or redistribute full-track audio.
- Melon, Apple Music and YouTube Music use Android MediaSession `playFromSearch`. Enable Sync notification access manually. If no active session exists, open the chosen music app, log in and play once, then return and retry.
- Spotify uses official App Remote 0.8.0, Auth SDK 5.0.0 and Web API catalog search. Authorization uses code + PKCE and `app-remote-control`; no client secret is embedded. Access/refresh tokens and the pending PKCE verifier are encrypted separately with Android Keystore and never sent to the Sync server.
- A non-exact or ambiguous Spotify search opens a track confirmation list. Session providers must report matching title/artist before Sync confirms playback. This is a metadata check, not an ISRC/recording identity guarantee.
- The 30-second timer is not used. Pause/resume and stop apply to the selected, confirmed track. A manual track change detaches Sync's controls without pausing that new track.
- Leaving Sync cancels pending searches and nearby-person track following; already confirmed playback can continue. Pausing also stops automatic nearby following. Logout stops the owned playback and clears the local Spotify connection.
- iTunes/other catalog metadata lookup remains in this branch. Only the audio-preview playback route is replaced.

## Developer configuration

Set the public `SPOTIFY_CLIENT_ID` in ignored `local.properties`, a Gradle property or an environment variable. Never add a Spotify client secret.
Register the actual APK signing certificate SHA-1 and Android package `com.madcamp.sync` in the Spotify developer app, plus redirect `sync-music://spotify-callback`.
The official Auth SDK owns the redirect receiver. Login and permission consent are performed by the user.

For server-independent testing, build a debug APK and start:

```text
adb shell am start -n com.madcamp.sync/com.example.myapplication.music.playback.MusicPlaybackTestActivity
```

This activity exists only in `src/debug`. It calls the production playback implementation and shared dialogs/player bar. It does not authenticate a Sync account or bypass production authentication. It does not verify the end-to-end two-phone presence or lounge flow.

Normal app testing still requires a running Sync backend and normal account login. The development APK used for this task points its API/WebSocket configuration at localhost; no AWS resources were started for these tests.

## Verification

Automated checks cover requested-track matching, rejecting alternate versions/wrong artists, exact provider selection, stale callbacks, stopping only confirmed owned playback, cancelling a pending search when backgrounded, explicit confirmation of ambiguous Spotify results, and OAuth state/expiry validation.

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
| YouTube Music 9.47.52, Premium | **Unresolved in Sync.** Requests for 밤편지 and Dynamite did not switch to the requested song and correctly timed out. Cold-session guidance and user-granted notification access were exercised. |

YouTube Music reference comparison: the unchanged Google Media Controller Tester successfully switched to both songs on the same phone. Sync was tested with native transport, structured title/artist extras, and the legacy MediaControllerCompat handshake/callback including readiness waiting; no successful requested-song switch was observed. The prototype retains the native transport implementation and labels YouTube Music experimental. The difference is not yet explained; the reference-tool success is **not** counted as Sync success. The temporary reference app and its notification access were removed after comparison.

No test waited through an entire 253-second song. The Apple/Spotify results demonstrate provider playback beyond the former 30-second limit, not end-to-end completion of every track. All results are for this one device/account setup.

Final packaging checks: `assembleDebug`, `testDebugUnitTest` and `lintDebug` succeeded. All 169 tests passed with no failures, errors or skips. Android lint reported no errors, 99 warnings and one hint. `git diff --check` passed. The final APK was installed successfully and the debug activity opened on the device.

Final debug APK SHA-256: `E357216B566094C09A58FC1558FA8F0B1A007F249E4B2E89A4BE17452F1229EF`.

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
