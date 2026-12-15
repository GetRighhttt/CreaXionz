"""Build an isolated verification app using production source files and the shared Kotlin phase."""

import argparse
import shutil
from pathlib import Path

parser = argparse.ArgumentParser()
parser.add_argument("output", type=Path)
args = parser.parse_args()
repo = Path(__file__).resolve().parents[2]
output = args.output.resolve()
sources = output / "Sources"
sources.mkdir(parents=True, exist_ok=True)
for source in (repo / "iosApp/CreaXionz").iterdir():
    if source.name == "CreaXionzApp.swift":
        continue
    target = sources / source.name
    if target.is_symlink():
        target.unlink()
    if source.is_dir():
        shutil.copytree(source, target, dirs_exist_ok=True)
    else:
        shutil.copy2(source, target)
for source in (repo / "tools/apple-color-checks").glob("*.swift"):
    target = sources / source.name
    if target.is_symlink():
        target.unlink()
    shutil.copy2(source, target)
project = output / "AppleColorChecks.xcodeproj"
project.mkdir(exist_ok=True)
s = (repo / "iosApp/CreaXionz.xcodeproj/project.pbxproj").read_text()
s = s.replace("path = CreaXionz;", "path = Sources;")
s = s.replace('"$(SRCROOT)/../shared/', f'"{repo}/shared/')
s = s.replace('INFOPLIST_FILE = "CreaXionz-Info.plist";', f'INFOPLIST_FILE = "{repo}/iosApp/CreaXionz-Info.plist";')
s = s.replace("com.stefan.creaxionz;", "com.stefan.creaxionz.applecolorchecks;")
s = s.replace("INFOPLIST_KEY_CFBundleDisplayName = CreaXionz;", 'INFOPLIST_KEY_CFBundleDisplayName = "CreaXionz QA";')
s = s.replace('cd \\"$SRCROOT/..\\"', f'cd \\"{repo}\\"')
(project / "project.pbxproj").write_text(s)
print(project)
