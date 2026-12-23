const { test, before, after, beforeEach } = require('node:test');
const assert = require('node:assert');
const { createApp } = require('../src/app');
const { bookingMessage } = require('../src/notify');
const { priceCents, formatAmount, validHours } = require('../src/price');

let server, base, sales, saved, saleResult, saveError, notified, notifyError;
const gateway = {
  clientToken: { generate: async () => ({ clientToken: 'tok123' }) },
  transaction: { sale: async (req) => { sales.push(req); return saleResult; } },
};
const verifyIdToken = async (t) => { if (t !== 'good') throw new Error('bad'); return { uid: 'renter1' }; };
const saveTrip = async (trip) => { if (saveError) throw new Error('db down'); saved.push(trip); return 'trip1'; };
const notifyLender = async (trip) => { if (notifyError) throw new Error('fcm down'); notified.push(trip.lenderUid); };

before(async () => {
  server = createApp({ gateway, verifyIdToken, saveTrip, notifyLender }).listen(0);
  base = `http://127.0.0.1:${server.address().port}`;
});
after(() => server.close());
beforeEach(() => { sales = []; saved = []; saleResult = { success: true, transaction: { id: 'tx9' } }; saveError = false; notified = []; notifyError = false; });

const post = (body, auth = 'Bearer good') =>
  fetch(base + '/checkout', { method: 'POST', headers: { 'Content-Type': 'application/json', ...(auth && { Authorization: auth }) }, body: JSON.stringify(body) });
const ok = { nonce: 'n', hours: 2, lender: 'lender1' };

test('price matches the app: 1h 8.13, 2h 13.26, 4h 23.52, 12h 64.56', () => {
  assert.deepStrictEqual([1, 2, 4, 12].map((h) => formatAmount(priceCents(h))), ['8.13', '13.26', '23.52', '64.56']);
});
test('validHours accepts whole 1-12 only', () => {
  assert.ok(validHours(1) && validHours(12));
  assert.ok(!validHours(0) && !validHours(13) && !validHours(1.5) && !validHours('2'));
});
test('no or bad auth is rejected on every route', async () => {
  assert.strictEqual((await fetch(base + '/token')).status, 401);
  assert.strictEqual((await fetch(base + '/token', { headers: { Authorization: 'Bearer nope' } })).status, 401);
  assert.strictEqual((await post(ok, null)).status, 401);
});
test('token route returns the Braintree client token', async () => {
  const r = await fetch(base + '/token', { headers: { Authorization: 'Bearer good' } });
  assert.strictEqual(await r.text(), 'tok123');
});
test('checkout charges the server-computed amount and records the trip', async () => {
  const r = await post({ ...ok, amount: '0.01' }); // client amount is ignored
  assert.strictEqual(r.status, 200);
  assert.deepStrictEqual(await r.json(), { ok: true, tripId: 'trip1', amount: '13.26' });
  assert.strictEqual(sales[0].amount, '13.26');
  assert.strictEqual(sales[0].paymentMethodNonce, 'n');
  assert.deepStrictEqual(saved[0], { renterUid: 'renter1', lenderUid: 'lender1', hours: 2, amount: 13.26, transactionId: 'tx9' });
});
test('renter uid comes from the token, not the body', async () => {
  await post({ ...ok, renterUid: 'someoneElse' });
  assert.strictEqual(saved[0].renterUid, 'renter1');
});
test('bad input is rejected before any charge', async () => {
  for (const body of [{ ...ok, hours: 0 }, { ...ok, hours: 13 }, { ...ok, hours: 1.5 }, { ...ok, nonce: '' }, { ...ok, lender: '' }, { ...ok, lender: 'renter1' }, {}]) {
    assert.strictEqual((await post(body)).status, 400, JSON.stringify(body));
  }
  assert.strictEqual(sales.length, 0);
});
test('declined payment returns 402 and saves nothing', async () => {
  saleResult = { success: false };
  assert.strictEqual((await post(ok)).status, 402);
  assert.strictEqual(saved.length, 0);
});
test('charged but not saved reports the transaction id', async () => {
  saveError = true;
  const r = await post(ok);
  assert.strictEqual(r.status, 500);
  assert.strictEqual((await r.json()).transactionId, 'tx9');
});
test('lender is notified only after a recorded trip', async () => {
  await post(ok);
  assert.deepStrictEqual(notified, ['lender1']);
  saleResult = { success: false };
  await post(ok);
  saleResult = { success: true, transaction: { id: 'tx9' } };
  saveError = true;
  await post(ok);
  assert.strictEqual(notified.length, 1);
});
test('a failed notification does not fail checkout', async () => {
  notifyError = true;
  assert.strictEqual((await post(ok)).status, 200);
});
test('booking message has no renter details', () => {
  assert.strictEqual(bookingMessage('t', 1).notification.body, 'A rider paid for 1 hour.');
  assert.strictEqual(bookingMessage('t', 2).notification.body, 'A rider paid for 2 hours.');
});
