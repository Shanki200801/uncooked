# Helpers for e2e.sh. Every check reads a fact: the window list, a box, the focused activity, a counter.
# uiautomator is not used: running it suspends accessibility services.

APP=io.github.shanki200801.uncooked
SERVICE=$APP/$APP.service.GuardService
ACTIVITY=io.github.shanki200801.uncooked.fixture.MainActivity
IG=com.instagram.android
YT=com.google.android.youtube
TT=com.zhiliaoapp.musically
FB=com.facebook.katana
SC=com.snapchat.android
RD=com.reddit.frontpage
CHROME=com.android.chrome
FIXTURES="$IG $YT $TT $FB $SC $RD $CHROME"
# BUILD=releaseTest tests the shrunk build.
BUILD=${E2E_BUILD:-debug}
# Screenshots go to an ignored directory. E2E_SHOTS=docs/screenshots/e2e renews the committed ones.
SHOTS=${E2E_SHOTS:-build/screenshots/e2e}

PASSES=0 FAILS=0

pass() { PASSES=$((PASSES + 1)); echo "  ok    $1"; }
miss() {
    FAILS=$((FAILS + 1))
    echo "  FAIL  $1"
    echo "        state: $(dump)"
    echo "        focus: $(focused); windows: $(frames | tr '\n' ';')"
}

# check <what> <command...>: passes if the command succeeds now.
check() { local what=$1; shift; if "$@"; then pass "$what"; else miss "$what"; fi; }

# until_ok <tenths of a second> <command...>: polls until the command succeeds.
until_ok() {
    local end=$(($(date +%s%N) + $1 * 100000000)); shift
    while true; do
        "$@" && return 0
        (($(date +%s%N) > end)) && return 1
        sleep 0.1
    done
}

# soon <what> <command...>: passes if the command succeeds within 8 s.
soon() { local what=$1; shift; if until_ok 80 "$@"; then pass "$what"; else miss "$what"; fi; }

# holds <seconds> <command...>: the command succeeds again and again for that long.
holds() {
    local end=$((SECONDS + $1)); shift
    while ((SECONDS <= end)); do "$@" || return 1; sleep 0.3; done
}
# stays <what> <seconds> <command...>
stays() { local what=$1; shift; if holds "$@"; then pass "$what"; else miss "$what"; fi; }

# --- the app under test

send() {
    local cmd=$1; shift
    adbx shell am broadcast -n "$APP/.debug.E2eReceiver" --es cmd "$cmd" "$@" |
        sed -n 's/^Broadcast completed: result=0, data="\(.*\)"$/\1/p'
}
dump() { send dump; }
value() { dump | jq -r "$1"; }
# state <jq filter> <expected>: a value in the dump.
state() { [ "$(value "$1")" = "$2" ]; }
overlay() { state .overlay "$1"; }
blocked() { value ".blocked[\"$1\"] // 0"; }
blocked_is() { [ "$(blocked "$1")" = "$2" ]; }

# config <jq object of apps> [jq object of other settings]
config() {
    local other=${2:-'{}'} json
    json=$(jq -cn "{apps: $1} + $other") || fail "bad config"
    [ "$(send config --es json64 "$(base64 -w0 <<<"$json")")" = ok ] || fail "config was not accepted"
}

enable_service() {
    adbx shell "settings put secure enabled_accessibility_services $SERVICE
        settings put secure accessibility_enabled 1"
}
disable_service() { adbx shell settings delete secure enabled_accessibility_services >/dev/null; }
bound() { state .bound true; }
# Reconnects the service, which forgets that the user already continued.
reconnect() {
    disable_service
    until_ok 50 eval '! bound'
    enable_service
    until_ok 100 bound
}

# --- the device

prepare_device() {
    local apk
    ./gradlew ":app:assemble${BUILD^}" :fixture:assembleDebug -q >/dev/null || fail "build failed"
    if [ "${E2E_CLEAN:-0}" = 1 ]; then
        for p in $APP $FIXTURES; do adbx uninstall "$p" >/dev/null 2>&1; done
    fi
    for apk in "app/build/outputs/apk/$BUILD/app-$BUILD.apk" fixture/build/outputs/apk/*/debug/*.apk; do
        adbx install -r -g "$apk" >/dev/null || fail "could not install $apk"
    done
    adbx shell 'settings put global window_animation_scale 0
        settings put global transition_animation_scale 0
        settings put global animator_duration_scale 0
        settings put secure immersive_mode_confirmations confirmed
        settings put system screen_off_timeout 1800000
        settings put secure show_ime_with_hard_keyboard 1
        input keyevent KEYCODE_WAKEUP
        wm dismiss-keyguard'
    mkdir -p "$SHOTS"
}

# Also after a run that stopped half way, so what single tests change is put back too.
restore_device() {
    adbx shell 'settings put system font_scale 1.0
        settings delete global enable_freeform_support
        settings delete global force_resizable_activities
        wm density reset
        cmd statusbar collapse' >/dev/null
    navigation threebutton
    rotate 0
    home
}

# A known start: no fixture running, default config, empty counters, a newly connected service.
fresh() {
    rotate 0
    adbx shell cmd statusbar collapse
    home
    for p in $FIXTURES com.android.settings; do adbx shell am force-stop "$p"; done
    disable_service
    until_ok 50 eval '! bound' || fail "the service did not disconnect"
    enable_service
    until_ok 100 bound || fail "the service did not connect"
    [ "$(send reset)" = ok ] || fail "reset failed"
    adbx logcat -c
}

# open <package> <screen> [am extras...]
open() {
    local pkg=$1 screen=$2; shift 2
    adbx logcat -c
    local out
    out=$(adbx shell am start -W -n "$pkg/$ACTIVITY" --es screen "$screen" "$@" 2>&1)
    grep -q '^Status: ok' <<<"$out" || { miss "$pkg opens on $screen: $(tr '\n' ' ' <<<"$out")"; return 1; }
}
# The same, stopped first so that nothing of its last screen remains.
launch() { adbx shell am force-stop "$1"; open "$@"; }

fixture_log() { adbx logcat -d -s Fixture:I | sed -n 's/^.*Fixture *: //p'; }
# The screen the fixture of a package last showed.
screen_of() { fixture_log | sed -n "s/^$1 screen=//p" | tail -1; }
on_screen() { [ "$(screen_of "$1")" = "$2" ]; }
# showing <package> <screen>: the fixture is on that screen and in front. Without this, "nothing of ours is
# up" would also pass at the launcher.
showing() { on_screen "$1" "$2" && in_front "$1"; }
# left_alone <package> <screen>: showing it, with nothing of ours.
left_alone() { showing "$1" "$2" && gone; }
keyboard_shown() { adbx shell dumpsys input_method | grep -q 'mInputShown=true'; }
# went <package> <screen>: the fixture showed it since the last launch.
went() { fixture_log | grep -qx "$1 screen=$2"; }
logged() { fixture_log | grep -cx "$1" || true; }
# bounds <package> <view id>: "l t r b" as the fixture last logged it.
bounds() { fixture_log | sed -n "s/^$1 bounds $2=//p" | tail -1 | tr , ' '; }
has_bounds() { [ -n "$(bounds "$1" "$2")" ]; }
# edge <package> <view id> <l|t|r|b>
edge() {
    local l t r b
    until_ok 50 has_bounds "$1" "$2" || return 1
    read -r l t r b <<<"$(bounds "$1" "$2")"
    echo "${!3}"
}

focused() {
    adbx shell dumpsys activity activities | grep -m1 -E 'topResumedActivity|mResumedActivity' |
        grep -o '[a-zA-Z0-9_.]*/[a-zA-Z0-9_.$]*' | head -1
}
in_front() { [[ $(focused) == "$1"/* ]]; }
at_home() { in_front com.android.launcher3; }

home() { adbx shell input keyevent KEYCODE_HOME; until_ok 50 at_home || true; }
back_key() { adbx shell input keyevent KEYCODE_BACK; }
tap() { adbx shell input tap "$1" "$2"; }
tap_box() { local l t r b; read -r l t r b <<<"$*"; [ -n "$b" ] || return 1; tap $(((l + r) / 2)) $(((t + b) / 2)); }
swipe_up() { adbx shell input swipe 500 1600 500 1100 150; }
screen_size() { adbx shell dumpsys window displays | grep -m1 -o 'cur=[0-9]*x[0-9]*' | cut -d= -f2 | tr x ' '; }

# Our overlay windows according to the window manager, "l t r b" each. Nothing else on the emulator has an
# accessibility overlay.
frames() {
    adbx shell dumpsys window windows | awk '
        /^  Window #/ { overlay = 0 }
        /ty=ACCESSIBILITY_OVERLAY/ { overlay = 1 }
        overlay && / frame=\[/ {
            s = $0; sub(/.* frame=\[/, "", s); sub(/\] last=.*/, "", s); gsub(/\]\[|,/, " ", s); print s }'
}
# The frame of a visible system window of a type: STATUS_BAR or NAVIGATION_BAR.
window_frame() {
    adbx shell dumpsys window windows | awk -v type="ty=$1" '
        /^  Window #/ { found = 0; shown = 1 }
        index($0, type " ") { found = 1 }
        found && /mViewVisibility=0x[48]/ { shown = 0 }
        found && shown && / frame=\[/ {
            s = $0; sub(/.* frame=\[/, "", s); sub(/\] last=.*/, "", s); gsub(/\]\[|,/, " ", s); print s; exit }'
}
nav_frame() { window_frame NAVIGATION_BAR; }
status_frame() { window_frame STATUS_BAR; }

# The screen without the navigation bar, wherever that is: where a full-screen panel goes.
above_nav() {
    local w h l t r b
    read -r w h <<<"$(screen_size)"
    read -r l t r b <<<"$(nav_frame)"
    if ((t > 0)); then echo "0 0 $w $t"
    elif ((l > 0)); then echo "0 0 $l $h"
    else echo "$r 0 $w $h"; fi
}
# The same without the status bar: the most a website panel may use.
between_bars() {
    local l t r b sl st sr sb
    read -r l t r b <<<"$(above_nav)"
    read -r sl st sr sb <<<"$(status_frame)"
    echo "$l $sb $r $b"
}
# The page area of the Chrome fixture: below its address bar, or above it when the bar is at the bottom.
page_below_bar() {
    local l t r b
    read -r l t r b <<<"$(between_bars)"
    echo "$l $(edge $CHROME url_bar b) $r $b"
}
page_above_bar() {
    local l t r b
    read -r l t r b <<<"$(between_bars)"
    echo "$l $t $r $(edge $CHROME url_bar t)"
}
# The Home feed cover: from under the Stories row to the bottom bar.
feed_box() { echo "$(edge $IG main_feed_action_bar l) $(edge $IG reels_tray_container b) $(edge $IG main_feed_action_bar r) $(edge $IG bottom_bar t)"; }
cover_at() { overlay cover && window_is "$($1)"; }
page_at() { overlay page && window_is "$($1)"; }
panel_at() { overlay panel && window_is "$($1)"; }

no_window() { [ -z "$(frames)" ]; }
# window_is <l t r b>: exactly one window of ours, at that place.
window_is() { [ "$(frames)" = "$*" ]; }
# up <kind>: the service says it shows that kind, and the window manager has a window of ours.
up() { overlay "$1" && [ -n "$(frames)" ]; }
gone() { overlay none && no_window; }
# apart <box> <box>: both are boxes of four numbers and do not overlap. A missing box proves nothing.
apart() {
    local al at ar ab bl bt br bb box='^-?[0-9]+ -?[0-9]+ -?[0-9]+ -?[0-9]+$'
    [[ $1 =~ $box && $2 =~ $box ]] || return 1
    read -r al at ar ab <<<"$1"
    read -r bl bt br bb <<<"$2"
    ((ar <= bl || br <= al || ab <= bt || bb <= at))
}

button() { value ".buttons[$1] // empty | \"\(.l) \(.t) \(.r) \(.b)\""; }
button_enabled() { state ".buttons[$1].enabled" true; }
# False, too, when there is no such button.
button_disabled() { state ".buttons[$1].enabled" false; }
press() { tap_box "$(button "$1")"; }

# A window is listed before its first frame is drawn, so wait a moment.
shot() { sleep 0.5; adbx exec-out screencap -p >"$SHOTS/$1.png"; }
# True when the Leave button is drawn pure white, with nothing laid over the panel.
leave_is_white() {
    local l t r b
    read -r l t r b <<<"$(button 0)"
    sleep 0.5
    adbx exec-out screencap -p | python3 -I -c 'import io, sys; from PIL import Image
image = Image.open(io.BytesIO(sys.stdin.buffer.read())).convert("RGB")
sys.exit(image.getpixel((int(sys.argv[1]), int(sys.argv[2]))) != (255, 255, 255))' $((l + 60)) $(((t + b) / 2))
}

# navigation threebutton|gestural
navigation() {
    adbx shell cmd overlay enable-exclusive --category "com.android.internal.systemui.navbar.$1"
    until_ok 50 navigation_is "$1" || true
    sleep 1
}
navigation_is() { adbx shell cmd overlay list | grep -q "\[x\] com.android.internal.systemui.navbar.$1"; }

# rotate 0|1|2|3. Counts a failure, and returns it, when the display does not turn.
# A turn made while the launcher is in front does not last: the next app brings the old one back. So it is
# then made with Settings in front.
rotate() {
    local from_home=0
    if at_home; then
        from_home=1
        adbx shell am start -W -n com.android.settings/.Settings >/dev/null
    fi
    local turned=0
    adbx shell cmd window user-rotation lock "$1"
    until_ok 50 rotation_is "$1" || turned=1
    ((turned == 0)) || miss "the screen turns to $(($1 * 90)) degrees"
    ((from_home == 0)) || home
    return $turned
}
# Turn only with the app under test in front: the launcher stays upright.
landscape() { local w h; read -r w h <<<"$(screen_size)"; ((w > h)); }
# The display itself, not the setting: its rotation, and its shape to match.
rotation_is() {
    local now w h
    now=$(adbx shell dumpsys window displays | grep -m1 -o 'mCurrentRotation=ROTATION_[0-9]*')
    [ "$now" = "mCurrentRotation=ROTATION_$(($1 * 90))" ] || return 1
    read -r w h <<<"$(screen_size)"
    [ -n "$h" ] || return 1
    if (($1 % 2)); then ((w > h)); else ((w < h)); fi
}
