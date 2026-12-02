#!/usr/bin/env bash
# Store screenshots + a demo video (for the Play SMS permission declaration).
# A local SMTP server runs on the CI host (10.0.2.2:2525) so forwarding really succeeds.
set -x
OUT=screenshots; mkdir -p "$OUT"
PKG=com.arabickindle.sms2emailconditional
UI="python3 tools/ui.py"
adb install -r "$(find out -name '*.apk' | head -1)"
adb shell settings put system screen_off_timeout 1800000
shot() { sleep "${2:-3}"; adb exec-out screencap -p > "$OUT/$1.png"; }
type_() { adb shell input text "$(echo "$1" | sed 's/ /%s/g')"; }
up() { adb shell input swipe 540 1700 540 500 300; sleep 1; }

adb shell screenrecord --bit-rate 4000000 --time-limit 175 /sdcard/demo.mp4 &
REC=$!
sleep 2
adb shell monkey -p "$PKG" -c android.intent.category.LAUNCHER 1
shot 01_home 6

# Email account: Gmail page (for the store), then a demo server.
$UI tap-text "Email account"; shot 02_account_gmail 4
$UI tap-text "Other"; sleep 1
$UI tap-edit 0; type_ "office@example.com"
$UI tap-edit 1; type_ "app-password"
$UI tap-edit 2; type_ "office@example.com"
up
$UI tap-edit 3; type_ "10.0.2.2"
$UI tap-edit 4; for i in 1 2 3 4 5; do adb shell input keyevent KEYCODE_DEL; done; type_ "2525"
up
$UI tap-text "None"
$UI tap-text "Send test email"; shot 03_test_ok 8
$UI tap-text "OK"; sleep 2

# Rules
$UI tap-text "Forwarding rules"; sleep 2
add_rule() {
  $UI tap-text "Add rule"; sleep 2
  $UI tap-edit 0; type_ "$1"
  $UI tap-edit 1; type_ "$2"
  $UI tap-edit 2; type_ "$3"
  $UI tap-edit 3; type_ "$4"
  $UI tap-text "Save"; sleep 2
}
add_rule "Bank" "BANK,3434" "OTP" "finance@example.com"
add_rule "Support" "" "help,support" "support@example.com"
shot 04_rules 2
adb shell input keyevent KEYCODE_BACK; sleep 2

# Turn on: prominent disclosure, then the system permission dialog.
$UI tap-cls Switch; sleep 2
shot 05_disclosure 2
$UI tap-text "Agree"; sleep 3
$UI tap-text "Allow"; sleep 3
shot 06_on 3

# Incoming SMS from the emulator console.
adb emu sms send 3434 "BANK: Your OTP is 482913. Do not share it."
sleep 4
adb emu sms send 5550123 "Hi, I need help with my order 1042, please call me."
sleep 4
adb emu sms send 5550199 "Meeting moved to 4 pm today."
sleep 15
$UI tap-text "Activity"; shot 07_activity 6
adb shell input keyevent KEYCODE_BACK; shot 08_home_counts 3

sleep 5
kill $REC; sleep 3
adb pull /sdcard/demo.mp4 "$OUT/demo.mp4"
cat smtp.log | head -80 > "$OUT/smtp.log" || true
ls -la "$OUT"
