# V2 current handoff

V2 source at remote `main` commit `efc0ae847ed58ef0e0aa673fe06319f9d31d9942` has now passed the requested build, copy, install, and launch checks on 2026-12-08. The checkout is `C:\Github\Hide-and-Beep`.

## Reproduce

- Run `Build_APK.bat` on Windows with JDK 17+, Android SDK API 37.2, and H: Google Drive mounted.
- It runs `:app:testDebugUnitTest`, `:app:lintDebug`, and `:app:assembleDebug` using Gradle 9.6.0.
- APK: `H:\My Drive\Android Builds\Hide-and-Beep\HideAndBeep.apk`.
- Install/update while preserving app data: `adb install -r "H:\My Drive\Android Builds\Hide-and-Beep\HideAndBeep.apk"`.

## Latest qualification

- Build entrypoint: PASS; APK copied to the path above.
- Unit tests: PASS, 10 total (MatchTest 3, SynthesisTest 7), 0 failures/errors.
- Android lint: PASS (`:app:lintDebug`). Compilation has deprecated API and unused-result warnings.
- Galaxy S23 (`SM-S911U`, Android 17 / API 37): `adb install -r` PASS; launcher dispatch PASS; `MainActivity` observed resumed and focused. One post-launch screenshot was visually inspected; the Players screen rendered and stored app content remained after update.
- APK SHA-256: `24d912f901b64fcf2e01edff72bb86efc7389f78727a6c1c596f10f1e907b00f`.
- Debug signing uses the existing host debug keystore; release signing is not configured.

## Remaining qualification

This pass was scoped to build, test, copy, install, and launch. It did not exercise the V2 four-player match workflow, scoring and rotation, skipped rounds/history, photo picker/camera/crop, sound preview and timing, large-font/landscape layout, screen-off audio/directionality, OLED visibility, or brightness/system-bar restoration. These remain for family playtesting or a later focused qualification. AndroidTestBench emulator discovery remains unavailable because the installed CLI reported the emulator tool missing from `C:\Android`; the connected Galaxy S23 was used for this requested install check.
