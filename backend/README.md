# Kinetra commerce backend

Firebase Functions v2 (Node 22), Firebase Authentication and server-only Firestore. Region `asia-southeast1`. No workout/photo/GPS data is uploaded here.

Functions:
- `getAccess`: revalidates stored purchases and optional Family-owner purchases, returns a bounded offline lease.
- `verifyPlayPurchase`: verifies product, package and obfuscated account ownership with Google Play; claims token ownership transactionally and acknowledges verified delivery. Lifetime products are never consumed.
- `familyStatus`, `createFamilyInvite`, `acceptFamilyInvite`, `removeFamilyMember`: owner + three seats, one-use seven-day invitations, transactional seat allocation. Only ownership/access is shared.
- `playNotifications`: authenticated Pub/Sub delivery from Play RTDN, refetches purchase state rather than trusting notification payload for access.
- `reconcilePurchases`: six-hour reconciliation, paginates records. Review cost/runtime and shard reconciliation for a large customer base.

Firestore denies all direct client access. Callable functions require Google/Facebook Firebase identity and App Check. Purchase tokens are server-only documents and must never be logged. Use managed service identity, not a private-key file in source.

Setup/deployment instructions and incomplete release work: [../docs/COMMERCE_SETUP.md](../docs/COMMERCE_SETUP.md).

Local policy checks (do not contact Play):

```bash
cd backend/functions
npm ci --ignore-scripts
npm test
npm run check
```

The updated suite covers policy and the dependency-injected service (36 local cases plus one emulator-only rules check); see docs/COMMERCE_REVIEW.md. The suite also runs against the Firestore emulator; Auth/Play are mocked. It does not validate deployed callable token/App Check verification, real Google Play responses or actual payments. These require emulator/integration and Play license-tester checks before release.

Additional current endpoints: `startTrial`, `syncAccount`, `dissolveFamily`, `deleteAccount`; hourly `completeDeletions` retries erasure and purges expired pseudonymous tombstones. See the current review for recent-auth, rate limiting, retention and account isolation.
