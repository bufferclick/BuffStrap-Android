# BuffStrap for Android

This is an Android companion, not a port of the Windows Roblox bootstrapper. It
uses BuffStrap's logo and a phone-adapted dark launcher. It opens the installed
`com.roblox.client`, and can save favorites by place ID and hand their official
Roblox links to Roblox (or a browser if the installed app cannot handle them).
Sign-in, account switching and launching an experience are controlled
by Roblox, not BuffStrap. Roblox link handling can vary by device and app version.

The FastFlag editor stores a local list and imports/exports a JSON object via the
system document picker. The home page offers mesh detail (using the same four
LOD values as Windows BuffStrap), texture quality and FRM quality presets. The
texture control selects low quality, **not removal of all textures**.

### Testing FastFlags without root (Android 11+)

The previous test build only supported root; it cannot work on an unrooted phone.
This build adds an **experimental Shizuku shared-file test**:

1. Install [Shizuku](https://shizuku.rikka.app/) from its official source.
   Enable Developer options and wireless debugging, pair inside Shizuku and press
   Start. [Official setup guide](https://shizuku.rikka.app/guide/setup/).
   You normally need to start it again after a reboot.
2. In BuffStrap, choose Settings → FastFlag access → Shizuku shared file.
   Authorize BuffStrap when Shizuku asks. You can select No access to launch
   normally without flags.
3. Add flags or enable the gray-sky test flag. Use **Test write without
   launching**, then launch Roblox. The write result confirms the JSON was read
   back from disk; it does not verify that Roblox reads or applies it.
4. Try the JSON formats (preserve types, strings, native booleans/integers).
   These are three payload variations for the **same path**, not three proven
   Roblox mechanisms. Compare the same experience after a full Roblox restart.
5. Before uninstalling BuffStrap, select the method you used and tap Restore.
   Switching methods or disabling them does not undo previous writes.

This mode uses the official Shizuku UserService API and writes
`/data/local/tmp/ClientAppSettings.json` using the shell identity. It force-stops
Roblox for the current Android user. The file is shared with other tools; the
first write backs up an existing file and its mode. Restore refuses to overwrite
a file that another tool changed in the meantime. Existing files owned by a
different UID are not replaced. Failures may require manual recovery using a
shell; don't use the mode if you are uncomfortable with that. The fixed backup
and metadata are stored alongside the file. Do not share your JSON if it contains
sensitive information.

### Optional root method

Root is optional and does **not** work unless the phone is rooted and a root
manager grants permission. It writes to
`/data/user/<current-user>/com.roblox.client/files/exe/ClientSettings/` and
backs up the previous file. Use that method's Restore button before uninstalling.

**Neither method has been tested on a physical device.** Community launchers
claim the shared path works, but reports conflict about whether current Roblox
Android builds load local FastFlags at all. Roblox's
[allowlist](https://devforum.roblox.com/t/allowlist-for-local-client-configuration-via-fast-flags/3966569)
can change, and unsupported flags are ignored. These methods do not circumvent
Roblox's allowlist or patch the APK. Roblox may change the path or behavior.
Sources: [community private path and conflicting report](https://devforum.roblox.com/t/fast-flags-clientappsettingsjson-folder-locations-for-most-os-eg-windows-macos-android-and-ios/3180597),
[community shared-path launcher](https://github.com/al1n04ka/S-DroidStraps),
[official Shizuku API and shell limitations](https://github.com/RikkaApps/Shizuku-API).

### Paste FastFlags

In **Configure settings → FastFlag editor → Paste JSON**, paste a JSON object.
Choose **Merge** to retain existing flags (matching names are replaced), or
**Replace** to discard the old list. The file picker remains available. Invalid,
nested, null, excessively large, or non-object input is rejected without changing
your flags. Values are still applied only when an enabled access method writes
them. Importing a flag does not mean Roblox will accept it.

### Experimental FPS counter

Use **FPS Counter** on the home screen, start Shizuku and grant overlay permission.
Drag the compact label to move it; BuffStrap stores its position across restarts and
scales it after screen rotation. Stop it from the home menu or its notification.
The monitor stays visible over other apps while running and uses a foreground
service; no screen recording or game modification is performed. Notification
permission is optional; use the home menu to stop it if notifications are denied.

Through Shizuku, a read-only service finds Roblox SurfaceView layers and samples
SurfaceFlinger actual-present timestamps. This estimates the selected layer's
presented FPS, **not** the display refresh rate or an engine instrumentation
counter. It can show `FPS --` if access, matching layers, or fresh frames are
unavailable; it may measure a non-game Roblox surface. Samsung/device and Roblox
compatibility, overlay behavior and accuracy have not been tested on-device.
The Android platform does not expose a universal public API for another app's
in-game FPS. The counter is not a guarantee of accuracy or performance gains.

### Download Roblox from a mirror

**Download / update Roblox** contacts the unofficial third-party APKPure Android
API, shows the version and asks for confirmation. It chooses the highest version
code of the compatible standalone APKs in the API response, rather than the old
x86-only rbxoffsets mirror. APKPure can still lag Roblox or stop serving an APK;
this is not an official Roblox source. If the API lists a newer compatible split
bundle but no equivalent standalone APK, BuffStrap refuses to install the older
build instead of silently downgrading. Split bundles are not yet supported.

The download goes to BuffStrap's private cache, not Downloads. Before opening
Android's installer, BuffStrap verifies the mirror's size and SHA-256 (which only
checks consistency with the same mirror), checks the package name, version,
Android/CPU compatibility and pins the SHA-256 of the Roblox signing certificates listed by
[Privacy Guides](https://github.com/privacyguides/verified-apps/issues/4244)
and [APKMirror](https://www.apkmirror.com/apk/roblox-corporation/roblox/roblox-2-741-1062-release/roblox-2-741-1062-android-apk-download/).
Android's installer verifies the APK signature and asks for user approval. A
certificate rotation or another Roblox distribution key will be rejected until
independently verified and updated; the pin is not an official Roblox statement.
Installing an update signed with a different key than your existing Roblox is
rejected by Android. Never uninstall Roblox to force an update without backing up
or understanding the potential loss of data.

Android may ask you to allow BuffStrap to install unknown apps, then confirm the
installation. The cached APK is removed when the install finishes or is cancelled;
interrupted files are removed after a day or by Android's normal cache cleanup.
Roblox **must be installed** as an Android package to run and will appear in the
installed-app list. A launcher may let you hide its icon, but BuffStrap cannot
guarantee that. Roblox recommends official stores for trusted installation and
[may enforce device/app integrity](https://en.help.roblox.com/hc/en-us/articles/49648939984916-Android-Remote-Attestation),
so a mirrored APK is not guaranteed to run. Real-device install and update testing
is still required. Windows-only mods, desktop integrations and account sessions
remain unimplemented.

## Build and releases

Requires JDK 17, Android SDK 35 and Gradle 8.9. From this directory run
`gradle assembleDebug lintDebug testDebugUnitTest`. The debug APK is in
`app/build/outputs/apk/debug/`. GitHub Actions builds it for each push and PR
and uploads it as the `buffstrap-android-debug` artifact. Debug APKs are for
testing and their signing keys are not stable across GitHub runners.

The existing Windows release workflow also builds a signed `BuffStrap-Android.apk`
and attaches it to each stable or alpha release. Before tagging, configure the
following repository Actions secrets using a persistent Android release keystore:

* `ANDROID_KEYSTORE_BASE64`: base64-encoded keystore file
* `ANDROID_KEYSTORE_PASSWORD`: keystore password
* `ANDROID_KEY_ALIAS`: signing key alias
* `ANDROID_KEY_PASSWORD`: signing key password

Keep a secure backup of the same keystore; changing it prevents normal APK
updates. Tagged builds deliberately fail rather than publish an unsigned or
randomly signed APK if these secrets are missing. Do not commit the keystore.
The version name comes from `BuffStrap.Version.props`; CI uses the workflow's
increasing run number for Android's version code. Use this same release workflow
for later builds so signed APKs can be installed as updates. The app has not been
verified against all Roblox or Android versions; test launch and experience links
on a physical device before publishing.
