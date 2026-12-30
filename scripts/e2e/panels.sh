# Full-screen panels: Mindful Open and full block, their buttons, and leaving from under them.

panel_up() { soon "$1" up panel; }
no_panel() { soon "$1" gone; }

group_panels() {
    local mindful='{"com.google.android.youtube":{"mindfulOpen":true}}'
    config "$mindful" '{mindfulSeconds: 3}'
    launch $YT home
    panel_up "Mindful Open asks on opening"
    shot panel-mindful
    check "Continue waits for the countdown" button_disabled 1
    press 1
    stays "a tap on the waiting button does nothing" 1 up panel
    soon "Continue enables" button_enabled 1
    press 1
    no_panel "Continue closes the panel"
    stays "and it stays closed" 2 left_alone $YT home
    home
    open $YT home
    stays "no question again within five minutes" 3 left_alone $YT home

    home
    reconnect
    launch $YT home
    panel_up "it asks again after a reconnect"
    press 0
    soon "Leave goes Home" at_home
    no_panel "and closes the panel"
    check "Leave counts as an open resisted" state .resisted 1
    launch $YT home
    panel_up "asked again"
    back_key
    soon "the Back key does what Leave does" at_home
    check "counted as resisted too" state .resisted 2

    launch $YT home
    panel_up "panel for leaving: Home key"
    home
    no_panel "Home removes the panel"
    launch $YT home
    panel_up "panel for leaving: Recents"
    adbx shell input keyevent KEYCODE_APP_SWITCH
    no_panel "Recents removes the panel"
    home
    launch $YT home
    panel_up "panel for leaving: am start Settings"
    adbx shell am start -W -n com.android.settings/.Settings >/dev/null
    no_panel "Settings started over it removes it"
    stays "and it stays away" 2 eval 'gone && in_front com.android.settings'
    launch $YT home
    panel_up "panel for leaving: another app"
    adbx shell am start -W -n $CHROME/$ACTIVITY --es screen page >/dev/null
    no_panel "another app started over it removes it"
    stays "and it stays away" 2 left_alone $CHROME page
    launch $YT home
    panel_up "panel for leaving: our own screen"
    adbx shell am start -W -n $APP/.ui.MainActivity >/dev/null
    no_panel "our own screen removes it"
    launch $YT home
    panel_up "panel under the shade"
    adbx shell cmd statusbar expand-notifications
    stays "the shade does not remove a panel" 3 up panel
    # The shade opens underneath a full-screen panel, so nothing in it can be tapped until the panel goes.
    shot panel-over-shade
    adbx shell cmd statusbar collapse
    stays "and it is still there after" 2 up panel
    home

    adbx shell am start -W -n $SC/io.github.shanki200801.uncooked.fixture.PipActivity >/dev/null
    soon "a picture-in-picture window is up" pip_up
    launch $YT home
    panel_up "panel with a picture-in-picture window"
    stays "which does not remove it" 4 up panel
    adbx shell am force-stop $SC
    home

    config '{"com.google.android.youtube":{"fullBlock":true}}'
    launch $YT home
    panel_up "full block shows its panel"
    shot panel-full-block
    check "counted once" blocked_is $YT 1
    check "it is not dimmed: Leave is white" leave_is_white
    check "it has the focus" eval 'adbx shell dumpsys window | grep -m1 mCurrentFocus | grep -q "u0 Uncooked}"'
    press 0
    soon "Leave goes Home" at_home
    no_panel "and closes the panel"

    large_font
}

# Twice the normal text size on a sideways screen: the panel scrolls, and both buttons can be reached.
large_font() {
    local l t r b
    adbx shell settings put system font_scale 2.0
    config "{\"$YT\":{\"mindfulOpen\":true}}" '{mindfulSeconds: 3}'
    reconnect
    launch $YT home
    rotate 1
    soon "large text, sideways: the panel is up" panel_at above_nav
    read -r l t r b <<<"$(above_nav)"
    adbx shell input swipe $((r / 2)) $((b - 100)) $((r / 2)) 100 200
    soon "Continue enables" button_enabled 1
    check "and can be scrolled into view" eval "[ \"\$(value '.buttons[1].b')\" -le $b ]"
    shot panel-large-font
    press 1
    soon "and works" gone
    rotate 0
    adbx shell settings put system font_scale 1.0
    home
}
pip_up() { adbx shell dumpsys activity activities | grep -q 'mWindowingMode=pinned\|windowingMode=pinned'; }
