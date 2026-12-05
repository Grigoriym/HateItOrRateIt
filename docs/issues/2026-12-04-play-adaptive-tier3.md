# Google Play adaptive quality: Tier 3 audit (code only)

Date: 2026-12-04. Code audit, then an emulator run on a foldable and a tablet AVD (see "Device results").

## What Play requires

From the [Play post](https://developer.android.com/blog/posts/google-play-adaptive-quality-standards)
(2026-11-18) and the
[Tier 3 checklist](https://developer.android.com/docs/quality-guidelines/adaptive-app-quality/tier-3):

- **From April 2027, Tier 3 "Adaptive ready" is mandatory.** Apps below it can't publish or update
  on Play. Existing, un-updated apps stay downloadable.
- **3 foldable screenshots** are required on any listing update from April 2027, in addition to the
  2 phone ones: an unfolded 1:1 (or 4:3) inner-display shot plus a folded 10:16 portrait shot.
- **Target API 37** from August 2027.
- Tier 2 and Tier 1 are optional for now and only affect badging.
- Only the `gplay` flavor is affected. F-Droid doesn't use Play.

Tier 3 guidelines (the page has no exemptions list):

| Guideline | What it means here |
|---|---|
| Config_Changes | Fill the window with no letterboxing or compat mode, and no content overflow. Keep scroll position, typed text and keyboard state across rotation, fold/unfold and resize |
| Config_Combinations | Same checks for combined changes, e.g. resize then rotate |
| Multi-Window_Functionality | Fully usable at every split-screen and desktop window size |
| Multi-Resume | Keep updating the UI while unfocused, and release and reacquire camera/mic. Mostly N/A here |
| Camera_Preview / Media_Projection | N/A: the app uses the system camera through `TakePicture()` and has no in-app preview or projection |
| Keyboard_Input | External keyboard typing works, and switching between hardware and soft keyboards needs no relaunch |
| Mouse_Trackpad_Basic | Click, select and scroll with a mouse or trackpad |
| Stylus_Basic / Stylus_Text_Input | Stylus works like touch. Handwriting into text fields works on API 34+ |

The test device must be sw ≥ 600dp on API 31+, and must include the **Foldable 1:1** and
**Foldable 4:3** emulators.

## What already passes (from code, confirmed on device below)

- **targetSdk 37 and compileSdk 37** (`gradle/libs.versions.toml:5-8`), so the August 2027 target
  is already met. At targetSdk 36+ the system ignores orientation, resizability and aspect-ratio
  restrictions on large screens anyway.
- **No letterboxing triggers in any manifest.** The single activity
  (`app/src/main/AndroidManifest.xml:51-60`) has no `screenOrientation`, `resizeableActivity`,
  `maxAspectRatio`/`minAspectRatio` or `configChanges`. The gplay overlay
  (`app/src/gplay/AndroidManifest.xml`) only sets the label and Firebase meta-data. There is no
  `requestedOrientation` call anywhere in the code.
- **Edge-to-edge** (`MainActivity.kt:35`) with `adjustResize`, Material3 NoActionBar themes, and no
  floating or fixed-size window theme.
- **Config changes recreate the activity, and screen state lives in Hilt ViewModels.** Text input
  is held in ViewModel state, not in composable state: the Home search query (`HomeViewModel.kt:84`)
  and the ProductManager fields. Nav args come from `SavedStateHandle` (`DetailsViewModel.kt:38`,
  `ProductManagerViewModel.kt:53`, `ProductImageViewModel.kt:21`). Typed text should survive
  rotation and resize. Process death is not part of Tier 3.
- **Scroll and pager state is saveable.** `rememberScrollState` (`DetailsScreen.kt:200`,
  `ProductManagerScreen.kt:177`), the default `LazyListState` (`HomeScreen.kt:95`) and
  `rememberPagerState` (`DetailsScreen.kt:244`, `ProductManagerScreen.kt:258`) all use
  `rememberSaveable` internally.
- **Dialog visibility** (the ProductManager discard dialog) lives in the ViewModel.
- **No media playback, in-app camera preview, or media projection**, so those guidelines are N/A.
- **Keyboard, mouse and stylus input** come from stock Compose `TextField`, `clickable` and
  scrolling. These should pass by default, but need a device check.

## Gaps

### 1. Settings screens don't scroll, so content overflows: blocker, confirmed on device

These screens use `Modifier.scrollable(rememberScrollState(), Vertical)`. That modifier only
detects drag gestures and never moves the content, so the column is clipped and the lower items
can't be reached when the window is short:

- `feature/settings/ui/.../screen/SettingsScreen.kt:97`
- `feature/settings/ui/.../screen/interfacescreen/SettingsInterfaceScreen.kt:79`
- `feature/settings/ui/.../screen/database/SettingsDatabaseScreen.kt:80`
- `feature/settings/ui/.../screen/analytics/SettingsAnalyticsScreen.kt:71`
- `feature/settings/ui/.../screen/product/SettingsProductScreen.kt:69`

`SettingsBackupScreen.kt` and `SettingsAboutScreen.kt` have no scroll container at all.

On the device (folded cover screen in landscape, and a small freeform window on the tablet):

- **Settings:** only Product, Database, Backup & Export and part of Interface are visible. About
  can't be reached. On gplay the extra Analytics row pushes it down further.
- **Interface:** only "System Default" is visible. The Light and Dark options can't be reached.
- **Backup & Export:** the Import Data button is below the fold, so a backup can't be restored.

Swiping does nothing on any of them. This fails "content does not overflow" and
Multi-Window_Functionality. It is also a phone-landscape bug today.

### 2. Camera capture crashes the app after a fold or rotation: blocker, confirmed on device

`ProductManagerScreen.kt:144` holds the pending `CameraTakePictureData` (URI and file) in a plain
`remember`. The system camera runs on top, so a fold, unfold or rotation recreates `MainActivity`
and resets that value to `CameraTakePictureData.empty()`. The `TakePicture` result then calls
`onAddCameraPictureClicked` with `Uri.EMPTY` (`ProductManagerScreen.kt:157-163`).

Reproduced on the foldable: open ProductManager folded, tap Camera, unfold, take the photo, tap
Done. The app **crashes**:

```
java.lang.IllegalStateException: Cannot get mimeType from
  at ...FileInfoRetrieverImpl.getMimeType(FileInfoRetrieverImpl.kt:46)
  at ...FileUriManagerImpl.getFileDataFromCameraPicture(FileUriManagerImpl.kt:62)
  at ...ProductManagerViewModel$addCameraPicture$1.invokeSuspend(ProductManagerViewModel.kt:196)
  at ...ProductManagerScreenKt.ProductManagerContent$lambda$4$0(ProductManagerScreen.kt:162)
```

The form the user was filling in is lost with it. The control run, the same steps with no fold,
added the photo normally. The same crash should also follow process death while the camera is open.

### 3. Minor state resets (not blockers)

- **Focus is not restored.** After a rotation or fold, the ProductManager form keeps its text, but
  focus moves off the field that had it. The keyboard stays up. Tier 3 asks for "keyboard state
  restored", so this is borderline.
- **Image zoom and pan** reset on rotation: `ProductImageScreen.kt:81-85` uses `remember`. Found in
  code, not tested on device.
- **The theme dropdown** closes on rotation: `SettingsInterfaceScreen.kt:114` uses `remember`.
  Found in code, not tested on device.
- **gplay only:** `checkForAppUpdates()` runs in `onCreate` (`MainActivity.kt:36`), so it runs again
  on every rotation or resize. It can't be tested on an emulator without Play. The "update
  downloaded" snackbar is re-emitted in `onResume` (`PlayStoreAppUpdateCheckerImpl.kt:65`), so it
  survives.

### 4. No adaptive layouts (Tier 2, not Tier 3, but it affects the screenshots)

There are no window size classes, no `material3-adaptive` dependency, and no
`NavigationSuiteScaffold` or list-detail layout. On the tablet and the unfolded foldable, every
screen stretches to full width:

- The search field and the 200dp product cards (`HomeScreen.kt:165`) span about 2000px.
- The bottom bar has two items about 1000px apart.
- The ProductManager image card is fixed at 350×300dp (`ProductManagerScreen.kt:285`) and sits
  left of centre.

None of this fails Tier 3. It does mean the 3 required foldable screenshots will show a stretched
phone UI.

## Device results

AVDs:
- `Pixel_9_Pro_Fold`: API 36, inner display 2076×2152 (about 1:1), plus the cover display.
- `Pixel_Tablet`: API 36, 2560×1600.

Both were reused from other sessions, then reset and shut down afterwards. The app was the
`fdroidDebug` build, seeded with 25 products. The layout and state code is the same in gplay; only
the Analytics row and in-app update differ.

| Check | Result |
|---|---|
| Fills the display, no letterbox (fold inner and cover, tablet landscape and portrait, split screen, freeform) | ✅ |
| Home scroll position across tablet rotation, fold, and freeform resize down and back | ✅ |
| Home search text across rotation and freeform resize | ✅ |
| Details scroll position (long description) across rotation | ✅ |
| ProductManager typed text across rotation, then fold | ✅ text kept; ⚠️ focus moves (gap 3) |
| ProductManager in a 550×325dp window: form scrolls, Create button reachable, text survives resize | ✅ |
| Split screen with another app | ✅ fills its half |
| Settings, Interface and Backup in a short window | ❌ gap 1 |
| Camera capture with a fold during capture | ❌ crash, gap 2 |
| Camera capture with no config change (control) | ✅ |
| Mouse: click Back, dialog button and filter chip, and wheel-scroll the list | ✅ |
| Typing through key events (the hardware-keyboard path) and through Gboard | ✅ |

Not done:
- Desktop-mode minimize/restore.
- Hot-plugging a keyboard (switching between hardware and soft keyboards).
- Stylus and handwriting.
- The image viewer.
- A 4:3 foldable. Only the 1:1 Pixel 9 Pro Fold exists here.
- The split-divider drag. `input draganddrop` didn't move it, so `am task resize` was used for
  resize instead.

## Fix plan

Each part can be built and tested on its own and fits in one small PR. Parts 1 and 2 are the Tier 3
blockers, part 3 is polish, and part 4 is release work.

**Part 1: make the Settings screens scroll** (gap 1)
- Replace `.scrollable(rememberScrollState(), Vertical)` with `.verticalScroll(rememberScrollState())`
  on the 5 screens above. Add `verticalScroll` to `SettingsBackupScreen` and
  `SettingsAboutScreen`.
- Test with a Compose UI test, or an e2e test in `app/src/androidTest/.../e2e/` that sets a short
  window or landscape, opens Settings, `performScrollTo()` on About, then on Backup → Import Data,
  and asserts each is displayed. Recheck on device: folded landscape and a small freeform window.
- Size: about 1–2 hours.

**Part 2: keep the pending camera capture across recreation** (gap 2)
- Move the pending `CameraTakePictureData` into `ProductManagerViewModel`. Save its URI and file
  path in `SavedStateHandle` before launching the camera, and read them back in the result. The
  composable stops holding it.
- Also make the result path fail safe: ignore a result whose pending capture is empty or missing,
  instead of letting `FileInfoRetrieverImpl.getMimeType` throw.
- Tests:
  - JVM unit tests in `ProductManagerViewModelDraftTest`/`EditTest`. A pending capture survives a
    new ViewModel built from the same `SavedStateHandle`, and an empty capture doesn't crash.
  - A device recheck of the fold-during-capture repro.
  - Optionally an e2e test: stub the camera intent with Espresso-Intents, recreate the activity
    while it is pending, and assert one image was added.
- Size: about half a day.

**Part 3: polish state restoration** (gap 3, optional for Tier 3)
- `rememberSaveable` for the zoom and pan in `ProductImageScreen`, and for the dropdown
  `expanded` flag.
- Restore focus on ProductManager: keep the focused field in `rememberSaveable` and use a
  `FocusRequester` per field.
- gplay: only call `checkForAppUpdates()` when `savedInstanceState == null`.
- Test each one by rotating on device. The update check is a unit test on `MainViewModel` if the
  call moves there.
- Size: about 2–3 hours.

**Part 4: Play listing assets** (needed by April 2027)
- After parts 1 and 2, capture the foldable screenshots: unfolded inner display (1:1) and folded
  portrait (10:16). Create a 4:3 foldable AVD too if the 4:3 option is wanted. Upload them in Play
  Console.
- Size: about 1 hour.

**Later, optional (Tier 2 badge):** a list-detail layout for Home → Details, a navigation rail on
expanded widths, and width-capped forms and cards. This is the only part that makes the foldable
screenshots look native, and it takes several days.

## Rough size

Tier 3 compliance is about **1 day**: parts 1 and 2 plus a device recheck. Part 3 adds a few hours.
Part 4 is an hour of release work. Tier 2 is a separate project.
