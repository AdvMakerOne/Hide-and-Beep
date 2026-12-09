# Hide & Beep

Offline family audio scavenger hunt. Play screen with countdown, interval, hiding delay and screen mode; Sound Lab with preview and adjustable sound. Build on Windows using `Build_APK.bat` (JDK 17+, Android SDK 37, H: drive). Copies a debug-signed APK to `H:\HideAndBeep.apk` after unit tests and build succeed. Keep the same host debug keystore for updates. Screen-off behavior requires device qualification; see docs/CURRENT_HANDOFF.md. Source-only initial implementation, not yet compiled or released.

Playtest update: enter a player or team name, start a hunt, tap Found It, and compare saved best times in Scoreboard. Sound Lab includes three cadence trends and optional ±15% timing variation. Dark mode is the default for new installations.

API 37 compile and target; saved roster and audio error handling. Build remains unexecuted.

Launcher icon: adaptive radar mark with monochrome themed layer. Default dim-awake hunt. Local build/device qualification pending.
