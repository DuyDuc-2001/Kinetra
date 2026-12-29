import { initializeApp } from 'firebase-admin/app';
import { getFirestore } from 'firebase-admin/firestore';
import { getAuth } from 'firebase-admin/auth';
import { onCall, HttpsError } from 'firebase-functions/v2/https';
import { onMessagePublished } from 'firebase-functions/v2/pubsub';
import { onSchedule } from 'firebase-functions/v2/scheduler';
import { google } from 'googleapis';
import { createCommerceService } from './service.js';
initializeApp();
const service = createCommerceService({ db: getFirestore(), auth: getAuth(), packageName: process.env.PLAY_PACKAGE_NAME,
  play: google.androidpublisher({ version: 'v3', auth: new google.auth.GoogleAuth({ scopes: ['https://www.googleapis.com/auth/androidpublisher'] }) }) });
const options = { region: 'asia-southeast1', enforceAppCheck: true, maxInstances: 10 };
// SDK exceptions may embed request URLs containing purchase tokens. Never send/log them raw.
const safeCall = handler => async request => {
  try { return await handler(request); }
  catch (error) {
    if (error instanceof HttpsError) throw error;
    throw new HttpsError('unavailable', 'Could not complete this operation. Retry later.');
  }
};
const safeEvent = handler => async event => {
  try { return await handler(event); }
  catch { throw new Error('Commerce background operation failed; retry required.'); }
};
export const getAccess = onCall(options, safeCall(service.getAccess));
export const startTrial = onCall(options, safeCall(service.startTrial));
export const syncAccount = onCall(options, safeCall(service.syncAccount));
export const verifyPlayPurchase = onCall(options, safeCall(service.verifyPlayPurchase));
export const familyStatus = onCall(options, safeCall(service.familyStatus));
export const createFamilyInvite = onCall(options, safeCall(service.createFamilyInvite));
export const acceptFamilyInvite = onCall(options, safeCall(service.acceptFamilyInvite));
export const removeFamilyMember = onCall(options, safeCall(service.removeFamilyMember));
export const dissolveFamily = onCall(options, safeCall(service.dissolveFamily));
export const deleteAccount = onCall({ ...options, timeoutSeconds: 120 }, safeCall(service.deleteAccount));
export const playNotifications = onMessagePublished({ topic: 'kinetra-play-rtdn', region: options.region, retry: true }, safeEvent(service.playNotifications));
export const reconcilePurchases = onSchedule({ schedule: 'every 6 hours', region: options.region, timeoutSeconds: 540 }, safeEvent(service.reconcilePurchases));
export const completeDeletions = onSchedule({ schedule: 'every 1 hours', region: options.region, timeoutSeconds: 540 }, safeEvent(service.completeDeletions));
