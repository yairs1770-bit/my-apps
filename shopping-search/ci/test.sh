set -x
PK=il.shopsearch.app; mkdir -p out
snap() { adb exec-out screencap -p > out/$1.png; }
adb shell wm size 1080x2340; adb shell wm density 420
adb install -r app/build/outputs/apk/debug/app-debug.apk
python3 ci/mock.py > out/mock.log 2>&1 &
adb logcat -c
adb shell am start -W -n $PK/.MainActivity; sleep 4; snap 1-key
adb shell am force-stop $PK
adb shell "run-as $PK sh -c 'mkdir -p shared_prefs; echo \"<map><string name=\\\"key\\\">test-key-test-key-test-key</string></map>\" > shared_prefs/app.xml'"
adb shell am start -W -n $PK/.MainActivity; sleep 3; snap 2-home
adb shell input tap 540 400; sleep 2; adb shell input text drill; adb shell input keyevent 66; sleep 60; snap 3-results
adb shell uiautomator dump /sdcard/r.xml; adb pull /sdcard/r.xml out/result.xml
adb logcat -d | grep -E "AndroidRuntime|shopsearch|FATAL" | tail -80 > out/log.txt
grep -q "מוצרים" out/result.xml && grep -q "49.90" out/result.xml
