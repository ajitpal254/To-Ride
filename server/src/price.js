// Must match UserTime.price() in the Android app: $5/h + $0.13/h fee + $3 booking, in cents.
const MIN_HOURS = 1;
const MAX_HOURS = 12;

function validHours(h) {
  return Number.isInteger(h) && h >= MIN_HOURS && h <= MAX_HOURS;
}

function priceCents(hours) {
  return hours * 513 + 300;
}

function formatAmount(cents) {
  return (cents / 100).toFixed(2);
}

module.exports = { validHours, priceCents, formatAmount };
