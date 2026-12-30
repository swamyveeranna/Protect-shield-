# Protect Shield Android demo

Open Actions → Android APK → latest successful run → Artifacts → ProtectShield-debug. Extract the ZIP and install ProtectShield.apk on a test phone. Debug builds can use different keys across runs. Use a test profile and keep important data elsewhere.

## Local build
Use Python 3.12 in a virtual environment, JDK 17, Gradle 8.9, Android SDK platform 35 and build tools 34.0.0. Set ANDROID_HOME. From the repository root run

    python -m pip install -r requirements.txt
    python train.py
    gradle :app:assembleDebug

Output is app/build/outputs/apk/debug/app-debug.apk. The exporter checks all 64 feature combinations against scikit-learn. Generated assets are bundled during assembly.

## Test before granting access
In airplane mode manually check "Lunch tomorrow" and "Urgent verify bank account https://test.invalid". Only the second should trigger. The English demo uses 18 invented examples and cannot distinguish "share OTP" from "never share OTP". It detects link presence only. Do not rely on it for safety.

Optional monitoring reads visible notification previews across apps, including private messages. Enable warnings and notification access only after reviewing this source. Test with a local reminder, refresh counters, then revoke access in Android settings. No message history is saved by this app. Event counters persist until reset. Warnings have a shared 15 second cooldown. Redaction, duplicates and queue overflow can affect results. No automatic blocking, link opening or cloud inference.
