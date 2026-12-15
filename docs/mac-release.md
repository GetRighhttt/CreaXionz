# Mac release handoff

Status: **Deferred at Stefan’s request on December 14, 2026.** Mac upload is blocked by the missing supported platform integration. Resume only when Mac work is requested again. This checkpoint is saved locally; no release branch was pushed.

Prepared December 14, 2026. Stefan clarified that the requested release handoff is for **Mac**. This is the separate macOS App Store release; the earlier iOS handoff remains historical context.

## Source and release stage

- App: CreaXionz. App Store Connect ID `6843555700`, bundle ID `com.stefan.creaxionz`, Apple team `5P5T7XT5P2`.
- Source baseline: [`8e94610b7d90532e7d5df4528a819d51f06c2cc9`](https://github.com/GetRighhttt/GRDrawingApp/commit/8e94610b7d90532e7d5df4528a819d51f06c2cc9). `git fetch origin master` confirmed that local and remote `master` matched before this handoff.
- Handoff branch: `release/creaxionz-mac-1.0`. This handoff changes documentation only. No app version, platform, signing setting, installed app, or store draft was changed.
- Status: **Mac platform integration blocks creation of a distribution candidate.** There is no new Mac archive, installer, uploaded build, TestFlight assignment, App Review submission, or public Mac release from this step.
- Do not use the previously suggested iOS 1.0.3 (6) as a Mac release identity. The macOS draft is **1.0**; assign its actual build number only after checking the Mac upload history immediately before packaging.

## Live App Store Connect check

Checked the signed-in account on December 14, 2026:

| Item | Observed state |
| --- | --- |
| [macOS version 1.0](https://appstoreconnect.apple.com/apps/6843555700/distribution/macos/version/inflight) | Prepare for Submission |
| Selected Mac build | None; Build section asks for an upload |
| Mac screenshots / previews | 0 of 10 screenshots; 0 of 3 previews |
| Mac description | Empty |
| Keywords / support URL / copyright | Present |
| Sign-in required | Off |
| Mac reviewer attachment | None |
| Mac reviewer notes | Copied iOS instructions; incorrectly refer to an attached iPhone build-5 movie that is absent from this Mac draft |
| Release timing | Automatically release after approval |
| iOS version | 1.0.2 (5), Ready for Distribution; latest visible upload is build 5 |
| [iOS app on Apple silicon Macs](https://appstoreconnect.apple.com/apps/6843555700/distribution/pricing) | “Make this app available” unchecked; version 1.0.2 is marked compatible |

The Mac draft currently needs its own build, description, screenshots, accurate reviewer notes, and Mac walkthrough. Retain existing iOS assets. The iOS draft's `CreaXionz-1.0.2-5-Review-Clean.mov` and build-5 phone/tablet screenshots are historical iOS evidence, not Mac candidate verification.

No account setting was changed. Do not re-enable iOS-on-Mac distribution as a substitute for the requested Mac build.

## Confirmed build blocker

A fresh `xcodebuild -project iosApp/CreaXionz.xcodeproj -scheme CreaXionz -showdestinations` check exposes **Designed for [iPad,iPhone]** on this Mac, plus iOS destinations. The native macOS destination is incompatible. There is no configured Mac Catalyst destination.

`shared/build.gradle.kts` provides only `iosArm64()` and `iosSimulatorArm64()` Apple frameworks. The editor relies on UIKit (`DrawingSurface`, `CanvasViewportRenderer`, touch observers), and the renderer uses UIKit graphics-context functions. Adding `macosx` or Catalyst to the Xcode project alone cannot supply a compatible shared framework.

The earlier Apple-silicon Catalyst probe's saved linker evidence remains at `/private/tmp/creaxionz-catalyst-arm.log`:

```text
ld: building for 'macCatalyst', but linking in object file ... built for 'iOS-simulator'
```

The earlier universal probe also failed with `Xcode Requested Architecture Not Configured in Gradle`. These are prior diagnostic results, not a fresh archive attempt. The fresh destination and current-source inspections confirm that platform integration is still missing. See [the work log](work-log.md#december-14-2026--mac-color-crash-investigation).

The next implementation needs a supported Mac integration. A native macOS target with a matching Kotlin macOS framework and AppKit-backed viewport/services is a path to evaluate. Preserve the common engine and existing MVVM boundaries. If considering Catalyst, first prove a supported framework integration in an isolated link/run probe. Do not relabel an iOS-simulator binary or ship the manually wrapped QA installation.

## Existing evidence and its limits

- [Color verification](color-verification/2026-12-14/README.md): production-code checks for extended colors, old swatch migration, explicit erasing, history, blending, P3 rendering, and profiled 16-bit PNG exports passed in a separate QA app. Mac mouse drawing, Fill, Undo/Redo, Blend, Save and Share entry were exercised. Stefan confirmed custom-color fill and drawing without the old conversion crash.
- [Viewport verification](microscope-verification/2026-12-14/README.md): mouse Hand/zoom/Fit and export independence passed in that QA runtime. Stefan confirmed trackpad pinch/scroll and temporary Space navigation. Before/after navigation PNGs were byte-identical.
- Those checks used `com.stefan.creaxionz.applecolorchecks` in the iPad-on-Mac runtime, not a dedicated Mac distribution candidate.
- [QA suspension investigation](microscope-verification/2026-12-14/mac-qa-suspension.md): RunningBoard `0xdead10cc` terminated the manually wrapped QA app for a Metal-cache lock outside permitted directories. Its temporary cache relocation is a local diagnostic workaround, not a production fix. Full suspension/resume remains unverified. Do not copy that workaround into release code.

## Ordered continuation

1. Implement and verify a supported Mac app/framework integration before preparing distribution signing. Inspect nearby architecture and [GetRight conventions](../../../XcodeProjects/docs/GetRight%20mobile%20dev%20comparison.md), preserve task cancellation and weak captures, and document coordinate ownership. Scope the first proof to building, linking, launching and drawing through the real entry point.
2. Use the existing App Store record and bundle ID. Set a Mac-specific marketing version matching the draft (currently 1.0) and an unused build. Commit intended source/assets/settings before archiving; record that exact commit. Choose and verify architecture coverage rather than assuming Intel support.
3. Configure App Sandbox and the minimum capabilities needed for actual photo/file actions. Use the team's existing suitable signing identities/profiles, keeping signing material out of Git. Verify final app entitlements, identifier, version/build, embedded profiles, signature and installer. Validate with Xcode; export success alone does not establish upload processing or TestFlight eligibility.
4. Run the signed candidate on this physical Mac through a supported installation path. Exercise launch/welcome/sample and blank drawing; vivid custom colors followed by Fill and Brush; legacy swatch migration; brush/blend/eraser; Keep/Replace/Remove fill; photo import/cancel/removal; history/clear; Hand/Space/trackpad/zoom/Fit; and hide/show tools. Exercise narrow/large windows, light/dark appearance, large text, keyboard and mouse input.
5. Save and reopen a PNG, checking the complete photo/fill/strokes, P3 profile and precision. Save the same drawing before/after viewport navigation and compare output. Verify Save/Share cancellation and failure recovery. Test background/hide/minimize, confirmed OS suspension/resume, long idle and clean relaunch after drawing, color picking, Save and Share. Record actual OS, hardware, commit, version/build, observed results and gaps.
6. Prepare Mac-specific listing screenshots from the verified candidate. The live draft lists 2880 × 1800, 2560 × 1600, 1440 × 900 and 1280 × 800 as supported screenshot sizes. Check current [Apple specifications](https://developer.apple.com/help/app-store-connect/reference/app-information/screenshot-specifications/) at capture time; inspect the complete images for clipping and accurate UI. Retain existing saved assets.
7. Record a short walkthrough of the actual candidate on the physical Mac. Show launch, drawing, custom color use, undo/redo and a saved/opened PNG. Review the exported recording, attach it under the Mac App Review Information and verify it saved. Replace the copied iPhone notes with Mac steps and the exact Mac model, OS, version/build and clip scope. Public support contact: `stefanbusiness95@gmail.com`.
8. Within the authorized release stage, upload and verify processing, then select the Mac build and verify saved metadata, attachment and automatic release setting. Source push, upload, TestFlight testing, review submission and public release are separate outcomes. This handoff authorizes no claim that these stages have already happened.

## Copy prepared for candidate verification

Suggested Mac description, to verify against the finished Mac build before saving:

> CreaXionz is an offline drawing app for quick sketches, doodles, and drawing over your own photos. Start with a blank canvas or the included sample photo. Pick a brush color and size, save custom colors, blend or erase strokes, and use Undo and Redo. Move around a magnified drawing with Hand and Fit, then save or share the complete canvas as a PNG. Add or remove a background fill and choose how it works with a photo. No account or subscription is required.

Reviewer notes must include the actual Mac import, Save and Share paths after they are tested. Do not retain the current claim that an iPhone movie is attached to this Mac submission. Keep unverified candidate fields out of the live draft until the evidence is available.

## Reference checks

The installed toolchain is Xcode 27.2 (27B52) and JDK 21. Apple's current [SDK minimum requirement](https://developer.apple.com/support/upcoming-requirements/requirement-20260428a/) requires Xcode 26 or later and iOS-family SDK 26 or later for the listed mobile uploads; that does not resolve the Mac platform-linking blocker or validate a future Mac artifact. Check [Mac distribution requirements](https://developer.apple.com/macos/distribution/) and the actual final archive before upload.
