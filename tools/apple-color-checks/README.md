# Apple color integration checks

This separate app compiles the production Apple sources and the real shared Kotlin framework. It runs a deterministic color/migration/export walkthrough with isolated preferences, saves its report and PNGs to Documents, and provides **Open drawing editor** for interactive checks of the actual editor. It does not replace the installed CreaXionz app.

Use a fresh temporary output directory. The generator copies current production sources and assets at invocation time, excluding the production `@main` entry point. Regenerate after changing source; the copied project is not a maintained checkout.

```sh
python3 tools/apple-color-checks/make_project.py /tmp/creaxionz-production-color-checks
xcodebuild -project /tmp/creaxionz-production-color-checks/AppleColorChecks.xcodeproj \
  -scheme CreaXionz -configuration Debug -destination 'id=DEVICE_UDID' \
  -derivedDataPath /tmp/creaxionz-production-color-checks/DerivedData \
  DEVELOPMENT_TEAM=TEAM_ID build
```

Install the built app with `xcrun devicectl device install app`, then launch `com.stefan.creaxionz.applecolorchecks`. Retrieve Documents through `devicectl device copy from`, using the `appDataContainer` domain and that bundle ID.

The app checks migration and swatch reload, full color through shared stroke history, P3 brush and fill export, blending, erasing, top-origin coordinates, preview agreement, photo orientation, export state transitions, invalid geometry recovery, and worker cancellation. Reopened PNGs must have Display P3 profiles, 16-bit components, and pixel error below 0.002 against the expected P3 values.

For Mac verification, use Xcode's Designed for iPad destination and development provisioning for the actual Mac. Running the built iOS app requires the Mac iOS-app packaging/installation path; opening its bare build product is insufficient. The December 14 check used a local wrapper around the properly signed app and did not modify its signed executable. A dedicated native Mac/Catalyst build is a separate target.
