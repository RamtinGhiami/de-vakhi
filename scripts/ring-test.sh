#!/usr/bin/env bash
# Does a real alarm really ring? Runs on an emulator with the debug build:
#   1. the app is closed and killed, the screen is off;
#   2. the phone restarts and nobody opens the app.
# It replaces the app's saved alarms, so it refuses to touch a real phone unless told to.
set -u

cd "$(dirname "$0")/.." || exit 1

PKG=com.devakhi.app
APK=${APK:-app/build/outputs/apk/debug/app-debug.apk}
OUT=${RING_TEST_OUT:-build/ring-test}
FILES=/data/user_de/0/$PKG/files
failures=()

mkdir -p "$OUT"

# A device that is restarting can make adb wait forever.
a() { timeout 60 adb "$@"; }
sh_() { a shell "$@" </dev/null 2>/dev/null | tr -d '\r'; }

info() { echo "      $*"; }
pass() { echo "PASS  $*"; }
fail() { echo "FAIL  $*"; failures+=("$*"); }
die() { echo "FAIL  $*"; exit 1; }

# until_ok SECONDS COMMAND...: polls COMMAND until it succeeds or the time is up.
until_ok() {
  local end=$((SECONDS + $1))
  shift
  until "$@"; do
    [ "$SECONDS" -ge "$end" ] && return 1
    sleep 1
  done
}

# check NAME SECONDS COMMAND...
check() {
  local name=$1 limit=$2
  shift 2
  if until_ok "$limit" "$@"; then pass "$name"; else fail "$name"; fi
}

screenshot() { a exec-out screencap -p >"$OUT/$1.png" 2>/dev/null </dev/null; }
save_log() { a logcat -d >"$OUT/$1.log" 2>/dev/null </dev/null; }

dump_system() {
  {
    for what in "activity services $PKG" "activity activities" audio power alarm notification; do
      echo "=== dumpsys $what"
      sh_ dumpsys $what
    done
  } >"$OUT/$1-dumpsys.txt"
}

finish() {
  local code=$?
  save_log last
  exit "$code"
}
trap finish EXIT

# --- what is true on the device right now ---

service_foreground() {
  local dump
  dump=$(sh_ dumpsys activity services $PKG)
  grep -q 'engine\.RingService' <<<"$dump" && grep -q 'isForeground=true' <<<"$dump"
}
ring_screen_resumed() {
  sh_ dumpsys activity activities | grep -Eq "[rR]esumedActivity.*$PKG/\.ring\.RingActivity"
}
ring_screen_gone() {
  local dump
  dump=$(sh_ dumpsys activity activities)
  [ -n "$dump" ] && ! grep -Eq "[rR]esumedActivity.*$PKG/\.ring\.RingActivity" <<<"$dump"
}
alarm_sound_playing() {
  sh_ dumpsys audio | grep "u/pid:$APP_UID/" | grep 'state:started' | grep -q 'USAGE_ALARM'
}
alarm_scheduled() { sh_ dumpsys alarm | grep -Eq "tag=\*walarm\*:$PKG/"; }
screen_awake() { sh_ dumpsys power | grep -q 'mWakefulness=Awake'; }
screen_off() { sh_ dumpsys power | grep -Eq 'mWakefulness=(Asleep|Dozing)'; }
# "none" tells a dead app from an adb that did not answer.
app_dead() { [ "$(sh_ "pidof $PKG || echo none")" = none ]; }
app_alive() { [[ "$(sh_ pidof $PKG)" =~ ^[0-9]+$ ]]; }
kill_app() { sh_ am kill $PKG >/dev/null; app_dead; }
scheduled_or_ringing() { alarm_scheduled || service_foreground; }

# --- steps ---

put_file() {
  a shell "run-as $PKG sh -c 'mkdir -p $FILES && cat > $FILES/$1'" <"$OUT/state.json"
}

# arm SECONDS: saves one single-shot alarm at least that far ahead and lets the app schedule it.
arm() {
  local clock h m s total
  clock=$(sh_ date +%H:%M:%S)
  IFS=: read -r h m s <<<"$clock"
  [[ "$h$m$s" =~ ^[0-9]{6}$ ]] || die "cannot read the clock of the device: '$clock'"
  # Rounded up to a whole minute, because alarms have no seconds.
  total=$(((10#$h * 3600 + 10#$m * 60 + 10#$s + $1 + 59) / 60))
  wait_seconds=$((total * 60 - (10#$h * 3600 + 10#$m * 60 + 10#$s)))
  due_at=$((SECONDS + wait_seconds))
  h=$((total / 60 % 24))
  m=$((total % 60))
  info "device clock $clock, alarm at $(printf '%02d:%02d' "$h" "$m"), in $wait_seconds s"

  # The app keeps its state in memory, so it has to be stopped before the files change.
  # Never after that: a force stop also deletes the scheduled alarms.
  sh_ am force-stop $PKG
  # The alarm manager hears of the stop a little later and would drop an alarm set too early.
  sleep 10
  cat >"$OUT/state.json" <<JSON
{"alarms":[{"id":1,"hour":$h,"minute":$m,"days":[],"enabled":true,"label":"ring-test",
"missions":[{"type":"MATH","difficulty":1,"count":3}],"sound":"sunrise","volume":80,
"fadeInSeconds":0,"vibrate":true,"armedAt":0}],"nextId":2,"settings":{"onboarded":true}}
JSON
  put_file state.json || die "cannot write state.json"
  put_file state.backup.json || die "cannot write state.backup.json"
  sh_ am start -W -n $PKG/.ui.MainActivity >/dev/null
  check "$2: the alarm is scheduled" 30 alarm_scheduled
}

until_due() {
  local left=$((due_at - SECONDS))
  [ "$left" -gt 0 ] || left=0
  echo $((left + 60))
}

booted_after() {
  local id
  id=$(timeout 10 adb shell cat /proc/sys/kernel/random/boot_id </dev/null 2>/dev/null | tr -d '\r')
  [ -n "$id" ] && [ "$id" != "$1" ] && [ "$(sh_ getprop sys.boot_completed)" = 1 ]
}

# --- start ---

[ -f "$APK" ] || die "no APK at $APK, run ./gradlew :app:assembleDebug first"
timeout 120 adb wait-for-device || die "no device"
if [ "$(sh_ getprop ro.kernel.qemu)$(sh_ getprop ro.boot.qemu)" = "" ] &&
  [ "${RING_TEST_ON_PHONE:-0}" != 1 ]; then
  die "this is a real phone and its alarms would be replaced; set RING_TEST_ON_PHONE=1 to go on"
fi

timeout 240 adb install -r "$APK" || die "install failed"
APP_UID=$(sh_ pm list packages -U $PKG | sed -n "s/^package:$PKG uid:\([0-9]*\).*/\1/p")
[ -n "$APP_UID" ] || die "cannot find the uid of the app"
sdk=$(sh_ getprop ro.build.version.sdk)
info "Android API $sdk, app uid $APP_UID"
a logcat -c </dev/null

[ "$sdk" -ge 33 ] && sh_ pm grant $PKG android.permission.POST_NOTIFICATIONS
[ "$sdk" -ge 29 ] && sh_ pm grant $PKG android.permission.ACTIVITY_RECOGNITION
sh_ pm grant $PKG android.permission.CAMERA
sh_ appops set $PKG SYSTEM_ALERT_WINDOW allow
sh_ am start -W -n $PKG/.ui.MainActivity >/dev/null
check "the app starts" 30 app_alive

echo "--- 1. app killed, screen off"
arm 100 killed
screenshot 1-app
sh_ input keyevent KEYCODE_HOME
sh_ input keyevent 223
check "killed: the screen is off before the alarm" 10 screen_off
check "killed: the process is dead before the alarm" 30 kill_app

check "killed: the service rings in the foreground" "$(until_due)" service_foreground
check "killed: the ring screen is open" 20 ring_screen_resumed
check "killed: the alarm sound plays" 15 alarm_sound_playing
check "killed: the screen is on" 10 screen_awake
screenshot 2-ringing
dump_system 1-killed

sh_ input keyevent KEYCODE_HOME
check "home: the ring screen can be left" 10 ring_screen_gone
check "home: the ring screen comes back within 40 s" 40 ring_screen_resumed
check "home: the sound is still playing" 5 alarm_sound_playing
screenshot 3-back

echo "--- 2. restart, app not opened"
arm 240 reboot
# Android saves "this app was opened after its force stop" about ten seconds late. A restart before
# that would leave the app stopped, and stopped apps get no boot broadcast.
sleep 15
a shell sync </dev/null
save_log before-reboot
boot_id=$(sh_ cat /proc/sys/kernel/random/boot_id)
a reboot </dev/null
if until_ok 300 booted_after "$boot_id"; then
  pass "reboot: the device is up again"
  check "reboot: the alarm is back without opening the app" 60 scheduled_or_ringing
  screenshot 4-after-boot
  check "reboot: the service rings in the foreground" "$(until_due)" service_foreground
  check "reboot: the alarm sound plays" 15 alarm_sound_playing
  screenshot 5-ringing-after-reboot
  dump_system 2-reboot
else
  fail "reboot: the device is up again"
fi

echo
if [ ${#failures[@]} -eq 0 ]; then
  echo "All checks passed."
else
  echo "${#failures[@]} failed:"
  printf '  - %s\n' "${failures[@]}"
  exit 1
fi
