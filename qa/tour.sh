#!/bin/zsh
# Mode tour on the Pixel 9a emulator: autopilot plays each level; screenshots mid-play and at the result.
# usage: qa/tour.sh <outdir> <level...>
OUT=$1; shift
mkdir -p $OUT
A=(/Users/ngd_vi/Library/Android/sdk/platform-tools/adb -s emulator-5554)
for L in "$@"; do
  $A shell am start -n com.ngstudio.brainlogic/.MainActivity --ez autopilot true --ei playLevel $L >/dev/null 2>&1
  sleep ${MID:-5}
  $A exec-out screencap -p > $OUT/L${L}_a.png
  sleep ${MID2:-4}
  $A exec-out screencap -p > $OUT/L${L}_b.png
  sleep ${END:-14}
  $A exec-out screencap -p > $OUT/L${L}_c.png
done
