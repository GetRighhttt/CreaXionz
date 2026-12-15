# Color support plan

Prepared December 14, 2026. The shared model and Apple services are implemented and verified for the documented scope. See [implementation verification](color-verification/2026-12-14/README.md) and the earlier [prototype results](color-prototype/2026-12-14/README.md). Android adaptation and the dedicated Mac release remain pending.

## Goal and scope

Preserve selected RGB colors through swatches, brush strokes, fills, undo and redo, rendering, and PNG export. Begin with the Apple implementation, then adapt Android using the verified behavior. This work is additional to resolving the dedicated Mac build's Kotlin integration and preparing its store submission.

Exact visible appearance depends on the display and viewing application. A Display P3 export cannot preserve every color from an arbitrary wider input profile. Support RGB drawing with a defined working space and export policy; CMYK print workflows, HDR output, and arbitrary document profiles are outside this estimate.

## Original constraints before implementation

- `BrushColor.id` and saved swatches use 24-bit RGB integers.
- `BackgroundFill` and canvas background state also use RGB integers.
- Shared `DrawingStroke.colorArgb` stores 8-bit ARGB. Swift reconstructs `CGColor` from those integers, including after redo.
- Erasing is inferred from zero alpha in the Apple renderer. Separate erasing from transparency before expanding color representation.
- Apple PNG output uses default `UIGraphicsImageRendererFormat` settings. Android export requests `ARGB_8888`. Neither path currently establishes an explicit end-to-end wide-color contract.
- The crash guard prevents invalid integer conversion but clips valid extended-range colors.

## Platform ownership

Keep the existing shared Kotlin drawing engine as the core. Extend its color value and stroke contracts there. Apple and Android retain distinct platform rendering/conversion adapters and focused export services; native graphics objects do not belong in the shared domain. ViewModels continue to own actions, state, and request lifecycles.

## Recommended implementation sequence

1. **Prove the color path (4–6 hours).** Capture a reproducible out-of-sRGB color from the picker. Carry its color-space information through a minimal drawing and export experiment. Inspect the decoded PNG profile and pixel values; compare in a color-managed viewer. Confirm the chosen canvas context supports the required gamut. Decide the working and export spaces from this evidence.
2. **Update model and persistence (6–10 hours).** Introduce a shared RGB color value with floating-point components and explicit interpretation. Prefer a defined extended sRGB working representation if the prototype verifies it. Keep alpha and eraser intent explicit. Migrate existing saved integers as sRGB, retaining their appearance and deduplication behavior. Update fill, stroke history, and platform mapping without parallel histories that can drift.
3. **Complete Apple rendering and export (6–10 hours).** Preserve colors through swatches, brush, fill, Blend, and undo/redo. Use explicit color-managed canvas and export settings. Offer a defined wide-color PNG path and an sRGB compatibility path only if useful to the product. Verify that export embeds the intended profile and import retains image color information. Do not treat a renderer's range setting alone as proof of correct export.
4. **Verify Apple behavior (4–10 hours).** Exercise negative/over-range components, legacy swatches, repeated fills, blend and eraser behavior, undo/redo, photo backgrounds, save, share, and reopening the PNG. Check the actual Mac execution mode and the physical iPhone. Use image-level checks for profiles and numeric conversion in addition to visual checks.
5. **Adapt Android (8–16 hours).** Map the shared representation into Android's color-managed rendering APIs, configure compatible bitmap/export behavior, and verify capability-dependent fallback. Repeat the affected drawing and export flows on a physical Android device; its actual display capabilities determine wide-color visual coverage.

## Estimate

- Controlled sRGB conversion with an intentionally limited output gamut: approximately 0.5–1.5 working days, including focused QA. It cannot retain every selected wide-gamut color.
- Apple wide-color path and shared model: approximately 20–36 hours, or 3–5 working days.
- Android adaptation: approximately 8–16 additional hours.
- Both platforms: approximately 28–52 hours, or 4–7 working days. These are engineering estimates, not measured effort or guaranteed elapsed turnaround. A renderer or PNG prototype failure may require revising them.

## References

- [Apple: UIColor component ranges](https://developer.apple.com/documentation/uikit/uicolor/getred(_:green:blue:alpha:))
- [Apple: Color spaces](https://developer.apple.com/documentation/uikit/determining-color-values-with-color-spaces)
- [Apple: Renderer format](https://developer.apple.com/documentation/uikit/uigraphicsimagerendererformat)
- [Android: Color representations](https://developer.android.com/reference/android/graphics/Color)
