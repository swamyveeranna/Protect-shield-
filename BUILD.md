# Protect Shield build and verification

## Android phone

Use a signed-in browser to open [the APK workflow](https://github.com/swamyveeranna/Protect-shield-/actions/workflows/build-apk.yml). Pick a successful build of main or choose Run workflow. Download ProtectShield-debug under Artifacts and extract ProtectShield.apk. Push builds run additional smoke tests on an API 35 emulator. Manual builds can opt in via the emulator input. The APK is uploaded before those tests, so check the full run status. Artifacts expire. Debug signing keys can differ between runners. A signature mismatch prevents upgrades. Use a test profile and preserve important data before changing installations. This is not a release-signed Play Store build.

## Android Studio or command line

Clone or extract the repository. Open the directory with settings.gradle in Android Studio. Set Gradle JDK 17, select the wrapper, install Android SDK platform 35 and build tools 34.0.0 and sync. Run the app on API 26 or newer. No model generation or Python setup is needed for an ordinary build.

With ANDROID_HOME configured and a JDK 17 on PATH, use the following from the root.

```sh
# macOS / Linux
sh gradlew :app:testDebugUnitTest :app:assembleDebug
# With one emulator or dedicated test device connected
sh gradlew :app:connectedDebugAndroidTest
```

```powershell
# Windows PowerShell
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug
.\gradlew.bat :app:connectedDebugAndroidTest
```

Output: app/build/outputs/apk/debug/app-debug.apk. Initial Gradle downloads need Internet access. Runtime inference stays offline.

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

1. Start on the Overview screen with monitoring off. Change language, switch themes, rotate and try larger system font sizes.
2. Test the README examples in airplane mode. Scan a locally generated QR containing a reserved example URL. Check that the browser never opens. A photo without a code must show a decode error.
3. On a dedicated test device, choose one installed supported messaging app, enable monitoring and grant warning and listener permissions. Use only synthetic messages sent from a test account. Check that previews from other apps do not change the counts.
4. Send a fresh suspicious and a benign example. Compare flags with actual notifications. Repeated identical updates with the same key within 15 seconds should count once. Notification group summaries, hidden bodies and oversized text may not be checked.
5. Disable alerts, revoke access, re-enable, reboot, and verify the dashboard. Confirm no new checks after access is revoked. Reset counts, then relaunch. Android may restrict some sideloaded listeners. Do not bypass a device policy.

## Before distribution

Audit dependencies and notices, 16 KB native page support, release signing, notification permission disclosures and Play policy. Keep signing keys outside source control. Evaluate real opt-in data with a campaign-separated test set. Report precision, recall, coverage and false alerts per 1,000 legitimate notifications by script. Do not publish accuracy claims derived from synthetic samples.

## Notification delivery regression test

The API 35 CI job uses a disposable emulator. The instrumentation-only ListenerTest checks a test warning with monitoring off, then uses Android's notification shell to publish invented previews from a separate source. It checks source selection, a benign update, a model alert, private alert content, duplicate suppression, pause and revocation. It removes listener access in cleanup. The shell fixture is not part of the app or its list of selectable sources. Regular local instrumentation skips it. Do not opt a personal phone into the disposable emulator test. Testing a real messaging app on a phone remains separate.
