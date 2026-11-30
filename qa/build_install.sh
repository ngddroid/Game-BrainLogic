#!/bin/zsh
# Rebuilds the Godot pack and the debug APK, then installs on the Pixel 9a emulator (emulator-5554) only.
set -e
ROOT=${0:A:h:h}
cd $ROOT
tools/godot/build_pck.sh
./gradlew -q :app:assembleDebug 2>&1 | grep -v "^w:" || true
/Users/ngd_vi/Library/Android/sdk/platform-tools/adb -s emulator-5554 install -r app/build/outputs/apk/debug/app-debug.apk | tail -1
