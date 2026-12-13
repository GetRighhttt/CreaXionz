# iOS release

## Version 1.0.2 (5) — preparation

- Bundle ID `com.stefan.creaxionz`
- Source `a19b85d` on `master`, with version and release notes on `release/creaxionz-1.0.2`
- [App Store Connect draft](https://appstoreconnect.apple.com/apps/6843555700/distribution/ios/version/inflight) is **Prepare for Submission** with build 5 selected as of December 13, 2026.
- Build 1.0.2 (4) remains unselected. Build 1.0.2 (5) processed successfully and is selected in the saved App Store Connect draft.
- Automatic release after approval and immediate availability to all users are selected in the draft.
- The new 1024 × 1024 app icon is in the asset catalog.
- An unsigned Release archive of build 4 compiled successfully on December 13, 2026. A signed build-5 archive was exported and installed on an iPhone 17 Pro.
- The App Store Connect description, What's New copy, and App Review notes describe the new tools. A build-5 physical-device walkthrough is attached to App Review Information and its saved attachment was verified.
- App Store Connect shows builds 4 and 5 as **Ready to Submit**. The 1.0.2 draft saved build 5 as its selected build on December 13, 2026.
- On the physical iPhone 17 Pro running build 1.0.2 (5), the user confirmed the same imported photo fits in the canvas after pinch zoom and appears correctly in the saved or shared PNG. A device screenshot independently showed the photo fitted within the canvas.
- A temporary XCUI test passed on the physical iPhone 17 Pro with build 5: launch, bundled sample photo, red stroke, Undo, Redo, and Save PNG. A native QuickTime recording captured that flow and is saved in App Review Information. The raw local movie is `/tmp/CreaXionz-1.0.2-5-App-Review.mov`; a trimmed local copy is `/tmp/CreaXionz-1.0.2-5-Review-Clean.mov`.
- The [1920 × 1280 Search Results graphic](store-media/search-results-1920x1280.png) uses the current app icon and sample-photo editor screenshot. It is saved in the 1.0.2 App Store Connect Search Results slot (1 of 1), and its iPhone search preview was inspected.
- The draft now has two current build-5 iPhone screenshots and two current build-5 13-inch iPad screenshots: welcome and the bundled sample photo in the editor. Both simulator UI capture tests passed, the PNGs were checked at full device resolution (1206 × 2622 and 2064 × 2752), and the saved App Store Connect sets were verified after reload. The old screenshots were removed from the listing and remain recoverable in the Asset Library. A 13-inch iPad Pro simulator check found Blend wrapping in build 4; the wider control renders on one line in the build-5 editor.
- A later temporary XCUI run on the physical iPhone 17 Pro confirmed that the Blend control turns on, the dock hides and shows, a pinch gesture is accepted, and drawing creates an Undo action. The Eraser menu accepted Fine and Extra large selections and an erase drag. Tapping Fill over the bundled photo presented Keep photo and Replace photo; choosing Keep photo exposed Remove fill. The run lost app focus when the phone switched to another app, so Remove fill completion, Replace photo completion, custom color add/remove, and visual zoom/color retention remain unverified by this run. The test harness stayed outside the release source tree.

### Candidate checks before upload

1. Complete a physical-device walkthrough of brush sizes and colors, saved color removal, blending, eraser sizes, fill and Remove fill, photo keep/replace choices, hide/show controls, and undo/redo. The imported-photo fit, pinch zoom, and PNG export check passed on build 5.
2. Open an exported PNG that includes fill, photo, and strokes to verify its complete composition.
3. Complete the remaining iPad interactions and confirm an exported PNG with fill, photo, and strokes.
4. Verify the selected build, reviewer attachment, and refreshed store media in the saved draft before submission. The build, attachment, and screenshot sets were saved and checked on December 13, 2026.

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
