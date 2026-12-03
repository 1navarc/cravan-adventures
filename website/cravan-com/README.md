# Cravan.com: TV + Adventures

Reviewable website content and artwork for introducing **Cravan Adventures alongside Cravan TV**. This folder is a portable handoff; merging it into this app repository does not deploy cravan.com.

## Preview

![Proposed homepage introducing Cravan TV and Cravan Adventures](review/homepage-desktop.jpg)

Open `index.html` directly, or serve this folder:

```sh
python3 -m http.server 8767 --bind 127.0.0.1 --directory website/cravan-com
```

Visit `http://127.0.0.1:8767/`. No build, dependencies, JavaScript, account or API keys are required.

The full preview keeps the existing site's navy, pale blue and gold palette and TV/learning sections. The new introduction gives both products equal space. `preview.css` contains global styles for this complete preview only.

## Integrate into cravan.com

1. Copy the Adventures WebP files from `assets/` into the website's asset directory (suggested destination: `/cravan-assets/adventures/`). Original-resolution PNGs in `artwork/` are for future editing; do not serve those large files on the homepage.
2. Insert `adventures-section.html` after the existing TV/learning content. Rewrite its relative `assets/` URLs to the deployed asset path, including `srcset`. Include `adventures.css`; its selectors are scoped to `.ca-section`.
3. Use the two-product introduction in `index.html` as the proposed homepage update, adapting it to the existing site's components. Keep the Family Hub link attached to Cravan TV. Add an Adventures navigation link to `#adventures`.
4. Use `homepage-copy.json` for structured copy, or `COPY.txt` for the full proposed text. The HTML fragment includes the three game descriptions, library/download explanation and FAQ.
5. Review the Adventures-specific privacy draft in `handoff/`. Publish the approved version at a stable public HTTPS URL and link it near the download button and in the footer. Report the final URL for the Play Console privacy-policy field. The existing `/privacy` policy is labeled **Cravan TV privacy** in this preview; it is not a substitute for an Adventures policy.
6. Confirm the existing website hosting/deployment process and review this preview before publishing. Test the integrated result at phone, tablet and desktop widths; host CSS can differ from this standalone preview.

## Current release wording

- Feature only The Temple of the Golden Crane, Moon Rescue and Paper Peak. Do not advertise the unfinished games.
- Adventures is an **Android preview**; the Google Play release is still being prepared. No Play badge or assigned content rating is included.
- The download points to the existing public `v1.1.3-tablet` APK: **5,613,453 bytes / 5.6 MB**. Its size and URL were checked against GitHub release metadata on December 2, 2026. Game downloads are additional.
- The new signed Play bundle is **1.3.1 (30)**, 8,088,251 bytes, with the app's licensing public key. Android 7.0 (API 24) is now the minimum required for Play automatic protection. The Console app and merchant profile are created; both USD 1.00 permanent products are active and the corrected bundle is live on the internal-test track. The confirmed tester is also configured for free license-test payments. Bank verification, Galaxy installation and Play purchase testing remain pending. The website does not claim that the older public APK is this billing build. Update the URL, size and status copy together when the release changes.
- No TV reward, Family Hub profile or saved-game synchronization is implied. Game progress stays on the device. Removing a game preserves progress; uninstalling the app or clearing app data erases it.
- Approved Play-launch pricing: Golden Crane free; Moon Rescue and Paper Peak US$1 each as permanent, non-consumable unlocks. Re-downloads are free on the same Play account; local checkout prices come from Play. The existing public APK remains an older free preview. There are no ads or subscriptions.

## Assets and provenance

- `adventures-worlds-800.webp` / `adventures-worlds-1600.webp`: new text-free promotional panorama, responsive sizes, used on the page.
- `adventures-icon-512.webp`: optional square product icon.
- `adventures-feature-1200.webp`: optional title-bearing banner for a separate product page or announcement.
- `golden-crane.webp`, `moon-rescue.webp`, `paper-peak.webp`: optimized versions of existing repository game covers.
- `tv-family.webp`, `learning-*.webp`, `phone-calendar.webp`: existing public cravan.com screenshots, optimized for the integration preview. They show sample app data. Reuse the website's existing originals if preferred.
- `artwork/GENERATION-PROMPTS.txt`: exact prompts and generation method for the three new illustrations, created using ChatGPT image generation with the existing covers as visual references. They are promotional art, not gameplay screenshots.
- `asset-manifest.json`: dimensions, byte sizes, SHA-256 hashes and source notes.

Generated artwork does not add new game features or characters. The original game art, music and voice publishing-rights review remains part of the release handoff.

## Verification

The standalone preview was inspected at desktop and 390px phone widths. The three game covers load; navigation anchors and the offline-play FAQ work; no horizontal overflow was observed. Local asset references, duplicate IDs, image alt text and internal anchors were checked. Current desktop website pricing and desktop/mobile library test previews are in `review/`. The library previews use simulated billing and do not process payments.

See `handoff/PLAY-BILLING-SETUP.md` for product setup and payment tests. See `handoff/PLAY-SUBMISSION-STATUS.md` for completed Android work and remaining submission steps. No app has been submitted to Play through this website change.
