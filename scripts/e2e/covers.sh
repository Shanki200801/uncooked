# Covers over the Home feed and Explore: where they are, and that they go when the user does.

explore_box() { echo "$(edge $IG action_bar_search_edit_text l) $(edge $IG action_bar_search_edit_text b) $(edge $IG action_bar_search_edit_text r) $(edge $IG bottom_bar t)"; }
covered() { soon "$1" cover_at feed_box; }
explored() { soon "$1" cover_at explore_box; }
# Explore, with the keyboard up and still nothing of ours.
typing_uncovered() {
    keyboard_shown || { echo "        no keyboard"; return 1; }
    showing $IG "$1" || { echo "        not showing $1"; return 1; }
    gone || { echo "        a cover: $(dump | jq -c '[.overlay,.box,.adds]')"; return 1; }
}
removed() { soon "$1" gone; }
cover_moved() { ! window_is "$1"; }
counts() { value '"\(.adds) \(.removes)"'; }

# The fixture posts a notification that opens Settings; it is tapped in the shade, where it lies first.
jump_by_notification() {
    open $IG home --ez notify true
    covered "covered, with a notification waiting"
    adbx shell cmd statusbar expand-notifications
    removed "the cover goes while the shade is down"
    sleep 1
    tap 540 760
    soon "the notification opens the other app" in_front com.android.settings
}

group_covers() {
    local box before top bottom
    launch $IG home
    soon "a Reel on Home is covered" up cover
    check "over that post only" window_is "$(bounds $IG clips_container)"
    shot cover-home-reel
    check "counted once" blocked_is $IG 1
    box=$(bounds $IG clips_container)
    read -r _ top _ bottom <<<"$box"
    adbx shell input swipe 540 $((bottom - 40)) 540 $((top - 300)) 400
    soon "a swipe that starts on it scrolls the feed" cover_moved "$box"

    config '{"com.instagram.android":{"feed":"COVER","explore":true}}'
    launch $IG home
    covered "the Home feed is covered from the Stories row to the bottom bar"
    shot cover-feed
    before=$(counts)
    open $IG home --ez tick true
    covered "the cover is up while the content keeps changing"
    before=$(counts)
    stays "it stays for 10 s of content events" 10 window_is "$(feed_box)"
    check "without being added or removed ($before)" state '"\(.adds) \(.removes)"' "$before"
    tap_box "$(frames)"
    stays "a tap on the cover does not take it away" 2 up cover

    adbx shell input keyevent KEYCODE_VOLUME_UP
    stays "the volume window does not take it away" 2 up cover

    home
    removed "Home removes it"
    open $IG home
    covered "it is back on return"
    adbx shell input keyevent KEYCODE_APP_SWITCH
    removed "Recents removes it"
    home
    open $IG home
    covered "back again"
    adbx shell am start -W -n com.android.settings/.Settings >/dev/null
    removed "another app started over it removes it"
    open $IG home
    covered "back again"
    adbx shell am start -W -n $IG/io.github.shanki200801.uncooked.fixture.OverActivity >/dev/null
    removed "another screen of the same app removes it"
    back_key
    covered "back when that screen closes"
    adbx shell am start -W -n $APP/.ui.MainActivity >/dev/null
    removed "our own screen removes it"
    open $IG home
    covered "back again"
    adbx shell cmd statusbar expand-notifications
    removed "the shade removes it"
    adbx shell cmd statusbar collapse
    covered "back when the shade closes"
    jump_by_notification
    removed "after a notification to another app there is no cover"
    stays "and none comes back" 2 eval 'gone && in_front com.android.settings'
    open $IG home
    covered "back again"
    adbx shell input keyevent KEYCODE_SLEEP
    removed "screen off removes it"
    adbx shell 'input keyevent KEYCODE_WAKEUP; wm dismiss-keyguard'
    covered "back after unlocking"

    tap_box "$(bounds $IG direct_tab)"
    removed "the DM tab has no cover"
    check "the DM tab opened" on_screen $IG dm_inbox

    for rotation in 1 3; do
        launch $IG home
        covered "portrait, before turning"
        rotate $rotation
        check "the screen is sideways" landscape
        covered "after turning to $((rotation * 90)) degrees the cover lines up"
        box=$(frames)
        check "and keeps off the navigation bar" apart "$box" "$(nav_frame)"
        shot cover-landscape-$((rotation * 90))
        rotate 0
        covered "and lines up again in portrait"
    done

    launch $IG explore
    explored "Explore is covered from the search field to the bottom bar"
    shot cover-explore
    home
    removed "Home removes the Explore cover"
    open $IG explore
    explored "it is back on return"
    adbx shell input keyevent KEYCODE_APP_SWITCH
    removed "Recents removes it"
    home
    open $IG explore
    explored "back again"
    adbx shell am start -W -n com.android.settings/.Settings >/dev/null
    removed "another app started over Explore removes it"
    open $IG explore
    explored "back again"
    adbx shell am start -W -n $IG/io.github.shanki200801.uncooked.fixture.OverActivity >/dev/null
    removed "another screen of the same app removes it"
    back_key
    explored "back when that screen closes"
    tap_box "$(bounds $IG action_bar_search_edit_text)"
    removed "focusing the search field removes the cover"
    soon "the keyboard comes up" keyboard_shown
    stays "the keyboard does not bring it back" 3 typing_uncovered explore
    launch $IG focused_search
    soon "a focused search brings the keyboard up" keyboard_shown
    stays "a focused search with the keyboard up is not covered" 3 typing_uncovered focused_search
    launch $IG submitted_search
    stays "search results are not covered" 3 left_alone $IG submitted_search
    launch $IG profile
    stays "a profile opened from Home is not covered" 3 left_alone $IG profile
    launch $IG dm_thread
    stays "a DM thread is not covered" 2 left_alone $IG dm_thread
}
