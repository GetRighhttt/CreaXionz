# Mac QA suspension failure

December 14, 2026. Stefan reported repeated crashes in **CreaXionz QA**, not the installed App Store app. Android Compose/MVI implementation was paused for investigation.

## Evidence

The local reports at 18:54:30 and 19:41:05 CST identify `com.stefan.creaxionz.applecolorchecks`, version 1.0.1 (3), with `EXC_CRASH / SIGKILL`, RunningBoard termination `0xdead10cc`, and a background process role. The later process launched at 19:16:58; it was not a startup exception. Its main thread was idle in the event loop.

The unified system log identifies the precise cause for both reports:

```text
Suspending task.
Found locked file lock: $DARWIN_USER_CACHE_DIR/com.stefan.creaxionz.applecolorchecks/
  com.stefan.creaxionz.applecolorchecks/com.apple.metal/archiveUsage.db/lock.mdb
RunningBoard terminated ... because it was suspended while holding a shared file lock.
```

RunningBoard allowed locks under the app's Foundation cache directory, the user's home, or the user's temporary directory. The Metal shader cache above was outside those locations in this manually wrapped iOS-on-Mac QA installation. Apple's [SIGKILL documentation](https://developer.apple.com/documentation/xcode/sigkill) explains this termination code. This is separate from the App Store version's earlier extended-color integer-conversion trap.

## Local QA workaround

With QA quit cleanly, its generated `com.apple.metal` directory was moved intact to `/private/tmp/creaxionz-qa-metal-cache-20261214`. The original path is now a symbolic link to that directory. This keeps the resolved cache files in the temporary directory allowed by RunningBoard. No drawing, preference, production source, or App Store app was changed. No protection was disabled.

This is a reversible, machine-local diagnostic workaround for the temporary QA installation, **not a release fix**. Quit QA before undoing: replace the symlink with the intact directory at its current target. If macOS clears the temporary target, quit QA and remove the dangling symlink so Metal can rebuild its cache, then reevaluate the supported installation path.

Adding App Sandbox entitlements to a separate experimental QA copy was rejected by provisioning verification; that copy was not used. The original correctly signed QA executable remains unchanged. Do not ship hand-edited signing metadata or transfer this cache workaround into production startup code.

## Verification

After relocation, QA launched and passed its production-code color and viewport checks. A red stroke was drawn; after hiding/minimizing and reopening the editor the same process and enabled Undo remained, demonstrating the session was retained. The OS did not emit a confirmed suspension event during this short check, so full suspension/resume remains unverified. A subsequent clean Quit → launch also passed the color and viewport checks and reopened the QA screen. Full OS suspension/resume remains a release check; these short checks do not establish long-idle stability.

Before a Mac release, verify the supported Xcode/TestFlight/App Store installation path and repeat background/suspend/resume checks, including after drawing, custom colors, Save, Share, and idle time. Earlier drawing and export checks did not establish background lifecycle stability.
