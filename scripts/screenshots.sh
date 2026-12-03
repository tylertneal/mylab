#!/usr/bin/env bash
# Takes README screenshots on a running emulator. Used by .github/workflows/screenshots.yml.
# Needs a debug build (the debug manifest exports the screens and adds SeedActivity).
set -uo pipefail

PKG=com.mylab.launcher
APK=app/build/outputs/apk/debug/app-debug.apk
OUT=docs/screenshots
mkdir -p "$OUT"

# Local demo login page for the auto-fill screenshot. The emulator reaches
# this machine at 10.0.2.2, so no public demo site (or its banners) is needed.
python3 -m http.server 8080 --directory scripts/demo-site >/dev/null 2>&1 &
DEMO_PID=$!
trap 'kill $DEMO_PID 2>/dev/null' EXIT

adb wait-for-device
adb install -r "$APK"

# Clean status bar: fixed clock, full battery and signal, no notifications.
adb shell settings put global sysui_demo_allowed 1
demo() { adb shell am broadcast -a com.android.systemui.demo -e command "$@" >/dev/null; }
demo_mode() {
  demo enter
  demo clock -e hhmm 0941
  demo battery -e level 100 -e plugged false
  demo network -e wifi show -e level 4
  demo network -e mobile show -e datatype none -e level 4
  demo notifications -e visible false
}
adb shell cmd notification post -S bigtext -t x x x >/dev/null 2>&1; adb shell cmd notification cancel x >/dev/null 2>&1
sleep 10   # let System UI finish starting, or it ignores demo mode
demo_mode

shot() { sleep "${2:-2}"; adb exec-out screencap -p > "$OUT/$1.png"; echo "saved $1.png"; }
start() { adb shell am force-stop "$PKG"; adb shell am start -W -n "$PKG/$1" "${@:2}" >/dev/null; }

# Center of the first on-screen element whose text matches $1.
center_of() {
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
  python3 - "$1" <<'EOF'
import re, sys
xml = open('/tmp/ui.xml', encoding='utf-8').read()
for m in re.finditer(r'<node [^>]*>', xml):
    node = m.group(0)
    if f'text="{sys.argv[1]}"' in node:
        x1, y1, x2, y2 = map(int, re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', node).groups())
        print((x1 + x2) // 2, (y1 + y2) // 2)
        break
EOF
}

# Wait until the emulator can actually reach the internet before seeding.
for _ in $(seq 1 45); do
  adb shell ping -c 1 -W 2 cdn.jsdelivr.net >/dev/null 2>&1 && break
  sleep 2
done
echo "network ready"

# Seed the demo apps; icons are fetched by the app itself from GitHub.
SEED=$(base64 -w0 scripts/seed.json)
adb shell am start -W -n "$PKG/.SeedActivity" --es seed "$SEED" >/dev/null
for _ in $(seq 1 90); do
  adb shell run-as "$PKG" ls files/seed_done >/dev/null 2>&1 && break
  sleep 2
done
echo "seeded"

# 1. Home grid (light)
demo_mode
start .MainActivity
shot home 3

# 2. Long-press menu on an icon
read -r X Y <<< "$(center_of 'Immich')"
if [ -n "${X:-}" ]; then
  adb shell input swipe "$X" "$Y" "$X" "$Y" 1000
  shot app_menu 2
  adb shell input keyevent KEYCODE_BACK
fi

# 3. Home grid (dark)
adb shell cmd uimode night yes
sleep 2
start .MainActivity
shot home_dark 3
adb shell cmd uimode night no
sleep 2
demo_mode

# 4. Add / edit screen
start .EditAppActivity --es id immich
shot edit 3
adb shell input swipe 540 1800 540 600 300
sleep 1

# 4b. Icon search sheet
read -r X Y <<< "$(center_of 'Search icons')"
if [ -n "${X:-}" ]; then
  adb shell input tap "$X" "$Y"
  shot icon_search 10
  adb shell input keyevent KEYCODE_BACK
fi

# 4c. Settings / app lock
start .SettingsActivity
shot settings 3

# 5. Web view, mobile layout, then the overflow menu
start .WebAppActivity --es id jellyfin
shot web_mobile 30
adb shell input keyevent KEYCODE_MENU
shot web_menu 2
adb shell input keyevent KEYCODE_BACK

# 6. Same app in desktop layout
start .WebAppActivity --es id jellyfin --ez desktop true
shot web_desktop 30

# 7. Login filled in automatically
start .WebAppActivity --es id homeserver
shot autofill 12

adb shell am force-stop "$PKG"
mkdir -p logs
adb logcat -d > logs/logcat.txt || true
# Surface crashes in the workflow summary (annotations are publicly readable).
report() {
  local text
  text=$(cat | tail -n 45 | sed -e 's/%/%25/g' | sed -e ':a;N;$!ba;s/\n/%0A/g')
  [ -n "$text" ] && echo "::warning title=$1::$text"
}
adb logcat -d -b crash | report "crash log"
grep -E "AndroidRuntime|lowmemorykiller|Renderer process|render process|am_crash|am_kill|com.mylab" logs/logcat.txt | grep -v "D/" | report "app events"
ls -la "$OUT"
