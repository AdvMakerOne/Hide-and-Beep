# Hide & Beep

Offline family audio scavenger hunt. Play screen with countdown, interval, hiding delay and screen mode; Sound Lab with preview and adjustable sound. Build on Windows using `Build_APK.bat` (JDK 17+, Android SDK API 37.2). The entrypoint runs unit tests, Android lint, and assembles a debug APK at `H:\My Drive\Android Builds\Hide-and-Beep\HideAndBeep.apk`. Debug signing uses the host debug keystore; keep that keystore to install updates over existing app data. Screen-off behavior still needs dedicated device qualification; see `docs/CURRENT_HANDOFF.md`.

Playtest update: enter a player or team name, start a hunt, tap Found It, and compare saved best times in Scoreboard. Sound Lab includes three cadence trends and optional ±15% timing variation. Dark mode is the default for new installations.

API 37.2 compile and API 37 target; saved roster and audio error handling.

Launcher icon: adaptive radar mark with monochrome themed layer. Default dim-awake hunt. Build, lint, unit tests and Galaxy S23 install/launch verified 2026-12-08.
