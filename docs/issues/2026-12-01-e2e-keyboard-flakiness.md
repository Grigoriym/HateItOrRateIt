# 2026-12-01 — E2E suite is flaky on `Pixel_10a` (API 37)

**Status:** Done
**Link:** formerly entry 1 of `docs/revisit.md`   **Updated:** 2026-12-02

## Report

`:app:connectedFdroidDebugAndroidTest` (8 tests) failed on most runs, with different tests failing
each time. Two shapes: a 10 s timeout waiting for "Home" after tapping Create, and "New shop" not
displayed in `editedProductShowsNewValues`. Suspected causes were a missing wait, a lost tap, or slow
headless rendering. No root cause was known.

## Findings

Headless `Pixel_10a`, `-gpu swiftshader_indirect`, `dev` at `a468b69`.

1. **Reproduced.** Full suite: 1 of 4 runs failed (`searchShowsOnlyMatchingProducts`, "Home" timeout).
   `editedProductShowsNewValues` alone, with logging added: 4 failures in 45 runs.
2. The Gboard soft keyboard opens during the tests (`WindowInsets changed: ime:[0,0,0,883]`), although
   `show_ime_with_hard_keyboard` is `0`.
3. **Shape 2 is an overwritten edit, not a missing wait.** At failure, Details showed "New name"
   with "Old shop", with the keyboard already closed. Logging `setShop` showed the test writing
   `New shop`, then a second call writing `Old shop` from the keyboard's input connection
   (`LegacyTextInputMethodRequest…onEditCommands`), before Save.
4. **Shape 1 is a tap on a moving button.** `MainScreen`'s `Scaffold` uses `imePadding()`, so Create
   moves while the keyboard animates. With the keyboard forced to stay up (an experiment with
   `FLAG_ALT_FOCUSABLE_IM`), 26 of 60 runs of `searchShowsOnlyMatchingProducts` failed. The first
   failing run examined tapped bounds `0,0–1038,2170` while the button settled at y 1300–1410. In the
   failing baseline run the keyboard stayed up for the whole 10 s wait, which fits, but that run had
   no bounds logging, so for the unmodified suite this is inference.
5. **No app-side cause found.** A stress test (40 rounds of filling name and shop, 8 runs, 640 edits) counted
   edits the keyboard wrote back:

   | Variant | Keyboard writes |
   |---|---|
   | Current app | 137 |
   | Field text held synchronously in the composable | 162 |
   | `InterceptPlatformTextInput` in the test | 0 |

   Delivery of field text through `StateFlow` was suspected and is ruled out by the second row.

## Root cause

The E2E tests change text through semantics actions and tap by coordinates while a real Gboard is
attached. Gboard does not know about programmatic edits and can write its own older copy back, and the
keyboard's appearance moves Create and Save (`imePadding()` in `MainScreen.kt`) while a tap is
computed. That Gboard re-commits its own copy is inferred from the overwrites, all of which restored
an older value; its internal behaviour was not read.

## Impact

Only the test suite is known to be affected. Users type through the keyboard itself, so the conflict is
not expected for them; that is inference, and typing through a real keyboard was not tested.

## Open questions

None that block the fix.

## Options

| Option | Pros | Cons |
|---|---|---|
| Wait for the keyboard to close before tapping | Keeps the keyboard in the tests | Does not stop the overwritten edits |
| `FLAG_ALT_FOCUSABLE_IM` on the window | One line | Tried: keyboard stays up and lost taps get worse |
| Disable the keyboard on the device | No test code | Changes a shared emulator; easy to forget |
| **`InterceptPlatformTextInput` (chosen)** | Official Compose API; 0 overwrites; buttons stop moving | Tests set their own content, so they skip `MainActivity.setContent` (theme wiring only); keyboard insets need their own test (added) |
| Raise the timeout | Trivial | Does not address either cause |

## Decision

The user asked to investigate and implement whatever is needed (2026-12-01). Fixed in the tests;
production code is unchanged.

## What landed

`AppRobot.launchWithoutSoftKeyboard()`, called from `@Before` in `ProductFlowsE2ETest`. It re-sets
`MainActivity`'s content to `MainScreen` inside `InterceptPlatformTextInput`.

Verification:

- `editedProductShowsNewValues` and `searchShowsOnlyMatchingProducts`: 60/60 each, no keyboard writes,
  `ime=0` throughout, Create and Save at fixed bounds. This was with the same temporary logging.
- Full suite through Gradle, final code without logging: 8 of 8 runs passed 8/8 (before the fix: 3 of 4).

Follow-up (2026-12-02): the interceptor removed incidental keyboard exposure, though no test had
asserted keyboard behaviour. `KeyboardInsetsE2ETest.createButtonStaysAboveSoftKeyboard` now checks it
directly, with the real keyboard. It focuses Name, waits until the keyboard height is non-zero and
unchanged for 3 samples 150 ms apart (`AppRobot.waitForSoftKeyboardSettled`), then asserts Create's
bottom is at or above the keyboard's top. It edits no text and taps nothing while the keyboard is up.
If the keyboard never appears it fails with that message instead of skipping.

- Fails with `imePadding()` removed from `MainScreen.kt`: "Create bottom 2319.0 is below the keyboard top 1541.0"
- 60/60 passes in a loop; full suite (9 tests) 5 of 5 runs passed 9/9
