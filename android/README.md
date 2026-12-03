# Cravan Adventures Android launcher

This is the main game library for tablets and Android TV. Build, test, and installation details are in the repository's root README.

The APK contains the library, covers, ratings UI, and tablet compatibility code. Game files are downloaded into the app's private `files/shelf/packs/<id>/files` folders. Their locations and the package name remain stable, preserving existing WebView localStorage through game removals and redownloads.

The three-game release does not inspect or uninstall other apps. Removing a game only deletes files inside this launcher. The WebView blocks network loads; catalog and pack downloads go through the native HTTPS downloader.

Tablet control bar: Library returns immediately to the game list. Menu uses the game's Back behavior. Arrows and OK provide controls for directional movement, dialogue, menus, and puzzles. Android TV keeps remote navigation and long-press Back to return to the library.

Downloads run while the app process is alive; completed files are reusable after interruption. Keeping the app open is recommended during large downloads. No Cravan account, analytics or cloud saves are involved. Google Play handles the optional one-time game purchases and restores them using the buying Play account. See [billing setup](PLAY-BILLING-SETUP.md).
