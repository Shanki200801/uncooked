# The panel over a blocked website in the Chrome fixture.

page_up() { soon "$1" up page; }
page_gone() { soon "$1" gone; }
counts() { value '"\(.adds) \(.removes)"'; }

group_browser() {
    local before
    config '{"com.google.android.youtube":{"site":"ALL"},"com.instagram.android":{"site":"SHORTS"}}'
    launch $CHROME page --es url example.org
    stays "another site is not blocked" 3 left_alone $CHROME page

    launch $CHROME page --es url m.youtube.com/feed --es history example.org
    soon "a blocked site is covered below the address bar" page_at page_below_bar
    shot panel-site-top
    check "counted once, for YouTube" blocked_is $YT 1
    check "off the navigation bar" apart "$(frames)" "$(nav_frame)"
    check "off the status bar" apart "$(frames)" "$(status_frame)"
    press 0
    soon "Leave goes back a page" went $CHROME history
    page_gone "and the panel goes"
    check "the browser is still in front" in_front $CHROME

    launch $CHROME page --es url youtube.com/a --es history youtube.com/b
    page_up "a blocked page after another blocked page"
    press 0
    soon "Leave goes back to it, and Home since that is blocked too" at_home
    check "Back was pressed first" went $CHROME history
    page_gone "with no panel left"

    launch $CHROME page --es url youtube.com
    page_up "a blocked page with no history"
    press 0
    soon "Leave goes Home" at_home
    page_gone "with no panel left"

    launch $CHROME page --es url youtube.com --es bar bottom
    soon "with the bar at the bottom the panel is above it" page_at page_above_bar
    shot panel-site-bottom
    home
    page_gone "Home removes it"
    launch $CHROME page --es url youtube.com
    page_up "up again"
    adbx shell am start -W -n com.android.settings/.Settings >/dev/null
    page_gone "another app removes it"

    launch $CHROME page --es url youtube.com --ez typing true
    stays "no panel while typing in the address bar" 3 left_alone $CHROME page
    launch $CHROME page --es url "what is youtube.com"
    stays "no panel for a search that names a site" 2 left_alone $CHROME page
    launch $CHROME page --es url instagram.com/direct/inbox
    stays "short-videos-only leaves other pages" 2 left_alone $CHROME page
    launch $CHROME page --es url https://www.instagram.com/reel/abc
    page_up "short-videos-only blocks a Reel page"

    launch $CHROME page --es url youtube.com
    page_up "panel for the address bar row"
    tap_box "$(bounds $CHROME tab_switcher)"
    soon "the bar row can be used: the tab switcher opens" on_screen $CHROME tabs
    page_gone "which has no panel"
    back_key
    page_up "back on the page it returns"
    tap_box "$(bounds $CHROME menu_button)"
    page_gone "the browser menu is not covered"
    page_up "and the panel returns when it closes"

    launch $CHROME page --es url youtube.com --ez tick true
    page_up "page whose content keeps changing"
    before=$(counts)
    stays "the panel stays for 5 s of content events" 5 up page
    check "without being added or removed" state '"\(.adds) \(.removes)"' "$before"
    for extra in toast popup; do
        launch $CHROME page --es url youtube.com --ez $extra true
        page_up "panel before a $extra"
        before=$(counts)
        soon "the $extra shows" eval "fixture_log | grep -qx '$CHROME $extra'"
        stays "a $extra does not disturb the panel" 4 up page
        check "not added or removed" state '"\(.adds) \(.removes)"' "$before"
    done
    adbx shell cmd statusbar expand-notifications
    page_gone "the shade hides it"
    adbx shell cmd statusbar collapse
    page_up "and it returns"
}
