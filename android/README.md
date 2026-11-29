# BuffStrap for Android

This is an Android companion, not a port of the Windows Roblox bootstrapper. It
uses BuffStrap's logo and a phone-adapted dark launcher. It opens the installed
`com.roblox.client`, and can save favorites by place ID and hand their official
Roblox links to Roblox (or a browser if the installed app cannot handle them).
Sign-in, account switching, updates and launching an experience are controlled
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

Roblox must be installed as an Android package to launch. BuffStrap opens the
store when it is missing; no verified direct official APK download source is
implemented. Installing a package and its launcher icon are separate: a launcher
may let you hide the icon, but BuffStrap cannot guarantee that on all devices.
Windows-only features including client installation, mods, desktop integrations
and account sessions remain unimplemented.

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
