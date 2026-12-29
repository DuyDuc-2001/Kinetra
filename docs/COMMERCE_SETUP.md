# Google/Facebook, Premium, Play Billing and Family — implementation 29/12/2026

## Current implementation update

The initial implementation below has been extended: server identity trial, provider linking, separate account storage and explicit guest-diary adoption, deletion/Family dissolution, plan replacement, payment status/error handling and real Firestore-emulator tests. See [COMMERCE_REVIEW.md](COMMERCE_REVIEW.md) for the current behavior and limitations. No service is deployed and Android integration is not compiled.

## Initial implementation (historical; see update above)

Android Google Credential Manager → Firebase Authentication, Facebook Login SDK → Firebase Authentication. There is no phone/SMS sign-in. Local continuation remains available; GPS recording never waits for identity, commerce calls or network.

Profile Account/Membership opens a shared sheet for sign-in, five store plans, restore, Play subscription management and Family operations. Store prices are read from ProductDetails; no HTML price is substituted for a failed query. Only plain base plans are offered; introductory offers and subscription replacement are not yet implemented. An already-active paid user cannot buy another plan from this sheet, avoiding accidental duplicate billing.

Products match the original plan:

| Product ID | Play product type | Intended VN plan price (configure in Console) |
|---|---|---|
| kinetra_monthly | Subscription, monthly auto-renewing base plan | 49,000 VND |
| kinetra_yearly | Subscription, yearly auto-renewing base plan | 499,000 VND |
| kinetra_family_yearly | Subscription, yearly auto-renewing base plan | 1,499,000 VND |
| kinetra_lifetime | Non-consumable one-time product | 1,499,000 VND |
| kinetra_family_lifetime | Non-consumable one-time product | 3,499,000 VND |

Backend verifies through subscriptionsv2.get / products.get, including product and account mapping (SHA-256 of Firebase UID passed to Play as obfuscatedAccountId). No grant from pending purchases, on-hold/paused/expired subscriptions, another account, consumed/refunded one-time purchases, or replaced tokens. Cancellation retains access until the verified expiration; grace period is supported. Token ownership and predecessor invalidation are transactional. Acknowledgement runs server-side after durable verified ownership. Restore repeats verification; RTDN and periodic reconciliation requery Play.

Family has one owner plus three seats. The owner creates a one-use code valid seven days; a new code invalidates the previous unused one. Joining uses a Firestore transaction to reject a fifth member and membership in multiple groups. Members can leave, owners can remove other members; owners cannot leave their own group. There is no server route granting access to anyone else's workout data. UIDs are used internally; no email/name directory or automatic invitation messages are sent.

Rust accepts only platform-delivered verified grants capped at 24 hours from server time, stored separately from trial. It ignores older server responses and tracks time high-water marks. On successful access refresh, revoked membership loses new grants; failed network checks keep only the existing lease. A member removed while offline may retain that lease for up to 24 hours. GPS remains free, stored data remains intact, and capture eligibility of an already-started eligible workout remains valid through its completion. This client bridge is not a claim of tamper-proof protection against a modified APK/rooted device.

## Configuration still required from project owner

1. Final Android application ID. Current ID is explicitly development-only (`local.kinetra.dev`). Choose/register the production ID before creating store products or publishing.
2. Firebase project: enable Google and Facebook providers, Firestore, Functions and App Check. Cloud Functions/Firestore/Cloud Scheduler can incur cloud usage charges and require the appropriate billing plan; free social sign-in does not make this backend free to operate.
3. Register Android package and debug/release/Play App Signing fingerprints. Obtain Firebase App ID/API key/project ID and **web OAuth client ID**, not Android client ID.
4. Copy `android/commerce.properties.example` to `android/commerce.properties`, fill public config values. Gradle `-Pkinetra.<key>=...` overrides this file. Never put a service-account private key or Meta App Secret in the APK or repository.
5. Meta app: Android package, activity `local.kinetra.app.MainActivity`, key hashes and Facebook Login. Set Firebase's OAuth redirect URI in Meta; configure Meta App ID/App Secret in the Firebase provider. Android only receives App ID and client token. Complete Meta app review/live-mode requirements for public users.
6. Register App Check. Debug variant uses the separate debug provider/token registered only for development; release uses Play Integrity. Callable functions enforce App Check for both. Firebase/Play service accounts need only the relevant project/Android Publisher permissions.
7. Play Console merchant/payment profile, five active products above, country availability and prices. Create auto-renewing monthly/yearly base plans without introductory phases initially. Add license testers and an internal-testing release. A locally installed debug APK is not proof that checkout works.
8. Set `PLAY_PACKAGE_NAME` using `backend/functions/.env.example` as a template. It must equal the Play package. Grant the Functions runtime service identity permission in Play Console and enable Android Publisher API.
9. Configure RTDN topic `kinetra-play-rtdn`, allow publisher `google-play-developer-notifications@system.gserviceaccount.com`, connect it to the Play app and send a Console test notification. Do not grant arbitrary publishers access to this topic.

After reviewing project/billing configuration, deployment is performed explicitly by the owner/operator:

```bash
cd backend/functions
npm ci --ignore-scripts
npm test
cd ..
firebase deploy --project YOUR_FIREBASE_PROJECT --only firestore:rules,functions:commerce
```

No project was created, payment account enabled, service deployed, real purchase made or APK built during this source review.

## Data ownership and remaining release work

The existing diary uses the `local-owner` DB/media namespace. Signing in pins this diary to the first Firebase UID. A different account is rejected; signing out retains the device diary and clears the paid lease. This prevents silently exposing that diary to another signed-in identity, but is **not multi-account storage or cloud sync**. Guest continuation intentionally retains device-local access. Separate account namespaces, explicit migration/export and deletion flows are still required before supporting account switching or release.

The 72-hour trial is still the original local first-workout trial; it is not yet an authoritative cross-device server trial. Subscription upgrades/downgrades/replacement UI, account linking, account deletion (including Family-owner handling), privacy policy/terms URLs, final license inventory, server rate limits/cost limits/monitoring, and full release review remain unfinished. Do not sell production products until these and validation below are completed.

## Validation completed / pending

- Node policy tests: 17/17 pass on local Node 24; deployment targets Node 22 (repeat CI there).
- Backend module import/export discovery and JavaScript syntax checked, without external API calls.
- Android Kotlin parse and XML/resource parity/reference checks only; no type resolution or Android compilation.
- Update in the subsequent Rust analytics review: 53 Rust host tests pass, including the three verified-membership tests. Android ABI/integration is still not built/tested; see RUST_ANALYTICS.md.
- Not run: Auth/Firestore emulator authorization and concurrency tests; actual provider sign-in/cancellation/process death; Play sandbox purchases, pending completion, refund/revoke, duplicate restore, acknowledgement retries, renewal/grace/on-hold; Family races/revocation; offline lease expiry; account privacy paths.

## API references consulted

- https://firebase.google.com/docs/auth/android/google-signin
- https://firebase.google.com/docs/auth/android/facebook-login
- https://firebase.google.com/docs/functions/callable
- https://developer.android.com/google/play/billing/integrate
- https://developers.google.com/android-publisher/api-ref/rest/v3/purchases.subscriptionsv2/get
- https://developers.google.com/android-publisher/api-ref/rest/v3/purchases.subscriptions/acknowledge
