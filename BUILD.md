# Protect Shield build and verification

## Android phone

Sign in to GitHub in your browser and open the [APK workflow](https://github.com/swamyveeranna/Protect-shield-/actions/workflows/build-apk.yml). Download **ProtectShield-Scanner** from a successful run of main. Extract ProtectShield-Scanner.apk. The scanner is a non-debuggable test build signed with a temporary CI test certificate. It cannot read notifications. Signatures can change between builds. For updates use a stable key you own. A build passing emulator tests does not imply Play Protect approval.

If Play Protect blocks an installation, stop and keep it enabled. A generic sensitive-access warning does not establish the specific trigger. The older Monitor APK declares a notification listener service even when monitoring is off. The scanner omits this component and its code entirely. The CI scanner check inspects the final signed package for permissions, services and listener code.

## Monitor edition and Google Play

The **Monitor-unsigned-bundle-for-developers** artifact is an Android App Bundle for review, not an installable APK. Nothing is submitted to Play automatically.

1. In Android Studio open the project, use **Build → Generate Signed Bundle / APK → Android App Bundle**, select the app module and the **monitorRelease** variant. Use your private upload key and store a backup outside this repository. If the app is already registered, use its existing package and signing setup. Never send a key or password in chat.
2. Confirm the application ID, target API requirements, native library compatibility, app identity and version code for your Play developer account. Prepare the privacy policy, in-app disclosure, consent and any Play declarations for notification access. Review the actual app and dependencies when completing Data safety.
3. In Play Console, configure Play App Signing, create an [internal test](https://support.google.com/googleplay/android-developer/answer/9845334) and upload the signed AAB. Add consenting testers and use the opt-in link once it is available. Google controls distribution and review. A signature alone cannot resolve a policy block.
4. If you believe a package is incorrectly flagged, use Google's [Play Protect information and appeal process](https://developers.google.com/android/play-protect/appeals). Do not disable device protections.

## Android Studio or command line

Clone or extract the repository. Open the directory with settings.gradle in Android Studio. Set Gradle JDK 17, select the wrapper, install Android SDK platform 35 and build tools 34.0.0 and sync. Run the app on API 26 or newer. No model generation or Python setup is needed for an ordinary build.

With ANDROID_HOME configured and a JDK 17 on PATH, use the following from the root.

```sh
# macOS / Linux
sh gradlew :app:testManualDebugUnitTest :app:assembleManualPreview
# With one emulator or dedicated test device connected
sh gradlew :app:connectedManualPreviewAndroidTest
```

```powershell
# Windows PowerShell
.\gradlew.bat :app:testManualDebugUnitTest :app:assembleManualPreview
.\gradlew.bat :app:connectedManualPreviewAndroidTest
```

Output: app/build/outputs/apk/manual/preview/app-manual-preview.apk. Initial Gradle downloads need Internet access. Runtime inference stays offline.

## Optional Termux route

On ARM64 Android with a working JDK 17, native aapt2 and an Android SDK under ANDROID_HOME, clone into Termux home (shared storage can prevent execution). Run `bash build-termux.sh`. Android is an unofficial SDK host. Some Linux executables require x86-64. Prefer the hosted build if native dependencies fail.

## Model and parity

Use 64-bit Python 3.12 in an isolated virtual environment. From the repository root:

```sh
python -m pip install -r requirements.txt
python train.py --check
# Only when deliberately replacing the bundled model
python train.py
```

The exporter validates the graph, compares every binary input against scikit-learn and verifies synthetic features. It writes a Base64-encoded ONNX protobuf into app/src/main/assets. The phone decodes it once when the model is first needed. Shared regex order is part of the model interface. Test changes against both Java and Python fixtures.

## Device checks

1. Open the scanner. Share synthetic plain text and verify it waits for you to tap Scan offline. Change language, switch themes, rotate and try larger system font sizes.
2. Test the README examples in airplane mode. Scan a locally generated QR containing a reserved example URL. Check that the browser never opens. A photo without a code must show a decode error.
3. Steps 3–5 apply only to the monitor edition. On a dedicated test device, choose one installed supported messaging app, enable monitoring and grant warning and listener permissions. Use only synthetic messages sent from a test account. Check that previews from other apps do not change the counts.
4. Send a fresh suspicious and a benign example. Compare flags with actual notifications. Repeated identical updates with the same key within 15 seconds should count once. Notification group summaries, hidden bodies and oversized text may not be checked.
5. Disable alerts, revoke access, re-enable, reboot, and verify the dashboard. Confirm no new checks after access is revoked. Reset counts, then relaunch. Android may restrict some sideloaded listeners. Do not bypass a device policy.

## Before distribution

Audit dependencies and notices, 16 KB native page support, release signing, notification permission disclosures and Play policy. Keep signing keys outside source control. Evaluate real opt-in data with a campaign-separated test set. Report precision, recall, coverage and false alerts per 1,000 legitimate notifications by script. Do not publish accuracy claims derived from synthetic samples.

## Notification delivery regression test

The API 35 CI job uses a disposable emulator. The instrumentation-only ListenerTest checks a test warning with monitoring off, then uses Android's notification shell to publish invented previews from a separate source. It checks source selection, a benign update, a model alert, private alert content, duplicate suppression, pause and revocation. It removes listener access in cleanup. The shell fixture is not part of the app or its list of selectable sources. Regular local instrumentation skips it. Do not opt a personal phone into the disposable emulator test. Testing a real messaging app on a phone remains separate.
