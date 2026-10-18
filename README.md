# KidCreations

KidCreations is an Android drawing app built around a custom `Canvas` view. It began as my first Udemy project. I later updated the app with undo and redo, image export, and light and dark themes.

## Features

- Draw strokes in different colors and sizes
- Undo, redo, and clear the canvas
- Choose a photo as the canvas background
- Export the finished drawing as a PNG with Android's system file picker
- Edge-to-edge layout with light and dark themes
- No storage permissions required

## Tech

- Kotlin
- Android custom views and `Canvas`
- Activity Result APIs
- Coroutines for file output
- XML layouts with Material Components
- Centralized dependency versions through a Gradle version catalog

## Build

Open the project in Android Studio and run the `app` configuration, or build from the command line:

```shell
./gradlew assembleDebug
```

The app currently compiles against Android 36 and supports Android 6.0 (API 23) and newer.

## App demo

[Watch the latest app demo](./KidsCreations.mp4)
