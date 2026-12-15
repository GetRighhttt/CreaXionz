# Microscope viewport verification

December 14, 2026. Implementation follows the [zoom and pan plan](../../zoom-pan-plan.md). This stage covers the Apple app and its existing iPad-on-Mac execution mode, not a dedicated native Mac/Catalyst target or Android adaptation.

## Implemented behavior and source ownership

- `DrawingDocumentGeometry` and the feature ViewModel capture fixed session coordinates and export resolution once. Layout changes cannot resize the drawing or alter exported dimensions.
- `DrawingSurface` bridges SwiftUI to a native `DrawingViewportView`. Its `UIScrollView` owns pan and pinch state locally. One pointer/Pencil draws, two direct touches navigate; Hand enables one-pointer panning. Space temporarily switches to navigation while held.
- `CanvasViewportGeometry` calculates Fit, usable space around the floating controls, centered margins, and constrained offsets. Relative zoom is bounded from 100% to 600% of Fit. Native view conversion maps pointer samples into document coordinates.
- `CanvasViewportRenderer` redraws vector paths and the decoded photo into a viewport-sized P3 bitmap. A display-link proxy holds a weak viewport reference, coalesces frames, and pauses when idle. No whole 6× document bitmap is allocated.
- `CanvasNavigationTouchObserver` passively observes the complete physical touch sequence even after UIKit cancels delivery to the drawing view. `CanvasNavigationSequence` keeps drawing suppressed through uneven finger lifts and a subsequently added finger. Navigation cancels transient strokes; Fill commits only after a validated stationary single-pointer tap ends.
- `AppleDrawingRenderer` fits the complete photo into the fixed canvas and clips marks to the paper. Save and Share render that entire document independently of navigation.
- Hand, zoom controls, magnification, Fit, and directional accessibility actions expose navigation without requiring multi-touch. Hiding/restoring tools changes the usable viewport while retaining relative magnification. The guide explains the new controls.

Coordinate contracts, ownership, cancellation, tool occlusion, and export independence are documented in the implementation's Swift `///` comments and the shared engine's Kotlin documentation. When Android is adapted, document the same contracts beside its actual gesture/coordinate code; do not copy UIKit mechanisms into shared code.

## Verification

| Check | Result |
| --- | --- |
| Production Debug compilation | Passed after integrating the new viewport. |
| Final observer-inclusive QA builds | Passed for iPhone and the Mac Designed for iPad destination. |
| Production Release build | Passed; unsigned compilation, not a release archive or upload. |
| Pure geometry/sequence checks | Passed Fit, invalid geometry, centered margins, both pan extremes, tool occlusion, oversized/nonfinite inset handling, and asymmetric-lift/new-finger suppression. |
| Physical iPhone 17 Pro, iOS 27.3 | Final production-code integration checks passed. [Report](iphone-report.txt). |
| MacBook Air, macOS 27.2.1 | The same integration checks passed in the iPad-on-Mac runtime (which reports iPad/iOS 27.2). Mouse walkthrough and user trackpad/Space checks passed as described below. |

The integration checks exercise the actual UIKit scroll viewport, all four document corners at maximum zoom, native coordinate round trips, Hand/two-finger configuration, navigation without history mutations, relative magnification/center preservation through resize, fixed document/export size, bounded viewport rendering, zoomed drawing coordinates, full-document export, and whole-photo fitting. Existing migration, wide-color, blending, erasing, orientation, and export recovery checks also pass.

## Physical gesture walkthroughs

Stefan confirmed on the updated physical iPhone QA app that pinch, two-finger pan, drawing near edges, and Fit work without accidental marks. He also checked navigation while Fill is selected and lifting one finger before the other.

On Mac, automation selected a color, drew a baseline, zoomed to 225%, enabled Hand, and dragged to move the drawing. It invoked a directional accessibility action, returned to Fit, hid/restored tools at 225%, drew another mark while magnified, and returned to Fit to inspect its placement. The complete drawing remained available between the floating controls.

Stefan separately confirmed Mac trackpad pinch/two-finger scrolling and temporary Space panning, including releasing Space to draw again, without unintended marks.

## Export independence evidence

The baseline drawing was saved through the ordinary Mac Save dialog. After zooming to 225% and panning with Hand, it was saved again without changing the artwork. Both saved PNGs are 2612 × 1944, 16 bits per component, and tagged Display P3. Their SHA-256 hashes are identical:

```text
bdbe063347f2b2993c92ec5cae7b9157c252c1feac839a83b934ac2c32cd496f
```

[Before navigation](mac-before-navigation.png) · [After navigation](mac-after-navigation.png)

Landscape and rotated portrait test photos retain their entire content and have paper margins where needed: [landscape](whole-wide-photo.png) · [portrait](whole-portrait-photo.png).

## Remaining coverage and release scope

The actual Mac window resize gesture could not be exercised through automation; resize-center and document-size invariants passed the UIKit integration checks. Pencil hardware on a compatible iPad, broader accessibility text sizes, and device/OS coverage remain release QA. Photo detail is limited by the existing 4096-pixel decode cap; the viewport cannot reconstruct missing photo detail.

The QA app has its own bundle ID and preferences. The installed production app was not replaced. Android rendering/navigation, dedicated Mac build integration, versioning, and store submission remain separate work. Nothing was committed or uploaded in this stage.

## Later QA lifecycle report

Stefan subsequently reported repeated Mac QA failures. The [suspension investigation](mac-qa-suspension.md) identifies a Metal cache file-lock termination in the temporary QA installation. Earlier interactive checks did not establish background lifecycle stability; this remains a distinct release gate.
