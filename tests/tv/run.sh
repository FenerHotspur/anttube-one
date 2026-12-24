#!/bin/bash
# Builds the probe app and runs the smoke test. Called by .github/workflows/tv-test.yml.
set -e
cd "$(dirname "$0")/../.."
BT=$(ls -d "$ANDROID_HOME"/build-tools/* | sort -V | tail -1); PF=$(ls "$ANDROID_HOME"/platforms/*/android.jar | sort -V | tail -1)
"$BT/aapt2" link -o /tmp/probe-u.apk -I "$PF" --manifest tests/tv/probe/AndroidManifest.xml
"$BT/zipalign" -f 4 /tmp/probe-u.apk /tmp/probe.apk
[ -f /tmp/probe.jks ] || keytool -genkeypair -keystore /tmp/probe.jks -storepass probe123 -alias p -keyalg RSA -dname CN=probe
"$BT/apksigner" sign --ks /tmp/probe.jks --ks-pass pass:probe123 /tmp/probe.apk
python3 -c "import PIL" 2>/dev/null || pip install -q --break-system-packages pillow || true
python3 tests/tv/smoke.py app/build/outputs/apk/debug/app-debug.apk /tmp/probe.apk tv-results 2>&1 | tee tv-results.txt
exit "${PIPESTATUS[0]}"
