# Cravan Adventures: developer handoff

Status recorded December 2, 2026. **Prepared for testing; not submitted to Google Play.**

## Pricing update: source 1.3.0 (29)

Golden Crane stays free. Moon Rescue and Paper Peak are each a US$1 permanent unlock, with free re-downloads through the same Google Play account. The new source includes Play Billing 9.1.0, purchase verification, pending-payment handling, acknowledgement and purchase restoration. Products and the real licensing public key still need Play Console configuration; payments are not live. See [billing setup and test checklist](PLAY-BILLING-SETUP.md).

The earlier signed 1.2.0 (28) AAB below predates billing. Build a new AAB after configuration; do not submit that older bundle for the paid launch. The privacy draft now includes purchases.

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
- Offline privacy/support content and store-listing/privacy drafts are prepared. That baseline had no accounts, ads, analytics SDKs, chat or in-app purchases. Version 1.3.0 adds Google Play purchases.
- New [512px Play icon](play-artwork/play-icon-512.png) and [1024×500 feature graphic](play-artwork/feature-graphic-1024x500.png) exports are included. The generated masters are in `../artwork/`. Current tablet screenshots and launcher-icon alignment still need a final release pass.
- Gradle release builds and lint passed (0 errors, 14 warnings). Bundletool and signatures validated. JavaScript library/map checks, 35 downloader checks and HTML compatibility checks passed.
- Browser checks passed for all three maps and four Golden Crane rope-bridge cases.
- A release-mode QA build was installed on the Galaxy Tab S7+ running Android 13, using its existing development signature so progress was retained. All three downloads and the Golden Crane Continue save survived. Native privacy and system Back were checked.
- The existing **Cravan** personal Play developer account was reached. It currently shows Cravan TV as a draft. Cravan Adventures has not been created or uploaded.

## Remaining before submission / production access

1. Review the final privacy policy and child-directed download hosting. GitHub receives IP/request metadata; do not assume a blanket “no data collected” declaration. Resolve Data safety and Families answers against the final app and provider behavior.
2. Confirm exact target-age bands and countries; configure the approved free/US$1 pricing; complete the IARC content questionnaire and art/music/voice rights review. “Children and families” is the intended audience, not an assigned content rating.
3. Finish all three game playthroughs, audio checks, physical touch-map checks, background/process-death download scenarios, and Android 16+ device testing. The local Android emulator failed to start, so newer-OS runtime checks remain outstanding.
4. Finalize current tablet screenshots and the app/store icon set. The website illustrations are not gameplay screenshots.
5. Create the Adventures Console app, complete app-content declarations, configure Play App Signing, upload the AAB to an internal test and review the pre-launch report. The owner must handle any account verification or legal acceptance.
6. Confirm the account's production-access requirements. Personal accounts created after November 13, 2023 normally require at least 12 testers continuously opted in to a closed test for 14 days, then an application for production access. Account age/eligibility has not been established here.

The public website preview APK remains **v1.1.3-tablet**, 5,613,453 bytes. It is separate from the locally prepared **1.2.0 (28)** Play bundle. Do not uninstall the existing Galaxy copy to force a differently signed release APK over it; that would erase progress.

Official references: [target API requirements](https://support.google.com/googleplay/android-developer/answer/11926878), [personal-account testing](https://support.google.com/googleplay/android-developer/answer/14151465), [Families policy](https://support.google.com/googleplay/android-developer/answer/9893335), [Data safety](https://support.google.com/googleplay/android-developer/answer/10787469), [preview assets](https://support.google.com/googleplay/android-developer/answer/9866151).
