# Cravan Adventures

The main Cravan Adventures Android app currently offers three ready games. On the first online library visit the app asks once whether to download Golden Crane, the free starter; Moon Rescue and Paper Peak are US$1 one-time Google Play unlocks, with free re-downloads. Installed games work offline. Whatever the answer, it does not ask again; the game can still be downloaded from its card. Each game can be updated or removed independently. Removing a pack keeps its WebView saved progress and device-local ratings; clearing the main app's data or uninstalling it removes those saves.

## Getting the app

The app is in testing on Google Play. Golden Crane is free; Moon Rescue and Paper Peak are one-time US$1 unlocks. The earlier free tablet previews are retired.

The Android app is in `android/`. It supports touch on tablets (including Samsung Galaxy tablets) and remote navigation on Android TV. Tablet games use a compact directional pad in the bottom-right corner: tap or hold an arrow to move, slide to change direction, and tap the central OK button to interact. Paper Trail map and exit icons sit in the bottom-left corner, alongside each game’s own touch interactions. The map icon opens the current adventure’s map when available; Exit returns to the library. Games use landscape presentation; the library also adapts to smaller and portrait windows.

## Games

- The Temple of the Golden Crane — free starter, offered on the first visit (70 MB)
- Moon Rescue — US$1 one-time unlock; optional download (65 MB)
- Paper Peak — US$1 one-time unlock; optional download (65 MB)

The library lists only these three games, including when an older seven-game catalog is cached on the device.

Golden Crane v0.2 (pack 4) shows the repaired Rope Gap bridge once the rope is collected, including in existing saves. Use **Refresh library**, then **Update** on Golden Crane to get the game update; the main APK does not need reinstalling.

`catalog.json` describes the packs. Each `packs/<id>/manifest.txt` lists SHA-1 hashes and byte lengths. The downloader verifies every file before activating a pack, retains completed files when cancelled, reuses unchanged files during updates, and can recover the previous game after an interrupted update swap. Public downloads remain at `https://raw.githubusercontent.com/1navarc/cravan-adventures/main/`.

Game changes in Golden Crane 0.3, Moon Rescue 0.5 and Paper Peak 0.7: OK on a quiet page repeats the goal, lists missing parts with the level they are in, and names the nearest unexplored path; the same text appears after twelve pages without a discovery. Golden Crane shuffles quiz answers, has a safe spot halfway through the escape with a direction arrow after a miss, and washes any golden crane missed above the river down to Waterfall Steps or Temple Dock. Golden Crane 0.4, Moon Rescue 0.6 and Paper Peak 0.8 follow a playtest: hints stay on the page they were asked on and sit below its own prompt, OK moves a speech along, a waiting character's thing gets a place to look, solved scenes keep the old picture until the new one loads, and the map marks finished places and one-way trails. Golden Crane 0.5, Moon Rescue 0.7 and Paper Peak 0.9 follow a full playtest: nothing can cancel the ending or a wrong answer's wash, arrows on the picture show the ways out, the place name appears on arrival, messages clear when the page turns, and the first call of the escape waits. After editing a game's files run `python3 tools/update-pack.py <id> --name <version>`. Golden Crane 0.6, Moon Rescue 0.8 and Paper Peak 1.0 follow a browser check of all three (issue #2): a wrong answer is explained inside the open puzzle, the dusting brush works on the dusty carvings, build pages say where every missing part is, the escape hint points the right way, the pack label stays clear of the arrows, the ending counts the machines you built, and its words stay readable over the fireworks.

## Access codes

"Have an access code?" at the bottom of the library opens the paid games for people who must see the whole app, such as store reviewers. See [docs/REVIEWER-ACCESS.md](docs/REVIEWER-ACCESS.md).

## Android build

Current source: `com.cravan.adventures`, version code 34, version `1.3.5`. Minimum Android API 24 (Android 7.0), required by Google Play automatic protection; target API 36. The app uses the platform WebView and uses Google Play Billing Library 9.1.0 for permanent paid-game unlocks. Keep Android System WebView up to date.

With Android SDK platform `android-37.0`, Build Tools 36.0.0, a Java 17+ JDK, and the existing private development signing key:

```sh
export ANDROID_HOME=/path/to/Android/sdk
export JAVA_HOME=/path/to/jdk
# Set CRAVAN_KEY_PASSWORD in the environment, without storing it in the repo.
python3 tools/build-apk.py --work /path/to/scratch/build \
  --output /path/to/Cravan-Adventures.apk --key /private/path/to/key.jks
```

This creates a signed **development APK** for sideload testing using the Gradle wrapper and official SDK tools. The signing key is not included. To update an existing installation while keeping its app data, use the same key. The Gradle project can also be opened in Android Studio; it uses AGP 9.5.1. Pass `-PsigningKey=/private/path/to/key.jks` for the existing development key. Play billing products and the app licensing public key must be configured before purchases can be tested through Play.

## Checks

```sh
npm ci
npm test
mkdir -p /path/to/scratch/java-tests
javac -d /path/to/scratch/java-tests \
  android/app/src/main/java/com/cravan/adventures/ControlLayout.java android/tests/ControlLayoutTest.java \
  android/app/src/main/java/com/cravan/adventures/PackStore.java \
  android/app/src/main/java/com/cravan/adventures/HtmlCompatibility.java \
  android/tests/PackStoreTest.java android/tests/HtmlCompatibilityTest.java \
  android/tests/LiveDownloadTest.java
java -cp /path/to/scratch/java-tests PackStoreTest "$PWD"
javac -d /path/to/scratch/access-tests android/app/src/main/java/com/cravan/adventures/{AccessPass,PackStore}.java android/tests/AccessPassTest.java
java -cp /path/to/scratch/access-tests AccessPassTest "$PWD"   # also runs tools/access-code.py in a pretend project
java -cp /path/to/scratch/java-tests HtmlCompatibilityTest "$PWD" /path/to/scratch/repaired-html
java -cp /path/to/scratch/java-tests LiveDownloadTest
java -cp /path/to/scratch/java-tests com.cravan.adventures.ControlLayoutTest
```

The Java checks exercise real pack downloads, corruption rejection, cancellation/resume, update reuse, interruption recovery, removal, and all seven manifests. The library interaction suite covers the three-game allowlist, old cached catalogs, the one-time starter offer, offline state, download progress, cancellation, removal, ratings, and invalid catalogs. Map animation tests cover dragging, edge limits, cancelled gestures, smooth retargeting, and reduced motion.

For browser layout/gameplay checks, run:

```sh
CRAVAN_COMPAT_DIR=/path/to/scratch/repaired-html python3 android/tests/preview-server.py
# In another terminal, after installing Playwright Chromium:
npm run test:games
npm run test:endings
npm run test:maps
npm run test:bridge
```

Map checks can also be run in a browser at `http://127.0.0.1:8766/android/tests/tablet-map-check.html`; the three available games are checked for opening, scrolling, dragging, and keeping arrow controls synchronized.

The bridge regression at `http://127.0.0.1:8766/android/tests/golden-crane-bridge-check.html` checks blocked crossing without rope, pickup during play, existing saves, returning over the bridge, and a fresh adventure.

The preview at `http://127.0.0.1:8766/library` uses a storage test double. It is not evidence of native Android downloads. The game preview uses the real game files and the same compatibility-adjusted HTML produced by the Java app code. The Android shell repairs misplaced finale rating hooks in four older packs while serving them; downloaded files and their hashes remain unchanged.

Installation, library display, directional-pad taps/holds/slides, Map and Exit, and scrolling in both directions were verified on a physical Galaxy tablet. A recording of Paper Peak reproduced the map-layer flash before the fix and showed stable layers after it. Further physical-device testing is still needed for WebView audio, Android Back/gesture navigation, background lifecycle, and any import from separately installed legacy games. Opening scenes and tablet controls were checked for all seven games in a browser, including solving an Atlas puzzle at 1024×600. Full game walkthroughs were not performed.

© Cravan Adventures. Published for downloading and playing; no license to redistribute or resell is granted.

## Preparing a Play release

See [Play billing setup](android/PLAY-BILLING-SETUP.md) for the approved pricing, product IDs, release configuration and payment test checklist. The pinned Gradle wrapper builds the production Android App Bundle. Set `JAVA_HOME`, `ANDROID_HOME`, `CRAVAN_UPLOAD_KEY` (an absolute private keystore path), `CRAVAN_UPLOAD_PASSWORD`, and `CRAVAN_PLAY_PUBLIC_KEY` through your local build environment, then run `python3 tools/build-play-release.py --output-dir /absolute/private-output-directory`. The keystore alias must be `cravan-upload`. Never commit the key or password. Release builds reject alternate shelf URLs and disable app/WebView debugging. `android/version.properties` is shared by Gradle and the Gradle-backed APK builder.

Use Play App Signing when creating the new Play app. The upload key is separate from the previous Galaxy development key. The Play-signed app cannot necessarily update a manually installed development build; preserve saves before any signing transition. Do not uninstall a testing copy merely to get past a signature mismatch.

For a device-only QA update that preserves the existing development signature, `tools/build-apk.py --release-mode` disables debugging while signing with the explicitly supplied development key. This is not the Play submission artifact.

The app includes an offline Privacy & support page with the operator details from https://www.cravan.com/privacy. Its Adventures-specific public URL, hosting/data-safety review, exact age bands, content rating, asset rights, listing images and Play testing/account requirements must still be completed before production submission. The signed 1.3.1 (30) bundle is live on the Play internal-test track; both USD 1.00 products are active and the owner-confirmed tester has license-test access. Galaxy installation and purchase testing remain pending. The app has not been released to production.

Ready game packs now include Fredoka and Nunito fonts with their SIL Open Font License files, so gameplay no longer contacts Google Fonts. Golden Crane pack 7, Moon Rescue pack 9 and Paper Peak pack 11 retain the same save locations.
