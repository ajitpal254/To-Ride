const braintree = require('braintree');
const admin = require('firebase-admin');
const { createApp } = require('./app');
const { bookingMessage } = require('./notify');
const { isActive } = require('./price');

function need(name) {
  const v = process.env[name];
  if (!v) throw new Error(`Missing env var ${name}`);
  return v;
}

admin.initializeApp({
  credential: admin.credential.cert(JSON.parse(need('FIREBASE_SERVICE_ACCOUNT'))),
  databaseURL: need('FIREBASE_DATABASE_URL'),
});

const gateway = new braintree.BraintreeGateway({
  environment: process.env.BRAINTREE_ENV === 'production' ? braintree.Environment.Production : braintree.Environment.Sandbox,
  merchantId: need('BRAINTREE_MERCHANT_ID'),
  publicKey: need('BRAINTREE_PUBLIC_KEY'),
  privateKey: need('BRAINTREE_PRIVATE_KEY'),
});

const app = createApp({
  gateway,
  verifyIdToken: (t) => admin.auth().verifyIdToken(t),
  async saveTrip(trip) {
    const ref = admin.database().ref('Trips').push();
    await ref.set({ ...trip, startedAt: admin.database.ServerValue.TIMESTAMP });
    return ref.key;
  },
  async lenderBusy(lenderUid) {
    const trips = (await admin.database().ref('Trips').orderByChild('lenderUid').equalTo(lenderUid).get()).val();
    return Object.values(trips || {}).some((t) => isActive(t, Date.now()));
  },
  async notifyLender({ lenderUid, hours }) {
    const token = (await admin.database().ref('Tokens').child(lenderUid).get()).val();
    if (token) await admin.messaging().send(bookingMessage(token, hours));
  },
});

const port = process.env.PORT || 3000;
app.listen(port, () => console.log(`payment server on :${port}`));
