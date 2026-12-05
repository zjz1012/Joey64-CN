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
check_locale() {
    local locale=$1 expected=$2
    adb shell am force-stop "$package_name"
    adb shell cmd locale set-app-locales "$package_name" --locales "$locale"
    adb shell am start -W -n "$package_name/com.joeysretro.joey64.launcher.LauncherActivity"
    for attempt in {1..8}; do
        if adb shell uiautomator dump /data/local/tmp/joey64-layout.xml &&
           adb shell cat /data/local/tmp/joey64-layout.xml | grep -F "$expected" >/dev/null; then
            return
        fi
        sleep 2
    done
    echo "Missing expected first-run title for $locale: $expected" >&2
    exit 1
}
check_locale zh-CN '选择 ROM 文件夹'
check_locale en 'Choose your ROMs folder'
