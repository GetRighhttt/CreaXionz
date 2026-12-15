# Changelog

## iOS 1.0.3 (6) — Waiting for Review

- Upload one iOS/iPadOS build for iPhone, iPad and Apple silicon Macs. Candidate checks passed, review metadata/media are saved, and App Store Connect shows Waiting for Review.
- Improve magnified drawing with panning, Hand, zoom controls and Fit, while keeping full-document PNG export independent of the viewport.
- Preserve custom wide colors and fix the custom-color conversion crash. Migrate saved colors and export profiled 16-bit Display P3 PNGs.

## Unreleased source changes

Android changes in this section remain unreleased on Android.

- Migrate Android controls and dialogs to Jetpack Compose with typed editor actions, explicit output phases, and injected platform services.
- Render Android PNGs from a fixed document snapshot instead of capturing and temporarily resetting the live view. Fit whole photos and preserve explicit eraser intent.
- Defer Android Fill until a validated single-pointer tap ends, preventing pinch from committing a fill. Add editor state tests and compiled device checks. [Migration scope and pending device verification](docs/android-compose-migration.md).

- Add Apple microscope zoom and panning with Hand, temporary Space navigation, Fit, zoom controls, and accessible directional navigation.
- Keep a fixed drawing canvas and fit the complete background photo. Export the full drawing independently of zoom, pan, or window size.
- Prevent pinch/pan from leaving accidental strokes or triggering Fill, including uneven finger lifts. [Microscope verification](docs/microscope-verification/2026-12-14/README.md).

- Preserve extended sRGB color values in the shared drawing engine, including explicit eraser intent and full color through undo and redo.
- Preserve wide colors on Apple canvases and in profiled 16-bit Display P3 PNG exports. Migrate saved Apple swatches from the previous integer format.
- Prevent the Mac custom-color conversion crash and keep the Blend label readable at the default size. [Apple verification](docs/color-verification/2026-12-14/README.md).

- Add fine and large brush sizes, custom saved colors, color blending, and pinch zoom on iOS and Android.
- Add an eraser with five independent sizes and undo and redo support.
- Add a canvas Fill tool that reveals the selected background color from the tap point and asks whether to replace or keep a background photo.
- Let people remove a background fill and return to the paper color without clearing strokes or a photo.
- Add a hide and show control for the editor chrome while keeping the canvas geometry stable.
- Record the December 13 implementation window in [the work log](docs/work-log.md).

## iOS 1.0.1 (3)

- Replace the app icon with a square crop of a drawing made in CreaXionz.

## iOS 1.0 (2)

- Show a first-launch welcome with a blank canvas and an offline sample photo.
- Remember welcome completion on the device.
- Declare the app's local preference access in the iOS privacy manifest.
