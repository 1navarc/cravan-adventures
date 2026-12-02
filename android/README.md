# Cravan Adventures Android launcher

This is the main game library for tablets and Android TV. Build, test, and installation details are in the repository's root README.

The APK contains the library, covers, ratings UI, and tablet compatibility code. Game files are downloaded into the app's private `files/shelf/packs/<id>/files` folders. Their locations and the package name remain stable, preserving existing WebView localStorage through game removals and redownloads.

The launcher retains the original import flow for separately installed Moonglow, Wild Signal preview, and Atlas apps. Companion apps must support the local progress export action. The launcher stores the exported backup before allowing removal, and Android still presents its own separate-app uninstall confirmation. This legacy migration needs validation on the user's device.

Tablet control bar: Library returns immediately to the game list. Menu uses the game's Back behavior. Arrows and OK provide controls for directional movement, dialogue, menus, and puzzles. Android TV keeps remote navigation and long-press Back to return to the library.

Downloads run while the app process is alive; completed files are reusable after interruption. Keeping the app open is recommended during large downloads. No account, analytics, or cloud-save service is involved.
