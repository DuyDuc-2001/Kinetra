import { createHash } from 'node:crypto';
export const hash = value => createHash('sha256').update(value).digest('hex');
export const CATALOG = Object.freeze({
  kinetra_monthly: { type: 'subs', family: false },
  kinetra_yearly: { type: 'subs', family: false },
  kinetra_family_yearly: { type: 'subs', family: true },
  kinetra_lifetime: { type: 'inapp', family: false },
  kinetra_family_lifetime: { type: 'inapp', family: true },
});
export const FAMILY_SIZE = 4;
export const LEASE_MS = 24 * 60 * 60 * 1000;

export function verifiedPurchase(data, productId, uid, now) {
  const product = CATALOG[productId];
  if (!product) throw new Error('UNKNOWN_PRODUCT');
  const account = product.type === 'subs'
    ? data.externalAccountIdentifiers?.obfuscatedExternalAccountId : data.obfuscatedExternalAccountId;
  if (account !== hash(uid)) throw new Error('WRONG_ACCOUNT');
  if (product.type === 'inapp') return {
    productId, family: product.family, active: data.purchaseState === 0 && data.consumptionState === 0,
    expiresAt: null, state: data.purchaseState === 0 ? 'PURCHASED' : data.purchaseState === 2 ? 'PENDING' : 'REVOKED', autoRenewing: false, deferredProductId: null, acknowledge: data.purchaseState === 0 && data.acknowledgementState === 0,
  };
  const requested = (data.lineItems ?? []).find(item => item.productId === productId);
  if (requested?.expiryTime !== undefined && !Number.isFinite(Date.parse(requested.expiryTime))) throw new Error('INVALID_EXPIRY');
  const candidates = (data.lineItems ?? []).filter(item => CATALOG[item.productId]?.type === 'subs' && Number.isFinite(Date.parse(item.expiryTime)));
  const item = candidates.filter(item => Date.parse(item.expiryTime) > now).sort((a,b) => Date.parse(b.expiryTime)-Date.parse(a.expiryTime))[0]
    ?? candidates.find(item => item.productId === productId);
  if (!item) throw new Error('WRONG_PRODUCT');
  // A deferred replacement keeps the old item until renewal; the future item has no expiry yet.
  productId = item.productId;
  const expiresAt = Date.parse(item.expiryTime);
  if (!Number.isFinite(expiresAt)) throw new Error('INVALID_EXPIRY');
  const active = ['SUBSCRIPTION_STATE_ACTIVE', 'SUBSCRIPTION_STATE_IN_GRACE_PERIOD', 'SUBSCRIPTION_STATE_CANCELED']
    .includes(data.subscriptionState) && expiresAt > now;
  return { productId, family: CATALOG[productId].family, active, expiresAt,
    state: data.subscriptionState, autoRenewing: item.autoRenewingPlan?.autoRenewEnabled === true,
    deferredProductId: item.deferredItemReplacement?.productId ?? null,
    acknowledge: active && data.acknowledgementState === 'ACKNOWLEDGEMENT_STATE_PENDING' };
}

export function entitlement(purchases, now, familyOnly = false) {
  const eligible = purchases.filter(p => !p.replacedBy && p.active && (!familyOnly || p.family) &&
    (p.expiresAt === null || p.expiresAt > now));
  const lifetime = eligible.find(p => p.expiresAt === null);
  const best = lifetime ?? eligible.sort((a, b) => b.expiresAt - a.expiresAt)[0];
  return { active: !!best, family: !!best?.family, productId: best?.productId ?? null,
    expiresAt: best?.expiresAt ?? null,
    leaseUntil: best ? Math.min(now + LEASE_MS, best.expiresAt ?? Infinity) : 0 };
}

export function joinMembers(members, uid) {
  if (members.includes(uid)) return members;
  if (members.length >= FAMILY_SIZE) throw new Error('FAMILY_FULL');
  return [...members, uid];
}

export const TRIAL_MS = 72 * 60 * 60 * 1000;
export function trialAccess(startedAt, now) {
  const expiresAt = Number.isSafeInteger(startedAt) ? startedAt + TRIAL_MS : null;
  return { trialStartedAt: startedAt ?? null, trialExpiresAt: expiresAt,
    active: expiresAt !== null && now < expiresAt, leaseUntil: expiresAt !== null && now < expiresAt ? Math.min(now + LEASE_MS, expiresAt) : 0 };
}
