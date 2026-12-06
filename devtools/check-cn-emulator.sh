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
adb shell wm size 1280x720
adb shell wm density 160
adb shell settings put system accelerometer_rotation 0

dump_ui() {
    adb shell uiautomator dump /data/local/tmp/joey64-layout.xml >/dev/null &&
        adb shell cat /data/local/tmp/joey64-layout.xml > "$1"
}

tap_text() {
    local xml=$1 expected=$2 point x y
    point=$(python3 - "$xml" "$expected" <<'PY'
import re
import sys
import xml.etree.ElementTree as ET

root = ET.parse(sys.argv[1]).getroot()
parents = {child: parent for parent in root.iter() for child in parent}
fallback = None

for node in root.iter("node"):
    if sys.argv[2] not in (node.get("text"), node.get("content-desc")):
        continue
    coords = [int(n) for n in re.findall(r"\d+", node.get("bounds", ""))]
    if len(coords) != 4:
        continue
    x1, y1, x2, y2 = coords
    if x2 <= x1 or y2 <= y1:
        continue
    point = ((x1 + x2) // 2, (y1 + y2) // 2)
    fallback = fallback or point
    target = node
    while target is not None and target.get("clickable") != "true":
        target = parents.get(target)
    if target is not None:
        print(*point)
        break
else:
    if fallback is not None:
        print(*fallback)

PY
)
    [[ -n $point ]] || return 1
    read -r x y <<< "$point"
    adb shell input tap "$x" "$y"
}

capture_page() {
    local page=$1
    shift
    local prefix="emulator-diagnostics/$page" attempt expected matched
    for attempt in {1..8}; do
        if dump_ui "$prefix.xml"; then
            matched=true
            for expected in "$@"; do
                if ! grep -Fq -- "$expected" "$prefix.xml"; then
                    matched=false
                    break
                fi
            done
            if "$matched"; then
                adb exec-out screencap -p > "$prefix.png"
                echo "Verified $page"
                return
            fi
            if grep -Fq 'package="com.android.systemui"' "$prefix.xml"; then
                tap_text "$prefix.xml" 'Got it' || true
            fi
        fi
        sleep 2
    done
    adb exec-out screencap -p > "$prefix.png" || true
    adb shell dumpsys activity activities | grep -F topResumedActivity || true
    adb logcat -b crash -d > "$prefix-crashes.txt" || true
    echo "Missing expected text on $page: $*" >&2
    return 1
}

show_page() {
    adb shell am broadcast -a com.joeysretro.joey64.SHOW -p "$package_name" --es what "$1"
}

settings_pages() {
    if [[ $1 == zh-CN ]]; then
        cat <<'EOF'
video|画面|分辨率
emulation|模拟|主机
audio|声音|音量
display|屏幕显示|性能信息
saves|存档|退出和启动游戏时
library|游戏库|排序方式
achievements|RetroAchievements|登录 RetroAchievements
about|关于|Joey64 是自由软件
EOF
    else
        cat <<'EOF'
video|Video|Resolution
emulation|Emulation|Console
audio|Audio|Volume
display|On screen|Stats overlay
saves|Saves|When you quit and play
library|Library|Sort by
achievements|RetroAchievements|Sign in to RetroAchievements
about|About|Joey64 is free software
EOF
    fi
}

check_locale() {
    local locale=$1 welcome=$2 data=$3 video=$4 host=$5 join=$6 prompt=$7 delete=$8
    adb shell am force-stop "$package_name"
    adb shell cmd locale set-app-locales "$package_name" --locales "$locale"
    adb shell cmd locale get-app-locales "$package_name" | grep -F "$locale"
    adb shell am start -W -n "$package_name/com.joeysretro.joey64.launcher.LauncherActivity"
    capture_page "$locale-first-run" "$welcome"
    show_page data
    capture_page "$locale-data" "$data"
    show_page ui-settings
    capture_page "$locale-settings" "$video"
    local previous="$locale-settings" page tab marker
    while IFS='|' read -r page tab marker <&3; do
        tap_text "emulator-diagnostics/$previous.xml" "$tab"
        previous="$locale-settings-$page"
        case "$locale/$page" in
            zh-CN/video) capture_page "$previous" "$marker" '实验性功能' '0 个材质包' ;;
            zh-CN/emulation) capture_page "$previous" "$marker" '按键切换' '1 分钟' ;;
            zh-CN/display) capture_page "$previous" "$marker" '类提示' ;;
            zh-CN/saves) capture_page "$previous" "$marker" '应用存储' '每 2 分钟' ;;
            zh-CN/library) capture_page "$previous" "$marker" '所有地区' '0 个文件夹' ;;
            *) capture_page "$previous" "$marker" ;;
        esac
        if [[ $page == video ]]; then
            if [[ $locale == zh-CN ]]; then
                tap_text "emulator-diagnostics/$previous.xml" '材质包管理'
                capture_page "$locale-texture-packs" '从文件夹添加材质包' '添加材质包文件'
            else
                tap_text "emulator-diagnostics/$previous.xml" 'Texture packs'
                capture_page "$locale-texture-packs" 'Add packs from a folder' 'Add a pack file'
            fi
            adb shell input keyevent KEYCODE_BACK
            capture_page "$previous" "$marker"
            if [[ $locale == zh-CN ]]; then
                tap_text "emulator-diagnostics/$previous.xml" '着色器'
                capture_page "$locale-shader" '清晰像素' '柔和 CRT' '高级'
            else
                tap_text "emulator-diagnostics/$previous.xml" 'Shader'
                capture_page "$locale-shader" 'Sharp pixels' 'CRT light' 'Advanced'
            fi
            adb shell input keyevent KEYCODE_BACK
            capture_page "$previous" "$marker"
            if [[ $locale == zh-CN ]]; then
                tap_text "emulator-diagnostics/$previous.xml" '画面两侧'
                capture_page "$locale-sides" '模糊游戏画面' '调整游戏画面位置'
            else
                tap_text "emulator-diagnostics/$previous.xml" 'Sides of the picture'
                capture_page "$locale-sides" 'Blurred game' 'Place the game'
            fi
            adb shell input keyevent KEYCODE_BACK
            capture_page "$previous" "$marker"
            if [[ $locale == zh-CN ]]; then
                tap_text "emulator-diagnostics/$previous.xml" '叠加层'
                capture_page "$locale-overlay" '自定义图片' '不透明度'
            else
                tap_text "emulator-diagnostics/$previous.xml" 'Overlay'
                capture_page "$locale-overlay" 'Your own image' 'Opacity'
            fi
            adb shell input keyevent KEYCODE_BACK
            capture_page "$previous" "$marker"
        fi
    done 3< <(settings_pages "$locale")

    tap_text "emulator-diagnostics/$previous.xml" 'RetroAchievements'
    adb shell am broadcast -a com.joeysretro.joey64.RA_FAKE -p "$package_name" --ez on true
    if [[ $locale == zh-CN ]]; then
        capture_page "$locale-ra-account" '离线解锁' '退出登录' '硬核模式'
        tap_text "emulator-diagnostics/$locale-ra-account.xml" '离线解锁'
        capture_page "$locale-ra-offline" '选择由哪个应用保存离线解锁' '未运行'
        adb shell input keyevent KEYCODE_BACK
    else
        capture_page "$locale-ra-account" 'Offline unlocks' 'Sign out' 'Hardcore'
        tap_text "emulator-diagnostics/$locale-ra-account.xml" 'Offline unlocks'
        capture_page "$locale-ra-offline" 'Who keeps the unlocks you earn offline' 'Not running'
        adb shell input keyevent KEYCODE_BACK
    fi
    adb shell am broadcast -a com.joeysretro.joey64.RA_FAKE -p "$package_name" --ez on false
    show_page ui-controls
    if [[ $locale == zh-CN ]]; then
        capture_page "$locale-controls" '方向键与 C 键' '摇杆'
        tap_text "emulator-diagnostics/$locale-controls.xml" '内置按键  ›'
        capture_page "$locale-controller-picker" '玩家 1 的手柄' '玩家 1 未连接手柄。'
    else
        capture_page "$locale-controls" 'D-pad and C buttons' 'Analog stick'
        tap_text "emulator-diagnostics/$locale-controls.xml" 'Built-in controls  ›'
        capture_page "$locale-controller-picker" 'Player 1 controller'
    fi
    adb shell input keyevent KEYCODE_BACK
    if [[ $locale == zh-CN ]]; then
        capture_page "$locale-controls" '方向键与 C 键'
        tap_text "emulator-diagnostics/$locale-controls.xml" '摇杆手感'
        capture_page "$locale-stick-feel" '玩家 1 的摇杆手感' '八角限位'
        adb shell input keyevent KEYCODE_BACK
        capture_page "$locale-controls" '摇杆手感'
        tap_text "emulator-diagnostics/$locale-controls.xml" '配置方案'
        capture_page "$locale-control-profiles" '保存为配置方案'
        adb shell input keyevent KEYCODE_BACK
        capture_page "$locale-controls" '配置方案'
        tap_text "emulator-diagnostics/$locale-controls.xml" '连接手柄'
        capture_page "$locale-controls-connecting" '手柄连接时' '每次询问' '移至下一个空闲玩家'
        tap_text "emulator-diagnostics/$locale-controls-connecting.xml" '快捷键'
        capture_page "$locale-hotkeys" '快捷键修饰键' '即时存档' '上一个存档槽'
        tap_text "emulator-diagnostics/$locale-hotkeys.xml" '即时存档'
        capture_page "$locale-hotkey-save" '保存到当前存档槽。'
        adb shell input keyevent KEYCODE_BACK
    else
        capture_page "$locale-controls" 'D-pad and C buttons'
        tap_text "emulator-diagnostics/$locale-controls.xml" 'Stick feel'
        capture_page "$locale-stick-feel" 'Player 1 stick feel' 'Octagon gate'
        adb shell input keyevent KEYCODE_BACK
        capture_page "$locale-controls" 'Stick feel'
        tap_text "emulator-diagnostics/$locale-controls.xml" 'Profiles'
        capture_page "$locale-control-profiles" 'as a profile'
        adb shell input keyevent KEYCODE_BACK
        capture_page "$locale-controls" 'Profiles'
        tap_text "emulator-diagnostics/$locale-controls.xml" 'Connecting'
        capture_page "$locale-controls-connecting" 'When a controller connects' 'Ask every time' 'Move to the next free player'
        tap_text "emulator-diagnostics/$locale-controls-connecting.xml" 'Hotkeys'
        capture_page "$locale-hotkeys" 'Hotkey button' 'Save state' 'Previous slot'
        tap_text "emulator-diagnostics/$locale-hotkeys.xml" 'Save state'
        capture_page "$locale-hotkey-save" 'Saves to the current slot.'
        adb shell input keyevent KEYCODE_BACK
    fi
    show_page ui-play-notice
    if [[ $locale == zh-CN ]]; then
        capture_page "$locale-mute-notice" '声音已关闭' '再按一次可恢复声音。'
    else
        capture_page "$locale-mute-notice" 'Sound off' 'Stays off until you press it again.'
    fi
    show_page ui-pause
    if [[ $locale == zh-CN ]]; then
        capture_page "$locale-pause-menu" '继续游戏' '即时存档' '退出到游戏库' '全局设置' '手柄记忆卡'
        tap_text "emulator-diagnostics/$locale-pause-menu.xml" '即时存档'
        capture_page "$locale-pause-save" '即时存档' '空'
    else
        capture_page "$locale-pause-menu" 'Resume' 'Save state' 'Quit to library' 'Global' 'Controller Pak'
        tap_text "emulator-diagnostics/$locale-pause-menu.xml" 'Save state'
        capture_page "$locale-pause-save" 'Save state' 'Empty'
    fi
    adb shell input keyevent KEYCODE_BACK
    adb shell input keyevent KEYCODE_BACK
    show_page ra-setup
    if [[ $locale == zh-CN ]]; then
        capture_page "$locale-ra-setup" '用户名' '密码' '跳过'
    else
        capture_page "$locale-ra-setup" 'Username' 'Password' 'Skip'
    fi
    show_page ui-netplay
    capture_page "$locale-netplay" "$host" "$join"
    tap_text "emulator-diagnostics/$locale-netplay.xml" "$join"
    capture_page "$locale-room-code" "$prompt" "$delete"
}

check_locale zh-CN '选择 ROM 文件夹' '要将 Joey64 的数据存放在哪里？' '画面' '创建房间' '输入房间码加入' '向房主索取房间码。' '删除'
check_locale en 'Choose your ROMs folder' 'Where should Joey64 keep your data?' 'Video' 'Host a room' 'Join by code' 'Ask the host for their room code.' 'Delete'

# Catch an accidentally shortened navigation loop even if its first tab passed.
for locale in zh-CN en; do
    pages=(emulator-diagnostics/"$locale"-settings-*.xml)
    test "${#pages[@]}" -eq 8
done
