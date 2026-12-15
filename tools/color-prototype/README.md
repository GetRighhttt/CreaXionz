# Color prototype

This tool is separate from the app. It tests the proposed color path before shared-model changes. It does not establish that the production drawing flow is verified.

## Mac graphics checks

From the repository root:

```sh
xcrun swiftc -parse-as-library -module-cache-path /tmp/creaxionz-swift-modules \
  tools/color-prototype/ColorPrototype.swift -o /tmp/creaxionz-color-prototype-bin
/tmp/creaxionz-color-prototype-bin build/color-prototype
```

The tool checks four known Display P3 colors through a floating-point extended sRGB image and a profiled 16-bit Display P3 PNG. It verifies reopened profiles, bit depth, and component error below 0.001. A separate P3 compositing check compares a translucent stroke and erased region against a reference. Comparison PNGs have the original on the left and the clipped sRGB approximation on the right. Their visible difference depends on the viewer and display.

## Physical iPhone probe

Generate an isolated project that references only the UIKit probe source:

```sh
python3 tools/color-prototype/make_ios_probe.py /tmp/creaxionz-color-ios
xcodebuild -project /tmp/creaxionz-color-ios/ColorProbe.xcodeproj \
  -scheme CreaXionz -configuration Debug -destination 'id=DEVICE_UDID' \
  -derivedDataPath /tmp/creaxionz-color-ios/DerivedData DEVELOPMENT_TEAM=TEAM_ID build
```

Install the product with `xcrun devicectl device install app`, then launch bundle ID `com.stefan.creaxionz.colorprobe`. The probe writes `report.txt` and its PNGs to Documents. Retrieve them with `devicectl device copy from` using the `appDataContainer` domain and that bundle ID. The existing CreaXionz app is a separate installation.

The screen includes a color picker for manual exploration. Automated checks use a deterministic P3 green; they do not simulate picker interaction or the production drawing flow. UIKit renderer-mode measurements are observations, while the explicit P3 export has pass/fail assertions. Device and OS details are recorded in the report.
