"""Create an isolated Xcode project for the color probe, using the app's project layout."""

import argparse
from pathlib import Path

parser = argparse.ArgumentParser()
parser.add_argument("output", type=Path, help="New directory for the generated Xcode project")
args = parser.parse_args()
repo = Path(__file__).resolve().parents[2]
project = args.output / "ColorProbe.xcodeproj"
project.mkdir(parents=True, exist_ok=True)
source = (repo / "iosApp/CreaXionz.xcodeproj/project.pbxproj").read_text()
replacements = {
    "                B20000000000000000000010,\n": "",
    "path = CreaXionz;": f'path = "{repo / "tools/color-prototype/ios"}";',
    "ASSETCATALOG_COMPILER_APPICON_NAME = AppIcon;": "",
    'INFOPLIST_FILE = "CreaXionz-Info.plist";': "",
    'OTHER_LDFLAGS = ("$(inherited)", "-framework", DrawingShared);': "",
    "PRODUCT_BUNDLE_IDENTIFIER = com.stefan.creaxionz;":
        "PRODUCT_BUNDLE_IDENTIFIER = com.stefan.creaxionz.colorprobe;",
    "INFOPLIST_KEY_CFBundleDisplayName = CreaXionz;":
        'INFOPLIST_KEY_CFBundleDisplayName = "Color Probe";',
}
for original, replacement in replacements.items():
    if original not in source:
        raise SystemExit(f"Project layout changed; inspect the generator: {original}")
    source = source.replace(original, replacement)
(project / "project.pbxproj").write_text(source)
print(project)
