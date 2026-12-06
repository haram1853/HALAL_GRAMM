# Real Telegram sign-in (TDLib)

HALAL GRAMM uses the official Telegram Database Library (TDLib), not a web form or a simulated login.

## Integration stages

1. Build the official TDLib Android Java interface and native ARM64 library.
2. Add the generated Java API and native libraries to the Android app.
3. Implement the authorization state machine:
   - `authorizationStateWaitTdlibParameters`
   - `authorizationStateWaitPhoneNumber`
   - `authorizationStateWaitCode`
   - `authorizationStateWaitPassword` when two-step verification is enabled
   - `authorizationStateReady`
4. Persist the encrypted TDLib database in the app's private internal storage.
5. Load chat updates and the real chat list only after authorization reaches `Ready`.

## Telegram API credentials

TDLib requires an API ID and API hash created for the app by its developer. Configure them as local Gradle properties or protected CI secrets. Never commit credentials to this repository, put them in screenshots, or send them in chat.

For local builds, use the machine-local `~/.gradle/gradle.properties` file (not the repository):
```properties
HALALGRAMM_TG_API_ID=your_api_id
HALALGRAMM_TG_API_HASH=your_api_hash
```

The app must show a clear configuration error when either value is missing. Do not silently substitute demo credentials.

## Native build

The `Build TDLib for Android` GitHub Actions workflow builds the official Java interface and native library for `arm64-v8a`. The output is published as a short-lived workflow artifact so it can be inspected before being integrated into the APK.

The official Android build uses TDLib's own scripts: `check-environment.sh`, `fetch-sdk.sh`, `build-openssl.sh`, and `build-tdlib.sh`. See the upstream instructions in [tdlib/td](https://github.com/tdlib/td/tree/master/example/android).

## Security

- Phone numbers, login codes, and two-step verification passwords are entered only in HALAL GRAMM.
- Never log authentication codes or passwords.
- Keep the TDLib database in app-private storage.
- Do not mark the user as signed in until TDLib reports `authorizationStateReady`.
- Provide a logout action that calls TDLib's log-out method and clears only the app's own session data.
