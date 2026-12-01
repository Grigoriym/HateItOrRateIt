# Revisit

Known problems and follow-ups that are not being worked on yet. Remove an entry when it is fixed.

| # | What | Size | Details |
|---|---|---|---|
| 1 | E2E suite is flaky on `Pixel_10a` (API 37) | unknown | this file |

---

## 1. E2E suite is flaky on `Pixel_10a` (API 37)

**Seen (2026-12-01):** `:app:connectedFdroidDebugAndroidTest`, 8 tests, run while checking #436.
Headless emulator, `-gpu swiftshader_indirect`, throwaway debug key.

| Commit | Run | Passed | Failed tests |
|---|---|---|---|
| `c3b0487` (#436) | 1 | 7/8 | `searchShowsOnlyMatchingProducts` |
| `c3b0487` (#436) | 2 | 8/8 | none |
| `c3b0487` (#436) | 3 | 7/8 | `editedProductShowsNewValues` |
| `d6c2a0f` (`dev`) | 1 | 6/8 | `deletedProductDisappearsFromHome`, `editedProductShowsNewValues` |
| `d6c2a0f` (`dev`) | 2 | 6/8 | `deletedProductDisappearsFromHome`, `searchWithApostropheDoesNotCrash` |

`dev` fails without #436's change, so that change is not needed to trigger the failures.

**Two failure shapes:**

1. `ComposeTimeoutException`: no node with the text "Home" within `TIMEOUT_MS` (10 s), in
   `searchShowsOnlyMatchingProducts`, `deletedProductDisappearsFromHome` and
   `searchWithApostropheDoesNotCrash`. In the one stack trace read in full
   (`searchShowsOnlyMatchingProducts`), it is the `waitForHome()` at `AppRobot.kt:59`, after tapping
   Create in `createProduct`.
2. `AssertionError`: "New shop" is not displayed, in `editedProductShowsNewValues`. The test waits for
   "New name" (`ProductFlowsE2ETest.kt:52`), then asserts "New shop" on the next line without waiting.

**Cause:** not investigated. Guesses to check first:

- Shape 2 may be a missing wait for "New shop".
- Shape 1 may be a lost or ignored tap on Create, or slow headless rendering. Compare with a windowed
  emulator and with another AVD before changing the timeout.

**Why it matters:** the E2E gate in `CLAUDE.md` needs every test to pass before a PR, and a different
test fails from run to run.

**Done when:** the full suite passes several times in a row on `Pixel_10a`.
