#!/usr/bin/env bash
# Dedicated headless Android test device for the Codex cloud workspace.
set -euo pipefail
source /workspace/.aac-dev/activate.sh
export HOME=/workspace/.aac-dev/virtual
export ANDROID_AVD_HOME="$HOME/avd"
export ANDROID_EMULATOR_HOME="$HOME/.android"
export ANDROID_SDK_ROOT="$ANDROID_HOME"
mkdir -p "$ANDROID_AVD_HOME" "$ANDROID_EMULATOR_HOME"
export PATH="$ANDROID_HOME/emulator:$PATH"

case "${1:-}" in
install)
set -eu
cd "$ANDROID_HOME"
fetch_zip() {
 local file=$(mktemp)
 curl -fsSL --retry 2 "https://dl.google.com/android/repository/$1" -o "$file"
 echo "$2  $file" | sha1sum -c -
 mkdir -p "$3"
 unzip -qn "$file" -d "$3"
 unlink "$file"
}
if ! test -x emulator/emulator; then fetch_zip emulator-linux_x64-16970787.zip 5f7314368fc6c05c937f6991bb4106214dc389e7 . & e=$!; fi
if ! test -s system-images/android-27/default/x86/system.img; then fetch_zip sys-img/android/x86-27_r01.zip 4ec990fac7b62958decd12e18a4cd389dfe7c582 system-images/android-27/default; fi
if test -n "${e:-}"; then wait "$e"; fi
emulator/emulator -version | head
;;
start)
if adb devices | grep -q '^emulator-5562[[:space:]]'; then
  echo "Port 5562 already in use"
  exit 1
fi
export ANDROID_I_WANT_MY_TCG=yes
d="$ANDROID_AVD_HOME/aac27.avd"
mkdir -p "$d"
printf 'path=%s\ntarget=android-27\n' "$d" > "$ANDROID_AVD_HOME/aac27.ini"
cat > "$d/config.ini" <<EOF
AvdId=aac27
abi.type=x86
hw.cpu.arch=x86
hw.cpu.ncore=2
hw.keyboard=no
hw.lcd.density=240
hw.lcd.width=540
hw.lcd.height=960
hw.ramSize=1536
disk.dataPartition.size=2G
image.sysdir.1=system-images/android-27/default/x86/
tag.id=default
tag.display=Default
EOF
adb start-server
exec emulator -avd aac27 -no-window -no-audio -no-boot-anim -no-snapshot -gpu swiftshader_indirect -accel off -port 5562 -no-metrics > "$HOME/boot.log" 2>&1
;;
load)
export ANDROID_SERIAL=emulator-5562
timeout 360 adb wait-for-device
for i in {1..120}; do
    if [[ "$(adb shell getprop sys.boot_completed)" == 1 ]]; then break; fi
    sleep 5
done
[[ "$(adb shell getprop sys.boot_completed)" == 1 ]] || exit 1
[[ "$(adb emu avd name | sed -n '1p' | tr -d '\r')" == aac27 ]] || exit 1
adb shell input keyevent 82
adb install -r "${2:-build/outputs/apk/debug/PictureKeys-debug.apk}"
adb shell ime enable kr.aac.board/.PictureKeyboard
adb shell ime set kr.aac.board/.PictureKeyboard
adb shell am start -n kr.aac.board/.Setup
;;
*) echo "Usage: $0 install | start | load [apk]"; exit 1 ;;
esac
