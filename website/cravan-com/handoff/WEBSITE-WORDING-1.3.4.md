# Website wording for 1.3.4

For approval. **Nothing here is live.** The live pages are built from the CravanTV project (`dashboard/site/`), which this change does not touch.

## Privacy page: https://www.cravan.com/adventures/privacy

1. Change the date line to: **Last updated December 31, 2026** (use the real publishing date).
2. Under "Internet and downloads", replace

   > Golden Crane starts downloading on the first online library visit. Moon Rescue and Paper Peak download when selected. Cancelling or removing the starter game is respected.

   with

   > Each game downloads only when you choose it. On the first online visit the app asks once whether to download the free starter game.
3. Just before "Removing data", add:

```html
<h2>Access codes</h2>
<p>An access code opens the paid games without a purchase, for example for app store reviewers. If you enter one, the app saves it in private app storage and downloads a small access record from raw.githubusercontent.com, then and from time to time, to check that the code is still current. The code itself is checked on your device and is not sent. You can turn it off at the bottom of the library, which removes it from the device.</p>
```

Publish this before 1.3.4 goes out for review.

## Game page: https://www.cravan.com/adventures

Replace

> Golden Crane begins downloading on your first online library visit.

with

> Golden Crane is free, and the app asks before downloading it.

## Play Console

The saved privacy link, `https://www.cravan.com/adventures-privacy.html`, does not open. Change it to `https://www.cravan.com/adventures/privacy`.
