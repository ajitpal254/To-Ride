const { test, before, after } = require('node:test');
const { initializeTestEnvironment, assertFails, assertSucceeds } = require('@firebase/rules-unit-testing');
const { ref, set, get, remove, query, orderByChild, equalTo, serverTimestamp } = require('firebase/database');
const { ref: sref, uploadBytes, getBytes } = require('firebase/storage');
const fs = require('node:fs');

let env;
before(async () => {
  env = await initializeTestEnvironment({
    projectId: 'demo-toride',
    database: { rules: fs.readFileSync(__dirname + '/../database.rules.json', 'utf8'), host: '127.0.0.1', port: 9000 },
    storage: { rules: fs.readFileSync(__dirname + '/../storage.rules', 'utf8'), host: '127.0.0.1', port: 9199 },
  });
});
after(() => env.cleanup());

const db = (uid) => (uid ? env.authenticatedContext(uid) : env.unauthenticatedContext()).database();
const st = (uid) => (uid ? env.authenticatedContext(uid) : env.unauthenticatedContext()).storage();
const profile = { name: 'A', email: 'a@x.com', phoneNo: '5551234' };
const png = new Uint8Array([1, 2, 3]);

test('Users: owner can write and read own profile', async () => {
  await assertSucceeds(set(ref(db('a'), 'Users/a'), profile));
  await assertSucceeds(get(ref(db('a'), 'Users/a')));
});
test('Users: other user cannot read or write', async () => {
  await assertFails(get(ref(db('b'), 'Users/a')));
  await assertFails(set(ref(db('b'), 'Users/a'), profile));
});
test('Users: anonymous cannot read or write', async () => {
  await assertFails(get(ref(db(), 'Users/a')));
  await assertFails(set(ref(db(), 'Users/a'), profile));
});
test('Users: password field rejected', async () => {
  await assertFails(set(ref(db('a'), 'Users/a'), { ...profile, password: 'secret' }));
});
test('Users: missing name or email rejected', async () => {
  await assertFails(set(ref(db('a'), 'Users/a'), { email: 'a@x.com' }));
  await assertFails(set(ref(db('a'), 'Users/a'), { name: 'A' }));
});
test('Users: oversize name and phone rejected', async () => {
  await assertFails(set(ref(db('a'), 'Users/a'), { ...profile, name: 'x'.repeat(81) }));
  await assertFails(set(ref(db('a'), 'Users/a'), { ...profile, phoneNo: '1'.repeat(21) }));
});
test('Users: list of all users denied', async () => {
  await assertFails(get(ref(db('a'), 'Users')));
});
test('Listings: signed-in user can read, anonymous cannot', async () => {
  await assertSucceeds(set(ref(db('a'), 'Listings/a'), { latitude: 43.67, longitude: -79.39 }));
  await assertSucceeds(get(ref(db('b'), 'Listings')));
  await assertFails(get(ref(db(), 'Listings')));
});
test('Listings: only owner writes', async () => {
  await assertFails(set(ref(db('b'), 'Listings/a'), { latitude: 1, longitude: 1 }));
});
test('Listings: out-of-range and non-numeric rejected', async () => {
  await assertFails(set(ref(db('a'), 'Listings/a'), { latitude: 91, longitude: 0 }));
  await assertFails(set(ref(db('a'), 'Listings/a'), { latitude: 0, longitude: -181 }));
  await assertFails(set(ref(db('a'), 'Listings/a'), { latitude: '43', longitude: 0 }));
});
test('Listings: extra fields (name/phone) rejected', async () => {
  await assertFails(set(ref(db('a'), 'Listings/a'), { latitude: 1, longitude: 1, name: 'A' }));
});
test('root: unknown path denied', async () => {
  await assertFails(set(ref(db('a'), 'Other/x'), 1));
  await assertFails(get(ref(db('a'), '/')));
});

test('Storage: owner uploads image under Users/ and users/', async () => {
  await assertSucceeds(uploadBytes(sref(st('a'), 'Users/a/p.png'), png, { contentType: 'image/png' }));
  await assertSucceeds(uploadBytes(sref(st('a'), 'users/a/p.png'), png, { contentType: 'image/png' }));
});
test('Storage: owner reads own photos, anonymous cannot', async () => {
  await assertSucceeds(uploadBytes(sref(st('a'), 'users/a/profile.jpg'), png, { contentType: 'image/jpeg' }));
  await assertSucceeds(getBytes(sref(st('a'), 'users/a/profile.jpg')));
  await assertFails(getBytes(sref(st(), 'users/a/profile.jpg')));
});
test('Storage: profile photo is private to its owner', async () => {
  await assertFails(getBytes(sref(st('b'), 'users/a/profile.jpg')));
});
test('Storage: bike photo is readable by any signed-in user, not anonymous', async () => {
  await assertSucceeds(uploadBytes(sref(st('a'), 'users/a/BikeLending.jpg'), png, { contentType: 'image/jpeg' }));
  await assertSucceeds(getBytes(sref(st('b'), 'users/a/BikeLending.jpg')));
  await assertFails(getBytes(sref(st(), 'users/a/BikeLending.jpg')));
});
test('Storage: other user cannot write', async () => {
  await assertFails(uploadBytes(sref(st('b'), 'Users/a/x.png'), png, { contentType: 'image/png' }));
});
test('Storage: non-image and oversize rejected', async () => {
  await assertFails(uploadBytes(sref(st('a'), 'Users/a/x.exe'), png, { contentType: 'application/octet-stream' }));
  await assertFails(uploadBytes(sref(st('a'), 'Users/a/big.png'), new Uint8Array(5 * 1024 * 1024 + 1), { contentType: 'image/png' }));
});
test('Storage: other root folder rejected', async () => {
  await assertFails(uploadBytes(sref(st('a'), 'Admin/a/x.png'), png, { contentType: 'image/png' }));
});

const trip = { renterUid: 'a', lenderUid: 'l', hours: 2, amount: 13.26, startedAt: 1700000000000, transactionId: 'tx1' };
const seedTrip = (id, data = trip) => env.withSecurityRulesDisabled((ctx) => set(ref(ctx.database(), 'Trips/' + id), data));
test('Trips: clients cannot create trips, even their own', async () => {
  await assertFails(set(ref(db('a'), 'Trips/c1'), trip));
  await assertFails(set(ref(db('b'), 'Trips/c1'), trip));
  await assertFails(set(ref(db(), 'Trips/c1'), trip));
});
test('Trips: renter reads own trip and lists own; others cannot', async () => {
  await seedTrip('t1');
  await assertSucceeds(get(ref(db('a'), 'Trips/t1')));
  await assertSucceeds(get(query(ref(db('a'), 'Trips'), orderByChild('renterUid'), equalTo('a'))));
  await assertFails(get(ref(db('b'), 'Trips/t1')));
  await assertFails(get(ref(db('a'), 'Trips')));
  await assertFails(get(query(ref(db('b'), 'Trips'), orderByChild('renterUid'), equalTo('a'))));
});
test('Trips: existing trip cannot be overwritten or deleted by anyone', async () => {
  await seedTrip('t1');
  await assertFails(set(ref(db('a'), 'Trips/t1'), { ...trip, amount: 1 }));
  await assertFails(remove(ref(db('a'), 'Trips/t1')));
  await assertFails(set(ref(db('a'), 'Trips/t1/amount'), 1));
});
test('Trips: renter rates once, 1-5 whole stars only', async () => {
  await seedTrip('t2');
  await assertFails(set(ref(db('a'), 'Trips/t2/rating'), 0));
  await assertFails(set(ref(db('a'), 'Trips/t2/rating'), 6));
  await assertFails(set(ref(db('a'), 'Trips/t2/rating'), 4.5));
  await assertSucceeds(set(ref(db('a'), 'Trips/t2/rating'), 4));
  await assertFails(set(ref(db('a'), 'Trips/t2/rating'), 5));
});
test('Trips: nobody else can rate, and a missing trip cannot be rated', async () => {
  await seedTrip('t3');
  await assertFails(set(ref(db('b'), 'Trips/t3/rating'), 5));
  await assertFails(set(ref(db('l'), 'Trips/t3/rating'), 5));
  await assertFails(set(ref(db('a'), 'Trips/nope/rating'), 5));
});

test('Trips: only the renter ends a ride, once, at the server time', async () => {
  await seedTrip('e1');
  await assertFails(set(ref(db('b'), 'Trips/e1/endedAt'), serverTimestamp()));
  await assertFails(set(ref(db('l'), 'Trips/e1/endedAt'), serverTimestamp()));
  await assertFails(set(ref(db('a'), 'Trips/e1/endedAt'), 1700000000000));
  await assertFails(set(ref(db('a'), 'Trips/nope/endedAt'), serverTimestamp()));
  await assertSucceeds(set(ref(db('a'), 'Trips/e1/endedAt'), serverTimestamp()));
  await assertFails(set(ref(db('a'), 'Trips/e1/endedAt'), serverTimestamp()));
  await assertFails(remove(ref(db('a'), 'Trips/e1/endedAt')));
});

const report = { renterUid: 'a', tripId: 'r-trip', text: 'The brake was loose.', createdAt: 1700000000000 };
test('Reports: renter reports a problem on their own trip', async () => {
  await seedTrip('r-trip');
  await assertSucceeds(set(ref(db('a'), 'Reports/r1'), report));
});
test('Reports: cannot report someone else\'s trip or file as someone else', async () => {
  await seedTrip('r-trip');
  await assertFails(set(ref(db('b'), 'Reports/r2'), { ...report, renterUid: 'b' }));
  await assertFails(set(ref(db('b'), 'Reports/r2'), report));
  await assertFails(set(ref(db('a'), 'Reports/r2'), { ...report, tripId: 'missing' }));
  await assertFails(set(ref(db(), 'Reports/r2'), report));
});
test('Reports: text length, extra fields, overwrite and reading are refused', async () => {
  await seedTrip('r-trip');
  await assertFails(set(ref(db('a'), 'Reports/r3'), { ...report, text: 'hi' }));
  await assertFails(set(ref(db('a'), 'Reports/r3'), { ...report, text: 'x'.repeat(501) }));
  await assertFails(set(ref(db('a'), 'Reports/r3'), { ...report, extra: 1 }));
  await assertSucceeds(set(ref(db('a'), 'Reports/r4'), report));
  await assertFails(set(ref(db('a'), 'Reports/r4'), { ...report, text: 'Changed my story' }));
  await assertFails(get(ref(db('a'), 'Reports/r4')));
});
test('Tokens: owner writes a string; nobody else writes and nobody reads', async () => {
  await assertSucceeds(set(ref(db('a'), 'Tokens/a'), 'device-token'));
  await assertFails(get(ref(db('a'), 'Tokens/a')));
  await assertFails(set(ref(db('b'), 'Tokens/a'), 'x'));
  await assertFails(set(ref(db(), 'Tokens/a'), 'x'));
  await assertFails(set(ref(db('a'), 'Tokens/a'), 'x'.repeat(4097)));
  await assertFails(set(ref(db('a'), 'Tokens/a'), 5));
});
