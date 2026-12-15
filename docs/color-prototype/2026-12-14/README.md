# Color prototype results

December 14, 2026. Prototype source and reproduction steps are in [tools/color-prototype](../../../tools/color-prototype/README.md).

## Verified

- The Mac command-line graphics prototype passed four known P3 color round trips. Red, green, and orange included values outside ordinary sRGB. A muted blue checked an ordinary color.
- The working representation retained floating-point extended sRGB values. Export converted to a bounded, explicitly named Display P3 bitmap with 16-bit components. Reopened PNGs retained the Display P3 profile and 16-bit precision. Maximum component error across these samples was approximately 0.00000765, below the 0.001 threshold.
- Separate P3 compositing checks covered a translucent stroke over a colored background and clearing the stroke layer while retaining the background. The reopened composite PNG matched the reference within 0.002 per channel.
- The independent Color Probe app built, installed, and ran on the physical iPhone 17 Pro with iOS 27.3. The first retrieved report verified that `UIColor.getRed` returned a negative red component for valid P3 green, and that the explicit P3 PNG passed profile, bit-depth, and component checks.
- `sips` independently identified a Mac-generated sample as RGB, Display P3, 16 bits per sample.

## Findings that affect implementation

1. Color storage and compositing space are separate choices. A first experiment using an extended sRGB compositing canvas differed from a P3 reference by about 0.1875 in a sampled component. After using a P3 canvas while retaining extended sRGB input colors, the compositing check passed. This illustrates that choosing a working canvas changes blend results; it is not evidence of a framework defect.
2. On the physical iPhone, both UIKit automatic and extended renderer modes wrote 16-bit P3 PNGs, but the decoded saturated-green sample differed from the intended value by about 0.427 in the largest component. The explicit Core Graphics P3 export passed. A profile tag alone is insufficient evidence of preserved color. The exact reason for the UIKit path's difference has not been established.
3. The initial iPhone report and exported PNG were retrieved and saved. An expanded diagnostic version built, installed, and launched, but its report could not be retrieved after the physical-device connection failed. Do not claim those expanded measurements are complete.

## Proposed architecture

The existing shared Kotlin engine already owns path commands and stroke history. Keep that ownership and extend its domain model with an immutable color value: floating-point RGB components in a defined working representation, plus alpha. Represent erasing explicitly rather than overloading alpha zero.

Apple presentation maps that domain value to `CGColor` for drawing and swatches. An Apple export service owns the explicit bitmap space, PNG encoding, and output profile. Android presentation maps the same domain value to Android colors; an Android export service owns compatible bitmap and encoding choices. Platform graphics objects stay outside the shared domain. Introduce shared service contracts only where a real shared caller needs them.

Saved swatches must migrate from their old integer representation as sRGB. Undo and redo must retain the same domain color rather than reconstructing it from a clipped integer. The Apple implementation and user flow must be verified before adapting Android rendering.

## Scope and remaining checks

This completes the first graphics feasibility experiment, not the production feature or Mac release. The prototype used deterministic colors, not the exact unrecoverable picker selection from the original crash. It does not verify actual picker gestures, production stroke history, swatch migration, file exporter/share UI, or window behavior. No production color model or platform renderer was replaced in this phase.

Recommended next implementation: extended sRGB values for shared color storage, an explicit P3 compositing/export path for supported SDR P3 colors on Apple, and a defined sRGB fallback policy for narrower outputs. Colors outside P3 and HDR/CMYK workflows remain outside this scope. Confirm production on-screen rendering and blend appearance before finalizing that canvas policy.

[Mac numeric results](mac-results.json) · [iPhone report](iphone-report.txt) · [iPhone explicit P3 PNG](iphone-explicit-p3.png)
