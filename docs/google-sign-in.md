# Google Sign-In setup

How "Continue with Google" works, and the one-time setup each developer machine needs.

## How it works

```text
Android app                      Google                    DailyMind backend
───────────                      ──────                    ─────────────────
Credential Manager  ── picker ─▶ account chosen
                    ◀─ ID token ─┘
POST /api/v1/auth/google { idToken } ────────────────────▶ verifyIdToken(audience = GOOGLE_CLIENT_ID)
                                                           find/create user by googleSub / email
◀──────────────────── { accessToken, refreshToken, user } ─┘
```

- The app never trusts the Google token itself. The backend verifies it with Google and issues DailyMind JWTs.
- Code: `android/.../core/auth/GoogleSignInClient.kt`, `AuthViewModel.onGoogleSignInClicked`, `backend/src/modules/auth/auth.service.ts` (`authenticateWithGoogle`).
- If no Web client ID is configured, debug builds fall back to the local dev sign-in dialog (`/auth/dev-session`).

## One-time setup (Google Cloud Console)

1. Create or pick a project at <https://console.cloud.google.com>.
2. **APIs & Services → OAuth consent screen**: user type *External*, fill in the app name and support email, and add your Google account under **Test users** while the app is in testing.
3. **APIs & Services → Credentials → Create credentials → OAuth client ID**, twice:
   - **Web application.** No redirect URIs are needed. Copy its **Client ID**: this is the value both the app and the backend use.
   - **Android.** Package name `com.dailymind.app.debug` (debug builds) and the SHA-1 of your debug keystore:
     ```bash
     keytool -list -v -keystore ~/.android/debug.keystore \
       -alias androiddebugkey -storepass android -keypass android | grep SHA1
     ```
     Every developer machine has its own debug keystore, so add one Android client (or SHA-1) per machine. Release builds need another Android client with package `com.dailymind.app` and the release (or Play App Signing) SHA-1.

   The Android client is never referenced in code. Google uses it to check that the app requesting a token is really yours.

## Configure the app and backend

Use the **Web application** client ID in both places:

```properties
# android/local.properties (not committed)
dailymind.googleWebClientId=1234567890-abc123.apps.googleusercontent.com
```

```dotenv
# backend/.env
GOOGLE_CLIENT_ID="1234567890-abc123.apps.googleusercontent.com"
```

Restart the backend and rebuild the app. Setting `GOOGLE_CLIENT_ID` on the backend **disables** `/auth/dev-session`, so dev sign-in stops working once Google is on.

## Troubleshooting

| Symptom | Likely cause |
|---|---|
| "No Google account is available on this device" | Add a Google account in the phone's Settings, or the account isn't a test user on the consent screen. |
| "Google sign-in failed…" (`GetCredentialException` in Logcat, tag `GoogleSignIn`) | The Android OAuth client is missing, or its package name or SHA-1 doesn't match the build you installed. |
| "Google sign-in was rejected…" (HTTP 401) | The app's `googleWebClientId` and the backend's `GOOGLE_CLIENT_ID` are different values. |
| "The server isn't set up for Google sign-in yet" (HTTP 400) | `GOOGLE_CLIENT_ID` is empty in `backend/.env`, or the backend wasn't restarted. |
| "Can't reach the DailyMind server" | The backend isn't running, or on a physical phone `adb reverse tcp:3000 tcp:3000` wasn't run. |
