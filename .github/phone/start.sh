#!/usr/bin/env bash
# Starts a virtual phone and opens the app on it. A machine without a graphics card can draw in several ways,
# and some of them give out under an app that is all pictures, so this keeps the first one that lasts.
set -u
apk="$1"; app=com.anaskhan.jantri.trial
export PATH="$ANDROID_HOME/platform-tools:$ANDROID_HOME/emulator:$PATH"
for way in swangle guest swiftshader_indirect; do
  echo "== drawing with $way"
  nohup emulator -avd phone -no-window -no-audio -no-boot-anim -no-snapshot -no-metrics -gpu "$way" -cores 4 > "emulator-$way.log" 2>&1 &
  pid=$!
  if timeout 60 adb wait-for-device && timeout 300 bash -c 'until [ "$(adb shell getprop sys.boot_completed | tr -d "\r")" = 1 ]; do sleep 3; done'; then
    sleep 10
    adb install -r -g "$apk" && adb shell am start -W -n "$app/com.anaskhan.jantri.MainActivity"
    sleep 25
    if timeout 30 adb shell pidof "$app"; then echo "== $way lasts"; adb shell am force-stop "$app"; exit 0; fi
    timeout 30 adb logcat -d -b crash | tail -n 40
  fi
  echo "== $way gave out"; tail -n 4 "emulator-$way.log" | cut -c1-300
  kill "$pid" 2> /dev/null; adb kill-server; sleep 5
done
exit 1
