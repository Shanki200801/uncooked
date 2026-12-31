# The app's own screens: settings changed through them persist, the password holds, and pictures of each.
# Our views are found through the debug receiver by tag or text.

# Like E2E_SHOTS: ignored unless named. APP_SHOTS_DIR=docs/screenshots renews the committed pictures.
APP_SHOTS=${APP_SHOTS_DIR:-build/screenshots/app}

# Quoted once more for the shell on the device, as some keys are phrases.
find_ui() { send find --es key "'$1'"; }
# The app answers with a box or with "absent"; no answer at all proves neither.
has_ui() { [[ $(find_ui "$1") =~ ^-?[0-9]+\  ]]; }
no_ui() { [ "$(find_ui "$1")" = absent ]; }
soon_ui() { until_ok 80 has_ui "$1"; }
# checked <key>: it is switched on, ticked or selected.
checked() { [[ $(find_ui "$1") == *" true" ]]; }
unchecked() { [[ $(find_ui "$1") == *" false" ]]; }
# ui <key>: taps it once it is there.
ui() {
    soon_ui "$1" || { miss "no view $1"; return 1; }
    sleep 0.3
    local l t r b on
    read -r l t r b on <<<"$(find_ui "$1")"
    tap $(((l + r) / 2)) $(((t + b) / 2))
}
# The dialog goes and the page is drawn again before the next tap.
cancel() { ui dialog:cancel && sleep 1; }
# Closes the keyboard afterwards: with large text it lies over part of the dialog, and a tap meant for the next
# field can hit Cancel.
type_into() {
    ui "$1" && sleep 0.5 && adbx shell input text "$2" && sleep 0.5 || return 1
    if keyboard_shown; then back_key; sleep 0.5; fi
}
# setting <jq filter> <expected>
setting() { [ "$(send getconfig | jq -r "$1")" = "$2" ]; }
app_screen() {
    adbx shell am start -W -n $APP/.ui.MainActivity >/dev/null
    until_ok 50 in_front $APP
}
# Its process dies and the next start reads everything from disk.
restart_app() {
    sleep 1
    adbx shell am force-stop $APP
    disable_service
    enable_service
    until_ok 100 bound || fail "the service did not connect"
    app_screen
}
picture() { sleep 0.7; adbx exec-out screencap -p >"${APP_SHOTS:?}/${1:?}.png"; }
# pictures <name>: the page from the top, one picture for each screenful.
pictures() {
    local w h i previous=""
    read -r w h <<<"$(screen_size)"
    for i in 1 2 3 4 5 6 7 8; do
        picture "$1-$i"
        # Nothing moved: the last picture showed the end.
        if same_page "${APP_SHOTS:?}/$1-$i.png" "$previous"; then rm -- "${APP_SHOTS:?}/${1:?}-${i:?}.png"; break; fi
        previous="$APP_SHOTS/$1-$i.png"
        adbx shell input swipe $((w / 2)) $((h * 3 / 4)) $((w / 2)) $((h / 4)) 600
    done
}
# Equal below the status bar, whose clock can change in between.
same_page() {
    [ -n "$2" ] && python3 -I -c 'import sys; from PIL import Image
a, b = (Image.open(p).convert("RGB") for p in sys.argv[1:3])
w, h = a.size
sys.exit(a.size != b.size or a.crop((0, 140, w, h)).tobytes() != b.crop((0, 140, w, h)).tobytes())' "$1" "$2"
}

group_screens() {
    mkdir -p $APP_SHOTS
    persistence
    added
    lock
    pausing
    gallery
    # Twice the text size on a screen 360 dp wide, the tightest case.
    adbx shell settings put system font_scale 2.0
    adbx shell wm density 480
    gallery -large
    dialogs -large
    adbx shell wm density reset
    adbx shell settings put system font_scale 1.0
    sideways
    home
}

# The dialogs that are not met on the way through the pages.
dialogs() {
    local s=$1
    [ "$(send reset)" = ok ] || fail "reset failed"
    settings_visit
    ui pauses
    soon_ui picker && picture "number-picker$s"
    cancel
    ui tab:APPS
    ui pause
    picture "pause-choice$s"
    cancel
    ui "app:$IG"
    ui addBreak
    picture "break-editor$s"
    cancel
    ui back
    ui tab:SETTINGS
    ui setPassword
    type_into field:new pw1234
    type_into field:repeat pw1234
    ui dialog:ok
    soon "a password for the picture$s" eval '! setting .lockHash null'
    ui pauses
    pick_next
    soon_ui field:unlock && picture "unlock$s"
    cancel
    [ "$(send reset)" = ok ] || fail "reset failed"
}

# The top of each page with the screen sideways.
sideways() {
    [ "$(send reset)" = ok ] || fail "reset failed"
    disable_service
    home
    adbx shell am force-stop $APP
    app_screen
    rotate 1
    soon_ui accessibility && picture onboarding-landscape
    rotate 0
    home
    enable_service
    until_ok 100 bound || fail "the service did not connect"
    app_screen
    rotate 1
    soon_ui "app:$IG" && picture apps-landscape
    ui "app:$IG"
    soon_ui shorts && picture detail-landscape
    ui back
    ui tab:STATS
    soon_ui period:7 && picture stats-landscape
    ui tab:SETTINGS
    soon_ui countdown && picture settings-landscape
    rotate 0
}

persistence() {
    app_screen
    ui "app:$IG"
    ui shorts
    soon "short videos: switched off" setting ".apps[\"$IG\"].shorts" false
    check "the DM option hides with it" no_ui dmReels
    ui feed:COVER
    soon "main feed: cover" setting ".apps[\"$IG\"].feed" COVER
    ui mindful
    soon "Mindful Open: on" setting ".apps[\"$IG\"].mindfulOpen" true
    ui scroll:STRICT
    soon "Anti-Scroll: strict" setting ".apps[\"$IG\"].scroll" STRICT
    ui site:ALL
    soon "website: whole site" setting ".apps[\"$IG\"].site" ALL
    ui addBreak
    ui day:2
    picture break-editor
    ui dialog:ok
    soon "a break is added" setting ".apps[\"$IG\"].breaks[0].days[0]" 2
    ui fullBlock
    soon "full block: on" setting ".apps[\"$IG\"].fullBlock" true
    rotate 1
    check "turning the screen keeps the page" soon_ui fullBlock
    rotate 0

    restart_app
    check "after a restart short videos are still off" setting ".apps[\"$IG\"].shorts" false
    ui "app:$IG"
    check "the feed choice persisted" checked feed:COVER
    check "Mindful Open persisted" checked mindful
    check "Anti-Scroll persisted" checked scroll:STRICT
    check "the website choice persisted" checked site:ALL
    check "the break persisted" has_ui removeBreak:0
    check "full block persisted" checked fullBlock
    ui removeBreak:0
    soon "and the break can be removed" setting ".apps[\"$IG\"].breaks | length" 0
    back_key
    soon "Back returns to the list" has_ui tab:SETTINGS

    ui "app:$RD"
    check "Reddit is marked experimental" has_ui Experimental
    check "Reddit offers the whole site" has_ui site:ALL
    check "but not short videos only" no_ui site:SHORTS
    ui shorts
    back_key
    check "with nothing on, a supported app stays in the list" soon_ui "app:$RD"
    ui "app:$RD"
    check "and cannot be removed" no_ui removeApp
    back_key
}

# An app without built-in detection: added, blocked, removed. The Chrome fixture serves as one.
added() {
    [ "$(send reset)" = ok ] || fail "reset failed"
    restart_app
    ui addApp
    check "other apps are offered" soon_ui "add:$CHROME"
    check "supported apps are listed already" no_ui "add:$IG"
    check "Settings is left out" no_ui add:com.android.settings
    check "the phone app is left out" no_ui add:com.android.dialer
    check "we are left out" no_ui "add:$APP"
    sleep 2
    picture add-app
    type_into field:search zzzz
    check "a search with no match shows none" no_ui "add:$CHROME"
    cancel
    ui addApp
    ui "add:$CHROME"
    soon "it is added with nothing on" setting ".apps[\"$CHROME\"].shorts" false
    check "it has no short video card" no_ui shorts
    check "and no website card" no_ui site:ALL
    pictures detail-added
    ui fullBlock
    soon "full block: on" setting ".apps[\"$CHROME\"].fullBlock" true
    home
    launch $CHROME page
    soon "opening it shows the panel" up panel
    press 0
    soon "Leave goes Home" at_home
    app_screen
    ui removeApp
    soon "it is removed" setting ".apps[\"$CHROME\"]" null
    check "and gone from the list" no_ui "app:$CHROME"
    home
    launch $CHROME page
    stays "it opens freely" 3 gone
    home
}

lock() {
    [ "$(send reset)" = ok ] || fail "reset failed"
    restart_app
    ui tab:SETTINGS
    ui setPassword
    type_into field:new pw1234
    type_into field:repeat pw0000
    picture password-set
    ui dialog:ok
    check "differing passwords are refused" eval 'soon_ui "The passwords differ" && setting .lockHash null'
    cancel
    ui setPassword
    type_into field:new pw1234
    type_into field:repeat pw1234
    ui dialog:ok
    soon "a password is set" eval '! setting .lockHash null'

    home
    app_screen
    ui tab:APPS
    ui "app:$YT"
    ui mindful
    check "a change asks for the password" soon_ui field:unlock
    picture password-ask
    cancel
    soon "after Cancel the switch is back off" unchecked mindful
    check "and nothing changed" setting ".apps[\"$YT\"].mindfulOpen" false
    ui mindful
    type_into field:unlock nope
    ui dialog:ok
    check "a wrong password is named" soon_ui "Wrong password"
    check "and changes nothing" setting ".apps[\"$YT\"].mindfulOpen" false
    cancel
    ui mindful
    type_into field:unlock pw1234
    ui dialog:ok
    soon "the right one makes the change" setting ".apps[\"$YT\"].mindfulOpen" true
    ui fullBlock
    soon "and is not asked again in this visit" setting ".apps[\"$YT\"].fullBlock" true
    rotate 1
    ui fullBlock
    soon "nor after turning the screen" setting ".apps[\"$YT\"].fullBlock" false
    rotate 0
    home
    app_screen
    ui fullBlock
    check "after leaving the app it is asked again" soon_ui field:unlock
    cancel
    # The Back key would only close the keyboard if it is still up.
    ui back
    ui pause
    ui pause:5
    check "a pause asks too" soon_ui field:unlock
    cancel
    check "and does not start without it" state .paused false
    leaving
    locked_writes
}

# A new visit on the Apps page, or on the Settings page.
new_visit() { restart_app; }
settings_visit() { restart_app; ui tab:SETTINGS; }
unlock_with() { type_into field:unlock "$1" && ui dialog:ok; }
asks() { check "$1" soon_ui field:unlock; }
password_hash() { send getconfig | jq -r .lockHash; }
recents() { adbx shell input keyevent KEYCODE_APP_SWITCH; sleep 3; }
# pick_next: the number picker's next number, then Save.
pick_next() {
    soon_ui picker || { miss "no number picker"; return 1; }
    local l t r b on
    read -r l t r b on <<<"$(find_ui picker)"
    [ -n "$b" ] || return 1
    tap $(((l + r) / 2)) $((t + (b - t) * 5 / 6))
    sleep 0.5
    ui dialog:ok
}

# What is left open when the app is left must not get past the password on the way back.
leaving() {
    local way
    for way in home recents; do
        settings_visit
        ui setPassword
        unlock_with pw1234
        check "$way: unlocked, the new password can be typed" soon_ui field:new
        type_into field:new other1
        $way
        sleep 2
        app_screen
        soon "$way: back again, the dialog is gone" no_ui field:new
        check "$way: and has no Save left" no_ui dialog:ok
        ui setPassword
        asks "$way: and the password is asked again"
        cancel
    done

    settings_visit
    ui setPassword
    type_into field:unlock pw12
    rotate 1
    check "turning the screen keeps a half-typed password" soon_ui field:unlock
    rotate 0
    home
    sleep 2
    app_screen
    soon "leaving drops the dialog with the half-typed password" no_ui field:unlock
}

# The other writes: numbers, adding and removing an app, the password itself. A password is set.
locked_writes() {
    settings_visit
    ui pauses
    pick_next
    asks "a number setting asks"
    cancel
    check "and is unchanged without it" setting .pausesPerDay 3
    ui pauses
    pick_next
    unlock_with pw1234
    soon "and changed with it" setting .pausesPerDay 4

    new_visit
    ui addApp
    ui "add:$CHROME"
    asks "adding an app asks"
    cancel
    check "and does not happen without it" setting ".apps[\"$CHROME\"]" null
    ui addApp
    ui "add:$CHROME"
    unlock_with pw1234
    soon "with it the app is added" setting ".apps[\"$CHROME\"].pkg // .apps[\"$CHROME\"].shorts" false

    new_visit
    ui "app:$CHROME"
    ui removeApp
    asks "removing an app asks, also after the process died"
    cancel
    check "and does not happen without it" setting ".apps[\"$CHROME\"].shorts" false
    ui removeApp
    unlock_with pw1234
    soon "with it the app is removed" setting ".apps[\"$CHROME\"]" null

    local before
    before=$(password_hash)
    settings_visit
    ui setPassword
    asks "changing the password asks"
    unlock_with pw1234
    type_into field:new pw5678
    type_into field:repeat pw5678
    ui dialog:ok
    soon "the password is changed" eval "[ \"\$(password_hash)\" != '$before' ]"
    new_visit
    ui "app:$YT"
    ui fullBlock
    unlock_with pw1234
    check "the old password is refused" soon_ui "Wrong password"
    cancel
    ui fullBlock
    unlock_with pw5678
    soon "the new one works" setting ".apps[\"$YT\"].fullBlock" true

    settings_visit
    ui removePassword
    asks "removing the password asks"
    cancel
    check "and it stays without it" eval '! setting .lockHash null'
    ui removePassword
    unlock_with pw5678
    soon "with it the password is removed" setting .lockHash null
}

pausing() {
    [ "$(send reset)" = ok ] || fail "reset failed"
    restart_app
    ui tab:SETTINGS
    ui pauses
    check "the number picker opens" soon_ui picker
    local l t r b on
    read -r l t r b on <<<"$(find_ui picker)"
    # Below the middle of a number picker is the next number.
    tap $(((l + r) / 2)) $((t + (b - t) * 5 / 6))
    picture number-picker
    ui dialog:ok
    soon "pauses per day can be changed" setting .pausesPerDay 4
    ui tab:APPS
    ui pause
    picture pause-choice
    ui pause:5
    soon "a pause starts" state .paused true
    check "and the button is gone while it runs" no_ui pause
    picture apps-paused
}

# gallery [suffix]: every page with some data in it.
gallery() {
    local s=${1:-} today stats
    today=$(($(date -u -d "$(adbx shell date +%F | tr -d '\r')" +%s) / 86400))
    disable_service
    home
    adbx shell am force-stop $APP
    [ "$(send reset)" = ok ] || fail "reset failed"
    app_screen
    check "onboarding shows while the service is off$s" soon_ui accessibility
    pictures "onboarding$s"

    home
    enable_service
    until_ok 100 bound || fail "the service did not connect"
    config "{\"$IG\":{\"mindfulOpen\":true,\"scroll\":\"CUSTOM\",
        \"breaks\":[{\"days\":[1,2,3,4,5],\"startMin\":1080,\"endMin\":1140}]},\"$RD\":{\"shorts\":false}}"
    stats=$(jq -cn --argjson d "$today" "{firstDay: (\$d - 20), days: {
        (\$d - 12 | tostring): {paused: true},
        (\$d - 3 | tostring): {blocked: {\"$IG\": 4}, resisted: 1},
        (\$d - 1 | tostring): {blocked: {\"$YT\": 11, \"$IG\": 3}, scrollAlerts: 2},
        (\$d | tostring): {blocked: {\"$IG\": 7, \"$YT\": 2, \"$FB\": 1}, resisted: 3, scrollAlerts: 1}}}")
    [ "$(send stats --es json64 "$(base64 -w0 <<<"$stats")")" = ok ] || fail "stats were not accepted"

    app_screen
    check "apps page$s" soon_ui "app:$IG"
    pictures "apps$s"
    ui "app:$IG" && pictures "detail-instagram$s"
    back_key
    ui addApp && sleep 2 && picture "add-app$s"
    cancel
    ui "app:$RD" && pictures "detail-reddit$s"
    back_key
    adbx shell appops set $APP android:get_usage_stats ignore
    ui tab:STATS
    check "without usage access there is a button for it$s" soon_ui grant
    pictures "stats-today$s"
    ui period:7
    pictures "stats-week$s"
    adbx shell appops set $APP android:get_usage_stats allow
    home
    launch $YT home
    sleep 2
    home
    app_screen
    ui period:1
    check "with access the times are shown$s" soon_ui Fixture
    check "and no button$s" no_ui grant
    pictures "stats-access$s"
    adbx shell appops set $APP android:get_usage_stats default
    ui tab:SETTINGS
    pictures "settings$s"
    ui setPassword && picture "password-dialog$s"
    back_key
    back_key
}
