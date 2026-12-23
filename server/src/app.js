const express = require('express');
const { validHours, priceCents, formatAmount } = require('./price');

/**
 * deps: { gateway: Braintree gateway, verifyIdToken(token) -> {uid}, saveTrip(trip) -> id, notifyLender(trip) }
 * Injected so tests run without Braintree or Firebase.
 */
function createApp({ gateway, verifyIdToken, saveTrip, notifyLender, maxPerMinute = 30 }) {
  const app = express();
  app.disable('x-powered-by');
  app.use(express.json({ limit: '2kb' }));

  // shortcut: both maps live in this process; move to a shared store before running more than one instance.
  const hits = new Map(); // uid -> requests this minute
  setInterval(() => hits.clear(), 60_000).unref();
  const checkouts = new Map(); // uid:requestId -> Promise<[status, body]>

  // Every route needs a signed-in Firebase user.
  app.use(async (req, res, next) => {
    const m = /^Bearer (.+)$/.exec(req.get('Authorization') || '');
    if (!m) return res.status(401).json({ error: 'sign in required' });
    try {
      req.user = await verifyIdToken(m[1]);
    } catch {
      return res.status(401).json({ error: 'invalid token' });
    }
    const count = (hits.get(req.user.uid) || 0) + 1;
    hits.set(req.user.uid, count);
    if (count > maxPerMinute) return res.status(429).json({ error: 'too many requests, try again in a minute' });
    next();
  });

  app.get('/token', async (req, res) => {
    try {
      const { clientToken } = await gateway.clientToken.generate({});
      res.type('text/plain').send(clientToken);
    } catch (e) {
      console.error('token', e.message);
      res.status(502).json({ error: 'payment provider unavailable' });
    }
  });

  app.post('/checkout', async (req, res) => {
    const { nonce, hours, lender, requestId } = req.body || {};
    if (typeof requestId !== 'string' || !/^[\w-]{8,64}$/.test(requestId)) return res.status(400).json({ error: 'bad requestId' });
    if (typeof nonce !== 'string' || !nonce || nonce.length > 200) return res.status(400).json({ error: 'bad nonce' });
    if (!validHours(hours)) return res.status(400).json({ error: 'hours must be a whole number 1-12' });
    if (typeof lender !== 'string' || !lender || lender.length > 128) return res.status(400).json({ error: 'bad lender' });
    if (lender === req.user.uid) return res.status(400).json({ error: 'cannot rent your own bike' });

    // A repeat of the same requestId gets the first answer back instead of a second charge.
    const key = `${req.user.uid}:${requestId}`;
    let outcome = checkouts.get(key);
    if (!outcome) {
      outcome = charge(req.user.uid, nonce, hours, lender);
      checkouts.set(key, outcome);
      outcome.then(([status]) => {
        // Nothing was charged on 402 and 502, so those may be tried again.
        if (status === 402 || status === 502) checkouts.delete(key);
        else setTimeout(() => checkouts.delete(key), 24 * 60 * 60 * 1000).unref();
      });
    }
    const [status, body] = await outcome;
    res.status(status).json(body);
  });

  async function charge(renterUid, nonce, hours, lender) {
    // The price is computed here; the amount the app shows is never trusted.
    const cents = priceCents(hours);
    let result;
    try {
      result = await gateway.transaction.sale({
        amount: formatAmount(cents),
        paymentMethodNonce: nonce,
        options: { submitForSettlement: true },
      });
    } catch (e) {
      console.error('sale', e.message);
      return [502, { error: 'payment provider unavailable' }];
    }
    if (!result.success) return [402, { error: 'payment declined' }];

    try {
      const trip = { renterUid, lenderUid: lender, hours, amount: cents / 100, transactionId: result.transaction.id };
      const tripId = await saveTrip(trip);
      // Not awaited: a failed notification must never fail a paid checkout.
      Promise.resolve().then(() => notifyLender(trip)).catch((e) => console.error('notify', e.message));
      return [200, { ok: true, tripId, amount: formatAmount(cents) }];
    } catch (e) {
      // Charged but not recorded: surface the transaction id so it can be reconciled.
      console.error('saveTrip failed after charge', result.transaction.id, e.message);
      return [500, { error: 'charged but trip not saved', transactionId: result.transaction.id }];
    }
  }

  return app;
}

module.exports = { createApp };
