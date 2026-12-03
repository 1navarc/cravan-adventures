# Cravan Adventures: developer handoff

Status recorded December 2, 2026. **Internal test live for the owner-confirmed tester; not released to production or submitted for production review.**

## Pricing and accepted build: 1.3.1 (30)

Golden Crane stays free. Moon Rescue and Paper Peak each have an **active USD 1.00 permanent Buy unlock** in Play Console, with free re-downloads through the same buying Google Play account. Product IDs are `moon_rescue_unlock` and `paper_peak_unlock`; each purchase option is `permanent-unlock`. Multi-quantity purchases are disabled. Both options are backwards compatible and available in 174 product regions, with Google-generated local prices and an explicit USD 1.00 U.S. override. App launch countries remain to be chosen.

The source includes Play Billing 9.1.0, signed-receipt verification, pending-payment handling, acknowledgement, offline ownership and purchase restoration. See [billing setup and test checklist](PLAY-BILLING-SETUP.md).

The signed **1.3.1 (30)** AAB is **8,088,251 bytes**, SHA-256 `36c91aada37d2cd4ec25835a4fb3ae0908a93f35e340b3a087d7fef963a40ec9`. It includes the app's real public verification key. Release build/lint (0 errors, 15 warnings), Bundletool validation and AAB/APK signature checks passed. Play accepted it and the internal-test release `1.3.1 (30) - permanent game unlocks` is now **Active / Available to internal testers**. The owner-confirmed account is selected for both internal and license testing. No Galaxy installation or purchase test has occurred.

Play rejected 1.3.0 (29) because automatic protection requires minSdk 24. The accepted 1.3.1 build supports Android 7.0+ (API 24) and targets API 36; protection remains enabled. The older 1.2.0 (28) AAB predates billing and must not be submitted for the paid launch.

## Play Console progress: December 2, 2026

- Created **Cravan Adventures**, package `com.cravan.adventures`, as a free game in the existing Cravan personal developer account. The owner explicitly approved both policy/export declarations before creation.
- Console app ID: `4976093446436899431`. [Open the app dashboard](https://play.google.com/console/developers/5072457624438997608/app/4976093446436899431/app-dashboard).
- The owner created the merchant payments profile and submitted payout bank details. **Bank verification is pending the small test deposit.** No private financial details are included here.
- Play reports releases are signed by Google Play. Automatic protection is on; the corrected billing AAB is live on the internal-test track.
- Both paid products are active. The **Cravan Adventures Galaxy Testing** list is selected for internal and license testing; license response remains `RESPOND_NORMALLY`. This does not release the app to production or demonstrate working checkout. The private invite link was supplied to the owner. The temporary store name is `com.cravan.adventures (unreviewed)`.
- The dashboard confirms **at least 12 testers opted in continuously for 14 days**, then an application for production access. The required closed test has not started.

## Needed on cravan.com

Please integrate the adjacent TV + Adventures introduction and the Adventures section from this package into the website's normal deployment pipeline. Keep only the three ready games visible. Use the Android-preview wording and the verified 5.6 MB preview APK link until a Play listing is available.

Please also review and publish the Adventures-specific privacy notice at a stable HTTPS URL, for example `/adventures/privacy`, and link it from the Adventures content. `privacy-policy-draft.html` is a review draft, not an approved policy. Confirm the operator/contact information, support-email handling and 30-day retention commitment, and review the actual download-hosting arrangement before publication.

Please reply with:

1. The website source repository, deployment owner/process and preferred integration location.
2. The final Adventures landing-page and privacy-policy URLs.
3. Whether the current GitHub download hosting will remain, and any changes to hosting/logging/retention relevant to the policy and Play declarations.
4. Any additional assets, copy or implementation details needed to merge this package.

## Completed baseline: Android 1.2.0 (28)

- Source is on `1navarc/cravan-adventures` main at commit [`1c6b769`](https://github.com/1navarc/cravan-adventures/commit/1c6b769aefb526cf2e6b2660c46dceb8456aa66e).
- Package `com.cravan.adventures`, version **1.2.0 (28)**, minimum API 23, target API 36.
- Signed production AAB and APK prepared locally using a separate upload key. The AAB is **6,246,775 bytes**. Signing credentials are private and are not included in this handoff.
- The app exposes only Golden Crane, Moon Rescue and Paper Peak. Download/remove controls, sizes before download, local progress, map controls and the Golden Crane rope-bridge repair are implemented.
- Release debugging is disabled. Internet is the only requested permission. Gameplay WebView networking is blocked, licensed fonts are bundled, and cloud backup is excluded.
- Offline privacy/support content and store-listing/privacy drafts are prepared. That baseline had no accounts, ads, analytics SDKs, chat or in-app purchases. Version 1.3.1 includes Google Play purchases.
- New [512px Play icon](play-artwork/play-icon-512.png) and [1024×500 feature graphic](play-artwork/feature-graphic-1024x500.png) exports are included. The generated masters are in `../artwork/`. Current tablet screenshots and launcher-icon alignment still need a final release pass.
- Gradle release builds and lint passed (0 errors, 14 warnings). Bundletool and signatures validated. JavaScript library/map checks, 35 downloader checks and HTML compatibility checks passed.
- Browser checks passed for all three maps and four Golden Crane rope-bridge cases.
- A release-mode QA build was installed on the Galaxy Tab S7+ running Android 13, using its existing development signature so progress was retained. All three downloads and the Golden Crane Continue save survived. Native privacy and system Back were checked.
- The existing **Cravan** personal Play developer account was reached. Cravan TV remains a separate draft. Adventures was subsequently created and the newer 1.3.1 billing bundle uploaded as recorded above.

## Remaining before submission / production access

1. Review the final privacy policy and child-directed download hosting. GitHub receives IP/request metadata; do not assume a blanket “no data collected” declaration. Resolve Data safety and Families answers against the final app and provider behavior.
2. Confirm exact target-age bands and app distribution countries; complete the IARC content questionnaire and art/music/voice rights review. The approved free/US$1 products are configured. “Children and families” is the intended audience, not an assigned content rating.
3. Finish all three game playthroughs, audio checks, physical touch-map checks, background/process-death download scenarios, and Android 16+ device testing. The local Android emulator failed to start, so newer-OS runtime checks remain outstanding.
4. Finalize current tablet screenshots and the app/store icon set. The website illustrations are not gameplay screenshots.
5. Verify the payout bank account and any outstanding payments/tax requirements. Install the live internal release after preserving the existing development-signed app's saves, test purchases using license-test payment methods, review the pre-launch report and finish app-content declarations. The owner must handle financial-account verification and any further legal acceptance.
6. Run the Console-confirmed closed test with at least 12 testers continuously opted in for at least 14 days, then apply for production access.

The public website preview APK remains **v1.1.3-tablet**, 5,613,453 bytes. It is separate from the live internal-test **1.3.1 (30)** billing release. Do not uninstall the existing Galaxy copy to force a differently signed release APK over it; that would erase progress.

Official references: [target API requirements](https://support.google.com/googleplay/android-developer/answer/11926878), [personal-account testing](https://support.google.com/googleplay/android-developer/answer/14151465), [Families policy](https://support.google.com/googleplay/android-developer/answer/9893335), [Data safety](https://support.google.com/googleplay/android-developer/answer/10787469), [preview assets](https://support.google.com/googleplay/android-developer/answer/9866151).
