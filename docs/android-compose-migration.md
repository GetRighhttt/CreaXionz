# Android Compose editor migration

December 14, 2026. This is the first Android architecture phase after the verified Apple color and viewport work. Android now uses Compose for controls and dialogs, with a lightweight MVI action/state flow in the existing ViewModel. The custom native canvas and shared drawing engine remain in place.

## Ownership and files to review

| Responsibility | Implementation |
| --- | --- |
| Typed feature inputs and feature state | [EditorAction](../app/src/main/java/com/example/drawingapp/presentation/EditorAction.kt), [DrawingUiState](../app/src/main/java/com/example/drawingapp/presentation/DrawingUiState.kt), [DrawingOutputState](../app/src/main/java/com/example/drawingapp/presentation/DrawingOutputState.kt) |
| Ordered actions, history, photo/output jobs, result acknowledgement | [DrawingViewModel](../app/src/main/java/com/example/drawingapp/presentation/DrawingViewModel.kt) |
| Platform dependencies, system pickers, share chooser | [MainActivity](../app/src/main/java/com/example/drawingapp/MainActivity.kt) |
| Declarative controls, palette, size dialogs, HSV picker, guide | [EditorScreen](../app/src/main/java/com/example/drawingapp/presentation/editor/EditorScreen.kt), [EditorDialogs](../app/src/main/java/com/example/drawingapp/presentation/editor/EditorDialogs.kt) |
| Fixed document geometry and detached export inputs | [DrawingDocumentGeometry](../app/src/main/java/com/example/drawingapp/presentation/DrawingDocumentGeometry.kt), [DrawingDocumentSnapshot](../app/src/main/java/com/example/drawingapp/presentation/DrawingDocumentSnapshot.kt) |
| Native pointer input, local centered zoom, fill reveal | [DrawingView](../app/src/main/java/com/example/drawingapp/view/DrawingView.kt) |
| Incremental paths, photo fitting, stroke-layer erasing | [AndroidDrawingRenderer](../app/src/main/java/com/example/drawingapp/presentation/AndroidDrawingRenderer.kt) |
| Offline bitmap rendering and private PNG/file operations | [AndroidDrawingExportService](../app/src/main/java/com/example/drawingapp/presentation/AndroidDrawingExportService.kt), [PngDrawingWriter](../app/src/main/java/com/example/drawingapp/data/PngDrawingWriter.kt) |
| Saved swatches | [BrushPaletteRepository](../app/src/main/java/com/example/drawingapp/domain/BrushPaletteRepository.kt), [SavedBrushPalette](../app/src/main/java/com/example/drawingapp/data/SavedBrushPalette.kt) |
| Editor motion | [EditorAnimationExtensions](../app/src/main/java/com/example/drawingapp/presentation/editor/EditorAnimationExtensions.kt), [DrawingViewAnimationExtensions](../app/src/main/java/com/example/drawingapp/view/DrawingViewAnimationExtensions.kt) |

This uses one explicit `onAction` entry point and exhaustive action handling, without an MVI framework or an asynchronous pointer channel. Pointer samples go directly into the shared engine on the UI thread. Compose renders feature state and owns visibility, focus, dialog drafts, guide paging, and motion. The native `AndroidView` owns its viewport transform and keeps an incremental path cache. These boundaries are documented beside the Android implementation, as with the Apple implementation.

The Activity supplies photo, palette and output services through a manual ViewModel factory. The ViewModel no longer accesses an Application, ContentResolver, SharedPreferences or a live View. Palette storage preserves the previous preference name and CSV format. Replaced ViewBinding layouts, native dialogs and the old animation controller were removed.

## Input and output changes

The first valid canvas measurement fixes unscaled document dimensions and export density. Window or tool-layout changes fit that document into the available native view. Existing Android zoom stays centered and bounded at 1–6× Fit. Complete photos now fit within the document, matching the Apple placement rule.

A Fill candidate is captured on down and committed only after a stationary single-pointer up. A second pointer cancels it and any provisional stroke. Drawing stays suppressed through the final up/cancel, including uneven finger lifts. Eraser intent comes from the shared stroke's explicit `isEraser` field, independent of color alpha.

Save/Share copy commands on the UI thread, then render the full document on a worker using a separate renderer. They never reset live zoom, finish an animation, or capture the screen. PNG encoding and destination copying use IO workers with closed streams. Output allocation is limited to 8192 pixels per edge and 16 million pixels total. The decoded photo remains read-only and is never recycled by export.

Save transitions through Preparing → DestinationReady → AwaitingDestination → Writing → Idle. The UI acknowledges the ready state before opening the system picker. Only the small PNG cache reference, request ID and picker phase go into `SavedStateHandle`, allowing a recreated process to finish an already prepared save. The drawing itself stays in memory. A process death during destination copying does not resume that copy automatically.

Share transitions through Preparing → ShareReady → acknowledgement → Idle. A failed chooser launch discards its file and reports a notice. A successful launch retains the file for the recipient. Files expire after one day and are cleaned during later preparation. Canceled preparation cleans unclaimed files. Notices stay in state until the visible UI acknowledges them, replacing buffered one-shot result channels. Replaced photo jobs are canceled and cannot publish stale results.

The Compose motion files retain the wordmark's centered hold, glide, reveal and landing sequence, plus tool visibility, brush preview and delayed busy feedback. Touch, resize, stop and disposal settle/cancel the entrance. System animation scale and touch exploration are honored. The fill animator settles immediately when system animations are disabled.

## Toolchain

The Compose compiler plugin matches the existing Kotlin 2.4.21 compiler. Compose BOM 2026.09.00 uses the installed API 37 SDK. The December BOM required API 37.1, so it was not adopted as part of this migration. `compileSdk` is now 37; `targetSdk` remains 36 and `minSdk` remains 23. No shared/Apple toolchain migration was needed. ConstraintLayout was removed from the app's dependencies after replacing its XML screen.

## Verification

```sh
./gradlew :app:assembleDebug :app:assembleRelease \
  :app:testDebugUnitTest :shared:testAndroidHostTest \
  :app:lintDebug :app:assembleDebugAndroidTest
```

| Check | Result |
| --- | --- |
| Debug APK | Passed. `app/build/outputs/apk/debug/app-debug.apk` |
| Unsigned Release APK | Passed. `app/build/outputs/apk/release/app-release-unsigned.apk`; not a store upload. |
| Editor host tests | 15 focused cases passed, zero failures or skips. |
| Shared host tests | 9 cases passed, zero failures or skips. |
| Android lint | Passed with zero errors and 51 warnings. Dependency/target-version, legacy resource, icon and KTX suggestions remain. |
| Device-test APK | Passed compilation and packaging. `app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk` |
| Device tests and actual Compose flow | Not run. Stefan's Android phone is unavailable. No emulator, simulator or mirroring app was launched. |

The [editor tests](../app/src/test/java/com/example/drawingapp/presentation/DrawingViewModelTest.kt) exercise fill cancellation, tool changes, transparent brush versus eraser intent, palette reload, frozen active paths, duplicate output requests, picker restoration and stale results, save/share failure and cleanup, acknowledged notices, canceled preparation and obsolete photo completion. The pre-existing example arithmetic test remains separate from these 15 cases.

The [device tests](../app/src/androidTest/java/com/example/drawingapp/presentation/DrawingEditorIntegrationTest.kt) exercise the real native two-pointer event sequence and Android bitmap export, including whole-photo placement, fixed dimensions and eraser compositing. They are **compiled but unrun**.

## Physical Android verification still required

Open the app normally on the phone. Check light/dark appearance and large system text, palette scrolling and long-press removal, the complete Blend label, custom color/brush/eraser size dialogs, guide and privacy entry, hide/show, and the interrupted/reduced-motion cold launch. Compare typography with the verified iPhone editor; the previous Android screenshots/demo predate this migration.

Draw dots and long strokes, cancel a stroke through pinch, then select Fill and pinch with uneven finger lifts before making a normal fill tap. Verify no accidental marks or fills. Test photo replacement/retention, whole landscape/portrait photos, undo/redo, clear confirmation, Save/canceled Save, Share and background/reopen. Export the same drawing before/after zoom and compare dimensions and pixels. Recreate the Activity while a destination picker is open and while loading a photo.

Android microscope panning/Hand/Fit controls and wide-gamut rendering/export remain subsequent platform work. This migration preserves centered pinch zoom and sRGB integer rendering; it does not claim Apple navigation or P3 export parity. The build artifacts are local review builds, and no install, commit, store upload or release action was performed.
