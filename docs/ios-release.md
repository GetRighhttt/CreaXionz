# iOS release

## iOS 1.0.3 (6) — Waiting for Review

- Active release path: one iOS/iPadOS app, offered on Apple silicon Macs after candidate verification. Stefan chose this path to keep one maintained Apple app. A dedicated macOS/Catalyst port is outside this release.
- Source branch: `release/creaxionz-1.0.3`, based on remote-verified `master` at `8e94610`. Debug and Release now use 1.0.3 (6). Archive source commit: `4d06f87`. The signed Release archive, App Store export and development export succeeded with Xcode 27.2 and JDK 21. See [candidate results and release copy](releases/1.0.3-6/README.md).
- December 14, 2026: archive uploaded successfully and build 1.0.3 (6) processed. Prepared the iOS review item with build 6, updated listing/reviewer notes, refreshed phone/tablet editor screenshots and the explicitly labeled prior walkthrough. After Stefan reported submission, the live record showed **Waiting for Review**. The final Submit for Review button was not clicked by automation.
- Corrected availability check: after account settings finished loading, Apple silicon Mac availability was already enabled (Automatic macOS 14.0), and 1.0.3 is marked compatible. The earlier unchecked reading was a loading placeholder. No availability changes were made. Automatic release after approval and immediate rollout are selected.
- Actual-candidate iPhone drawing/history/guide/local PNG save, Share, navigation, photo Fill and background return passed. The same archive’s development export installed through macOS’s IPA installer as CreaXionz 2. Mac drawing/Fill/Undo, Save/Share, zoom/Hand/Fit passed; Stefan confirmed vivid custom-color Fill/Brush and hide/reopen with the drawing retained. See the candidate report for iPad checks, coverage limits and remaining store steps.


## December 14, 2026 — earlier source-only handoff

- App: CreaXionz, bundle ID `com.stefan.creaxionz`, App Store Connect app `6843555700`, Apple team `5P5T7XT5P2`.
- Source branch: `master`. Source commit: [`dba5404`](https://github.com/GetRighhttt/GRDrawingApp/commit/dba540489bd2d3fe25ed6179334b18800200c219). Android and Apple changes are committed together; use this source for the next candidate.
- Outcome of this handoff: source prepared for a release agent. No new signed archive, upload, TestFlight assignment, App Review submission or public release was performed in this step.
- Current source settings still read **1.0.1 (3)** in both Xcode configurations. Do not archive/upload under those stale numbers. Local prior release history records **1.0.2 (5)**; the installed production crash report also identified that version. Verify live App Store Connect status, select the intended marketing version and next unused build, then update both configurations and commit before archiving. If 1.0.2 is live, 1.0.3 is a reasonable next patch version; do not assume build 6 remains unused.
- Previous 1.0.2 preparation history and saved media are on [`release/creaxionz-1.0.2` at `848b864`](https://github.com/GetRighhttt/GRDrawingApp/blob/848b864/docs/ios-release.md). That branch was inspected but was not merged into this source. Its photo-fit behavior and Blend layout fix are superseded by the current document renderer and editor. Its account-status statements are historical, not a fresh App Store Connect check.

### Changes for the next release

The shared engine now preserves extended sRGB components with explicit eraser intent. Apple color conversion no longer traps when a valid custom color has out-of-range sRGB components. Apple rendering uses Display P3 and exports profiled 16-bit PNGs. Saved custom colors migrate from the old integer representation.

The editor now has microscope navigation over a fixed drawing document: pinch/pan, Hand, temporary Space panning on iPad-on-Mac, magnification controls and Fit. Photos fit completely within the document. Navigation cancels provisional input and cannot trigger Fill through uneven finger lifts. Save and Share render the whole document independently of the viewport. Blend has room to remain readable at the default size.

The Android Compose migration shares the engine changes but is separate from the iOS binary. Physical Android verification, Android microscope panning and Android wide-color output remain pending and must not be described as shipped iOS features.

### Verified evidence and remaining release checks

- Production iOS Release compilation: **passed** during this source handoff. This is unsigned compilation, not archive/export/upload validation.
- Pure viewport geometry and navigation-sequence checks: **passed** during this handoff. Info.plist and privacy-manifest validation are included.
- Earlier production-code integration checks and Stefan's physical iPhone pinch/pan/drawing/Fill/Fit confirmation passed. See [Apple color verification](color-verification/2026-12-14/README.md) and [microscope verification](microscope-verification/2026-12-14/README.md) for the exact scope and reports. These used the separate QA app, not the final versioned distribution candidate.
- Stefan confirmed Mac trackpad and temporary Space navigation. Later QA failures were RunningBoard suspension terminations caused by a Metal-cache file lock in the manually wrapped QA installation. A reversible machine-local cache workaround was applied. Full supported-installation suspension/resume stability remains unverified; see [the investigation](microscope-verification/2026-12-14/mac-qa-suspension.md). This is distinct from the fixed color conversion trap.
- Native Mac/Catalyst integration remains separate; the current Kotlin framework does not provide the Catalyst target used by the earlier probe. Do not expand platform availability based on configuration changes alone.
- Recheck iPad portrait, landscape and narrow-window layouts, large text, Pencil and accessibility as hardware permits. New navigation controls mean earlier screenshots and reviewer recordings are historical coverage; inspect and update the selected candidate's media as necessary while retaining existing assets.

### Next agent steps

1. Read this handoff and its linked verification reports. Fetch `master` and confirm the source commit and clean project state before creating a release checkout.
2. Inspect the live CreaXionz App Store Connect record. Confirm the current public version, draft/review state, selected build, latest processed builds, platform availability and saved screenshots/reviewer attachment. Keep upload, tester assignment, review submission and public release within Stefan's requested stage.
3. Choose the version/build from that live state; fix the stale Xcode numbers in Debug and Release, update the changelog and this guide, and commit the candidate source. Use JDK 21 and Xcode 27.2 or a verified compatible toolchain.
4. Build and sign the actual iOS Release archive. Record its exact Git commit, version/build and bundle ID. Validate the export/upload requirements with Apple's current documentation and the artifact.
5. Install the actual candidate on the physical iPhone. Exercise welcome/sample photo, vivid custom colors and saved-swatch migration, brush/blend/eraser, Fill with photo Keep/Replace/Remove fill, asymmetric pinch lifts, panning to all edges, Fit, hide/show, undo/redo and clear. Save and reopen a PNG; compare the same drawing exported before/after viewport navigation. Test cancellation, background/reopen and recovery through the normal app entry point. Do not replace candidate checks with helper-only tests.
6. Complete iPad layout/interaction coverage, and verify the supported iOS-on-Mac installation lifecycle if Mac compatibility remains enabled. Keep the known QA wrapper limitation visible until that check passes.
7. Prepare accurate What's New / What to Test and reviewer notes. Suggested public copy: “Move around your drawing while zoomed in, fit the whole canvas with one tap, and keep custom colors accurate when drawing and exporting. This update also fixes a color-selection crash.” Confirm every claim against the candidate. Public support contact: `stefanbusiness95@gmail.com`.
8. Perform only the authorized distribution action, verify processing and the selected build/group/review state, and record the result here. A source push is not a store release.

### Local verification commands

```sh
xcodebuild -project iosApp/CreaXionz.xcodeproj -scheme CreaXionz \
  -configuration Release -destination 'generic/platform=iOS' \
  -derivedDataPath build/apple-release-handoff CODE_SIGNING_ALLOWED=NO build

xcrun swiftc -parse-as-library -module-cache-path /tmp/creaxionz-handoff-swift-modules \
  iosApp/CreaXionz/CanvasViewportGeometry.swift \
  iosApp/CreaXionz/CanvasNavigationSequence.swift \
  tools/viewport-checks/ViewportGeometryChecks.swift \
  -o /tmp/creaxionz-handoff-viewport-checks
/tmp/creaxionz-handoff-viewport-checks
```

The prior Android migration verification passed Debug and unsigned Release builds, 15 editor and 9 shared host tests, zero-error lint (51 warnings), and compilation of the unrun device checks. See [Android migration notes](android-compose-migration.md).

## Version 1.0.1 (3)

- Bundle ID `com.stefan.creaxionz`
- Source `92bfc6e` on `master`
- Xcode 27.2 and JDK 21
- [App Store Connect draft](https://appstoreconnect.apple.com/apps/6843555700/distribution/ios/version/inflight)
- Automatic release after App Review approval, with the update available to all users at once

### December 10, 2026

- The icon is a square crop of a drawing made in CreaXionz.
- Xcode validated the archive with App Store Connect. The App Store-signed IPA is at `build/apple-release/1.0.1-3/AppStore/CreaXionz.ipa`.
- Build 3 installed and launched on an iPhone 17 Pro running iOS 27.3 (24C65). The drawing guide, brush controls, drawing, undo, redo, clear, and PNG export to On My iPhone passed.
- Build 3 uploaded and is selected in the saved 1.0.1 draft. The App Store Connect icon preview matches the drawing. The draft is in Prepare for Submission.

## Version 1.0 (2)

- Bundle ID: `com.stefan.creaxionz`
- Source: `1c25039` on `master`
- Toolchain: Xcode 27.2 and JDK 21
- Release mode: Automatically release after App Review approval
- App Store Connect: [CreaXionz 1.0](https://appstoreconnect.apple.com/apps/6843555700/distribution/ios/version/inflight)

Install the candidate on a physical iPhone. On first launch, choose **Try a Sample Photo**, draw a few strokes, and verify **Undo** and **Redo**. Save a PNG and open it in Files. Relaunch to confirm that the blank editor opens. Also check **Start Drawing** from a fresh first launch.

The sample photo is bundled with the app and works offline. No account, purchases, or sample files are required for review. The privacy manifest declares access to the app's own welcome preference.

### December 9, 2026

- The signed archive uploaded successfully, and build 2 is selected for version 1.0 in App Store Connect.
- Build 2 installed on an iPhone 17 Pro and showed the new welcome. The iPhone runs iOS 27.3 beta.
- Submitted to App Review at 7:20 PM Central. App Store Connect showed **Waiting for Review**.
- App Review Information includes the 27-second physical-device walkthrough and notes for build 2. The clip shows the welcome, sample photo, brush controls, drawing, undo, and redo. The notes explain PNG export.
- The iPhone listing has seven screenshots, including six new images from build 2. The existing iPad screenshot remains in the 13-inch slot.
