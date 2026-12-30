#!/usr/bin/env bash
# Host-only tests of the helpers the end-to-end checks rest on. No emulator and no adb: adbx is a stand-in.
set -uo pipefail
cd "$(dirname "$0")/.."
. scripts/e2e-lib.sh

failed=0
expect() { # <0|1> <what> <command...>
    local want=$1 what=$2 got=0
    shift 2
    "$@" >/dev/null 2>&1 || got=1
    if [ "$got" = "$want" ]; then echo "ok    $what"; else echo "FAIL  $what"; failed=1; fi
}

a="0 0 100 100"
expect 1 "apart: both empty" apart "" ""
expect 1 "apart: first empty" apart "" "$a"
expect 1 "apart: second empty" apart "$a" ""
expect 1 "apart: three numbers" apart "$a" "200 200 300"
expect 1 "apart: not numbers" apart "$a" "null null null null"
expect 1 "apart: two boxes in one" apart "$a" $'200 200 300 300\n400 400 500 500'
expect 1 "apart: overlapping" apart "$a" "50 50 150 150"
expect 1 "apart: one inside the other" apart "$a" "10 10 20 20"
expect 0 "apart: separate" apart "$a" "200 200 300 300"
expect 0 "apart: touching edges" apart "$a" "0 100 100 200"
expect 0 "apart: separate, negative" apart "-100 -100 -10 -10" "$a"

# A display that answers as dumpsys does.
ROT=0 SIZE=1080x2340
adbx() { echo "    mCurrentRotation=ROTATION_$ROT mUserRotation=ROTATION_90"; echo "    init=1080x2340 cur=$SIZE app=$SIZE"; }
expect 0 "rotation: upright is 0" rotation_is 0
expect 1 "rotation: the setting says 90, the display did not turn" rotation_is 1
ROT=90 SIZE=2340x1080
expect 0 "rotation: turned to 90" rotation_is 1
expect 1 "rotation: turned to 90 is not 270" rotation_is 3
SIZE=1080x2340
expect 1 "rotation: rotation without the shape" rotation_is 1
adbx() { :; }
expect 1 "rotation: no answer" rotation_is 0

# open and the checks that nothing happened.
miss() { return 0; }
adbx() { case "$*" in *"am start"*) echo "Error: Activity class does not exist." ;; esac; }
expect 1 "open: a failed start is reported" open com.example home
adbx() { case "$*" in *"am start"*) echo "Status: ok" ;; esac; }
expect 0 "open: a start that worked" open com.example home
adbx() {
    case "$*" in
        *logcat*) echo "I Fixture : com.example screen=home" ;;
        *"activity activities"*) echo "  topResumedActivity=ActivityRecord{1 u0 $FRONT t1}" ;;
    esac
}
FRONT=com.example/.Main
expect 0 "showing: on the screen and in front" showing com.example home
FRONT=com.android.launcher3/.Launcher
expect 1 "showing: not at the launcher" showing com.example home

# A missing button is neither enabled nor disabled.
value() { jq -r "$1" <<<"$DUMP"; }
DUMP='{"buttons":[{"enabled":true},{"enabled":false}]}'
expect 0 "button_disabled: a waiting button" button_disabled 1
expect 1 "button_disabled: an enabled button" button_disabled 0
DUMP='{"overlay":"none"}'
expect 1 "button_disabled: no button" button_disabled 1

# emu.sh stops a process only when its arguments are exactly the expected ones.
eval "$(sed -n '/^ours() {$/,/^}$/p' scripts/emu.sh)"
pidfile=$(mktemp)
bash -c 'sleep 30; :' emulator -avd uncooked2 -port 5590 2>/dev/null &
other=$!
bash -c 'sleep 30; :' emulator -avd uncooked -port 5580 2>/dev/null &
mine=$!
sleep 0.2
echo "$other" >"$pidfile"
expect 1 "ours: another AVD with a longer name" ours "$pidfile" -avd uncooked
echo "$mine" >"$pidfile"
expect 0 "ours: the AVD" ours "$pidfile" -avd uncooked
expect 1 "ours: arguments not in a row" ours "$pidfile" -avd 5580
echo 999999999 >"$pidfile"
expect 1 "ours: no such process" ours "$pidfile" -avd uncooked
{ pkill -P "$other"; pkill -P "$mine"; kill "$other" "$mine"; wait; } 2>/dev/null
rm -f "$pidfile"

[ "$failed" = 0 ] && echo "all passed" || echo "FAILED"
exit "$failed"
