# Shared color and Apple services verification

December 14, 2026. These checks cover the production shared color model and Apple integration, following the earlier [graphics prototype](../../color-prototype/2026-12-14/README.md).

## Implemented ownership

- `DrawingColor` is the immutable shared Kotlin domain value. Its finite floating-point RGB components always mean extended sRGB; alpha is separate and constrained to 0...1. Strokes retain that value and explicit eraser intent through undo and redo.
- `DrawingColorValue` is the native Swift value snapshot used in presentation, persistence, and export tasks. `AppleColorService` maps between native, shared, and Core Graphics values. The ViewModel owns picker actions and swatch selection.
- `SavedBrushColorsStore` writes a versioned extended-sRGB record, migrates previous sRGB integer swatches, and retains the original key. Invalid records are rejected; failed writes preserve the previous data. Corrupt or unrecognized new records fall back to legacy swatches without being overwritten by loading.
- `AppleDrawingStrokeMapper` converts shared paths and full colors into immutable render snapshots.
- `AppleDrawingRenderer` composes strokes, fills, and photos in an explicit Display P3 context. The view caches 8-bit P3 display images, including the previous fill image during the reveal. Exports use 16-bit components. Preview precision and export precision differ; their color-space interpretation is the same.
- `AppleDrawingExportService` owns PNG encoding for both Save and Share, propagates cancellation to its worker, and reports invalid geometry/allocation/encoding failures. Bitmap dimensions are limited to 8192 on either axis and 16 megapixels total to bound memory allocation.
- Android source and rendering were not adapted. Existing callers retain their integer API through an explicitly lossy sRGB compatibility adapter. That adapter is not the future Android wide-color implementation.

## Automated and device checks

| Check | Result |
| --- | --- |
| `:shared:testAndroidHostTest` | 9 current tests passed, including 4 new color tests. Checks extended-color history, explicit erasing, transparent paint, legacy ARGB round trips, and invalid values. |
| Production iOS Debug build | Passed with the new Kotlin framework and Swift services. |
| Production iOS Release build | Passed with Xcode 27.2, unsigned compilation. This is not an uploaded release archive. |
| Physical iPhone 17 Pro, iOS 27.3 | Separate QA app built from production sources passed migration, swatch reload, invalid-save recovery, picker conversion, fill/brush/history, P3 PNG pixels/profile/precision, blending, erasing, top-origin coordinates, photo orientation, export state, and cancellation checks. [Final report](iphone-report.txt). |
| Apple silicon MacBook Air, macOS 27.2.1 (26B131) | Same production-code checks passed in the iOS-on-Mac runtime. The runtime identifies itself as iPad/iOS 27.2; this is not a native macOS or Catalyst build. |

The standalone verification target uses bundle ID `com.stefan.creaxionz.applecolorchecks` and isolated test preferences. It does not replace the installed CreaXionz app. The final iPhone run includes the extracted stroke mapper and bitmap-dimension helper. The observed Mac walkthrough used the equivalent implementation immediately before those responsibility-only extractions.

## Mac editor walkthrough

The production editor was opened inside the separate QA app. Mouse actions selected Green and Fill, applied a background, changed to Red and filled again, selected Blue and Brush, and drew a stroke. Undo removed the stroke and Redo restored it. Blend switched on and a crossing stroke was visibly translucent.

Save opened the normal save dialog, wrote `CreaXionz-Mac-Color-QA.png`, and showed **Drawing saved**. The saved file is 2612 × 1944, 16 bits per component, with a Display P3 profile, independently checked with `sips`. [Saved drawing](mac-ui-export.png). Share opened the system panel with a prepared PNG; no recipient or external destination was selected.

The Blend control previously wrapped its label at the default Mac text size. Changing the fixed 56-point frame to a minimum of 72 points made the complete label fit on one line; the updated control was exercised in the walkthrough. Larger accessibility text can still wrap.

The native custom-color panel was not sufficiently exposed to automation. Stefan manually verified choosing a vivid custom color, filling, switching to Brush, and drawing; he confirmed that the color stayed correct and no crash occurred.

## Limits and next stage

This verifies SDR colors representable in Display P3, with extended sRGB storage. Output remains bounded by P3 and the viewing device. HDR, CMYK print workflows, and preservation of colors beyond P3 are outside this implementation.

The physical iPhone checks were programmatic integration checks using the production ViewModel and services. The interactive picker/save/share walkthrough was on the Mac. A complete manual iPhone release walkthrough, broader accessibility/device coverage, and the dedicated Mac build integration remain release work. No App Store upload, version change, or Android wide-color rollout was performed.
