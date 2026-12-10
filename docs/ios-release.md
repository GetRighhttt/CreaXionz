# iOS release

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
- The 1.0.1 draft is saved in Prepare for Submission. Xcode recorded a canceled upload, and build 3 was absent from the App Store Connect build list when checked.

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
