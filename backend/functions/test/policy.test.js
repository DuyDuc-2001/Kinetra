import { test } from 'node:test';
import assert from 'node:assert/strict';
import { CATALOG, hash, verifiedPurchase, entitlement, joinMembers, LEASE_MS } from '../src/policy.js';
const now = Date.parse('2026-12-29T00:00:00Z');
const uid = 'owner';
const subscription = (state, expiry = now + 86400000, productId = 'kinetra_yearly') => ({
  subscriptionState: state, acknowledgementState: 'ACKNOWLEDGEMENT_STATE_PENDING',
  externalAccountIdentifiers: { obfuscatedExternalAccountId: hash(uid) },
  lineItems: [{ productId, expiryTime: new Date(expiry).toISOString() }],
});
for (const state of ['ACTIVE', 'IN_GRACE_PERIOD', 'CANCELED']) test(`subscription ${state} keeps access until expiry`, () => {
  const result = verifiedPurchase(subscription(`SUBSCRIPTION_STATE_${state}`), 'kinetra_yearly', uid, now);
  assert.equal(result.active, true);
  assert.equal(result.acknowledge, true);
});
for (const state of ['PENDING', 'ON_HOLD', 'PAUSED', 'EXPIRED', 'PENDING_PURCHASE_CANCELED']) test(`${state} never unlocks`, () => {
  assert.equal(verifiedPurchase(subscription(`SUBSCRIPTION_STATE_${state}`), 'kinetra_yearly', uid, now).active, false);
});
test('expiry boundary is exclusive', () => {
  assert.equal(verifiedPurchase(subscription('SUBSCRIPTION_STATE_ACTIVE', now), 'kinetra_yearly', uid, now).active, false);
});
test('account mapping is mandatory, including restore', () => {
  const data = subscription('SUBSCRIPTION_STATE_ACTIVE');
  assert.throws(() => verifiedPurchase(data, 'kinetra_yearly', 'other', now), /WRONG_ACCOUNT/);
  delete data.externalAccountIdentifiers;
  assert.throws(() => verifiedPurchase(data, 'kinetra_yearly', uid, now), /WRONG_ACCOUNT/);
});
test('unknown product and wrong line item are rejected', () => {
  assert.throws(() => verifiedPurchase({}, 'invented', uid, now), /UNKNOWN_PRODUCT/);
  assert.equal(verifiedPurchase(subscription('SUBSCRIPTION_STATE_ACTIVE'), 'kinetra_family_yearly', uid, now).family, false);
  const unknown = subscription('SUBSCRIPTION_STATE_ACTIVE'); unknown.lineItems[0].productId = 'unknown';
  assert.throws(() => verifiedPurchase(unknown, 'kinetra_family_yearly', uid, now), /WRONG_PRODUCT/);
});
test('malformed subscription expiry is rejected', () => {
  const data = subscription('SUBSCRIPTION_STATE_ACTIVE'); data.lineItems[0].expiryTime = 'invalid';
  assert.throws(() => verifiedPurchase(data, 'kinetra_yearly', uid, now), /INVALID_EXPIRY/);
});
for (const productId of ['kinetra_lifetime', 'kinetra_family_lifetime']) test(`${productId} is non-consumable`, () => {
  const data = { purchaseState: 0, consumptionState: 0, acknowledgementState: 0, obfuscatedExternalAccountId: hash(uid) };
  assert.equal(verifiedPurchase(data, productId, uid, now).active, true);
  assert.equal(verifiedPurchase({ ...data, purchaseState: 1 }, productId, uid, now).active, false);
  assert.equal(verifiedPurchase({ ...data, purchaseState: 2 }, productId, uid, now).active, false);
  assert.equal(verifiedPurchase({ ...data, consumptionState: 1 }, productId, uid, now).active, false);
});
test('five products match the plan, Family size includes owner', () => {
  assert.equal(Object.keys(CATALOG).length, 5);
  assert.equal(CATALOG.kinetra_family_yearly.family, true);
  assert.equal(CATALOG.kinetra_yearly.family, false);
  assert.deepEqual(joinMembers(['owner', 'one', 'two'], 'three'), ['owner', 'one', 'two', 'three']);
  assert.throws(() => joinMembers(['owner', 'one', 'two', 'three'], 'four'), /FAMILY_FULL/);
  assert.deepEqual(joinMembers(['owner'], 'owner'), ['owner']);
});
test('offline lifetime access is bounded, expired and replaced purchases do not grant', () => {
  const lifetime = { productId: 'kinetra_lifetime', family: false, active: true, expiresAt: null };
  assert.equal(entitlement([lifetime], now).leaseUntil, now + LEASE_MS);
  assert.equal(entitlement([{ ...lifetime, replacedBy: 'new' }], now).active, false);
  assert.equal(entitlement([{ ...lifetime, expiresAt: now }], now).active, false);
  assert.equal(entitlement([lifetime], now, true).active, false);
  assert.equal(entitlement([{ ...lifetime, family: true }], now, true).active, true);
});
test('lease never exceeds store expiry; lifetime wins over expiring personal plan', () => {
  const short = { productId: 'kinetra_yearly', family: false, active: true, expiresAt: now + 60000 };
  assert.equal(entitlement([short], now).leaseUntil, now + 60000);
  assert.equal(entitlement([short, { ...short, expiresAt: null }], now).expiresAt, null);
  assert.equal(entitlement([], now).leaseUntil, 0);
});
test('deferred plan changes keep old entitlement, then follow the renewed product', () => {
  const data = subscription('SUBSCRIPTION_STATE_ACTIVE');
  data.lineItems[0].deferredItemReplacement = { productId: 'kinetra_family_yearly' };
  data.lineItems.push({ productId: 'kinetra_family_yearly' });
  const before = verifiedPurchase(data, 'kinetra_yearly', uid, now);
  assert.equal(before.family, false); assert.equal(before.deferredProductId, 'kinetra_family_yearly');
  data.lineItems = [{ productId: 'kinetra_family_yearly', expiryTime: new Date(now + 86400000).toISOString() }];
  const after = verifiedPurchase(data, 'kinetra_yearly', uid, now);
  assert.equal(after.family, true); assert.equal(after.productId, 'kinetra_family_yearly');
});
