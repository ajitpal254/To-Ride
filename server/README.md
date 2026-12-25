# ToRide payment server

Small Express app the Android app calls to pay for a rental.

- `GET /token` returns a Braintree client token for the Drop-in UI.
- `POST /checkout` `{nonce, hours, lender, requestId}` prices the rental server-side (`src/price.js`, same formula as `UserTime.price()`), refuses with 409 while the bike is booked (a trip not ended and still inside its paid hours), charges Braintree, then writes `Trips/<id>` with the Firebase Admin SDK and sends the lender a push notification (Firebase Cloud Messaging, token from `Tokens/<lender>`).
- Every call needs `Authorization: Bearer <Firebase ID token>`. The renter is the token's uid; the amount the app shows is never trusted.

The database rules (`firebase/database.rules.json`) let clients read and rate their own trips but not create them, so deploy the rules together with this server.

## Run locally

```
cd server
npm install
npm test
```

To start it, set the env vars in `.env.example` (Braintree sandbox keys, Firebase service account JSON, database URL), then `npm start`. The debug app reaches it at `http://10.0.2.2:3000` from the emulator.

## Deploy

Any Node 20+ host works (Render, Fly, Cloud Run, ...): build `npm install`, start `npm start`, set the env vars as secrets, and serve it over HTTPS. Then set `PAYMENT_BASE_URL_RELEASE=https://your-host` in `local.properties` before building the release app. Without it, payments are disabled in release builds.

## Known limits

- A repeated `requestId` returns the first answer without charging again. These records and the rate limit (30 requests a minute per user) are kept in memory: they reset on restart and are not shared between instances.
- Requests without a valid token are not rate limited here; do that at the host or proxy.
- A new Billing screen gets a new `requestId`. After a timeout, check Trip history before paying again.
- If the charge succeeds but the trip write fails, the response carries the Braintree `transactionId` and the error is logged so it can be reconciled by hand.
