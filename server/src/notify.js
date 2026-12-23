// Push notification to a lender whose bike was just booked. No renter details are included.
function bookingMessage(token, hours) {
  return {
    token,
    notification: { title: 'Your bike was booked', body: `A rider paid for ${hours} ${hours === 1 ? 'hour' : 'hours'}.` },
  };
}

module.exports = { bookingMessage };
