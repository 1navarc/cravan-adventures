# One-time game unlocks

Owner-approved pricing: **Golden Crane free; Moon Rescue US$1 once; Paper Peak US$1 once.** Re-downloads and game updates do not require another purchase. Purchases belong to the buying Google Play account; game progress remains local to the device.

## Implemented in source 1.3.0 (29)

- Play Billing Library 9.1.0, native purchase confirmation for parents, localized Play prices and a Restore purchases control.
- Two non-consumable products; purchases are acknowledged and **never consumed**. Removing a pack does not remove its receipt or entitlement.
- Native download/play checks use verified purchase ownership, independently of catalog metadata and the web UI. An existing downloaded paid pack does not bypass the check.
- Completed receipts are checked against the app's Play licensing public key, package name, product ID, token, quantity and time. Pending, malformed or unverifiable purchases do not unlock games.
- Signed receipts are stored locally for offline play. A successful Play ownership query removes access for missing/refunded purchases; temporary connection failures retain previously verified access. Unacknowledged cached receipts have a two-day limit, before Play's automatic-refund window.
- Ownership is refreshed on app resume and on Restore purchases. Purchase updates supersede earlier ownership queries. The app does not auto-buy a game or silently charge for a download retry.
- No Cravan login, subscription, card form or purchase-verification server was added. Google Play handles checkout. The app uses client-side signed-receipt verification; server verification and real-time refund handling remain possible future hardening.

## Configure before sales can start

1. The `com.cravan.adventures` app was created in the existing Cravan Play developer account on December 2, 2026 as a **free game**, with the owner's explicit acceptance of the policy/export declarations. Console app ID: `4976093446436899431`. Complete the owner's merchant payments profile and Play App Signing setup. Console currently blocks the One-time products page until a merchant account is set up; it states that the full legal address and other relevant information will appear in Play app details. The owner must complete that financial-account step.
2. Create these **one-time products**. For each, create one active permanent **Buy** purchase option, with no rental, preorder, subscription or consumable configuration:

| Game | Product ID | U.S. price | Consumption |
| --- | --- | --- | --- |
| Moon Rescue | `moon_rescue_unlock` | USD 1.00 | Never consume |
| Paper Peak | `paper_peak_unlock` | USD 1.00 | Never consume |

3. Configure countries/local prices in Console. Confirm USD **1.00**, not 0.99. The app displays the localized price returned by Play, and Play shows the final checkout total.
4. This app's Base64 licensing public key has been retrieved from Console and used for the signed 1.3.0 (29) build. Set `CRAVAN_PLAY_PUBLIC_KEY` in the build environment for future builds. This is a public verification key, **not** the private upload keystore or a service-account key. A production release build fails when it is absent or malformed. Debug/QA builds without it leave paid games unavailable and Golden Crane free.
5. A signed AAB was built with `tools/build-play-release.py` on December 2, 2026: **1.3.0 (29), 8,100,873 bytes**, SHA-256 `181a90ed3217bb62a7b0183290747afe0d281287b71e84e3b8cf8bbf4e562857`. It has not been uploaded. Upload it to an internal test after Play App Signing setup, activate both products and configure license testers. The older signed **1.2.0 (28)** AAB predates billing and must not be used for the paid launch.
6. Test a successful purchase for each game, user cancellation, pending payment/family approval, failed payment, acknowledgement retry, process death during checkout, offline play, remove/re-download, reinstall/restore with the same Play account, another account, and a refund/revocation. Do not use a real charge for these checks; use Play license-test payments.
7. Update Play's in-app-purchase declaration, listing, Families/Data safety responses and public Adventures privacy notice. The draft now explains Play purchase data and replaces the earlier “no in-app purchases” text.

## Current limitations and handoff

The Console app and licensing key are ready. Billing products are blocked by the merchant-profile requirement; a Play-installed test build is not yet configured. Local tests and a signed release do **not** demonstrate a successful real Play purchase. No payments have been enabled or taken. The new app's dashboard confirms that production access requires a closed test with at least 12 testers continuously opted in for at least 14 days, followed by an application for production access.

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

After retrieving the real public key, `bundleRelease assembleRelease lintRelease` also passed (0 lint errors, 15 warnings). Bundletool validation and AAB/APK signature verification passed; the app-specific public key is present in the bundle's DEX. The release APK is 8,222,164 bytes. These files use the upload key and were not installed over the Galaxy's existing development-signed app. Actual Play purchase tests remain pending.

Official references: [Billing integration](https://developer.android.com/google/play/billing/integrate), [one-time product lifecycle](https://developer.android.com/google/play/billing/lifecycle/one-time), [verification and fraud guidance](https://developer.android.com/google/play/billing/security), [Data safety declarations](https://support.google.com/googleplay/android-developer/answer/10787469).
