# Work log

## December 14, 2026 — 1.0.3 (6) uploaded and review prepared

- Stefan authorized upload and review preparation. Uploaded the verified archive without rebuilding or changing its version/build. Apple processed build 6; selected it in the 1.0.3 iOS version.
- Saved updated listing copy and reviewer notes, retained the explicitly labeled build-5 core-flow movie, and refreshed editor screenshots. Confirmed two iPhone and three iPad screenshots in the saved version; superseded screenshot assets remain in the library.
- Used Add for Review to validate and prepare the single 1.0.3 (6) review item, stopping at Ready for Review. After Stefan reported submission, checked the live record and confirmed Waiting for Review. Automation did not click final Submit for Review.
- Verified automatic release after approval, immediate rollout, existing privacy/age-rating/identity settings and unchanged storefront choices. Corrected an earlier loading-placeholder read: Apple silicon Mac availability was already enabled, and 1.0.3 is compatible. No availability settings were changed.
- Saved [the release record](releases/1.0.3-6/README.md), including the exact build ID, media, QA scope and current review state. No tester invitations or notifications were sent.

## December 14, 2026 — unified Apple release candidate 1.0.3 (6)

- Stefan chose one maintained iOS/iPadOS app offered on Apple silicon Macs. Prepared `release/creaxionz-1.0.3` and versioned both Xcode configurations; no native macOS/Catalyst target was added.
- Signed archive at source commit `4d06f87`, App Store export and development export passed. Installed the archive export on the physical iPhone 17 Pro and through the normal macOS IPA installer on the physical Mac, where it appears as CreaXionz 2.
- Actual candidate checks passed drawing/history/guide, local PNG save, navigation, photo Fill, Share and background return on iPhone. The initial Share query expected buttons; observed iOS 27 action cells required a harness-only correction, and the rerun passed.
- Mac drawing/Fill/Undo, navigation, native Save and Share passed. Stefan confirmed custom-color Fill/Brush without a crash and hide/reopen retaining the drawing. The saved PNG is 2000 × 1524, 16-bit Display P3. The process remained alive with no new CreaXionz crash report during the observed session; confirmed OS suspension and long-idle coverage remain distinct limits.
- iPad simulator navigation/Fill checks passed. Portrait/landscape layout checks and full-screen visual inspection passed. Corrected a landscape app-crop capture mismatch in the harness; production code was unchanged. Physical iPad/Pencil and accessibility coverage remain separate.
- See [the candidate handoff](releases/1.0.3-6/README.md). This source-preparation stage did not upload or change availability. Its initial “Mac availability off” reading was corrected during the later live review preparation: the fully loaded setting was already enabled.

## December 14, 2026 — source checkpoint and iOS release handoff

- Stefan requested all current branch changes committed and pushed to `master`, including the shared color model, Apple renderer/export and microscope viewport, Android Compose/MVI migration, regression tools and verification evidence.
- Prepared [the next iOS release handoff](ios-release.md), recording stale source version/build settings, prior 1.0.2 release-branch history, verification scope, known Mac QA suspension limitation, and the required live App Store Connect/candidate checks. No release numbers were guessed or reused.
- Fresh production iOS Release compilation, viewport geometry/sequence checks, plist/privacy validation and whitespace checks passed. Android migration build/test results are recorded separately. No signed archive, upload or submission was performed.

## December 14, 2026 — Android Compose and editor state migration

- Resumed the paused migration after the Mac QA investigation. Replaced ViewBinding controls/dialogs with Compose, retaining the custom native drawing view through `AndroidView` and the shared engine.
- Added typed editor actions, explicit output phases and acknowledged notices, injected photo/output/palette services, and kept native pointer input synchronous. Documented coordinate ownership, cancellation and export boundaries in code.
- Added independent full-document rendering/export, whole-photo fitting, explicit eraser mapping, delayed Fill commit, and a small saved-state record for a pending PNG destination picker. Kept Android centered zoom and sRGB output; microscope panning and wide-color support remain later work.
- Debug and unsigned Release builds passed, along with 15 editor and 9 shared host tests. Android lint passed with zero errors and 51 warnings; the two device checks compile but were not run.
- See [the migration review and verification](android-compose-migration.md). Android physical verification is blocked by the unavailable phone; no emulator or mirroring app was launched. Existing Apple/shared changes and personal IDE files were preserved. Nothing was committed or uploaded.

## December 14, 2026 — Mac QA background termination

- Investigated Stefan's repeated QA crashes during the Android architecture work. Both newest QA reports are RunningBoard `0xdead10cc` suspension terminations, separate from the App Store color-conversion trap.
- System logs identify Apple's Metal `archiveUsage.db/lock.mdb` cache outside the permitted lock directories in the manually wrapped iOS-on-Mac QA installation. Relocated only that generated QA cache intact into an allowed temporary directory and linked its old location; production app and source unchanged.
- See [evidence, local workaround, rollback, and lifecycle verification](microscope-verification/2026-12-14/mac-qa-suspension.md). Mac release verification must include supported installation plus background/suspend/resume, beyond the earlier drawing and export checks.

## December 14, 2026 — Apple microscope viewport

- Implemented the microscope plan using a native scroll viewport over fixed document geometry. Added Hand, temporary Space navigation, Fit, magnification controls, accessible pan actions, and sharp viewport-sized P3 redraws.
- Switched Apple photo placement to aspect fit, kept full-document Save/Share dimensions stable, and guarded navigation against transient marks/fills and uneven finger lifts. Documented those contracts in source, including the shared engine's unscaled-coordinate contract.
- Passed final iPhone/Mac QA builds, the production Release build, pure geometry/sequence checks, and physical iPhone integration checks. Stefan confirmed actual iPhone multi-touch and Mac trackpad/Space behavior. Mac mouse walkthrough passed; before/after navigation Save outputs were byte-identical.
- See [verification evidence and remaining coverage](microscope-verification/2026-12-14/README.md). Android code documentation and implementation will follow in the Android phase; native Mac release integration is still separate.

## December 14, 2026 — shared color model and Apple integration

- Implemented immutable extended sRGB colors in the shared engine, with explicit eraser intent and an integer compatibility adapter for existing Android callers.
- Added Apple color conversion, stroke mapping, P3 rendering, PNG export, and versioned saved-swatch storage. The initial clamping workaround was replaced with preservation of valid extended values.
- Passed 9 current shared tests, the production iOS Release build, and final production-code integration checks on the physical iPhone 17 Pro. Tested the editor interactively on macOS in the iPad-compatible runtime, including mouse drawing, fill changes, Blend, undo/redo, Save, and Share entry. Stefan confirmed custom-color fill/drawing without a crash.
- Fixed the Mac Blend label width. Registered the Mac for development testing after Stefan explicitly approved the account/provisioning change.
- Saved the [verification evidence and remaining release scope](color-verification/2026-12-14/README.md). Android wide-color rendering and native Mac build integration remain pending.

## December 14, 2026 — Mac color crash investigation

- Stefan reported crashes while switching fill colors and drawing on the Mac. The installed app was the iPhone and iPad version running on Apple silicon, not a dedicated Mac build.
- The local crash report for App Store version 1.0.2 (5) identifies a trap in the custom color change handler. The installed binary's instructions show that converting a negative red component to `UInt32` caused the trap. Color pickers can provide extended-range values.
- The source fix rejects non-finite RGB components and clamps finite values to 0...1 before conversion. Focused checks passed for negative, over-range, normal, NaN, and infinite components, and an unsigned iOS build succeeded. A Mac regression walkthrough and a released fix are still required. The local Mac development profile did not include the Mac, preventing a signed run of the candidate.
- An isolated universal Catalyst build probe failed because the requested Intel architecture is not configured. An Apple silicon-only probe compiled the Swift UI but failed to link: Gradle supplied an iOS simulator framework to the Mac Catalyst linker. The installed Kotlin/Native distribution has iOS and macOS targets but no Mac Catalyst target; a dedicated Mac release needs a compatible shared-engine integration, followed by full Mac QA.
- Regression sequence: select custom colors, switch to Fill, fill the canvas, switch colors and fill again, draw strokes, and check undo, redo, and export. Also check window resizing and mouse input in the intended Mac build.

## December 14, 2026 — wide-color prototype

- Added a reproducible Mac Core Graphics prototype and a separate UIKit probe app; the installed CreaXionz app was not replaced.
- Verified explicit 16-bit P3 PNG round trips on Mac and the physical iPhone 17 Pro, iOS 27.3. Mac checks also exercised translucent strokes and an erased region.
- Found that compositing space affects blend appearance and that UIKit renderer range/profile settings alone did not preserve the saturated test color in the first phone report. The explicit P3 export passed. The phone connection failed before the expanded diagnostic report could be retrieved.
- Recorded the existing shared-core/platform split and the proposed shared color model with platform-specific rendering/export services in the [prototype results](color-prototype/2026-12-14/README.md). Production integration, migration, full flow QA, Android adaptation, and the dedicated Mac build remain pending.

## December 13, 2026 — canvas controls

**Observed session window:** 12:58–15:15 Central, approximately **2 hours 17 minutes elapsed**. The start is the earliest timestamped build in this conversation; inspection and planning began earlier. This window includes conversation pauses and build waits, so it is **not a measured active or billable time total**.

Work recorded in this session:

- Expanded brush sizes and added custom colors that can be saved and removed.
- Added pinch zoom and a color blending toggle while retaining selected color and stroke colors.
- Added an eraser with five sizes, including undo and redo behavior.
- Added hide and show controls for the editor layout, leaving canvas dimensions stable while controls move.
- Built both platforms, ran the shared Android drawing engine tests, and installed and launched the iOS build on a physical iPhone. The updated visible iOS layout was captured on the device; the hide and show action itself was not physically exercised.

The editor additions were committed as `3600166`. Git timestamps record commits but cannot establish time spent.

## December 13, 2026 — background Fill continuation

**Observed window:** approximately 15:49–15:57 Central, about 8 minutes elapsed. This includes conversation and local build waits and is not a measured active-hours total.

- Added a color Fill tool with a reveal from the tap point on iOS and Android.
- Added a choice to replace a background photo or keep it above the new color.
- Verified local platform builds and shared Android drawing tests. Release packaging and App Store upload remain paused at Stefan’s request.

## December 13, 2026 — Remove fill continuation

**Observed window:** approximately 16:01–16:04 Central, about 3 minutes elapsed, including local build waits. This is not measured active time.

- Added Remove fill to the Fill controls on iOS and Android. It restores the paper color while retaining strokes and any photo.
- Verified local platform builds and shared Android drawing tests. The iPhone still had an active colored canvas, so this change was not installed over that session.
