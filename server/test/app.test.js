const { test, before, after, beforeEach } = require('node:test');
const assert = require('node:assert');
const { randomUUID } = require('node:crypto');
const { createApp } = require('../src/app');
const { bookingMessage } = require('../src/notify');
const { priceCents, formatAmount, validHours, isActive } = require('../src/price');

let server, base, sales, saved, saleResult, saveError, busy, notified, notifyError;
const gateway = {
  clientToken: { generate: async () => ({ clientToken: 'tok123' }) },
  transaction: { sale: async (req) => { sales.push(req); return saleResult; } },
};
const verifyIdToken = async (t) => { if (t !== 'good') throw new Error('bad'); return { uid: 'renter1' }; };
const saveTrip = async (trip) => { if (saveError) throw new Error('db down'); saved.push(trip); return 'trip1'; };
const lenderBusy = async () => { await new Promise((r) => setTimeout(r, 50)); if (busy instanceof Error) throw busy; return busy; };
const notifyLender = async (trip) => { if (notifyError) throw new Error('fcm down'); notified.push(trip.lenderUid); };

before(async () => {
  server = createApp({ gateway, verifyIdToken, saveTrip, lenderBusy, notifyLender, maxPerMinute: 1000 }).listen(0);
  base = `http://127.0.0.1:${server.address().port}`;
});
after(() => server.close());
beforeEach(() => { sales = []; saved = []; saleResult = { success: true, transaction: { id: 'tx9' } }; saveError = false; notified = []; notifyError = false; busy = false; });

const post = (body, auth = 'Bearer good') =>
  fetch(base + '/checkout', { method: 'POST', headers: { 'Content-Type': 'application/json', ...(auth && { Authorization: auth }) }, body: JSON.stringify({ requestId: randomUUID(), ...body }) });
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
test('a repeated requestId charges once, even when both arrive together', async () => {
  const body = { ...ok, requestId: 'same-request-1' };
  const [a, b] = await Promise.all([post(body), post(body)]);
  const again = await post({ ...body, nonce: 'n2' });
  assert.deepStrictEqual([a.status, b.status, again.status], [200, 200, 200]);
  assert.strictEqual(sales.length, 1);
  assert.strictEqual(saved.length, 1);
});
test('a declined requestId can be retried; a charged but unsaved one is not recharged', async () => {
  const body = { ...ok, requestId: 'same-request-2' };
  saleResult = { success: false };
  assert.strictEqual((await post(body)).status, 402);
  saleResult = { success: true, transaction: { id: 'tx9' } };
  saveError = true;
  assert.strictEqual((await post(body)).status, 500);
  assert.strictEqual((await post(body)).status, 500);
  assert.strictEqual(sales.length, 2);
});
test('missing or malformed requestId is rejected before any charge', async () => {
  for (const requestId of [undefined, 'short', 'x'.repeat(65), 'has spaces here', 12345678]) {
    assert.strictEqual((await post({ ...ok, requestId })).status, 400, String(requestId));
  }
  assert.strictEqual(sales.length, 0);
});
test('requests over the per-user limit get 429', async () => {
  const limited = createApp({ gateway, verifyIdToken, saveTrip, lenderBusy, notifyLender, maxPerMinute: 2 }).listen(0);
  const get = async () => (await fetch(`http://127.0.0.1:${limited.address().port}/token`, { headers: { Authorization: 'Bearer good' } })).status;
  assert.deepStrictEqual([await get(), await get(), await get()], [200, 200, 429]);
  limited.close();
});
test('a booked bike is not charged, and the same request works once it is free', async () => {
  const body = { ...ok, requestId: 'same-request-3' };
  busy = true;
  assert.strictEqual((await post(body)).status, 409);
  busy = new Error('db down');
  assert.strictEqual((await post(body)).status, 502);
  assert.strictEqual(sales.length, 0);
  busy = false;
  assert.strictEqual((await post(body)).status, 200);
});
test('two riders booking one bike together pay once', async () => {
  const [a, b] = await Promise.all([post(ok), post(ok)]);
  assert.deepStrictEqual([a.status, b.status].sort(), [200, 409]);
  assert.strictEqual(sales.length, 1);
});
test('a trip is active until ended or its hours run out', () => {
  const trip = { startedAt: 0, hours: 1 };
  assert.ok(isActive(trip, 3_599_999));
  assert.ok(!isActive(trip, 3_600_000));
  assert.ok(!isActive({ ...trip, endedAt: 1 }, 2));
});
