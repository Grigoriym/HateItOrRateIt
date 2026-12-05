# Revisit

Known problems and follow-ups that are not being worked on yet. Remove an entry when it is fixed.

## 1. Google Play adaptive quality, Tier 3 (April 2027)

Starting April 2027, Play blocks publishing and updates for apps below Tier 3 "Adaptive ready".
Listings will also need 3 foldable screenshots. Only the `gplay` flavor is affected. targetSdk is
already 37, so the August 2027 target is met.

A code audit and an emulator run (Pixel 9 Pro Fold and Pixel Tablet AVDs) found that the app
already fills the display with no letterboxing, and scroll position and typed text survive. There
are two blockers, both confirmed on device:
- The Settings screens use `.scrollable()`, which doesn't move content. In short windows, About,
  the Light/Dark theme options and Backup's Import button can't be reached.
- The pending camera capture is held in a plain `remember`. Folding or rotating during a capture
  crashes the app with `IllegalStateException: Cannot get mimeType`.

Findings, device results and a fix plan in 4 parts (about 1 day for Tier 3) are in
[`docs/issues/2026-12-04-play-adaptive-tier3.md`](issues/2026-12-04-play-adaptive-tier3.md).

**Trigger:** before April 2027. Any Play release after that date is blocked until Tier 3 passes.
