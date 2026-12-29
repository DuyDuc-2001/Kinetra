import { initializeApp } from 'firebase-admin/app';
import { getFirestore } from 'firebase-admin/firestore';
import { onCall, HttpsError } from 'firebase-functions/v2/https';
import { onMessagePublished } from 'firebase-functions/v2/pubsub';
import { onSchedule } from 'firebase-functions/v2/scheduler';
import { google } from 'googleapis';
import { randomUUID } from 'node:crypto';
import { CATALOG, hash, entitlement, verifiedPurchase, joinMembers } from './policy.js';

initializeApp();
const db = getFirestore();
const play = google.androidpublisher({ version: 'v3', auth: new google.auth.GoogleAuth({ scopes: ['https://www.googleapis.com/auth/androidpublisher'] }) });
// Must explicitly match the Play Console package; fail closed if not configured.
const packageName = process.env.PLAY_PACKAGE_NAME;
const options = { region: 'asia-southeast1', enforceAppCheck: true, maxInstances: 10 };
const uidOf = request => {
  if (!request.auth || !['google.com', 'facebook.com'].includes(request.auth.token.firebase?.sign_in_provider))
    throw new HttpsError('unauthenticated', 'Sign in with Google or Facebook.');
  return request.auth.uid;
};
const text = (value, max = 4096) => {
  if (typeof value !== 'string' || !value || value.length > max) throw new HttpsError('invalid-argument', 'Invalid request.');
  return value;
};
const purchasesRef = uid => db.collection('purchases').where('uid', '==', uid);

async function verify(uid, productId, token) {
  if (!packageName) throw new HttpsError('failed-precondition', 'Store configuration is missing.');
  const product = CATALOG[productId];
  if (!product) throw new HttpsError('invalid-argument', 'Unknown product.');
  const observedAt = Date.now();
  let data;
  try {
    data = product.type === 'subs'
      ? (await play.purchases.subscriptionsv2.get({ packageName, token })).data
      : (await play.purchases.products.get({ packageName, productId, token })).data;
  } catch (error) {
    // A previously verified purchase can later disappear after expiry/revocation.
    // Do not treat an arbitrary unverified token as an owned purchase.
    if ([404, 410].includes(Number(error.code ?? error.response?.status))) {
      const ref = db.collection('purchases').doc(hash(token));
      const record = (await ref.get()).data();
      if (record?.uid === uid && record.productId === productId) {
        await db.runTransaction(async tx => {
          const latest = (await tx.get(ref)).data();
          if (latest?.uid === uid && (latest.checkedAt ?? 0) <= observedAt)
            tx.update(ref, { active: false, acknowledge: false, checkedAt: observedAt });
        });
        return;
      }
    }
    throw new HttpsError('unavailable', 'Could not verify with Google Play. Retry later.');
  }
  let verified;
  try { verified = verifiedPurchase(data, productId, uid, observedAt); }
  catch { throw new HttpsError('permission-denied', 'Purchase does not belong to this account or product.'); }
  const ref = db.collection('purchases').doc(hash(token));
  const previous = data.linkedPurchaseToken && product.type === 'subs'
    ? db.collection('purchases').doc(hash(data.linkedPurchaseToken)) : null;
  await db.runTransaction(async tx => {
    const existing = await tx.get(ref);
    const predecessor = previous ? await tx.get(previous) : null;
    if (existing.exists && existing.data().uid !== uid || predecessor?.exists && predecessor.data().uid !== uid)
      throw new HttpsError('permission-denied', 'Purchase is already owned.');
    if ((existing.data()?.checkedAt ?? 0) > observedAt) return;
    tx.set(ref, { ...verified, uid, token, checkedAt: observedAt, replacedBy: existing.data()?.replacedBy ?? null });
    if (predecessor?.exists) tx.update(previous, { active: false, replacedBy: ref.id });
  });
  // Store verified ownership durably before acknowledgement. Never consume lifetime products.
  if (verified.acknowledge) {
    if (product.type === 'subs') await play.purchases.subscriptions.acknowledge({ packageName, subscriptionId: productId, token, requestBody: {} });
    else await play.purchases.products.acknowledge({ packageName, productId, token, requestBody: {} });
  }
}

async function refreshPurchases(uid) {
  const snapshot = await purchasesRef(uid).get();
  for (const doc of snapshot.docs) {
    const p = doc.data();
    if (!p.replacedBy) await verify(uid, p.productId, p.token);
  }
  return (await purchasesRef(uid).get()).docs.map(d => d.data());
}

async function access(uid) {
  const personal = entitlement(await refreshPurchases(uid), Date.now());
  const member = (await db.collection('accounts').doc(uid).get()).data();
  let inherited = { active: false };
  if (member?.familyId && member.familyId !== uid) {
    const group = (await db.collection('families').doc(member.familyId).get()).data();
    if (group?.memberUids.includes(uid)) inherited = entitlement(await refreshPurchases(member.familyId), Date.now(), true);
  }
  const ownGroup = entitlement((await purchasesRef(uid).get()).docs.map(d => d.data()), Date.now(), true);
  // Lifetime/personal access can coexist with membership; choose the longer valid lease.
  const result = inherited.active && (!personal.active || inherited.leaseUntil > personal.leaseUntil) ? inherited : personal;
  return { ...result, serverNow: Date.now(), familyOwner: ownGroup.active,
    familyId: member?.familyId ?? (ownGroup.active ? uid : null) };
}

export const getAccess = onCall(options, request => access(uidOf(request)));
export const verifyPlayPurchase = onCall(options, async request => {
  const uid = uidOf(request);
  await verify(uid, text(request.data?.productId, 100), text(request.data?.purchaseToken));
  return access(uid);
});

async function ensureOwner(uid) {
  if (!entitlement(await refreshPurchases(uid), Date.now(), true).active)
    throw new HttpsError('permission-denied', 'An active Family purchase is required.');
}

export const familyStatus = onCall(options, async request => {
  const uid = uidOf(request);
  const status = await access(uid);
  if (!status.familyId) return { owner: false, members: [], active: false };
  const group = (await db.collection('families').doc(status.familyId).get()).data();
  return { owner: status.familyOwner, active: status.active, members: group?.memberUids ?? [uid] };
});

export const createFamilyInvite = onCall(options, async request => {
  const uid = uidOf(request);
  await ensureOwner(uid);
  const code = randomUUID();
  const expiresAt = Date.now() + 7 * 86400000;
  await db.runTransaction(async tx => {
    const ref = db.collection('families').doc(uid);
    const account = db.collection('accounts').doc(uid);
    const group = await tx.get(ref);
    const member = await tx.get(account);
    if (member.data()?.familyId && member.data().familyId !== uid)
      throw new HttpsError('failed-precondition', 'Leave the current family first.');
    const members = group.data()?.memberUids ?? [uid];
    if (members.length >= 4) throw new HttpsError('resource-exhausted', 'Family is full.');
    // A fresh invitation replaces the previous unused code for this owner.
    tx.set(db.collection('invites').doc(hash(code)), { owner: uid, expiresAt, used: false });
    tx.set(ref, { memberUids: members, inviteHash: hash(code) }, { merge: true });
    tx.set(account, { familyId: uid }, { merge: true });
  });
  return { code, expiresAt };
});

export const acceptFamilyInvite = onCall(options, async request => {
  const uid = uidOf(request), code = text(request.data?.code, 64);
  const inviteRef = db.collection('invites').doc(hash(code));
  const invitation = (await inviteRef.get()).data();
  if (!invitation || invitation.used || invitation.expiresAt <= Date.now()) throw new HttpsError('not-found', 'Invitation expired.');
  await ensureOwner(invitation.owner);
  await db.runTransaction(async tx => {
    const invite = (await tx.get(inviteRef)).data();
    const groupRef = db.collection('families').doc(invitation.owner);
    const accountRef = db.collection('accounts').doc(uid);
    const group = (await tx.get(groupRef)).data();
    const account = (await tx.get(accountRef)).data();
    const ownedGroup = await tx.get(db.collection('families').doc(uid));
    if (!invite || invite.used || invite.expiresAt <= Date.now() || group?.inviteHash !== inviteRef.id)
      throw new HttpsError('not-found', 'Invitation expired.');
    if (uid === invite.owner || ownedGroup.exists || account?.familyId)
      throw new HttpsError('failed-precondition', 'Already belongs to a family.');
    let members;
    try { members = joinMembers(group.memberUids, uid); }
    catch { throw new HttpsError('resource-exhausted', 'Family is full.'); }
    tx.update(groupRef, { memberUids: members });
    tx.set(accountRef, { familyId: invite.owner }, { merge: true });
    tx.update(inviteRef, { used: true });
  });
  return access(uid);
});

export const removeFamilyMember = onCall(options, async request => {
  const uid = uidOf(request), target = text(request.data?.memberUid, 128);
  const accountRef = db.collection('accounts').doc(uid);
  const owner = (await accountRef.get()).data()?.familyId;
  if (!owner || target === owner || uid !== owner && target !== uid)
    throw new HttpsError('permission-denied', 'Only owners can remove others; owners cannot leave.');
  await db.runTransaction(async tx => {
    const groupRef = db.collection('families').doc(owner), targetRef = db.collection('accounts').doc(target);
    const group = (await tx.get(groupRef)).data(), member = (await tx.get(targetRef)).data();
    // Revalidate the caller membership inside the same transaction.
    const caller = (await tx.get(accountRef)).data();
    if (caller?.familyId !== owner || member?.familyId !== owner || !group?.memberUids.includes(target))
      throw new HttpsError('not-found', 'Membership changed.');
    tx.update(groupRef, { memberUids: group.memberUids.filter(id => id !== target) });
    tx.update(targetRef, { familyId: null });
  });
  return access(uid);
});

// The topic must allow publishing only from the Google Play notifications service account.
export const playNotifications = onMessagePublished({ topic: 'kinetra-play-rtdn', region: options.region, retry: true }, async event => {
  const data = event.data.message.json;
  if (data.packageName !== packageName) return;
  const notice = data.subscriptionNotification ?? data.oneTimeProductNotification ?? data.voidedPurchaseNotification;
  if (!notice?.purchaseToken) return; // Includes Play's test notifications.
  const record = (await db.collection('purchases').doc(hash(notice.purchaseToken)).get()).data();
  if (record) await verify(record.uid, record.productId, record.token);
});

// Reconcile even when users do not reopen the app; paginate rather than silently dropping records.
export const reconcilePurchases = onSchedule({ schedule: 'every 6 hours', region: options.region, timeoutSeconds: 540 }, async () => {
  let cursor;
  do {
    let query = db.collection('purchases').orderBy('__name__').limit(100);
    if (cursor) query = query.startAfter(cursor);
    const page = await query.get();
    for (const doc of page.docs) {
      const p = doc.data();
      if (!p.replacedBy) await verify(p.uid, p.productId, p.token);
    }
    cursor = page.size === 100 ? page.docs.at(-1) : null;
  } while (cursor);
});
