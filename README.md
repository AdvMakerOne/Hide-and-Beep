# Hide & Beep

Offline Android family scavenger hunt. Add 2–12 players, select game length and start. Each player hides in rotation (or choose a dedicated hider); the other players tap their own avatar when they find the device. One point per find; fastest find breaks a tie. Players can choose presets or crop a camera/gallery image. Local-only photos and scores; no network. Settings and advanced sound tuning are separate from play.

Windows build: `Build_APK.bat`, verified toolchain retained from previous version; output `H:\My Drive\Android Builds\Hide-and-Beep\HideAndBeep.apk`. V2 passed unit tests, lint, APK build, S23 install and launch on 2026-12-08. Full match/gameplay and screen-off behavior remain unqualified; see docs/CURRENT_HANDOFF.md.

Locator pulse is the default (700–6000 Hz filtered noise, 3 short pulses); app volume defaults to 80% on fresh installs; existing saved volume is preserved, with conservative RMS leveling and soft peak limiting. Phone media volume is independent and remains user controlled.

Clue interval is bounded to 10–120 seconds, with one-tap common durations. Adaptive/jitter timing respects those bounds, with non-overlap protection. Hiding delay 0–120 seconds; sound details remain under advanced settings.

Default OLED stealth hunt: pure black, dimmed faces and text, large invisible tap targets, transient system bars. Normal brightness is optional. Brightness is restored outside active hunts.
