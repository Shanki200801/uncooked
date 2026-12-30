# Short videos and Stories are left with Back; DMs and ordinary screens are not touched.

# left <package> <screen> <screen it ends on> <what>
left() {
    launch "$1" "$2"
    soon "$4 is left" went "$1" "$3"
}
# untouched <package> <screen> <what> [am extras...]: three seconds with no Back and nothing over it.
untouched() {
    local pkg=$1 screen=$2 what=$3; shift 3
    local before
    before=$(blocked "$pkg")
    launch "$pkg" "$screen" "$@"
    stays "$what stays open" 3 untouched_now "$pkg" "$screen"
    check "$what counts nothing" blocked_is "$pkg" "$before"
}
untouched_now() { on_screen "$1" "$2" && in_front "$1" && no_window && [ "$(logged "$1 back screen=$2")" = 0 ]; }

# Instagram opens on the tab it was last on, and Back from its Reels tab leaves the app.
restored_on_reels() {
    local n
    for n in 1 2 3 4; do
        launch $IG reels --ez restores true
        soon "start $n on the Reels tab ends on Home" eval 'went $IG home && in_front $IG'
    done
    check "by the Home tab, not Back" eval '[ "$(logged "$IG back screen=reels")" = 0 ]'
    soon "the bar is there" has_bounds $IG direct_tab
    tap_box "$(bounds $IG direct_tab)"
    soon "and DMs open" on_screen $IG dm_inbox
    stays "and stay open" 2 on_screen $IG dm_inbox
}

# fixture_time <line>: when the fixture logged it last, in milliseconds.
fixture_time() { adbx logcat -d -v epoch -s Fixture:I | grep -E "Fixture *: $1\$" | tail -1 | awk '{ sub(/\./, "", $1); print $1 }'; }

# A still Home screen, and one that keeps changing, where looks are the furthest apart.
opening_reels_is_quick() {
    local ms what extra
    for what in still changing; do
        extra=(--ez noReel true)
        [ $what = still ] || extra+=(--ez tick true)
        launch $IG home "${extra[@]}"
        soon "the bar is there" has_bounds $IG clips_tab
        sleep 2
        tap_box "$(bounds $IG clips_tab)"
        soon "opening the Reels tab is acted on ($what screen)" eval '[ "$(logged "$IG tap feed_tab")" -ge 1 ]'
        ms=$(($(fixture_time "$IG tap feed_tab") - $(fixture_time "$IG tap clips_tab")))
        check "within 400 ms (took $ms ms)" eval "((ms <= 400))"
    done
}

group_leave() {
    local box
    # No Reel on the Home screen it lands on, which would be covered and counted as a block of its own.
    launch $IG reels --ez noReel true
    soon "the Instagram Reels tab is left" went $IG home
    check "one block is counted for it" blocked_is $IG 1
    restored_on_reels
    opening_reels_is_quick
    untouched $IG dm_thread "a DM thread"
    untouched $IG dm_reel "a Reel sent in a DM"
    launch $IG dm_reel --ez blink true
    stays "a DM Reel survives its reply bar vanishing for 200 ms" 8 untouched_now $IG dm_reel
    check "the ids did vanish, more than once" eval '(($(logged blink) >= 3))'
    launch $IG dm_reel --ez suggested true
    soon "a Reel swiped to from a DM, which was not sent, is left" went $IG dm_thread
    launch $IG story
    stays "Stories stay when not blocked" 2 showing $IG story
    launch $IG comments
    stays "comments stay when not blocked" 2 showing $IG comments

    left $YT shorts home "YouTube Shorts"
    untouched $YT watch "a YouTube watch page"
    left $SC spotlight home "Snapchat Spotlight"
    untouched $SC chat "a Snapchat chat"
    left $FB viewer home "the Facebook Reels viewer"
    untouched $FB home "the Facebook feed"
    left $RD viewer home "the Reddit video player"
    untouched $RD home "the Reddit feed"

    launch $TT home
    soon "TikTok's player is covered" up cover
    box="0 $(edge $TT player_view t) $(edge $TT player_view r) $(edge $TT player_view b)"
    check "the cover is the player's box ($box)" window_is "$box"
    shot cover-tiktok
    untouched $TT chat "the TikTok inbox"

    config '{"com.instagram.android":{"stories":true,"comments":true,"allowDmReels":false}}'
    left $IG story home "an Instagram Story, when blocked"
    left $IG comments home "the comment sheet, when blocked"
    left $IG dm_reel dm_thread "a DM Reel, when not allowed"

    launch $YT shorts --ez ignoreBack true
    soon "a screen that ignores Back ends at Home" at_home
    check "after exactly three Backs" eval "[ \"\$(logged '$YT back screen=shorts')\" = 3 ]"
    stays "and it stays at Home" 3 at_home
    check "with no further Back" eval "[ \"\$(logged '$YT back screen=shorts')\" = 3 ]"
}
