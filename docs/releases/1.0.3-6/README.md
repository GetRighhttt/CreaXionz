# CreaXionz 1.0.3 (6) candidate handoff

Prepared December 14, 2026. One iOS/iPadOS app serves iPhone, iPad and Apple silicon Macs. Stefan selected this supported compatibility path to keep one maintained Apple implementation. A dedicated macOS target is not needed for this release; its existing unsubmitted App Store draft is left alone.

## Source and artifacts

- Bundle ID: `com.stefan.creaxionz`. App Store Connect app: `6843555700`. Team: `5P5T7XT5P2`.
- Branch: `release/creaxionz-1.0.3`. Archived source: [`4d06f87`](https://github.com/GetRighhttt/GRDrawingApp/commit/4d06f87), based on remote-verified `master` at `8e94610`.
- Marketing version/build: **1.0.3 (6)** in Debug and Release. Xcode 27.2 (27B52), iOS SDK 27.2, JDK 21. arm64 iOS artifact; iPhone and iPad device families.
- Signed archive, App Store export and development export: **passed**. Development app strict signature verification also passed outside the sandbox; a sandbox trust-store error was a tooling constraint.
- Local artifacts live under `build/apple-release/1.0.3-6/`: `CreaXionz.xcarchive`, `AppStore/CreaXionz.ipa`, `Development/CreaXionz.ipa`, export options/summaries and build logs. Signing profiles and binaries remain ignored by Git.
- App Store IPA SHA-256: `e46b668b8779e3eb3d47b3e22dc2732d5ff09882e4a1f811d41582b30c36c394`.
- Development IPA SHA-256: `222dd9dacf9da2d13b4bb185ec6dc4ddcbb8013c48fb4a513b733daa7c9a670a`.

Exporting is distinct from server-side validation, upload, processing, TestFlight access and App Review. Those distribution stages were not performed in this handoff.

## Candidate verification

| Target / check | Result and evidence |
| --- | --- |
| Physical iPhone 17 Pro, iOS 27.3 (24C65) | Installed development-signed export of the actual archive; installed version/build confirmed as 1.0.3 (6). Drawing, brush size, guide, Undo/Redo, Clear and local PNG save passed. |
| Same iPhone | Zoom in, Hand pan without history mutation, Fit, hide/show tools, photo Keep/Replace/Remove fill, drawing and Home → return passed. Share sheet passed after adapting the old harness from button-only queries to the observed iOS 27 action cells. |
| iPad Pro 13-inch (M5) simulator, iPadOS 27.0 | Same source/version Release build. Navigation, photo Fill and background return passed. Tablet layout evidence is recorded below. This simulator binary is separate from the archived device binary. |
| Physical Apple silicon Mac, macOS 27.2.1 (26B131) | Installed the archive’s development IPA through the normal macOS IPA installer. macOS generated its wrapper; no executable/signature edits or manual QA cache workaround were applied. The separate installed candidate appears as **CreaXionz 2** and its embedded version/build is 1.0.3 (6). The profile includes this Mac. |
| Mac editor walkthrough | Palette colors, Fill, drawing, Undo, 150% zoom, Hand, Fit, native Save dialog and Share sheet entry passed. No external recipient was selected. |
| Mac custom color | Stefan confirmed choosing a vivid color, Fill, switching to Brush and drawing retained the correct color without crashing. |
| Mac hide/reopen | Stefan confirmed that the same drawing returned without a crash. The observed process remained alive for more than 11 minutes and no newer local CreaXionz crash report appeared. This is an observed hide/reopen check; no confirmed full OS suspension event was captured. |
| Mac exported PNG | `CreaXionz-Mac-1.0.3-6-QA.png`: 2000 × 1524 pixels, 16 bits per sample, Display P3. Save reported “Drawing saved”; Share prepared a PNG. |
| Pure viewport/navigation checks | Passed asymmetric finger-lift/new-finger suppression, Fit, invalid documents, centered margins, pan bounds and tool occlusion. |

The earlier separate QA app's `0xdead10cc` termination and local Metal-cache workaround are documented in [the investigation](../../microscope-verification/2026-12-14/mac-qa-suspension.md). They were not silently treated as release fixes. The real archive export was installed separately through the supported IPA path and checked as described above. Hide/reopen success is useful evidence, but does not prove every long-idle or OS memory-pressure case.

Local evidence: `iphone-ui-run.xcresult` (drawing/history and Save passed; old Share query failed), `iphone-ui-followup.xcresult` (Share and navigation/Fill passed), their exported attachments, `ipad-ui.xcresult`, `ipad-layout-screen.xcresult` (settled full-screen visual evidence), and Mac install/lifecycle logs. Phone captures include incidental personal system UI and are QA evidence only; do not publish them as store screenshots or reviewer video.

### Tablet layout evidence

The settled full-screen portrait (2064 × 2752) and landscape (2752 × 2064) captures passed visual inspection: complete photo, readable Blend and tool labels, no clipped navigation or action controls. See [portrait](qa/ipad-portrait.png) and [landscape](qa/ipad-landscape.png). The initial landscape app-cropped attachments had an orientation/cropping mismatch; `XCUIScreen.main.screenshot()` corrected capture without changing the app. The final layout test also confirmed Save and Fit are hittable after rotation. Do not use the earlier cropped attachments as store assets.

### Coverage limits before distribution

- No physical iPad/Pencil check; no fresh narrow-window or large-accessibility-text walkthrough in this stage.
- No fresh actual-candidate saved-swatch migration/invalid-input integration run; production-code migration, color and export checks from the earlier QA app remain [separate evidence](../../color-verification/2026-12-14/README.md).
- Mac custom colors and hide/reopen were verified by Stefan. Full OS suspension, long idle and memory pressure were not established by the collected logs.
- App Store export passed locally. Apple server validation, upload/processing, Apple-distributed install checks and final selected-build verification remain open.

## App Store state and availability sequence

The live record checked December 14 showed iOS **1.0.2 (5) Ready for Distribution**, with no build newer than 5 in upload history. The macOS **1.0 Prepare for Submission** draft has no selected binary. Apple silicon Mac availability for the iOS app was unchecked.

Keep the Mac toggle off while the older color-crash binary is public. Prepare and verify the fixed iOS update, then enable the iOS app on Apple silicon Macs when the fixed version is available. Do not submit the separate macOS draft or mark it released. Apple documents [this compatibility distribution path](https://developer.apple.com/help/app-store-connect/manage-your-apps-availability/manage-availability-of-iphone-and-ipad-apps-on-macs-with-apple-silicon/) and [TestFlight testing on Mac](https://developer.apple.com/help/app-store-connect/test-a-beta-version/test-iphone-and-ipad-apps-on-macs-with-apple-silicon/).

If a fresh App Store Connect check reveals another upload using build 6, assign an unused build and regenerate the archive. Never rewrite only its metadata.

## Prepared release copy

### What's New

Move around your drawing while zoomed in and fit the whole canvas with one tap. Custom colors stay accurate when drawing and exporting, and PNG exports include the complete drawing regardless of zoom or pan. This update also fixes a custom-color selection crash.

### Reviewer notes draft

CreaXionz is a free offline drawing app for sketches and drawing over photos. There is no sign-in, public feed, purchase, subscription or external service. The sample photo is bundled and works offline. Photo selection, saving and sharing use Apple system services.

On first launch choose Start Drawing for a blank canvas or Try a Sample Photo. Choose a color and brush size, then draw. Use Undo/Redo, Eraser and Blend. The color wheel creates custom colors that can be saved. Select Fill and tap the canvas; with a photo, choose Keep photo or Replace photo. Remove fill restores the paper color.

Pinch/two-finger pan navigates on iPhone/iPad. Hand and the zoom controls also navigate, and Fit shows the complete drawing. On Apple silicon Mac, mouse Hand navigation and the same tools are available. Save PNG exports the full document independently of navigation; Share prepares the same composition for the system share sheet.

The actual 1.0.3 (6) archive export was checked on an iPhone 17 Pro running iOS 27.3 (24C65) and an Apple silicon Mac running macOS 27.2.1 (26B131). iPad portrait/landscape checks use an iPad Pro 13-inch simulator running iPadOS 27.0; see the QA scope above before saving these notes.

The retained reviewer movie, if reused, is **CreaXionz-1.0.2-5-Review-Clean.mov** from the previous iPhone build. Identify it as historical coverage, not a recording of build 6. Refresh store screenshots for the changed navigation controls before submission. No fresh reviewer movie was attached in this handoff.

### What to Test

Start with the sample photo, draw and change custom colors, use Fill with Keep/Replace/Remove fill, and check Brush/Blend/Eraser with Undo/Redo. Zoom and pan to every edge, return to Fit and compare a saved PNG before/after navigation. Cancel Save/Share and retry. On Mac, test trackpad/Hand/Space, window sizes and background/long-idle return. Report device/OS, version/build and exact steps for any color change, unintended mark, lost session, export problem or crash.

Public support contact: `stefanbusiness95@gmail.com`.
