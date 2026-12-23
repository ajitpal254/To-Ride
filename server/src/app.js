const express = require('express');
const { validHours, priceCents, formatAmount } = require('./price');

/**
 * deps: { gateway: Braintree gateway, verifyIdToken(token) -> {uid}, saveTrip(trip) -> id, notifyLender(trip) }
 * Injected so tests run without Braintree or Firebase.
 */
function createApp({ gateway, verifyIdToken, saveTrip, notifyLender }) {
  const app = express();
  app.disable('x-powered-by');
  app.use(express.json({ limit: '2kb' }));

  // Every route needs a signed-in Firebase user.
  app.use(async (req, res, next) => {
    const m = /^Bearer (.+)$/.exec(req.get('Authorization') || '');
    if (!m) return res.status(401).json({ error: 'sign in required' });
    try {
      req.user = await verifyIdToken(m[1]);
      next();
    } catch {
      res.status(401).json({ error: 'invalid token' });
    }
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
    const { nonce, hours, lender } = req.body || {};
    if (typeof nonce !== 'string' || !nonce || nonce.length > 200) return res.status(400).json({ error: 'bad nonce' });
    if (!validHours(hours)) return res.status(400).json({ error: 'hours must be a whole number 1-12' });
    if (typeof lender !== 'string' || !lender || lender.length > 128) return res.status(400).json({ error: 'bad lender' });
    if (lender === req.user.uid) return res.status(400).json({ error: 'cannot rent your own bike' });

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
      return res.status(502).json({ error: 'payment provider unavailable' });
    }
    if (!result.success) return res.status(402).json({ error: 'payment declined' });

    try {
      const trip = { renterUid: req.user.uid, lenderUid: lender, hours, amount: cents / 100, transactionId: result.transaction.id };
      const tripId = await saveTrip(trip);
      res.json({ ok: true, tripId, amount: formatAmount(cents) });
      // After the response: a failed notification must never fail a paid checkout.
      Promise.resolve().then(() => notifyLender(trip)).catch((e) => console.error('notify', e.message));
    } catch (e) {
      // Charged but not recorded: surface the transaction id so it can be reconciled.
      console.error('saveTrip failed after charge', result.transaction.id, e.message);
      res.status(500).json({ error: 'charged but trip not saved', transactionId: result.transaction.id });
    }
  });

  return app;
}

module.exports = { createApp };
