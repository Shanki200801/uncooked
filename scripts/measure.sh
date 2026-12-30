#!/usr/bin/env bash
# Measures the release build against the size and battery budgets, on the emulator. Usage: measure.sh
# UNCOOKED_SLOT picks the emulator (see guard.sh); it is left running. Exits non-zero if a budget is missed.
#
# CPU is that of the whole app process (utime + stime in /proc/PID/stat), not only of our callbacks, over
# windows of 60 s. The build measured is releaseTest: the release build plus the test receiver, which is what
# connects and checks the service here. Nothing is sent to the app during a window.
set -uo pipefail
cd "$(dirname "$0")/.."
. scripts/guard.sh
. scripts/e2e-lib.sh

WINDOW=60
TOOLS=$ANDROID_HOME/build-tools/36.0.0
misses=0

# result <what> <measured> <budget> <ok: 0 or 1>
result() {
    local verdict=PASS
    [ "$4" = 1 ] || { verdict=FAIL; misses=$((misses + 1)); }
    printf '%s  %-44s %-34s budget: %s\n' "$verdict" "$1" "$2" "$3"
}

# --- size and permissions, from the real release APK

./gradlew :app:assembleRelease :app:assembleReleaseTest :fixture:assembleInstagramDebug -q >/dev/null || fail "build failed"
# Gradle names it by whether there is a signing key.
apk=app/build/outputs/apk/release/app-release-unsigned.apk
[ ! -f "$HOME/.config/uncooked/signing.properties" ] || apk=app/build/outputs/apk/release/app-release.apk
[ -f "$apk" ] || fail "no release APK"
bytes=$(stat -c %s "$apk")
result "release APK ($(basename "$apk"))" "$bytes bytes" "< 1000000 bytes" $((bytes < 1000000))

permissions=$("$TOOLS/aapt2" dump permissions "$apk" | grep '^uses-permission' | sed "s/.*name='\(.*\)'.*/\1/" | paste -sd ' ')
result "permissions requested" "${permissions##*.}" "PACKAGE_USAGE_STATS only" \
    "$([ "$permissions" = android.permission.PACKAGE_USAGE_STATS ] && echo 1 || echo 0)"
receivers=$("$TOOLS/aapt2" dump xmltree --file AndroidManifest.xml "$apk" | grep -c 'E: receiver')
result "receivers in the release APK" "$receivers" "0" $((receivers == 0))

# --- the device

scripts/emu.sh start >/dev/null || fail "no emulator"
require_emulator
for file in app/build/outputs/apk/releaseTest/app-releaseTest.apk fixture/build/outputs/apk/instagram/debug/*.apk; do
    adbx install -r -g "$file" >/dev/null || fail "could not install $file"
done
adbx shell 'settings put global window_animation_scale 0
    settings put global transition_animation_scale 0
    settings put global animator_duration_scale 0
    settings put secure immersive_mode_confirmations confirmed
    settings put system screen_off_timeout 1800000
    input keyevent KEYCODE_WAKEUP
    wm dismiss-keyguard'
rotate 0
home

# A new process that runs only the service: force-stop, then enable. No activity is ever started.
disable_service
for p in $APP $IG com.android.settings; do adbx shell am force-stop "$p"; done
enable_service
until_ok 200 bound || fail "the service did not connect"
[ "$(send reset)" = ok ] || fail "reset failed"
home
echo "settling for 60 s" >&2
sleep 60

pid=$(adbx shell pidof $APP | tr -d '\r')
[ -n "$pid" ] || fail "the app has no process"
activities=$(adbx shell dumpsys activity activities | grep -c "Hist .*$APP/")
[ "$activities" = 0 ] || fail "an activity of the app is open"
clock=$(adbx shell getconf CLK_TCK | tr -d '\r')

pss() { adbx shell dumpsys meminfo "$pid" | sed -n 's/.*TOTAL PSS: *\([0-9]*\).*/\1/p' | head -1; }

# window <device shell script>: sets ticks and millis to what the script's run cost the app. The script sets n
# to the swipes it made.
window() {
    local out
    out=$(adbx shell "cpu() { set -- \$(sed 's/.*) //' /proc/$pid/stat); echo \$((\${12} + \${13})); }
        ms() { read -r up rest </proc/uptime; echo \${up%.*}\${up#*.}0; }
        n=0
        t0=\$(ms) c0=\$(cpu)
        $1
        c1=\$(cpu) t1=\$(ms)
        echo \$((c1 - c0)) \$((t1 - t0)) \$n" | tr -d '\r')
    read -r ticks millis swipes <<<"$out"
    [ "$(adbx shell pidof $APP | tr -d '\r')" = "$pid" ] || fail "the app's process was restarted"
    bound || fail "the service is no longer connected"
}
# swipes <from y> <to y>: a script that swipes there and back, about once a second, for the window.
swiping() {
    echo "end=\$((\$(date +%s) + $WINDOW))
        while [ \$(date +%s) -lt \$end ]; do
            input swipe 540 $1 540 $2 250; sleep 0.6
            input swipe 540 $2 540 $1 250; sleep 0.6
            n=\$((n + 2))
        done"
}
shot_sum() { adbx exec-out screencap -p | md5sum; }
# A scroll that does nothing would make a window look cheap, so one swipe must change the screen.
must_scroll() {
    local before
    before=$(shot_sum)
    adbx shell input swipe 540 "$1" 540 "$2" 250
    sleep 2
    [ "$(shot_sum)" != "$before" ] || fail "swiping does not scroll $3"
    adbx shell input swipe 540 "$2" 540 "$1" 250
    sleep 2
}
seconds() { printf '%d.%d' $((millis / 1000)) $((millis % 1000 / 100)); }

window "sleep $WINDOW"
result "idle on the launcher" "$ticks ticks in $(seconds) s" "<= 2 ticks" $((ticks <= 2))
pss_idle=$(pss)

# unguarded <which>: scrolls Settings, which is in front, for the window. Android goes on sending a service that
# has read a screen the events that keep its node cache right, also from apps outside its packageNames. They
# wake the process without reaching our callbacks, so this is measured before and after the first such read.
unguarded() {
    sleep 10
    in_front com.android.settings || fail "Settings is not in front"
    must_scroll 1800 900 Settings
    window "$(swiping 1800 900)"
    in_front com.android.settings || fail "Settings did not stay in front"
    result "scrolling Settings, $1" "$ticks ticks in $(seconds) s, $swipes swipes" "<= 2 ticks" $((ticks <= 2))
}
open_settings() { adbx shell am start -W -a android.settings.SETTINGS >/dev/null; }

# A new process and connection with Settings already in front, so that it has read no screen.
disable_service
open_settings
adbx shell am force-stop $APP
enable_service
until_ok 200 bound || fail "the service did not connect"
pid=$(adbx shell pidof $APP | tr -d '\r')
unguarded "service just connected"

# guarded <what> <instagram settings as JSON>: the Home feed fixture, scrolled, with a text that changes every
# 80 ms as a playing video's counter does. The swipes start beside a Reel's cover, which takes touches; a cover
# over the whole feed stops them, and then only the changing content costs anything.
guarded() {
    config "{\"$IG\":$2}"
    local extra=()
    [[ $1 != *"no Reel"* ]] || extra=(--ez noReel true)
    launch $IG home --ez tick true "${extra[@]}"
    sleep 5
    case $1 in
        *Reel\ covered* | feed*) until_ok 100 up cover || fail "nothing was covered: $1" ;;
    esac
    case $1 in
        default*)
            must_scroll 1900 1400 "the fixture feed"
            # The cover must move with its Reel, or the window would measure a still screen.
            local before
            before=$(frames)
            adbx shell input swipe 540 1900 540 1400 250
            sleep 2
            [ "$(frames)" != "$before" ] || fail "the cover did not follow the Reel"
            adbx shell input swipe 540 1400 540 1900 250
            sleep 2 ;;
        shorts* | "no Reel"*) must_scroll 1900 1400 "the fixture feed" ;;
    esac
    local looks
    looks=$(value .looks)
    window "$(swiping 1900 1400)"
    looks=$(($(value .looks) - looks))
    in_front $IG || fail "the fixture did not stay in front"
    percent=$(awk -v t="$ticks" -v ms="$millis" -v hz="$clock" 'BEGIN { printf "%.2f", 100 * t / hz / (ms / 1000) }')
    result "guarded feed, $1" "$ticks ticks in $(seconds) s = $percent %" \
        "<= 3 % of one core" "$(awk -v p="$percent" 'BEGIN { print (p <= 3) ? 1 : 0 }')"
    echo "      $swipes swipes, $(awk -v n="$looks" -v ms="$millis" 'BEGIN { printf "%.1f", n / (ms / 1000) }') looks a second"
}
SHORTS_ONLY='{"hideHomeReels":false}'
guarded "default options (Reel covered)" '{}'
guarded "no Reel in view, default options" '{}'
guarded "shorts only" "$SHORTS_ONLY"
guarded "feed cover" '{"feed":"COVER"}'
config '{}'
launch $IG home
# Straight from the guarded app to the unguarded one.
open_settings
adbx shell am force-stop $IG
unguarded "after a guarded app"

home
sleep 10
pss_after=$(pss)

worst=$((pss_idle > pss_after ? pss_idle : pss_after))
result "PSS with no activity open" "$pss_idle kB idle, $pss_after kB after" "< 45 MB (46080 kB)" $((worst < 46080))

echo "device: $(adbx shell 'getprop ro.product.model; getprop ro.build.version.release; getprop ro.product.cpu.abi' |
    tr -d '\r' | paste -sd ' ') emulator, $clock ticks/s; budgets missed: $misses"
[ "$misses" = 0 ]
