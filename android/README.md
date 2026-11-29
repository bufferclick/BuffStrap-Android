# BuffStrap for Android

This is an Android companion, not a port of the Windows Roblox bootstrapper. It
uses BuffStrap's logo and a phone-adapted dark launcher. It opens the installed
`com.roblox.client`, and can save favorites by place ID and hand their official
Roblox links to Roblox (or a browser if the installed app cannot handle them).
Sign-in, account switching, updates and launching an experience are controlled
by Roblox, not BuffStrap. Roblox link handling can vary by device and app version.

The FastFlag editor stores a local list and imports/exports a JSON object via the
system document picker. **It does not apply flags to Roblox.** Normal Android
app sandboxing prevents BuffStrap from changing the official Roblox app's files.
Roblox's own flag restrictions also apply. Windows features that rely on the
Windows client, file modifications, desktop integrations, or session injection
are not implemented. No root, modified Roblox APK or credentials are required.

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
