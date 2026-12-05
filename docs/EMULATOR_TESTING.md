# HateItOrRateIt — Emulator testing

Project-specific facts for the `emulator-testing` skill. Generic adb/uiautomator
technique lives in the skill itself, not here — this file is only what's true about
*this* app.

## Device facts

- Device: any phone AVD with an on-screen keyboard (`KeyboardInsetsE2ETest` fails if none appears).
  This machine's AVD and SDK path are in the gitignored `docs/machine.local.md`
- Package id(s): `com.grappim.hateitorrateit.fdroid.debug` (fdroid debug, used for day-to-day
  verification — no Firebase setup needed), `com.grappim.hateitorrateit.debug` (gplay debug)
- Activity: `com.grappim.hateitorrateit.ui.screens.main.MainActivity`
- Build + install: `./gradlew assembleFdroidDebug` then
  `adb -s emulator-5554 install -r app/build/outputs/apk/fdroid/debug/app-fdroid-debug.apk`

## App-specific gotchas

- **Seeding products without the UI.** The AVD image has no `sqlite3` binary. Launch the app
  once so Room creates `databases/hateitorrateit_debug.db`, `force-stop`, pull the `.db`,
  `-wal` and `-shm` via `adb exec-out run-as <pkg> cat databases/<file>`, insert rows on the
  host with Python's `sqlite3`, then `pragma wal_checkpoint(TRUNCATE)` +
  `pragma journal_mode=DELETE` and pipe the single `.db` back with
  `cat db | adb shell "run-as <pkg> sh -c 'cat > databases/hateitorrateit_debug.db && rm -f databases/hateitorrateit_debug.db-wal databases/hateitorrateit_debug.db-shm'"`.
  `products_table.createdDate` is `ISO_DATE_TIME` text (e.g. `2026-09-26T10:00:00+00:00`);
  only rows with `isCreated=1` appear on Home.
- **Home search field** is the `EditText` at bounds `[42,105][1038,269]`; results update on
  every keystroke, no submit needed.
- **Typing an apostrophe with `input text`**: `adb shell "input text \"Sam\\'s\""` types the
  backslash literally. Use `adb shell "input text 'Sam'\\''s'"` from the host shell instead.
- **Gboard opens during e2e tests** even with `show_ime_with_hard_keyboard=0`, and it reverts
  text the tests set through semantics actions. The investigation is in
  `docs/issues/2026-12-01-e2e-keyboard-flakiness.md`.
- **Looping one e2e test is much faster with `am instrument` than Gradle** (about 8 s per
  run instead of about 60 s). Install both APKs once, then for each run:
  `adb shell pm clear com.grappim.hateitorrateit.fdroid.debug` followed by
  `adb shell am instrument -w -e class com.grappim.hateitorrateit.e2e.ProductFlowsE2ETest#<test> com.grappim.hateitorrateit.tests/androidx.test.runner.AndroidJUnitRunner`.
  The `pm clear` stands in for the orchestrator's `clearPackageData`.
- **The Home "+" FAB has no `content-desc`**, so `ui.py tap` can't find it. Use the last
  `clickable="true"` node in a fresh dump.
- **Adaptive checks (foldable/tablet)**: the process and AVDs used are in
  `docs/issues/2026-12-04-play-adaptive-tier3.md` ("Device results"). Settings, Interface and
  Backup clip in short windows, so use folded landscape or a small freeform window to reproduce.
