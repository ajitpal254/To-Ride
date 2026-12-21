# ToRide: Privacy-First Security and Testing Plan

Scope: the Android app (Java, Material 3), Firebase (Auth, Realtime Database, Storage), the Braintree payment server, Google Maps, and the build/release pipeline.

## 1. Known issues to fix first (found during the port and emulator test)

| # | Issue | Risk | Fix |
|---|-------|------|-----|
| 1 | Firebase database is in test mode (open read/write) | Anyone can read or wipe all user data | Write per-user security rules (section 3); deny by default |
| 2 | Old `Users` records may contain a plaintext password field | Credential leak | Delete the field in the console; never store passwords outside Firebase Auth |
| 3 | Braintree token/checkout server called over `http://` (10.0.2.2) | Token and payment data readable on the network | HTTPS only; set `usesCleartextTraffic=false`; add a network security config; debug-only exception for the emulator host |
| 4 | Cardinal Commerce Maven credentials in root `build.gradle`, copied from public docs | Leaked or invalid secret in a public repo | Remove or verify; move to `~/.gradle/gradle.properties` |
| 5 | `google-services.json` and the Maps key in version control | Key abuse, quota theft | Already in `.gitignore`; restrict the Maps key by package name + SHA-1 and by API; rotate keys that were ever committed |
| 6 | Hardcoded UIDs and markers in `UserMapsActivity` | Data exposure; broken behavior | Replace with live, rule-protected Firebase queries |
| 7 | Test password pasted in chat and in `readme.txt` | Credential exposure | Rotate; use throwaway test accounts |
| 8 | Lender/renter exact locations stored and shown | Stalking risk | Location privacy design (section 4) |

## 2. Security principles

1. Collect the minimum data; delete it when it is no longer needed.
2. Deny by default: server rules, permissions, exported components.
3. Never trust the client: every rule is enforced server-side.
4. No secrets in the app or the repo.
5. Privacy by design: coarse location, short retention, user-controlled deletion.

## 3. Server side (Firebase)

- **Auth:** email/password plus phone verification; enable email enumeration protection; enable App Check (Play Integrity) for Auth, Database and Storage; enforce password minimum length; add re-authentication before sensitive actions.
- **Realtime Database rules:** default `.read`/`.write` false. Each user reads and writes only `Users/$uid`. Public bike listings expose only non-sensitive fields (type, price, coarse location). A renter sees a lender's exact pickup address only after a confirmed booking. Validate field types, lengths and ranges with `.validate`. Prevent writing another user's `uid`, rating or earnings.
- **Storage rules:** per-user paths, size limit (for example 5 MB), content type must be an image, no public listing.
- **Payments:** Braintree server holds the private keys; the app only gets a client token. The server computes amounts; the client never sends a trusted price. Use server-side idempotency and verify the booking before charging.
- **Cloud Functions (if added):** do price calculation, booking state transitions, and rating updates, so the client cannot forge them.
- **Quotas and abuse:** rate limit sign-up, SMS verification and booking creation; set budget alerts.

## 4. Privacy design

- **Location:** request only while in use; no background location. Show lenders on the map as an approximate area (rounded or offset by a few hundred meters); reveal the exact point only to the confirmed renter, and only until the trip ends. Never log coordinates.
- **Data minimization:** do not collect ID documents unless lender verification needs it; if it does, store them encrypted with restricted access and a retention limit.
- **User controls:** in-app account deletion (removes Auth user, database node, Storage files); data export; clear consent screens for location, camera and notifications.
- **Retention:** delete trip location history after a fixed period (for example 30 days); keep only totals.
- **Analytics and crash reporting:** off by default or opt-in; no personal data in events or logs.
- **Policy:** privacy policy and data-safety form that match what the app really does.

## 5. Client side hardening

- Set `android:allowBackup="false"` (or restrict with data extraction rules) so app data is not pulled by backups.
- Audit `AndroidManifest.xml`: every activity, service, receiver and provider not meant for other apps is `exported=false`; protect any exported component with a permission.
- Network security config: HTTPS only, no user-added CAs in release, optional certificate pinning for the payment server.
- Storage: no sensitive data in SharedPreferences or plain files; use EncryptedSharedPreferences or Keystore-backed storage for any token.
- Logging: strip `Log.d/e` of personal data; remove logging in release builds.
- Input handling: validate all user input; avoid WebViews, or disable JavaScript and file access if one is used.
- `FLAG_SECURE` on the payment and profile screens (blocks screenshots and the recent-apps preview).
- Release build: R8 minify and obfuscation, `debuggable=false`, signed with a protected key, Play App Signing.
- Dependencies: pin versions, enable Dependabot, scan on every build.

## 6. Testing plan

### 6.1 Automated, on every commit (CI)

- **Secrets scan:** gitleaks or trufflehog on the full history. The Cardinal credentials and any committed keys must be flagged, then removed.
- **Static analysis:** Android Lint (already clean) with security checks as errors; SpotBugs with the Find Security Bugs plugin; Semgrep Android rules; CodeQL for Java.
- **Dependency scan:** OWASP Dependency-Check or `osv-scanner` on the Gradle lockfile; fail the build on high severity.
- **Manifest and config check:** a script that fails if any component is exported unexpectedly, if cleartext traffic is allowed in release, or if `allowBackup` or `debuggable` is true in release.
- **Unit tests:** validation logic, price calculation, location fuzzing function, permission handling.

### 6.2 Firebase rules tests

- Use the Firebase Emulator Suite and `@firebase/rules-unit-testing`.
- Cases: unauthenticated read and write are denied; user A cannot read or write user B's node; a renter cannot read a lender's exact location before a confirmed booking; oversized or wrongly typed fields are rejected; Storage rejects non-image and over-size uploads.
- Run in CI; a failing case blocks the merge.

### 6.3 Dynamic and manual tests (pre-release and each major release)

Follow OWASP MASVS and the MASTG checklist.

- **Traffic:** proxy the app through mitmproxy or Burp. Confirm all traffic is TLS, the payment token and checkout calls fail on a bad certificate, and nothing personal appears in URLs or headers.
- **Local storage:** on a rooted emulator, inspect `/data/data/<package>`: databases, shared prefs, cache, logs. Nothing sensitive in plaintext.
- **Backdoor and debug hunt:** `apktool` decompile of the release APK; grep for hardcoded credentials, test logins, master passwords, debug flags, leftover test endpoints (for example `10.0.2.2`), and unused exported components. Confirm there is no hardcoded "master login" (this was declined earlier, keep it that way).
- **Component attacks:** use `drozer` or `adb` to launch every activity and send crafted intents; confirm no unauthenticated access to protected screens, no crashes, no data leaks.
- **Authentication and session:** token expiry, logout clears data, re-auth for sensitive actions, brute-force and SMS-flood limits, account enumeration via sign-up and reset responses.
- **Authorization (IDOR):** with two test accounts, try to read, change or delete the other account's bookings, bikes, payments and profile through direct database paths.
- **Payments:** tamper with the amount on the client; the server must ignore it. Replay a checkout request; no double charge.
- **Runtime tampering:** run on a rooted device with Frida; check that payment and auth logic cannot be trivially bypassed. Add Play Integrity checks for high-risk actions.
- **Privacy checks:** verify the approximate-location display, no background location use, deletion removes all data from Auth, Database and Storage, and no personal data in logcat or crash reports.
- **Fuzzing:** fuzz text fields, image upload and deep links for crashes.

### 6.4 External review

- Before public launch, an independent penetration test of the app and Firebase configuration.
- A private vulnerability disclosure contact (`SECURITY.md`), and a bug bounty later if the app grows.

## 7. Phased schedule

| Phase | Work | Exit check |
|-------|------|------------|
| 0 (now) | Fix the table in section 1: rules, secrets, HTTPS, rotate keys | Secrets scan clean; rules deployed |
| 1 | Client hardening (section 5); CI scans (6.1) | CI green with security gates |
| 2 | Rules tests (6.2); location privacy; account deletion | All rule tests pass |
| 3 | Manual and dynamic tests (6.3) on a release build | No high or critical findings open |
| 4 | External pen test; fix findings; privacy policy and data-safety form | Sign-off, then release |
| Ongoing | Dependency updates, quarterly re-test, key rotation | Dependabot clean |

## 8. Definition of done for "secure enough to ship"

- No secrets in the repo or its history (rewrite history if they were ever committed).
- Database and Storage rules deny by default and pass the emulator tests.
- Release build is HTTPS-only, non-debuggable, obfuscated, not backup-able.
- Every high and critical finding from sections 6.1 and 6.3 is fixed and retested.
- Users can delete their account and all data in the app.
