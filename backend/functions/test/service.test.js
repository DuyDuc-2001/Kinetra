import { test, after } from 'node:test';
import { initializeApp } from 'firebase-admin/app';
import { getFirestore } from 'firebase-admin/firestore';
import assert from 'node:assert/strict';
import { createCommerceService } from '../src/service.js';
import { hash, TRIAL_MS } from '../src/policy.js';
import { randomUUID } from 'node:crypto';
import { MemoryStore } from './memory-store.js';
const testRun = randomUUID().slice(0,8);
const emulatorStores = [];
after(async () => { await Promise.all(emulatorStores.map(db => db.terminate())); });
const START = Date.parse('2026-12-29T00:00:00Z');
function fixture() {
  let clock = START, failAck = false, failCancel = false;
  const db = process.env.FIRESTORE_EMULATOR_HOST
    ? getFirestore(initializeApp({ projectId: `demo-kinetra-${testRun}-${emulatorStores.length}` }, `test-${emulatorStores.length}`)) : new MemoryStore();
  if (process.env.FIRESTORE_EMULATOR_HOST) emulatorStores.push(db);
  const receipts = new Map(), users = new Map(), calls = { ack: 0, cancel: 0, deletes: [] };
  const auth = { getUser: async uid => { if (!users.has(uid)) users.set(uid, { providerData: [{ providerId: 'google.com', uid: `google-${uid}` }] }); return users.get(uid); }, deleteUser: async uid => { calls.deletes.push(uid); users.delete(uid); } };
  const play = { purchases: { subscriptionsv2: { get: async ({ token }) => {
    if (!receipts.has(token)) throw Object.assign(new Error(), { code: 404 }); return { data: structuredClone(receipts.get(token)) };
  } }, subscriptions: {
    acknowledge: async ({ token }) => { calls.ack++; if (failAck) throw new Error('temporary'); receipts.get(token).acknowledgementState = 'ACKNOWLEDGEMENT_STATE_ACKNOWLEDGED'; },
    cancel: async () => { calls.cancel++; if (failCancel) throw new Error('temporary'); },
  }, products: { get: async ({ token }) => ({ data: structuredClone(receipts.get(token)) }), acknowledge: async () => { calls.ack++; } } } };
  const api = createCommerceService({ db, play, auth, packageName: 'test.kinetra', now: () => clock });
  const request = (uid, data = {}) => ({ auth: { uid, token: { auth_time: clock / 1000, firebase: { sign_in_provider: 'google.com' } } }, app: { appId: 'test-app' }, data });
  const purchase = (uid, token = 'receipt', id = 'kinetra_family_yearly') => {
    receipts.set(token, { subscriptionState: 'SUBSCRIPTION_STATE_ACTIVE', acknowledgementState: 'ACKNOWLEDGEMENT_STATE_PENDING', externalAccountIdentifiers: { obfuscatedExternalAccountId: hash(uid) }, lineItems: [{ productId: id, autoRenewingPlan: { autoRenewEnabled: true }, expiryTime: new Date(clock + 30 * 86400000).toISOString() }] });
    return api.verifyPlayPurchase(request(uid, { productId: id, purchaseToken: token }));
  };
  return { db, api, request, purchase, receipts, users, calls, setClock: value => { clock = value; }, failAck: value => { failAck = value; }, failCancel: value => { failCancel = value; } };
}
test('authorization rejects missing identity, unsupported provider and missing App Check', async () => {
  const f = fixture(); await assert.rejects(f.api.getAccess({}), { code: 'unauthenticated' });
  const bad = f.request('u'); bad.auth.token.firebase.sign_in_provider = 'phone';
  await assert.rejects(f.api.getAccess(bad), { code: 'unauthenticated' });
  delete bad.app; bad.auth.token.firebase.sign_in_provider = 'google.com';
  await assert.rejects(f.api.getAccess(bad), { code: 'failed-precondition' });
});
test('trial starts at first workout and expires exactly at 72 hours', async () => {
  const f = fixture(); assert.equal((await f.api.getAccess(f.request('u'))).trialStartedAt, null);
  assert.equal((await f.api.startTrial(f.request('u', { firstWorkoutUtcMs: START }))).trialExpiresAt, START + TRIAL_MS);
  f.setClock(START + TRIAL_MS); assert.equal((await f.api.getAccess(f.request('u'))).active, false);
  assert.equal((await f.api.startTrial(f.request('u', { firstWorkoutUtcMs: START + TRIAL_MS }))).active, false);
});
test('future timestamps clamp and recreated Firebase UID cannot reset the same provider trial', async () => {
  const f = fixture(); assert.equal((await f.api.startTrial(f.request('u', { firstWorkoutUtcMs: START + TRIAL_MS }))).trialStartedAt, START);
  f.users.set('new', { providerData: [{ providerId: 'google.com', uid: 'google-u' }] }); f.setClock(START + TRIAL_MS + 1);
  assert.equal((await f.api.startTrial(f.request('new', { firstWorkoutUtcMs: START + TRIAL_MS + 1 }))).active, false);
});
test('linked provider reconciles earliest eligibility', async () => {
  const f = fixture(); await f.api.startTrial(f.request('old', { firstWorkoutUtcMs: START - TRIAL_MS }));
  f.users.set('u', { providerData: [{ providerId: 'facebook.com', uid: 'fb-u' }, { providerId: 'google.com', uid: 'google-old' }] });
  const result = await f.api.syncAccount(f.request('u')); assert.equal(result.trialStartedAt, START - TRIAL_MS); assert.equal(result.active, false);
});
test('duplicate verification is idempotent and a purchase cannot be stolen', async () => {
  const f = fixture(); await f.purchase('owner'); const req = f.request('owner', { productId: 'kinetra_family_yearly', purchaseToken: 'receipt' });
  await Promise.all([f.api.verifyPlayPurchase(req), f.api.verifyPlayPurchase(req)]);
  assert.equal((await f.db.collection('purchases').get()).size, 1);
  await assert.rejects(f.api.verifyPlayPurchase(f.request('other', req.data)), { code: 'permission-denied' });
});
test('acknowledgement failure retries the same durable purchase', async () => {
  const f = fixture(); f.failAck(true); await assert.rejects(f.purchase('u')); f.failAck(false);
  assert.equal((await f.api.getAccess(f.request('u'))).paidActive, true); assert.equal((await f.db.collection('purchases').get()).size, 1);
});
test('subscription replacement invalidates predecessor', async () => {
  const f = fixture(); await f.purchase('u', 'old', 'kinetra_monthly');
  f.receipts.set('new', { ...structuredClone(f.receipts.get('old')), linkedPurchaseToken: 'old', lineItems: [{ productId: 'kinetra_yearly', expiryTime: new Date(START + 86400000).toISOString() }] });
  await f.api.verifyPlayPurchase(f.request('u', { productId: 'kinetra_yearly', purchaseToken: 'new' }));
  assert.equal((await f.db.collection('purchases').doc(hash('old')).get()).data().replacedBy, hash('new'));
});
test('only one concurrent join obtains the last Family seat', async () => {
  const f = fixture(); await f.purchase('owner');
  for (const uid of ['one', 'two']) { const { code } = await f.api.createFamilyInvite(f.request('owner')); await f.api.acceptFamilyInvite(f.request(uid, { code })); }
  const { code } = await f.api.createFamilyInvite(f.request('owner'));
  const results = await Promise.allSettled(['three', 'four'].map(uid => f.api.acceptFamilyInvite(f.request(uid, { code }))));
  assert.equal(results.filter(r => r.status === 'fulfilled').length, 1); assert.equal((await f.api.familyStatus(f.request('owner'))).members.length, 4);
});
test('replaced, used and expired invitations are rejected', async () => {
  const f = fixture(); await f.purchase('owner'); const old = await f.api.createFamilyInvite(f.request('owner')); const next = await f.api.createFamilyInvite(f.request('owner'));
  await assert.rejects(f.api.acceptFamilyInvite(f.request('u', old)), { code: 'not-found' }); await f.api.acceptFamilyInvite(f.request('u', next));
  await assert.rejects(f.api.acceptFamilyInvite(f.request('v', next)), { code: 'not-found' });
  const third = await f.api.createFamilyInvite(f.request('owner')); await assert.rejects(f.api.acceptFamilyInvite(f.request('u', third)), { code: 'failed-precondition' });
  f.setClock(START + 8 * 86400000); await assert.rejects(f.api.acceptFamilyInvite(f.request('v', third)), { code: 'not-found' });
});
test('members cannot remove others; leaving removes inherited access', async () => {
  const f = fixture(); await f.purchase('owner'); const { code } = await f.api.createFamilyInvite(f.request('owner')); await f.api.acceptFamilyInvite(f.request('member', { code }));
  await assert.rejects(f.api.removeFamilyMember(f.request('member', { memberUid: 'owner' })), { code: 'permission-denied' });
  assert.equal((await f.api.removeFamilyMember(f.request('member', { memberUid: 'member' }))).paidActive, false);
});
test('dissolution removes pointers without canceling subscription', async () => {
  const f = fixture(); await f.purchase('owner'); const { code } = await f.api.createFamilyInvite(f.request('owner')); await f.api.acceptFamilyInvite(f.request('member', { code }));
  await f.api.dissolveFamily(f.request('owner', { confirm: true }));
  assert.equal((await f.db.collection('accounts').doc('member').get()).data().familyId, null); assert.equal(f.calls.cancel, 0);
});
test('deletion requires recent authentication and explicit confirmation', async () => {
  const f = fixture(), req = f.request('u', { confirm: true }); req.auth.token.auth_time -= 301;
  await assert.rejects(f.api.deleteAccount(req), { code: 'failed-precondition' }); await assert.rejects(f.api.deleteAccount(f.request('u')), { code: 'invalid-argument' });
});
test('deletion cancels renewal, dissolves group and tombstones receipt without token/UID', async () => {
  const f = fixture(); await f.purchase('owner'); await f.api.startTrial(f.request('owner', { firstWorkoutUtcMs: START }));
  const { code } = await f.api.createFamilyInvite(f.request('owner')); await f.api.acceptFamilyInvite(f.request('member', { code }));
  await f.api.deleteAccount(f.request('owner', { confirm: true }));
  assert.equal(f.calls.cancel, 1); assert.deepEqual(f.calls.deletes, ['owner']); assert.equal((await f.db.collection('accounts').doc('owner').get()).exists, false);
  assert.equal((await f.db.collection('accounts').doc('member').get()).data().familyId, null);
  const record = (await f.db.collection('purchases').doc(hash('receipt')).get()).data(); assert.equal(record.uid, null); assert.equal(record.token, undefined); assert.equal(record.deleted, true);
});
test('partial deletion blocks access and completes through retry job', async () => {
  const f = fixture(); await f.purchase('owner'); f.failCancel(true); await assert.rejects(f.api.deleteAccount(f.request('owner', { confirm: true })));
  await assert.rejects(f.api.getAccess(f.request('owner')), { code: 'failed-precondition' }); f.failCancel(false); await f.api.completeDeletions();
  assert.equal((await f.db.collection('accounts').doc('owner').get()).exists, false);
});
test('rate limit resets in the next minute', async () => {
  const f = fixture(); for (let i = 0; i < 60; i++) await f.api.getAccess(f.request('u'));
  await assert.rejects(f.api.getAccess(f.request('u')), { code: 'resource-exhausted' }); f.setClock(START + 60_000);
  assert.equal((await f.api.getAccess(f.request('u'))).active, false);
});

test('Firestore rules reject direct client reads and writes', { skip: !process.env.FIRESTORE_EMULATOR_HOST }, async () => {
  const url = `http://${process.env.FIRESTORE_EMULATOR_HOST}/v1/projects/demo-kinetra-rules/databases/(default)/documents/purchases/denied`;
  assert.equal((await fetch(url)).status, 403);
  assert.equal((await fetch(url, { method: 'PATCH', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ fields: { uid: { stringValue: 'attacker' } } }) })).status, 403);
});
test('deleted account fence prevents stale calls from recreating records', async () => {
  const f = fixture(); await f.api.startTrial(f.request('u', { firstWorkoutUtcMs: START }));
  await f.api.deleteAccount(f.request('u', { confirm: true }));
  // The mock can fabricate a user again; the deletion fence must still reject this old UID.
  await assert.rejects(f.api.getAccess(f.request('u')), { code: 'unauthenticated' });
  assert.equal((await f.db.collection('accounts').doc('u').get()).exists, false);
});
test('deletion retention cleanup removes pseudonymous tombstones after 90 days', async () => {
  const f = fixture(); await f.purchase('u'); await f.api.startTrial(f.request('u', { firstWorkoutUtcMs: START }));
  await f.api.deleteAccount(f.request('u', { confirm: true })); f.setClock(START + 91 * 86400000);
  await f.api.completeDeletions();
  assert.equal((await f.db.collection('purchases').get()).size, 0);
  assert.equal((await f.db.collection('trialIdentities').get()).size, 0);
  assert.equal((await f.db.collection('deletedAccounts').get()).size, 0);
});
test('a previously owned purchase disappearing from Play revokes its grant and status', async () => {
  const f = fixture(); await f.purchase('u'); f.receipts.delete('receipt');
  const result = await f.api.getAccess(f.request('u'));
  assert.equal(result.paidActive, false);
  assert.equal(result.ownedProducts[0].state, 'SUBSCRIPTION_STATE_EXPIRED');
});
