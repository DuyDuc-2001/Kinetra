import { HttpsError } from 'firebase-functions/v2/https';
import { randomUUID } from 'node:crypto';
import { CATALOG, hash, entitlement, verifiedPurchase, joinMembers, trialAccess } from './policy.js';

// Dependency injection keeps production logic identical in local transaction tests.
export function createCommerceService({ db, play, auth, packageName, now = Date.now, uuid = randomUUID }) {
const options = {};
const onCall = (_, handler) => handler;
const onMessagePublished = (_, handler) => handler;
const onSchedule = (_, handler) => handler;
const uidOf = async (request, { recent = false, allowDeleting = false } = {}) => {
  if (!request.auth || !['google.com', 'facebook.com'].includes(request.auth.token.firebase?.sign_in_provider))
    throw new HttpsError('unauthenticated', 'Sign in with Google or Facebook.');
  if (!request.app?.appId) throw new HttpsError('failed-precondition', 'App verification required.');
  const uid = request.auth.uid;
  let user;
  try { user = await auth.getUser(uid); }
  catch (error) {
    if (error.code === 'auth/user-not-found') throw new HttpsError('unauthenticated', 'Sign in again.');
    throw new HttpsError('unavailable', 'Could not verify identity. Retry later.');
  }
  const authTime = Number(request.auth.token.auth_time) * 1000;
  if (user.disabled || !Number.isFinite(authTime) || authTime < (Date.parse(user.tokensValidAfterTime) || 0))
    throw new HttpsError('unauthenticated', 'Sign in again.');
  if (recent && (now() - authTime > 5 * 60_000 || authTime > now() + 60_000))
    throw new HttpsError('failed-precondition', 'Recent sign-in required.', { reason: 'reauthenticate' });
  await db.runTransaction(async tx => {
    const ref = db.collection('accounts').doc(uid), account = (await tx.get(ref)).data() ?? {};
    const deleted = await tx.get(db.collection('deletedAccounts').doc(hash(uid)));
    if (deleted.exists && !account.deleting) throw new HttpsError('unauthenticated', 'Account was deleted.');
    if (account.deleting && !allowDeleting) throw new HttpsError('failed-precondition', 'Account deletion is in progress.', { reason: 'deleting' });
    const window = Math.floor(now() / 60_000);
    const count = account.rpcWindow === window ? account.rpcCount ?? 0 : 0;
    if (count >= 60) throw new HttpsError('resource-exhausted', 'Please wait before retrying.');
    tx.set(ref, { rpcWindow: window, rpcCount: count + 1, playAccountId: hash(uid) }, { merge: true });
  });
  return uid;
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
  const observedAt = now();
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
            tx.update(ref, { active: false, state: product.type === 'subs' ? 'SUBSCRIPTION_STATE_EXPIRED' : 'REVOKED', acknowledge: false, checkedAt: observedAt });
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
    const account = await tx.get(db.collection('accounts').doc(uid));
    const deleted = await tx.get(db.collection('deletedAccounts').doc(hash(uid)));
    if (account.data()?.deleting || deleted.exists) throw new HttpsError('permission-denied', 'Account is being deleted.');
    const predecessor = previous ? await tx.get(previous) : null;
    if (existing.exists && existing.data().uid !== uid || predecessor?.exists && predecessor.data().uid !== uid)
      throw new HttpsError('permission-denied', 'Purchase is already owned.');
    if ((existing.data()?.checkedAt ?? 0) > observedAt) return;
    tx.set(ref, { ...verified, uid, token, checkedAt: observedAt, replacedBy: existing.data()?.replacedBy ?? null });
    if (predecessor?.exists) tx.update(previous, { active: false, replacedBy: ref.id });
  });
  // Store verified ownership durably before acknowledgement. Never consume lifetime products.
  if (verified.acknowledge) {
    if (product.type === 'subs') await play.purchases.subscriptions.acknowledge({ packageName, subscriptionId: verified.productId, token, requestBody: {} });
    else await play.purchases.products.acknowledge({ packageName, productId, token, requestBody: {} });
  }
  if (product.type === 'inapp' && verified.active) {
    const prior = await purchasesRef(uid).get();
    for (const doc of prior.docs) {
      const p = doc.data();
      if (p.token && p.autoRenewing && CATALOG[p.productId]?.type === 'subs' && !p.replacedBy)
        await play.purchases.subscriptions.cancel({ packageName, subscriptionId: p.productId, token: p.token });
    }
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

async function identityKeys(uid) {
  const user = await auth.getUser(uid);
  return user.providerData.filter(p => ['google.com', 'facebook.com'].includes(p.providerId))
    .map(p => hash(`${p.providerId}:${p.uid}`));
}
async function reconcileTrial(uid, requestedStart = null) {
  const keys = await identityKeys(uid);
  if (!keys.length) throw new HttpsError('failed-precondition', 'A supported identity is required.');
  return db.runTransaction(async tx => {
    const accountRef = db.collection('accounts').doc(uid);
    const account = (await tx.get(accountRef)).data() ?? {};
    const deleted = await tx.get(db.collection('deletedAccounts').doc(hash(uid)));
    if (account.deleting || deleted.exists) throw new HttpsError('failed-precondition', 'Account is being deleted.');
    const refs = keys.map(key => db.collection('trialIdentities').doc(key));
    const records = [];
    for (const ref of refs) records.push((await tx.get(ref)).data());
    const previous = records.filter(r => r && (!r.retainUntil || r.retainUntil > now())).map(r => r.startedAt);
    if (Number.isSafeInteger(account.trialStartedAt)) previous.push(account.trialStartedAt);
    const startedAt = previous.length ? Math.min(...previous) : requestedStart;
    if (startedAt !== null) {
      tx.set(accountRef, { trialStartedAt: startedAt, trialKeys: keys }, { merge: true });
      for (const ref of refs) tx.set(ref, { startedAt }, { merge: false });
    }
    return trialAccess(startedAt, now());
  });
}
const startTrial = onCall(options, async request => {
  const uid = await uidOf(request);
  const reported = request.data?.firstWorkoutUtcMs;
  if (!Number.isSafeInteger(reported) || reported < 0) throw new HttpsError('invalid-argument', 'Invalid workout time.');
  // An offline report may shorten the initial server grant, never extend it beyond server-now + 72h.
  await reconcileTrial(uid, Math.min(reported, now()));
  return access(uid);
});
const syncAccount = onCall(options, async request => access(await uidOf(request)));

async function access(uid) {
  const personal = entitlement(await refreshPurchases(uid), now());
  const member = (await db.collection('accounts').doc(uid).get()).data();
  let inherited = { active: false };
  if (member?.familyId && member.familyId !== uid) {
    const group = (await db.collection('families').doc(member.familyId).get()).data();
    if (group?.memberUids.includes(uid)) inherited = entitlement(await refreshPurchases(member.familyId), now(), true);
  }
  const ownGroup = entitlement((await purchasesRef(uid).get()).docs.map(d => d.data()), now(), true);
  // Lifetime/personal access can coexist with membership; choose the longer valid lease.
  const result = inherited.active && (!personal.active || inherited.leaseUntil > personal.leaseUntil) ? inherited : personal;
  const trial = await reconcileTrial(uid);
  return { ...result, paidLeaseUntil: result.leaseUntil, paidActive: result.active, active: result.active || trial.active,
    source: result.active ? (inherited === result ? 'family' : 'paid') : trial.active ? 'trial' : 'free',
    trialStartedAt: trial.trialStartedAt, trialExpiresAt: trial.trialExpiresAt,
    leaseUntil: Math.max(result.leaseUntil, trial.leaseUntil), serverNow: now(), familyOwner: ownGroup.active,
    ownedProducts: (await purchasesRef(uid).get()).docs.filter(d => !d.data().replacedBy).map(d => {
      const p = d.data(); return { productId: p.productId, state: p.state ?? null, expiresAt: p.expiresAt, autoRenewing: p.autoRenewing ?? false, deferredProductId: p.deferredProductId ?? null };
    }), familyId: member?.familyId ?? (ownGroup.active ? uid : null) };
}

const getAccess = onCall(options, async request => access(await uidOf(request)));
const verifyPlayPurchase = onCall(options, async request => {
  const uid = await uidOf(request);
  await verify(uid, text(request.data?.productId, 100), text(request.data?.purchaseToken));
  return access(uid);
});

async function ensureOwner(uid) {
  if (!entitlement(await refreshPurchases(uid), now(), true).active)
    throw new HttpsError('permission-denied', 'An active Family purchase is required.');
}

const familyStatus = onCall(options, async request => {
  const uid = await uidOf(request);
  const status = await access(uid);
  if (!status.familyId) return { owner: false, members: [], active: false };
  const group = (await db.collection('families').doc(status.familyId).get()).data();
  return { owner: status.familyId === uid, active: status.familyOwner || status.source === 'family', members: group?.memberUids ?? [uid] };
});

const createFamilyInvite = onCall(options, async request => {
  const uid = await uidOf(request);
  await ensureOwner(uid);
  const code = uuid();
  const expiresAt = now() + 7 * 86400000;
  await db.runTransaction(async tx => {
    const ref = db.collection('families').doc(uid);
    const account = db.collection('accounts').doc(uid);
    const group = await tx.get(ref);
    const member = await tx.get(account);
    const currentPurchases = await tx.get(purchasesRef(uid));
    if (!entitlement(currentPurchases.docs.map(d => d.data()), now(), true).active)
      throw new HttpsError('permission-denied', 'Family plan expired.');
    if (member.data()?.deleting) throw new HttpsError('failed-precondition', 'Account is being deleted.');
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

const acceptFamilyInvite = onCall(options, async request => {
  const uid = await uidOf(request), code = text(request.data?.code, 64);
  const inviteRef = db.collection('invites').doc(hash(code));
  const invitation = (await inviteRef.get()).data();
  if (!invitation || invitation.used || invitation.expiresAt <= now()) throw new HttpsError('not-found', 'Invitation expired.');
  await ensureOwner(invitation.owner);
  await db.runTransaction(async tx => {
    const invite = (await tx.get(inviteRef)).data();
    const groupRef = db.collection('families').doc(invitation.owner);
    const accountRef = db.collection('accounts').doc(uid);
    const group = (await tx.get(groupRef)).data();
    const account = (await tx.get(accountRef)).data();
    const ownedGroup = await tx.get(db.collection('families').doc(uid));
    const ownerAccount = (await tx.get(db.collection('accounts').doc(invitation.owner))).data();
    const ownerPurchases = await tx.get(purchasesRef(invitation.owner));
    if (!entitlement(ownerPurchases.docs.map(d => d.data()), now(), true).active)
      throw new HttpsError('permission-denied', 'Family plan expired.');
    if (ownerAccount?.deleting) throw new HttpsError('failed-precondition', 'Family owner is deleting the account.');
    if (!invite || invite.used || invite.expiresAt <= now() || group?.inviteHash !== inviteRef.id)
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

const removeFamilyMember = onCall(options, async request => {
  const uid = await uidOf(request), target = text(request.data?.memberUid, 128);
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

async function dissolve(uid) {
  await db.runTransaction(async tx => {
    const groupRef = db.collection('families').doc(uid);
    const group = (await tx.get(groupRef)).data();
    if (!group) return;
    const refs = group.memberUids.map(id => db.collection('accounts').doc(id));
    const members = [];
    for (const ref of refs) members.push((await tx.get(ref)).data());
    refs.forEach((ref, i) => { if (members[i]?.familyId === uid) tx.set(ref, { familyId: null }, { merge: true }); });
    if (group.inviteHash) tx.delete(db.collection('invites').doc(group.inviteHash));
    tx.delete(groupRef);
  });
}
const dissolveFamily = onCall(options, async request => {
  const uid = await uidOf(request);
  if (request.data?.confirm !== true) throw new HttpsError('invalid-argument', 'Confirmation required.');
  await dissolve(uid); return access(uid);
});
async function erase(uid) {
  const accountRef = db.collection('accounts').doc(uid);
  const account = (await accountRef.get()).data();
  if (!account?.deleting) return;
  await db.collection('deletedAccounts').doc(hash(uid)).set({ retainUntil: account.deletionStartedAt + 90 * 86400000 });
  const purchases = await purchasesRef(uid).get();
  // Cancel auto-renewal before removing identity. A transient failure leaves a retryable deletion job.
  for (const doc of purchases.docs) {
    const p = doc.data();
    if (p.token && CATALOG[p.productId]?.type === 'subs' && !p.replacedBy) {
      try {
        const current = (await play.purchases.subscriptionsv2.get({ packageName, token: p.token })).data;
        if (current.lineItems?.some(item => item.autoRenewingPlan?.autoRenewEnabled === true))
          await play.purchases.subscriptions.cancel({ packageName, subscriptionId: p.productId, token: p.token });
      } catch (error) { if (![404, 410].includes(Number(error.code ?? error.response?.status))) throw error; }
    }
  }
  await dissolve(uid);
  const member = (await accountRef.get()).data();
  if (member?.familyId && member.familyId !== uid) {
    await db.runTransaction(async tx => {
      const ref = db.collection('families').doc(member.familyId);
      const group = (await tx.get(ref)).data();
      if (group) tx.update(ref, { memberUids: group.memberUids.filter(id => id !== uid) });
    });
  }
  // Each write is idempotent; scheduled completion resumes after a crash at any step.
  for (const key of account.deletionTrialKeys ?? []) {
    const ref = db.collection('trialIdentities').doc(key);
    const previous = (await ref.get()).data();
    if (previous) await ref.set({ startedAt: previous.startedAt, retainUntil: account.deletionStartedAt + 90 * 86400000 });
  }
  for (const doc of purchases.docs) await doc.ref.set({ deleted: true, uid: null, active: false, deletedAt: account.deletionStartedAt, retainUntil: account.deletionStartedAt + 90 * 86400000 });
  const invitations = await db.collection('invites').where('owner', '==', uid).get();
  for (const doc of invitations.docs) await doc.ref.delete();
  try { await auth.deleteUser(uid); }
  catch (error) { if (error.code !== 'auth/user-not-found') throw error; }
  await accountRef.delete();
}
const deleteAccount = onCall(options, async request => {
  const uid = await uidOf(request, { recent: true, allowDeleting: true });
  if (request.data?.confirm !== true) throw new HttpsError('invalid-argument', 'Confirmation required.');
  const keys = await identityKeys(uid);
  const accountRef = db.collection('accounts').doc(uid);
  await db.runTransaction(async tx => {
    const account = (await tx.get(accountRef)).data() ?? {};
    tx.set(accountRef, { deleting: true, deletionStartedAt: account.deletionStartedAt ?? now(), deletionTrialKeys: keys }, { merge: true });
  });
  await erase(uid);
  return { deleted: true };
});
const completeDeletions = onSchedule({}, async () => {
  const jobs = await db.collection('accounts').where('deleting', '==', true).get();
  for (const doc of jobs.docs) await erase(doc.id);
  for (const name of ['trialIdentities', 'purchases', 'deletedAccounts']) {
    let page;
    do {
      page = await db.collection(name).where('retainUntil', '<=', now()).limit(100).get();
      for (const doc of page.docs) await doc.ref.delete();
    } while (page.size === 100);
  }
});

// The topic must allow publishing only from the Google Play notifications service account.
const playNotifications = onMessagePublished({ topic: 'kinetra-play-rtdn', region: options.region, retry: true }, async event => {
  const data = event.data.message.json;
  if (data.packageName !== packageName) return;
  const notice = data.subscriptionNotification ?? data.oneTimeProductNotification ?? data.voidedPurchaseNotification;
  if (!notice?.purchaseToken) return; // Includes Play's test notifications.
  const record = (await db.collection('purchases').doc(hash(notice.purchaseToken)).get()).data();
  if (record?.uid && !record.deleted) await verify(record.uid, record.productId, record.token);
  else if (!record) {
    const productId = notice.subscriptionId ?? notice.sku;
    if (!CATALOG[productId]) return;
    const data = notice.subscriptionId
      ? (await play.purchases.subscriptionsv2.get({ packageName, token: notice.purchaseToken })).data
      : (await play.purchases.products.get({ packageName, productId, token: notice.purchaseToken })).data;
    const accountId = data.externalAccountIdentifiers?.obfuscatedExternalAccountId ?? data.obfuscatedExternalAccountId;
    if (!accountId) return;
    const owners = await db.collection('accounts').where('playAccountId', '==', accountId).limit(1).get();
    const owner = owners.docs[0];
    if (owner && !owner.data().deleting) await verify(owner.id, productId, notice.purchaseToken);
  }
});

// Reconcile even when users do not reopen the app; paginate rather than silently dropping records.
const reconcilePurchases = onSchedule({ schedule: 'every 6 hours', region: options.region, timeoutSeconds: 540 }, async () => {
  let cursor;
  do {
    let query = db.collection('purchases').orderBy('__name__').limit(100);
    if (cursor) query = query.startAfter(cursor);
    const page = await query.get();
    for (const doc of page.docs) {
      const p = doc.data();
      if (p.uid && !p.deleted && !p.replacedBy) await verify(p.uid, p.productId, p.token);
    }
    cursor = page.size === 100 ? page.docs.at(-1) : null;
  } while (cursor);
});

return { getAccess, verifyPlayPurchase, familyStatus, createFamilyInvite, acceptFamilyInvite,
  removeFamilyMember, playNotifications, reconcilePurchases, startTrial, syncAccount,
  dissolveFamily, deleteAccount, completeDeletions };
}
