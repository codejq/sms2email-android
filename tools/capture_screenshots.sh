#!/usr/bin/env bash
# Store screenshots + a demo video. No SMS permission: texts are read from the
# default SMS app's notifications, so the emulator SMS goes through Notification access.
# A local SMTP server runs on the CI host (10.0.2.2:2525) so forwarding really succeeds.
set -x
OUT=screenshots; mkdir -p "$OUT"
PKG=com.arabickindle.sms2emailconditional
UI="python3 tools/ui.py"
adb install -r "$(find out -name '*.apk' | head -1)"
adb shell settings put system screen_off_timeout 1800000
# No soft keyboard: "input text" still types into the focused field.
for pkg in $(adb shell ime list -s | tr -d '\r' | cut -d/ -f1); do adb shell pm disable-user --user 0 "$pkg"; done
adb shell ime list -s
# Let the system settle (slow CI emulator) before driving the UI.
adb shell am start -n "$PKG/.MainActivity"; sleep 20
shot() { sleep "${2:-3}"; adb exec-out screencap -p > "$OUT/$1.png"; }
type_() { adb shell input text "$(echo "$1" | sed 's/ /%s/g')"; }
up() { adb shell input swipe 540 1700 540 700 300; sleep 1; }
home() { adb shell am start -f 0x10008000 -n "$PKG/.MainActivity"; sleep 3; }
act() {
  case "$1" in
    MainActivity) home ;;
    AccountActivity) home; $UI tap-exact "Email account" ;;
    RulesActivity) home; $UI tap-exact "Forwarding rules" ;;
    LogActivity) home; $UI tap-exact "Activity" ;;
  esac
  sleep 3
}

adb shell screenrecord --bit-rate 4000000 --time-limit 178 /sdcard/demo.mp4 &
sleep 2
act MainActivity; shot 01_home 4

# Email account: Gmail guide (store screenshot), then the demo server.
act AccountActivity; shot 02_account_gmail 2
$UI tap-text "Other"; sleep 1
$UI tap-id user; type_ "office@example.com"
$UI tap-id pass; type_ "app-password"
$UI tap-id to; type_ "office@example.com"
$UI tap-id fromName; type_ "Office Phone"
$UI tap-id numbered
$UI tap-id host; type_ "10.0.2.2"
$UI tap-id port; for i in 1 2 3 4 5; do adb shell input keyevent KEYCODE_DEL; done; type_ "2525"
up
$UI tap-text "None"; sleep 1
$UI tap-text "Send test email"; shot 03_test_ok 8
$UI tap-text "OK"; sleep 2

# Rules
act RulesActivity
add_rule() {
  $UI tap-text "Add rule"; sleep 2
  $UI tap-id name; type_ "$1"
  $UI tap-id sender; [ -n "$2" ] && type_ "$2"
  $UI tap-id text; type_ "$3"
  $UI tap-id email; type_ "$4"
  $UI tap-text "Save"; sleep 2
}
add_rule "Bank" "BANK,3434" "OTP" "finance@example.com"
add_rule "Support" "" "help,support" "support@example.com"
shot 04_rules 2

# Turn on: prominent disclosure, then Settings > Notification access.
act MainActivity
$UI tap-cls Switch; shot 05_disclosure 3
$UI tap-text "Agree"; sleep 4
shot 05b_access_list 1
$UI tap-text "SMS 2 Email"; sleep 3
$UI tap-cls Switch; sleep 2
$UI tap-text "Allow"; sleep 2
shot 05c_access_allowed 1
# Fallback if the Settings layout differs on this image.
adb shell cmd notification allowed_listeners | grep -q "$PKG" || adb shell cmd notification allow_listener "$PKG/$PKG.SmsListener"
adb shell cmd notification allowed_listeners
act MainActivity; shot 06_on 3
echo "default SMS app: $(adb shell settings get secure sms_default_application)"

# Incoming SMS from the emulator console.
adb emu sms send 3434 "BANK: Your OTP is 482913. Do not share it."
sleep 5
adb emu sms send 5550123 "Hi, I need help with my order 1042, please call me."
sleep 5
adb emu sms send 5550199 "Meeting moved to 4 pm today."
sleep 20
adb shell dumpsys notification --noredact | grep -E 'pkg=|android.title=|android.text=' | head -40
act LogActivity; shot 07_activity 3
for t in "482913" "order 1042" "4 pm"; do grep -q "$t" smtp.log && echo "RESULT mail '$t': OK" || echo "RESULT mail '$t': FAIL"; done
act MainActivity; shot 08_home_counts 3

sleep 4
adb shell pkill -INT screenrecord; sleep 4
adb pull /sdcard/demo.mp4 "$OUT/demo.mp4"
cp smtp.log "$OUT/smtp.log" || true
ls -la "$OUT"
