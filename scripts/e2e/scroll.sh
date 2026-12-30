# Anti-Scroll, with the shortest limit of one minute. Two apps are scrolled in turn, so that one wait of a
# minute gives a panel for each button.

group_scroll() {
    local limit='{"scroll":"CUSTOM","customScrollMin":1,"shorts":false}'
    config "{\"$YT\":$limit,\"$RD\":$limit}" '{popupSeconds: 5, popupMessage: "Fixture message"}'
    local start=$SECONDS pkg
    open $YT home
    open $RD home
    # Each app is scrolled every few seconds, well within the 15 s that keep the count going.
    while ((SECONDS - start < 52)); do
        for pkg in $YT $RD; do
            open $pkg home
            swipe_up
        done
        sleep 4
    done
    check "no panel before a minute of scrolling" left_alone $RD home
    scrolled_out $YT
    shot panel-scroll-break
    check "the alert is counted" state .alerts 1
    check "Keep going waits" button_disabled 1
    home
    soon "Home removes the panel" gone
    open $YT home
    swipe_up
    soon "it returns at the next scroll" up panel
    check "as the same alert" state .alerts 1
    soon "Keep going enables" button_enabled 1
    press 1
    soon "Keep going closes it" gone
    swipe_up
    stays "and scrolling goes on" 2 left_alone $YT home

    home
    scrolled_out $RD
    press 0
    soon "Leave goes Home" at_home
    soon "and closes the panel" gone
    check "two alerts in all" state .alerts 2
}
# Scrolls one app until its panel shows.
scrolled_out() {
    local end=$((SECONDS + 30))
    open "$1" home
    while ! overlay panel && ((SECONDS < end)); do swipe_up; sleep 1; done
    check "scrolling $1 for a minute brings the panel" up panel
}
