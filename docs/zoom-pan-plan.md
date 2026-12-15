# Zoom and pan plan

Prepared December 14, 2026, following Stefan's request for an agent to plan navigation like a microscope. The Apple implementation is now complete for the verified scope. See [implementation and verification](microscope-verification/2026-12-14/README.md). Android adaptation remains pending.

## Intended behavior

The drawing is a fixed document. Zoom magnifies the view and panning moves that view over the document. Users can reach every edge, draw there, return to Fit, and export the complete drawing independently of the current view.

## Current limitations

- `DrawingSurface.swift` scales around the center from 1× to 6× and has no pan offset.
- Input coordinates invert only that centered scale.
- Background photos are aspect-filled into the canvas; source edges may already be cropped, so panning alone cannot expose the whole original photo.
- Canvas and export dimensions follow the viewport. Resizing currently changes the geometry used to draw and save.
- The display cache is rendered at normal viewport resolution. Magnifying that cache can blur vector strokes.

## Recommended implementation

1. Capture a fixed logical canvas size and export scale when the session starts. The ViewModel owns that session document geometry; zoom, offset, and navigation gestures remain renderer state. The shared engine keeps paths in document coordinates and needs no platform gesture objects.
2. Aspect-fit photos into that fixed canvas, retaining their orientation and color profile. Different aspect ratios leave paper margins. A document-size chooser, photo-sized documents, and photo-only exports are separate future features.
3. Wrap the logical drawing input view in `UIScrollView` for native pan bounds and pinch anchoring. Use view-coordinate conversion for pointer samples instead of extending the handwritten inverse-zoom formula.
4. Render the visible document region into a viewport-sized P3 image from the decoded photo and vector paths, using the scroll view's measured transform. Display it in an overlay that ignores input. Coalesce navigation redraws per frame. Do not allocate an entire 6× document bitmap or rely solely on magnifying the existing cached image.
5. Keep Save and Share on the full fixed canvas through `AppleDrawingExportService`; navigation and tool overlays do not affect the PNG.

## Input and controls

- On iPhone, one finger or Pencil draws; two fingers pan and pinch. Allow pan and pinch together. When navigation starts, cancel a transient stroke once and suppress drawing until all navigation touches lift.
- Change Fill to a validated single-touch tap rather than firing on initial touch-down. A pinch must not accidentally fill the canvas before its second finger arrives.
- On Mac, verify trackpad pinch and two-finger scrolling in the current iPad-on-Mac runtime. Provide a Hand mode for mouse dragging and a temporary keyboard pan shortcut where supported. Ordinary mouse drag in Brush mode still draws.
- Provide Fit, a magnification indicator, Zoom In/Out, and directional accessibility pan actions. Keep header/dock occlusion explicit: all document edges must be reachable in the unobscured work area.
- Fit centers the complete canvas. Resizing preserves the viewed document center and relative magnification, then constrains the offset; if already at Fit, refit. Pinching preserves the document point under the gesture centroid.

Conceptually, viewport position equals the viewport center plus the pan offset plus the scaled displacement from the document center. UIKit coordinate conversion should implement that mapping and its inverse without a second independent transform calculation.

## Image detail

Vector strokes can be rerendered sharply. Photo detail remains limited by the decoded image; the current loader downsamples to at most 4096 pixels on the longest edge. Zoom cannot add missing source detail. Higher-resolution photo decoding or tiled image loading is additional scope if device testing demonstrates a need.

## Verification order

Verify the Apple implementation before adapting Android:

- Physical iPhone: reach and draw at all four corners while zoomed, return to Fit, and check placement. Test pinch during drawing, pan with Fill selected, asymmetric finger lifts, simultaneous pan/pinch, zoom anchoring, limits, reset, rotation, hidden tools, and accessibility actions.
- Test portrait, landscape, and square photos; all source edges and orientation must remain correct.
- Export after zooming and panning. Check full document dimensions, P3 profile, color fidelity, stroke placement, and photo framing; navigation must not change the result.
- Exercise actual Mac mouse/trackpad flows, window resizing and system Save/Share. Trackpad behavior in the iPad-on-Mac runtime is a verification requirement, not an assumed capability.
- Adapt and repeat the affected checks on Android after Apple behavior passes. Native Mac/Catalyst build integration remains separate.

## Estimate

Apple implementation and device verification: approximately 2–4 working days. This includes fixed document geometry, full-photo fitting, viewport/input handling, sharp visible-region rendering, and controls. Android adaptation: approximately 1–2 additional working days after Apple verification. These are planning estimates, not measured effort or guaranteed elapsed turnaround.

## Code documentation contract

Both platform implementations must document their coordinate spaces, ownership of document versus viewport state, inverse input mapping, gesture cancellation and whole-touch-sequence suppression, bounds/Fit policy, and full-document export independence beside the relevant code. Swift documentation is included in the Apple implementation; matching Kotlin documentation belongs with the Android implementation when that phase begins.
