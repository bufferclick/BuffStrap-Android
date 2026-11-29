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

### Experimental root access

Ordinary app sandboxing prevents this app from writing Roblox's private files.
On a rooted device, opt in under Settings → FastFlag access. When launching,
BuffStrap requests `su`, saves the previous file once, force-stops Roblox, and
writes `ClientAppSettings.json` under
`/data/user/<current-user>/com.roblox.client/files/exe/ClientSettings/`. It
keeps the target owned by Roblox and restores the SELinux label. Use **Restore
original file** before uninstalling BuffStrap or disabling root if you want to
undo the change. Restore replaces subsequent changes to that file. Disabling
the switch alone stops future writes; it does not undo a previous one.

**Writing a file is not proof that Roblox loads it.** This path is reported by
community members, but reports conflict on whether current Android Roblox builds
read it. No physical-device test has been performed here. Roblox's
[official allowlist](https://devforum.roblox.com/t/allowlist-for-local-client-configuration-via-fast-flags/3966569)
can change, and non-allowlisted flags are ignored. Roblox may change the path or
behavior. Root may present security and stability risks. If the root operation
fails, BuffStrap reports the error and does not launch Roblox; disable root mode
to launch normally. The experimental method does not patch or re-sign Roblox.
Shizuku is **not implemented**: its normal shell identity does not have root
access to the private path. Some community launchers claim a different
`/data/local/tmp/ClientAppSettings.json` path works through Shizuku, but this is
not independently verified here and it is not used by BuffStrap.

Research: [Roblox allowlist](https://devforum.roblox.com/t/allowlist-for-local-client-configuration-via-fast-flags/3966569),
[community Android path and conflicting report](https://devforum.roblox.com/t/fast-flags-clientappsettingsjson-folder-locations-for-most-os-eg-windows-macos-android-and-ios/3180597),
[community launcher describing Shizuku and root](https://github.com/al1n04ka/S-DroidStraps).
Other Windows-only features including client installation, mods, desktop
integrations and account sessions remain unimplemented.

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
