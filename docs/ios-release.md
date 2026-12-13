# iOS release

## Version 1.0.2 (5) — preparation

- Bundle ID `com.stefan.creaxionz`
- Source `a19b85d` on `master`, with version and release notes on `release/creaxionz-1.0.2`
- [App Store Connect draft](https://appstoreconnect.apple.com/apps/6843555700/distribution/ios/version/inflight) is **Prepare for Submission** with no selected build as of December 13, 2026.
- Build 1.0.2 (4) was uploaded for processing but must remain unselected. Build 1.0.2 (5) is the next candidate because it fits imported photos inside the canvas and fixes the Blend label wrapping on iPad.
- Automatic release after approval and immediate availability to all users are selected in the draft.
- The new 1024 × 1024 app icon is in the asset catalog.
- An unsigned Release archive of build 4 compiled successfully on December 13, 2026. Build 5 requires a fresh signed archive, validation, and device check.
- The App Store Connect description, What's New copy, and App Review notes now describe the new tools. The obsolete build-2 walkthrough claim was removed; a new build-5 recording still needs attachment before submission.
- App Store Connect has finished processing build 4 and shows **Ready to Submit**. Leave build 4 unselected.
- The draft still has seven older iPhone screenshots and one older 13-inch iPad screenshot. A 13-inch iPad Pro simulator check found Blend wrapping in build 4; the wider control renders on one line in the build-5 editor. A full iPad flow and refreshed store media are still pending.

### Candidate checks before upload

1. Archive and validate a signed 1.0.2 (5) release build, then install that exact candidate on the physical iPhone.
2. Walk through brush sizes and colors, saved color removal, blending, eraser sizes, pinch zoom, fill and Remove fill, photo keep/replace choices, hide/show controls, undo/redo, PNG export, and sharing. Open the exported PNG to verify its color, photo, strokes, and zoom-independent composition.
3. Check the iPad layout and refresh screenshots that no longer match the editor.
4. Record a short physical-device walkthrough of the release candidate and attach it to App Review Information. Replace the reviewer notes that still describe build 2 and the old controls.
5. Select the processed 1.0.2 (5) build and verify the saved draft before submission.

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
