# Cravan Adventures

The main Cravan Adventures Android app currently offers three ready games. Golden Crane downloads automatically on the first online library visit; Moon Rescue and Paper Peak are optional downloads. Installed games work offline. Cancelling, removing, or finishing the starter download prevents future automatic attempts; it can still be downloaded manually. Each game can be updated or removed independently. Removing a pack keeps its WebView saved progress and device-local ratings; clearing the main app's data or uninstalling it removes those saves.

## Download for Galaxy tablets

**[Download the Galaxy APK · 5.6 MB](https://github.com/1navarc/cravan-adventures/releases/download/v1.1.3-tablet/Cravan-Adventures-Galaxy.apk)** · [Release details and installation instructions](https://github.com/1navarc/cravan-adventures/releases/tag/v1.1.3-tablet)

Open the APK on your Galaxy and follow Android's installation prompts. Then open **Cravan Adventures**, let Golden Crane finish downloading, and tap **Play**. This is version 1.1.3-tablet (build 27), a signed development build installed and opened on a Samsung Galaxy Tab S7+ (SM-T970). Drag a finger left or right across the map to move it. Map scrolling keeps the artwork and masks together to avoid flicker on Galaxy WebView, and the arrows continue from the dragged position. Download buttons show each game’s size before downloading; updates and resumed downloads show the maximum remaining transfer size.

The Android app is in `android/`. It supports touch on tablets (including Samsung Galaxy tablets) and remote navigation on Android TV. Tablet games use a compact directional pad in the bottom-right corner: tap or hold an arrow to move, slide to change direction, and tap the central OK button to interact. Paper Trail map and exit icons sit in the bottom-left corner, alongside each game’s own touch interactions. The map icon opens the current adventure’s map when available; Exit returns to the library. Games use landscape presentation; the library also adapts to smaller and portrait windows.

## Games

- The Temple of the Golden Crane — automatic starter download (70 MB)
- Moon Rescue — optional download (65 MB)
- Paper Peak — optional download (65 MB)

The library lists only these three games, including when an older seven-game catalog is cached on the device.

Golden Crane v0.2 (pack 4) shows the repaired Rope Gap bridge once the rope is collected, including in existing saves. Use **Refresh library**, then **Update** on Golden Crane to get the game update; the main APK does not need reinstalling.

`catalog.json` describes the packs. Each `packs/<id>/manifest.txt` lists SHA-1 hashes and byte lengths. The downloader verifies every file before activating a pack, retains completed files when cancelled, reuses unchanged files during updates, and can recover the previous game after an interrupted update swap. Public downloads remain at `https://raw.githubusercontent.com/1navarc/cravan-adventures/main/`.

## Android build

Package: `com.cravan.adventures`, version code 27, version `1.1.3-tablet`. Minimum Android API 23; target API 34. The app uses the platform WebView and has no third-party Android dependencies. Keep Android System WebView up to date.

With Android SDK platform `android-37.0`, Build Tools 36.0.0, a Java 17+ JDK, and the existing private development signing key:

```sh
export ANDROID_HOME=/path/to/Android/sdk
export JAVA_HOME=/path/to/jdk
# Set CRAVAN_KEY_PASSWORD in the environment, without storing it in the repo.
python3 tools/build-apk.py --work /path/to/scratch/build \
  --output /path/to/Cravan-Adventures.apk --key /private/path/to/key.jks
```

This creates a signed **development APK** for sideload testing using official SDK tools. The signing key is not included. To update an existing installation while keeping its app data, use the same key. The Gradle project can also be opened in Android Studio; it uses AGP 9.5.1. Pass `-PsigningKey=/private/path/to/key.jks` for the existing development key. A Play Store release, release signing setup, and target-SDK modernization are separate work.

## Checks

```sh
npm ci
npm test
mkdir -p /path/to/scratch/java-tests
javac -d /path/to/scratch/java-tests \
  android/app/src/main/java/com/cravan/adventures/PackStore.java \
  android/app/src/main/java/com/cravan/adventures/HtmlCompatibility.java \
  android/tests/PackStoreTest.java android/tests/HtmlCompatibilityTest.java \
  android/tests/LiveDownloadTest.java
java -cp /path/to/scratch/java-tests PackStoreTest "$PWD"
java -cp /path/to/scratch/java-tests HtmlCompatibilityTest "$PWD" /path/to/scratch/repaired-html
java -cp /path/to/scratch/java-tests LiveDownloadTest
```

The Java checks exercise real pack downloads, corruption rejection, cancellation/resume, update reuse, interruption recovery, removal, and all seven manifests. The library interaction suite covers the three-game allowlist, old cached catalogs, one-time starter downloads, offline state, download progress, cancellation, removal, ratings, and invalid catalogs. Map animation tests cover dragging, edge limits, cancelled gestures, smooth retargeting, and reduced motion.

For browser layout/gameplay checks, run:

```sh
CRAVAN_COMPAT_DIR=/path/to/scratch/repaired-html python3 android/tests/preview-server.py
# In another terminal, after installing Playwright Chromium:
npm run test:games
npm run test:maps
npm run test:bridge
```

Map checks can also be run in a browser at `http://127.0.0.1:8766/android/tests/tablet-map-check.html`; the three available games are checked for opening, scrolling, dragging, and keeping arrow controls synchronized.

The bridge regression at `http://127.0.0.1:8766/android/tests/golden-crane-bridge-check.html` checks blocked crossing without rope, pickup during play, existing saves, returning over the bridge, and a fresh adventure.

The preview at `http://127.0.0.1:8766/library` uses a storage test double. It is not evidence of native Android downloads. The game preview uses the real game files and the same compatibility-adjusted HTML produced by the Java app code. The Android shell repairs misplaced finale rating hooks in four older packs while serving them; downloaded files and their hashes remain unchanged.

Installation, library display, directional-pad taps/holds/slides, Map and Exit, and scrolling in both directions were verified on a physical Galaxy tablet. A recording of Paper Peak reproduced the map-layer flash before the fix and showed stable layers after it. Further physical-device testing is still needed for WebView audio, Android Back/gesture navigation, background lifecycle, and any import from separately installed legacy games. Opening scenes and tablet controls were checked for all seven games in a browser, including solving an Atlas puzzle at 1024×600. Full game walkthroughs were not performed.

© Cravan Adventures. Published for downloading and playing; no license to redistribute or resell is granted.
