#!/data/data/com.termux/files/usr/bin/bash
set -eu
cd "$(dirname "$0")"
export ANDROID_HOME="${ANDROID_HOME:-$HOME/android-sdk}"
if [ -d "$PREFIX/lib/jvm/java-17-openjdk" ]; then
    export JAVA_HOME="$PREFIX/lib/jvm/java-17-openjdk"
fi
test -f "$ANDROID_HOME/platforms/android-35/android.jar" || {
    echo "Install platform 35 under ANDROID_HOME before building." >&2
    exit 1
}
aapt_path="$(command -v aapt2)" || { echo "Missing native aapt2" >&2; exit 1; }
sh gradlew --no-daemon -Dorg.gradle.native=false \
    -Pandroid.aapt2FromMavenOverride="$aapt_path" :app:assembleManualPreview "$@"
