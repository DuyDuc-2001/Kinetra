# Kinetra privacy policy — DRAFT, NOT PUBLISHED

Operator: [LEGAL NAME/ADDRESS]. Privacy and deletion contact: [EMAIL/URL]. Effective date, markets and age policy: [TO BE COMPLETED]. This draft describes current source, not a deployed or audited service.

Kinetra stores workout GPS, metrics, photos, videos, notes and avatar in a device-local diary. Background location supports recording; camera and microphone support user-requested captures. Signing in does not upload that diary to the commerce backend. Each account has a separate storage namespace; adopting a guest diary requires explicit choice.

On devices with Google Play services, Kinetra requests high-accuracy updates from the Fused Location Provider, which may combine GPS and other system location sources according to device settings. System GPS is the fallback. Google’s processing is subject to its policies; review the SDK and Data safety disclosures before release. This integration does not upload workout routes to Kinetra’s commerce backend.

Google/Facebook and Firebase handle identity. The commerce backend processes Firebase UID, provider identity hashes for trial eligibility, Google Play purchase tokens/product/status/expiry and Family membership/invitations. Google Play processes payment methods; Kinetra does not collect the buyer's card/bank details. Family shares Premium access, not another member's diary.

Map providers may receive IP and tile/view-region requests. Android Geocoder may send coordinates to its provider to resolve a region. Files you choose to share are processed by the receiving app under its own policy. Facebook automatic app-event logging and advertiser-ID collection are disabled in this source; verify the final SDK inventory and store disclosures before release.

Diaries remain until deleted or the app is uninstalled. Uninstalling does not cancel subscriptions or delete the server account. Account deletion requires recent authentication and confirmation, cancels subscription renewal, removes Family/account records, then deletes Firebase identity. Partial deletion is retried. After server confirmation, local deletion is scheduled for the affected diary; failed file cleanup retries on launch. Other account namespaces are preserved. Copies already exported/shared outside Kinetra cannot be remotely erased.

Trial identity hashes, deleted-UID hash fences and unowned purchase-hash tombstones after deletion are retained for up to 90 days, then purged by a scheduled job. Tombstones contain no raw purchase token or Firebase UID. The operator must approve retention and any further requirements for the actual markets. Current deletion removes purchase associations, including Lifetime restoration; approve this product behavior before selling.

You can use a guest diary, control Android permissions, manage Google Play subscriptions and request account deletion in-app. [COMPLETE external access/export/deletion request process, support response times, age rules and international processing details.] Review this draft against the deployed service, SDK terms and applicable store/market requirements before publication.


### Body measurements (source 30 December 2026)

You may provide a complete set of weight, height, birth year and biological sex (including a prefer-not-to-say choice), or skip the entire form. Measurements are stored in the profile SQLite database on this device; this source does not sync them to a server. Weight is used for calorie estimates; other measurements are not yet used in the formula. You can edit/delete the profile measurements; deletion does not change the weight coefficient already recorded for current/past workouts. Deleting the diary/account namespace or uninstalling removes the corresponding local data as described above. This draft requires review before release.
