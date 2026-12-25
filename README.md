# To-Ride

Android app for renting and lending bikes. A rider opens the map, picks a nearby lender, chooses how many hours, pays, and later rates the trip. A lender goes online from the Lend screen so they show up on the rider's map.

Java, Material 3 (light and dark), Firebase Auth, Realtime Database, Storage and Cloud Messaging, Google Maps, Braintree Drop-in.

## What is in the repo

| Path | What |
|---|---|
| `app/` | The Android app (`com.example.registration`, minSdk 24, target 36) |
| `server/` | Payment server: prices a rental, charges Braintree, records the trip. See [server/README.md](server/README.md) |
| `firebase/` | Realtime Database and Storage rules, plus emulator tests |
| `docs/SECURITY_PLAN.md` | Security notes |

## Screens

Login and Register (with phone verification) lead to four tabs: **Explore**, **Lend**, **Trips** and **Profile**. Explore shows nearby bikes on a map and in a list, and has the **SOS** button. Renting goes Explore, Hours, Payment, Booking confirmed. Trip history lists your paid trips, lets you end a ride early so the bike can be booked again, and lets you rate each one once, 1 to 5 stars, or report a problem with it.

When a rider pays, the payment server sends the lender a push notification (no rider details). It needs the server running and the rules deployed. The app asks for notification permission on the Dashboard.

## Set up the app

You need Android Studio (or a JDK 17 and the Android SDK) and an emulator or device.

1. **Firebase:** add an Android app with package `com.example.registration` in the Firebase console and download `google-services.json` into `app/`. It is gitignored. Enable Email/Password sign-in, Realtime Database and Storage. Phone sign-in needs the Blaze plan for real SMS; for testing, add a fictitious number and code under Authentication, Sign-in method, Phone.
2. **`local.properties`** (gitignored, in the repo root), next to `sdk.dir`:

   ```
   MAPS_API_KEY=your-google-maps-key
   # optional: payment server for release builds (must be https://)
   PAYMENT_BASE_URL_RELEASE=https://your-payment-server
   # optional: override the debug server (default http://10.0.2.2:3000, the emulator's host)
   PAYMENT_BASE_URL=http://10.0.2.2:3000
   ```

   Restrict the Maps key in Google Cloud to package `com.example.registration`, your SHA-1 fingerprints, and the Maps SDK for Android.
3. **Deploy the rules** from `firebase/`:

   ```
   npx firebase deploy --only database,storage --project <your-project-id>
   ```
4. **Run:** open the project in Android Studio, or `./gradlew installDebug`.

Payments need the server running with your Braintree sandbox keys; see [server/README.md](server/README.md). Without it, Billing shows "Payments are not available right now".

SOS opens the phone dialer with the local emergency number filled in (you press call yourself) and can share your exact location as a maps link through the share sheet. It asks for location permission only when you tap Share, sends nothing to our servers, and needs no extra setup.

## Test

Everything in one command (unit tests, lint, release build, rules tests, server tests, then an emulator tour of every screen in light and dark mode):

```powershell
$env:TORIDE_TEST_EMAIL = "<test account email>"
$env:TORIDE_TEST_PASSWORD = "<test account password>"
python scripts/full_test.py
```

It boots the `medium_phone` AVD (`--avd` picks another), installs a debug APK, clears the app's data on the emulator and saves screenshots to `build/full-test/`. `--only unit,rules,server,device` runs a subset. It writes nothing to the database. The billing and rent-marker steps need one listing from another account.

Or run the parts yourself:

```
./gradlew testDebugUnitTest lintDebug
```

Rules tests run against the Firebase emulator and cover Users, Listings, Trips, Reports, Tokens and Storage:

```
cd firebase
npm install
npm test
```

Payment server tests: `cd server && npm install && npm test`.

## Data and rules

- `Users/<uid>`: name, email, phone. Owner only.
- `Listings/<uid>`: approximate lender area (latitude and longitude rounded to about 1 km). Any signed-in user can read; only the owner writes. No name, phone or exact address.
- `Trips/<id>`: renter, lender, hours, amount, time. Written only by the payment server; the renter reads their own, ends the ride once and sets the rating once.
- `Tokens/<uid>`: the device's push token. The owner writes it; only the payment server reads it.
- `Reports/<id>`: a problem report on one of your trips (5 to 500 characters). The renter can create it; nobody can read or change it from the app. Staff read reports in the Firebase console.
- Storage: profile photos are owner only; a bike photo is readable by signed-in users, writable by the owner, images under 5 MB.

## Before production

- Delete the test account, its `Users` and `Listings` records, the `Trips/seed*` records and the test phone number.
- Use Braintree production keys on the server, and serve it over HTTPS.
- Move the server's checkout records and rate limit to a shared store if you run more than one instance.
- Use the release build with a real signing key. Release builds refuse a non-HTTPS payment server.
