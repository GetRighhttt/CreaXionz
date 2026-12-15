# CreaXionz

![CreaXionz artwork with a colorful painted brushstroke](docs/readme-header.jpg)

An offline drawing app for Android and iOS. Sketch on a blank canvas or draw over a photo, then save or share the result as a PNG.

I started this project in a Udemy course as an Android app built around a custom `Canvas`. I rebuilt it as CreaXionz with native Android and iOS editors that share a Kotlin drawing engine.

## Screenshots and demos

| iPhone welcome | iPhone editor and tools |
| :---: | :---: |
| <img src="docs/screenshots/ios-welcome-current.png" width="300" alt="Current iPhone welcome screen with the sample photo and drawing options"> | <img src="docs/screenshots/ios-editor-current.png" width="300" alt="Current iPhone editor showing photo drawing, colors, brush, eraser, fill, undo, redo, sharing, saving, and zoom controls"> |

The editor screenshot shows the current iPhone tool layout, including brush, eraser, fill, blending, custom color, photo removal, zoom, Hand, Fit, Undo and Redo. The [older Android editor capture](docs/screenshots/android-editor.png) remains available for reference.

- Watch the [Android launch demo](docs/demo/android-launch.mp4?raw=true) to see the wordmark move from the splash screen into the toolbar.
- See the [iPhone launch screen](docs/screenshots/ios-launch.png) with the centered CreaXionz wordmark.
- Watch the [original Android app demo](KidsCreations.mp4?raw=true) to see the project before the multiplatform rebuild.

## Features

- Tap for a dot or drag to draw a stroke. Choose a color and brush size in the tool dock, or pick and save custom colors.
- Pinch to zoom without changing the drawing or selected color. On Apple, pan with two fingers, use Hand to drag with a mouse, or hold Space temporarily; Fit returns to the full canvas. Erase with adjustable sizes, and toggle color blending.
- Fill the canvas background with an animated tap, remove the fill, or choose whether a fill stays behind or replaces a photo.
- Hide the tool layout for more canvas space, then show it again when needed.
- Undo or redo strokes, or clear the canvas after confirmation.
- Choose a background through the system photo picker. The complete photo fits within a fixed canvas on both platforms. Export renders the full document independently of viewport navigation. Tap **Remove photo** to remove it while keeping the drawing.
- Use **Download** to choose where to save a PNG, or **Share** to send the same canvas through the system share sheet.
- Tap **?** for a two-step drawing guide. It opens as a dialog on Android and a sheet on iOS.
- Use light or dark appearance. The wordmark animates on a fresh launch and respects reduced-motion settings.

## Architecture and technology

On Apple, ViewModel-owned asynchronous actions use the GetRight `Task.scoped` pattern. A `ViewModelTaskScope` tracks tasks and cancels outstanding work during explicit cleanup or when released. Result callbacks run on the main actor, keep weak ViewModel captures visible, and skip cancellation. SwiftUI tasks continue to own work driven by the view lifecycle.

The Kotlin Multiplatform `:shared` module owns extended sRGB color values, stroke smoothing, the active stroke, and undo and redo history. Each platform's ViewModel maps shared drawing state to a native render model and handles background photos and PNG export. The views handle touch input, rendering, and launch motion. A drawing session stays in memory until the user saves or shares it. Apple rendering composes in Display P3 and exports a profiled 16-bit PNG; saved swatches migrate from the old sRGB integers. Android still uses the existing integer rendering adapter while its wide-color implementation is pending. See the [Apple color verification](docs/color-verification/2026-12-14/README.md) for the tested scope.

| Area | Implementation |
| --- | --- |
| Shared drawing engine | Kotlin Multiplatform with platform-independent stroke and path models |
| Android editor | Jetpack Compose controls/dialogs, lightweight MVI actions and `StateFlow`, with a native custom `Canvas` hosted through `AndroidView` |
| iOS editor | SwiftUI, a UIKit drawing surface backed by Core Graphics, and an observable Swift ViewModel |
| Photo and PNG actions | Android Photo Picker, document picker, and Sharesheet. iOS `PhotosPicker`, `fileExporter`, and `ShareLink`. |

```text
app/                   Android editor, drawing view, and file actions
shared/src/commonMain/ Kotlin drawing engine and stroke models
shared/src/commonTest/ Shared drawing tests
iosApp/                SwiftUI editor, drawing surface, and Xcode project
docs/                  Screenshots and launch demo
```

## Run locally

Use the Gradle wrapper with JDK 21. Android builds with SDK 37 and supports API 23 and later. The iOS app requires macOS and Xcode and supports iOS 17 and later.

```sh
git clone https://github.com/GetRighhttt/GRDrawingApp.git
cd GRDrawingApp
```

- Android: run the `app` configuration in Android Studio or build the debug APK with `./gradlew :app:assembleDebug`.
- iOS: open `iosApp/CreaXionz.xcodeproj` and run the `CreaXionz` scheme. The Xcode build phase compiles the Kotlin framework. Select your development team before running on a physical device.

## Verification and engineering notes

```sh
./gradlew :app:assembleDebug :app:testDebugUnitTest :shared:testAndroidHostTest
xcodebuild -project iosApp/CreaXionz.xcodeproj -scheme CreaXionz -destination 'generic/platform=iOS' CODE_SIGNING_ALLOWED=NO build
```

The Android Compose migration has separate [architecture notes and verification limits](docs/android-compose-migration.md). Its host tests cover editor input/output transitions, cancellation, and snapshot ownership. Physical Android verification of this migration is pending; the screenshots, launch demo and device checks below describe the earlier editor.

The shared tests cover stroke smoothing, taps, stroke cancellation, undo and redo order, and clearing history. Device checks used a Galaxy S21 FE and an iPhone 17 Pro. On the Galaxy, I checked drawing, undo and redo, PNG export and sharing, photo removal, and the cold-launch animation. On the iPhone, I checked the editor layout and captured the wordmark during cold launch.

[Support](docs/support.md) · [Privacy policy](PRIVACY.md)
