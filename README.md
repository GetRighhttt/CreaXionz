# CreaXionz

![CreaXionz artwork with a rainbow brushstroke on charcoal](docs/readme-header.jpg)

An offline drawing app for Android and iOS. Sketch on a blank canvas or draw over a photo, then save or share the result as a PNG.

I started this project in a Udemy course as an Android app built around a custom `Canvas`. I rebuilt it as CreaXionz with native Android and iOS editors that share a Kotlin drawing engine.

## Screenshots and demos

| Android editor | iOS welcome | iOS editor |
| :---: | :---: | :---: |
| <img src="docs/screenshots/android-editor.png" width="240" alt="CreaXionz on a Galaxy S21 FE with a blank canvas and drawing tools"> | <img src="docs/screenshots/ios-welcome.png" width="240" alt="First-launch welcome showing a marked-up camper van photo, Start Drawing, and Try a Sample Photo"> | <img src="docs/screenshots/ios-editor.png" width="240" alt="An orange sun drawn over the sample camper van photo in the iPhone editor"> |

- Watch the [Android launch demo](docs/demo/android-launch.mp4?raw=true) to see the wordmark move from the splash screen into the toolbar.
- See the [iPhone launch screen](docs/screenshots/ios-launch.png) with the centered CreaXionz wordmark.
- Watch the [original Android app demo](KidsCreations.mp4?raw=true) to see the project before the multiplatform rebuild.

## Features

- Tap for a dot or drag to draw a stroke. Choose a color and brush size in the tool dock, or pick and save custom colors.
- Pinch to zoom without changing the drawing or selected color. Erase with adjustable sizes, and toggle color blending.
- Fill the canvas background with an animated tap, remove the fill, or choose whether a fill stays behind or replaces a photo.
- Hide the tool layout for more canvas space, then show it again when needed.
- Undo or redo strokes, or clear the canvas after confirmation.
- Choose a background through the system photo picker. Tap **Remove photo** to remove it while keeping the drawing.
- Use **Download** to choose where to save a PNG, or **Share** to send the same canvas through the system share sheet.
- Tap **?** for a two-step drawing guide. It opens as a dialog on Android and a sheet on iOS.
- Use light or dark appearance. The wordmark animates on a fresh launch and respects reduced-motion settings.

## Architecture and technology

ViewModel-owned asynchronous actions use the GetRight `Task.scoped` pattern. A `ViewModelTaskScope` tracks tasks and cancels outstanding work during explicit cleanup or when released. Result callbacks run on the main actor, keep weak ViewModel captures visible, and skip cancellation. SwiftUI tasks continue to own work driven by the view lifecycle.

The Kotlin Multiplatform `:shared` module owns stroke smoothing, the active stroke, and undo and redo history. Each platform's ViewModel maps shared drawing state to a native render model and handles background photos and PNG export. The views handle touch input, rendering, and launch motion. A drawing session stays in memory until the user saves or shares it.

| Area | Implementation |
| --- | --- |
| Shared drawing engine | Kotlin Multiplatform with platform-independent stroke and path models |
| Android editor | Android Views and XML, a custom `Canvas`, Android ViewModel, and `StateFlow` |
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

Use the Gradle wrapper with JDK 21. Android builds with SDK 36 and supports API 23 and later. The iOS app requires macOS and Xcode and supports iOS 17 and later.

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

The shared tests cover stroke smoothing, taps, stroke cancellation, undo and redo order, and clearing history. Device checks used a Galaxy S21 FE and an iPhone 17 Pro. On the Galaxy, I checked drawing, undo and redo, PNG export and sharing, photo removal, and the cold-launch animation. On the iPhone, I checked the editor layout and captured the wordmark during cold launch.

[Support](docs/support.md) · [Privacy policy](PRIVACY.md)
