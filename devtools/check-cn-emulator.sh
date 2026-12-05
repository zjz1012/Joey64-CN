#!/usr/bin/env bash
set -euo pipefail
apk=app/build/outputs/apk/debug/app-debug.apk
package_name=$("$ANDROID_HOME/build-tools/35.0.0/aapt2" dump badging "$apk" | sed -n "s/^package: name='\([^']*\)'.*/\1/p")
test -n "$package_name"
adb shell getprop ro.product.cpu.abilist | grep -qw arm64-v8a || {
    echo 'Android image must provide ARM64 native translation for this APK.' >&2
    exit 1
}
adb install "$apk"
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard
adb shell settings put secure immersive_mode_confirmations confirmed
mkdir -p emulator-diagnostics
check_locale() {
    local locale=$1 expected=$2
    adb shell am force-stop "$package_name"
    adb shell cmd locale set-app-locales "$package_name" --locales "$locale"
    adb shell cmd locale get-app-locales "$package_name" | grep -F "$locale"
    adb shell am start -W -n "$package_name/com.joeysretro.joey64.launcher.LauncherActivity"
    for attempt in {1..8}; do
        if adb shell uiautomator dump /data/local/tmp/joey64-layout.xml; then
            adb shell cat /data/local/tmp/joey64-layout.xml > "emulator-diagnostics/$locale.xml"
            if grep -F "$expected" "emulator-diagnostics/$locale.xml" >/dev/null; then
                return
            fi
            # Some system images show the immersive-mode confirmation despite the stored preference.
            local tap
            tap=$(python3 - "emulator-diagnostics/$locale.xml" <<'PY'
import re
import sys
import xml.etree.ElementTree as ET

for node in ET.parse(sys.argv[1]).iter("node"):
    if node.get("package") == "com.android.systemui" and node.get("text") == "Got it":
        coords = [int(n) for n in re.findall(r"\d+", node.get("bounds", ""))]
        if len(coords) == 4:
            x1, y1, x2, y2 = coords
            print((x1 + x2) // 2, (y1 + y2) // 2)
        break
PY
)
            if [[ -n $tap ]]; then
                read -r x y <<< "$tap"
                adb shell input tap "$x" "$y"
            fi
        fi
        sleep 2
    done
    adb pull /data/local/tmp/joey64-layout.xml "emulator-diagnostics/$locale.xml" || true
    adb exec-out screencap -p > "emulator-diagnostics/$locale.png" || true
    adb shell dumpsys activity activities | grep -F topResumedActivity || true
    adb logcat -b crash -d > "emulator-diagnostics/$locale-crashes.txt" || true
    echo "Missing expected first-run title for $locale: $expected" >&2
    exit 1
}
check_locale zh-CN '选择 ROM 文件夹'
check_locale en 'Choose your ROMs folder'
