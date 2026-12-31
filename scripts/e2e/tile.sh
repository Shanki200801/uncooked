# The Quick Settings tile, tapped through the status bar service.

# Its settings are changed through our own screens.
. scripts/e2e/screens.sh
TILE=$APP/$APP.service.BlockingTile

tile_tap() {
    adbx shell cmd statusbar expand-settings
    sleep 1
    adbx shell cmd statusbar click-tile $TILE
    sleep 1
    adbx shell cmd statusbar collapse
}
service_off() { ! adbx shell settings get secure enabled_accessibility_services | grep -q "$APP"; }
accessibility_settings() { in_front com.android.settings; }

group_tile() {
    adbx shell cmd statusbar add-tile $TILE
    sleep 1
    local blocked='{"com.google.android.youtube":{"fullBlock":true}}'
    config "$blocked"
    launch $YT home --ez tick true
    soon "a panel is up" up panel
    tile_tap
    soon "a tap switches the service off" service_off
    soon "and the panel goes" no_window
    check "which is not a pause" state .paused false
    home
    tile_tap
    soon "a tap while it is off opens Accessibility settings" accessibility_settings
    check "and does not switch it on" service_off
    home
    enable_service
    until_ok 100 bound || fail "the service did not connect"

    config "$blocked" '{"tile":"PAUSE_5","pausesPerDay":1}'
    launch $YT home --ez tick true
    soon "the panel is up again" up panel
    tile_tap
    soon "set to pause, a tap pauses" state .paused true
    soon "and the panel goes" gone
    check "with the service on" bound
    tile_tap
    soon "a second tap ends the pause" state .paused false
    soon "and the panel returns" up panel
    tile_tap
    sleep 1
    check "with no pause left a tap does nothing" state .paused false
    check "and the panel stays" up panel
    home

    [ "$(send reset)" = ok ] || fail "reset failed"
    # Any app can start the activity as the tile does.
    adbx shell am start -W -n $APP/.ui.MainActivity --ez tile true >/dev/null
    sleep 2
    check "without a password that start alone changes nothing" bound
    ui tab:SETTINGS
    ui tile:PAUSE_15
    soon "the tile's action can be chosen" setting .tile PAUSE_15
    ui tile:SWITCH_OFF
    soon "and changed back" setting .tile SWITCH_OFF
    ui setPassword
    type_into field:new pw1234
    type_into field:repeat pw1234
    ui dialog:ok
    soon "a password is set" eval '! setting .lockHash null'
    home
    tile_tap
    check "with a password a tap asks for it" soon_ui field:unlock
    check "and changes nothing yet" bound
    cancel
    sleep 1
    check "cancelled, the service stays on" bound
    home
    tile_tap
    unlock_with pw1234
    soon "with the password it switches off" service_off
    home
    adbx shell cmd statusbar remove-tile $TILE
    enable_service
    until_ok 100 bound || fail "the service did not connect"
}
