# "Open DMs instead of the feed".

taps() { logged "$IG tap direct_tab"; }

group_dms() {
    config '{"com.instagram.android":{"feed":"OPEN_DMS"}}'
    launch $IG home
    soon "Home jumps to the DM tab" on_screen $IG dm_inbox
    stays "and stays there" 3 on_screen $IG dm_inbox
    check "with one tap and nothing over it" eval '[ "$(taps)" = 1 ] && no_window'
    check "counted once" blocked_is $IG 1
    launch $IG dm_thread
    stays "a DM thread is left alone" 2 showing $IG dm_thread

    # The app keeps sending events, as a feed does; a tap itself sends none that the service asks for.
    launch $IG home --ez deadTabs true --ez tick true
    soon "a tab that does not answer is tapped three times" eval '[ "$(taps)" = 3 ]'
    stays "and no more" 4 eval '[ "$(taps)" = 3 ]'
}
