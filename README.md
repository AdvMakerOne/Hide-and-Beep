# Hide & Beep

Offline Android family scavenger hunt. Add 2–12 players, select game length and start. Each player hides in rotation (or choose a dedicated hider); the other players tap their own avatar when they find the device. One point per find; fastest find breaks a tie. Players can choose presets or crop a camera/gallery image. Local-only photos and scores; no network. Settings and advanced sound tuning are separate from play.

Windows build: `Build_APK.bat`, verified toolchain retained from previous version; output `H:\My Drive\Android Builds\Hide-and-Beep\HideAndBeep.apk`. V2 passed unit tests, lint, APK build, S23 install and launch on 2026-12-08. Full match/gameplay and screen-off behavior remain unqualified; see docs/CURRENT_HANDOFF.md.

Locator pulse is the default (700–6000 Hz filtered noise, 3 short pulses); app volume defaults to 80% on fresh installs; existing saved volume is preserved, with conservative RMS leveling and soft peak limiting. Phone media volume is independent and remains user controlled.

Clue starting interval is bounded to 10–300 seconds, including 5-minute hunts. The default Faster cadence gradually reduces the interval based on elapsed active hunt time relative to the starting interval (full progression after eight starting intervals); Steady and Slower are also available, with Gentle/Normal/Strong intensity. Changes persist between games. Faster cadence has a 10-second floor and all modes protect against overlapping clue sounds. Hiding delay 0–120 seconds; sound details remain under advanced settings.

Default OLED stealth hunt: pure black, dimmed faces and text, large invisible tap targets, transient system bars. Normal brightness is optional. Brightness is restored outside active hunts.

Playtest feedback update: high-contrast normal text, 10% default adjustable stealth brightness (5–30%) with preview, natural-color dimmed faces, “I'm Done Hiding!” and Start countdown wording, automatic/manual/dedicated hider modes, temporary participation selection. Saved player photos and existing match/history data are retained. Manual mode uses the chosen game length and permits choosing any participating player each round.

0.3.2: explicit turns per player (rotation) or rounds (manual/dedicated), remembered independently. Finish game saves partial matches; competitive results use earliest equal completed hiding counts, dedicated hider counts all completed finds, skipped rounds excluded from scoring opportunities. Casual unbalanced games retain finds without competitive winner. Full final standings and podium; tied players share placement. Discard is explicit. All round records retained.

0.3.4: portrait game activity, mandatory awake OLED-black hunts, visible low-luminance player cards matching tap areas, winner correction on round/final/history screens with original time and search opportunity preserved, and deterministic clue intervals (10% of original interval per completed clue interval, 10s floor subject to non-overlap). Removed screen-mode and timing randomization settings; brightness remains adjustable. Existing saved photos, settings, scores and match history retained.

Latest cadence update: Settings → Clue timing now offers Get faster (default), Stay the same or Get slower, plus Gentle/Normal/Strong intensity. It scales with elapsed active hunt time and the chosen starting interval (10–300s) rather than an absolute per-clue step, allowing 5-minute starting intervals without abrupt transitions. No game-duration timer is required; each hunt ends when found. The change is source-committed but still requires a local Android build and device playtest.
