set -x
PK=il.shopsearch.app; mkdir -p out
tapd() { adb shell uiautomator dump /sdcard/u.xml >/dev/null; adb pull /sdcard/u.xml u.xml >/dev/null; adb shell input tap $(python3 ci/find.py "$1"); }
snap() { adb exec-out screencap -p > out/$1.png; }
adb shell wm size 1080x2340; adb shell wm density 420
adb install -r app/build/outputs/apk/debug/app-debug.apk
python3 ci/mock.py > out/mock.log 2>&1 &
adb logcat -c
adb shell am start -W -n $PK/.MainActivity; sleep 4; snap 1-key
adb shell am force-stop $PK
adb shell "run-as $PK sh -c 'mkdir -p shared_prefs; echo \"<map><string name=\\\"key\\\">test-key-test-key-test-key</string></map>\" > shared_prefs/app.xml'"
adb shell am start -W -n $PK/.MainActivity; sleep 3; snap 2-home
adb shell input tap 540 370; sleep 2; adb shell input text drill; adb shell input keyevent 66; sleep 60; snap 3-results
adb shell uiautomator dump /sdcard/r.xml; adb pull /sdcard/r.xml out/result.xml
adb shell input tap 800 900; sleep 3; snap 5-picture
adb shell "input tap 540 960 & sleep 0.08; input tap 540 960"; sleep 2; snap 6-zoomed
adb shell input swipe 300 960 700 960 200; sleep 1; snap 6b-panned
adb shell "input tap 540 960 & sleep 0.08; input tap 540 960"; sleep 2
adb shell input swipe 200 960 900 960 150; sleep 2; snap 7-second
adb shell input keyevent 4; sleep 2
adb shell input tap 800 900; sleep 3; snap 8-reopened; adb shell input keyevent 4; sleep 1
adb shell input tap 280 900; sleep 3; snap 9-amazon; adb shell input keyevent 4; sleep 1
[ $(grep -c "'ebay_product'" out/mock.log) = 1 ] || { echo "gallery fetched twice"; BAD=1; }
[ $(grep -c "'ebay'" out/mock.log) = 1 ] || { echo "search sent more than once"; BAD=1; }
adb shell am force-stop $PK; adb shell "am start -W -n $PK/.MainActivity --es q 'מקדחה חשמלית'"; sleep 25; snap 4-hebrew
adb shell am force-stop $PK; adb shell "am start -W -n $PK/.MainActivity --es q 'נוף' --es video 1"; sleep 15; snap A-videos
adb shell input tap 540 1000; sleep 20; snap B-player; adb shell input keyevent 4; sleep 2
adb shell input swipe 540 1700 540 700 600; sleep 2; snap C-scrolled
adb shell uiautomator dump /sdcard/v.xml; adb pull /sdcard/v.xml out/videos.xml
tapd "נוף הרי הגליל"; sleep 7; snap D-page; adb shell input keyevent 4; sleep 1
adb shell input swipe 540 1700 540 900 600; sleep 2
adb shell uiautomator dump /sdcard/v2.xml; adb pull /sdcard/v2.xml u.xml
adb shell input tap $(python3 ci/find.py 10.0.2.2 last); sleep 40; snap D2-none; adb shell input keyevent 4; sleep 1
grep -q "/big" out/mock.log || { echo "poster not opened"; BAD=1; }
grep -q "GET_PAGE\|/page" out/mock.log || { echo "video page not opened"; BAD=1; }
tapd הגדרות; sleep 2; snap E-settings
tapd "חיפוש בטוח"; sleep 2; adb shell input text 1111111; sleep 1; tapd אישור; sleep 4; snap F-wrong
adb shell input text 0000000; sleep 1; tapd אישור; sleep 4; snap G-off
adb shell input keyevent 4; sleep 1; tapd חפש; sleep 4
tapd הגדרות; sleep 2; tapd "חיפוש בטוח"; sleep 1; snap H-on; adb shell input keyevent 4; sleep 1; tapd חפש; sleep 4
[ "$(grep google_videos out/mock.log | grep -o "'safe': \['[a-z]*" | cut -d"'" -f4 | tr '\n' ' ')" = "active off active " ] || { echo "safe search wrong"; BAD=1; }
adb shell am force-stop $PK; adb shell "am start -W -n $PK/.MainActivity --es q 'נוף' --es photos 1"; sleep 10; snap I-photos
tapd "תמונה 1"; sleep 4; snap J-open
tapd "שמירה לגלריה"; sleep 1; snap K-saved; sleep 4
adb shell input swipe 200 960 900 960 150; sleep 3; snap L-next; adb shell input keyevent 4; sleep 1
adb shell content query --uri content://media/external/images/media --projection relative_path:mime_type:_size | tee out/media.txt
grep -q "Pictures/Search" out/media.txt || { echo "picture not opened in gallery"; BAD=1; }
adb logcat -d | grep -E "AndroidRuntime|shopsearch|FATAL" | tail -80 > out/log.txt
grep -q "64.99" out/result.xml && grep -qi "drill" <(grep "'ebay'" out/mock.log | tail -1) && [ -z "$BAD" ]
