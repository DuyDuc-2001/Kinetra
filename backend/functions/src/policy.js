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
    expiresAt: null, acknowledge: data.purchaseState === 0 && data.acknowledgementState === 0,
  };
  const item = (data.lineItems ?? []).find(item => item.productId === productId);
  if (!item) throw new Error('WRONG_PRODUCT');
  const expiresAt = Date.parse(item.expiryTime);
  if (!Number.isFinite(expiresAt)) throw new Error('INVALID_EXPIRY');
  const active = ['SUBSCRIPTION_STATE_ACTIVE', 'SUBSCRIPTION_STATE_IN_GRACE_PERIOD', 'SUBSCRIPTION_STATE_CANCELED']
    .includes(data.subscriptionState) && expiresAt > now;
  return { productId, family: product.family, active, expiresAt,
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
