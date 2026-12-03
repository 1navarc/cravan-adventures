# One-time game unlocks

Owner-approved pricing: **Golden Crane free; Moon Rescue US$1 once; Paper Peak US$1 once.** Re-downloads and game updates do not require another purchase. Purchases belong to the buying Google Play account; game progress remains local to the device.

## Implemented in source 1.3.1 (30)

- Play Billing Library 9.1.0, native purchase confirmation for parents, localized Play prices and a Restore purchases control.
- Two non-consumable products; purchases are acknowledged and **never consumed**. Removing a pack does not remove its receipt or entitlement.
- Native download/play checks use verified purchase ownership, independently of catalog metadata and the web UI. An existing downloaded paid pack does not bypass the check.
- Completed receipts are checked against the app's Play licensing public key, package name, product ID, token, quantity and time. Pending, malformed or unverifiable purchases do not unlock games.
- Signed receipts are stored locally for offline play. A successful Play ownership query removes access for missing/refunded purchases; temporary connection failures retain previously verified access. Unacknowledged cached receipts have a two-day limit, before Play's automatic-refund window.
- Ownership is refreshed on app resume and on Restore purchases. Purchase updates supersede earlier ownership queries. The app does not auto-buy a game or silently charge for a download retry.
- No Cravan login, subscription, card form or purchase-verification server was added. Google Play handles checkout. The app uses client-side signed-receipt verification; server verification and real-time refund handling remain possible future hardening.

## Configured in Play Console — December 2, 2026

The `com.cravan.adventures` app is a **free game** in the existing Cravan personal developer account. Console app ID: `4976093446436899431`. The owner created the merchant profile and submitted payout bank details; bank verification is pending the test deposit. Play reports that releases are signed by Google Play and automatic protection remains on.

Both products are created and **Active**, with one permanent **Buy** purchase option each:

| Game | Product ID | Purchase option ID | U.S. price | Consumption |
| --- | --- | --- | --- | --- |
| Moon Rescue | `moon_rescue_unlock` | `permanent-unlock` | USD 1.00 | Never consume |
| Paper Peak | `paper_peak_unlock` | `permanent-unlock` | USD 1.00 | Never consume |

Each option is backwards compatible, classified as digital content, and has multi-quantity purchases disabled. Product tax category: Digital app sales. Descriptions explain permanent ownership and free re-downloads with the same Google Play account. Optional product icons and product-specific age ratings were not assigned; the app's IARC/content declarations still require completion.

Console reports **174 countries/regions** for each active option. Google's default regional availability was retained; local prices were generated from a USD 1.00 base. Google initially rounded the U.S. price to USD 0.99, so it was manually corrected to exactly **USD 1.00** for both products before activation. Other regional prices retain Google's currency conversion, tax and rounding rules. App distribution countries remain a separate launch decision; product activation does not publish the app worldwide. The app displays the localized price returned by Play and the final checkout total is shown by Play.

The signed **1.3.1 (30)** AAB is **published to the internal-test track**, named `1.3.1 (30) - permanent game unlocks`. Console confirms **Active** and **Available to internal testers**, with API 24+, target 36. It has not been submitted for production review. The only remaining release warning concerns a missing deobfuscation file; this build does not enable R8/ProGuard minification.

AAB: **8,088,251 bytes**, SHA-256 `36c91aada37d2cd4ec25835a4fb3ae0908a93f35e340b3a087d7fef963a40ec9`. Play rejected 1.3.0 (29) because automatic protection requires minSdk 24. Version 1.3.1 raises the minimum to Android 7.0 and preserves protection; target API remains 36. The older 1.2.0 (28) AAB predates billing and must not be used for the paid launch.

This app's Base64 licensing public key is embedded in the signed build. Set `CRAVAN_PLAY_PUBLIC_KEY` in the build environment for future builds. This is a public verification key, **not** the private upload keystore or a service-account key. A production release build fails when it is absent or malformed. Debug/QA builds without it leave paid games unavailable and Golden Crane free.

## Internal test access

The **Cravan Adventures Galaxy Testing** email list contains one owner-confirmed Google account and is selected for this app's internal test. The same list is saved under account-wide **License testing**, with `RESPOND_NORMALLY` retained. No other users were added, and no tester email addresses are recorded in this public repository.

Use the opt-in link shared privately with the owner on the Galaxy, accept the invitation with the confirmed account, then install from Google Play. The temporary Play name is **`com.cravan.adventures (unreviewed)`** until app setup/review is complete. Console estimates **8.02 MB** for new installs; actual device download size may vary.

For each paid game, use **Test card, always approves** (or the equivalent test instrument) and confirm that the checkout says it is a test purchase. Stop if only a real card is offered. Internal-track membership alone does not prevent charges; license-testing status provides the test methods. No purchase has been made or verified yet.

The Galaxy's existing USB/development installation uses a different signing key. A Play update over it may fail. **Do not uninstall it or clear its storage to fix this**: that would erase progress. Preserve saves before a signing migration. No device installation or data changes were performed during Console setup.

## Remaining before sales

1. Owner verifies the payout bank account using Google's test deposit and completes any outstanding payments/tax verification. No bank details or signing credentials belong in the repository.
2. Accept the internal-test invitation and install the Play release on the Galaxy after resolving the existing development-signature transition without losing saves. Tester and license-test configuration are complete.
3. Use Play license-test payments to test a successful purchase for each game, user cancellation, pending payment/family approval, failed payment, acknowledgement retry, process death during checkout, offline play, remove/re-download, reinstall/restore with the same Play account, another account, and a refund/revocation. Do not use real charges for these checks.
4. Complete Play's in-app-purchase declaration, listing, Families/Data safety responses, content rating and public Adventures privacy notice. The privacy draft explains Play purchase data and replaces the earlier “no in-app purchases” text.

## Current limitations and handoff

The Console app, licensing key, active products, tester lists and live internal release are ready. Bank verification, Galaxy installation and purchase lifecycle testing remain pending. Local tests and a signed release do **not** demonstrate a successful Play purchase. The app is available only to internal testers, not in production, and no purchases or charges were made during setup. The new app's dashboard confirms that production access requires a closed test with at least 12 testers continuously opted in for at least 14 days, followed by an application for production access.

The existing public `v1.1.3-tablet` APK still offers the earlier free preview. Public game files are also still hosted on GitHub. This change enforces purchases in the new app; it cannot retrofit a payment check into old installed APKs or make public URLs private. Before the paid launch, decide whether to retire the old preview download and whether authenticated content delivery is needed. Do not silently erase existing tester downloads or saves.

The same Play account restores **game access**, not game progress. Purchased access is subject to refunds/revocation; deleting a download is not a refund or cancellation.

## Local verification

Run `npm test` for library and map checks. For receipt verification:

```sh
mkdir -p /tmp/cravan-purchase-tests
javac -d /tmp/cravan-purchase-tests \
  android/app/src/main/java/com/cravan/adventures/GameProducts.java \
  android/app/src/main/java/com/cravan/adventures/PurchaseProof.java \
  android/tests/PurchaseProofTest.java
java -cp /tmp/cravan-purchase-tests PurchaseProofTest
```

Validation on December 2, 2026: 21 JavaScript library/map checks and 19 Java receipt/product checks passed. The Gradle-backed QA APK built and its signature verified; lint passed with 0 errors and 15 warnings. The production build guard correctly rejected a missing licensing public key. The merged QA manifest includes Internet, Play Billing, network-state access and an app-scoped signature permission used by the SDK. Desktop/mobile browser fixtures were checked; they simulate billing and are not payment tests.

Use Gradle `assembleQa lintQa` to package and check the SDK dependency without enabling purchases. The `tools/build-apk.py` wrapper now uses Gradle, preserving its development-key and non-debuggable QA options.

After retrieving the real public key, `bundleRelease assembleRelease lintRelease` also passed (0 lint errors, 15 warnings). Bundletool validation and AAB/APK signature verification passed; the app-specific public key is present in the bundle's DEX. The 1.3.1 release APK is 8,193,913 bytes. Its bundle passed validation and signature checks; the manifest confirms minSdk 24, version code 30, BILLING permission and disabled debugging. These files use the upload key and were not installed over the Galaxy's existing development-signed app. Actual Play purchase tests remain pending.

Official references: [Billing integration](https://developer.android.com/google/play/billing/integrate), [one-time product lifecycle](https://developer.android.com/google/play/billing/lifecycle/one-time), [verification and fraud guidance](https://developer.android.com/google/play/billing/security), [Data safety declarations](https://support.google.com/googleplay/android-developer/answer/10787469).
