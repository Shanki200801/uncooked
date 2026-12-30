# Pause, scheduled breaks and config changes.

group_lift() {
    local always='[{"days":[1,2,3,4,5,6,7],"startMin":0,"endMin":0}]'
    config '{"com.google.android.youtube":{"fullBlock":true}}'
    check "pause accepted" eval '[ "$(send pause --ei seconds 600)" = ok ]'
    launch $YT home
    stays "a pause lifts a full block" 3 left_alone $YT home
    launch $IG reels
    stays "and short-video blocking" 3 showing $IG reels

    send pause --ei seconds 12 >/dev/null
    launch $YT shorts --ez tick true
    stays "Shorts play during a pause" 5 showing $YT shorts
    soon "when it ends while watching, the app is blocked" up panel
    send config --es json64 "$(base64 -w0 <<<'{"apps":{}}')" >/dev/null
    launch $YT shorts --ez tick true
    soon "and Shorts are left" on_screen $YT home

    config "{\"$YT\":{\"fullBlock\":true,\"breaks\":$always}}"
    launch $YT shorts --ez tick true
    stays "a break lifts blocking" 3 left_alone $YT shorts
    config "{\"$YT\":{\"fullBlock\":true}}"
    soon "a config change applies at once, at the next event" up panel
    config "{\"$YT\":{\"fullBlock\":false,\"shorts\":false}}"
    soon "and switching a block off removes its panel" gone

    config "{\"$IG\":{\"feed\":\"COVER\",\"breaks\":$always}}"
    launch $IG home --ez tick true
    stays "a break lifts a feed cover" 3 left_alone $IG home
    config "{\"$YT\":{\"site\":\"ALL\",\"breaks\":$always}}"
    launch $CHROME page --es url youtube.com --ez tick true
    # The cover of the app left behind takes a moment to go.
    soon "the cover of the app left behind goes" gone
    stays "and a break lifts a website block" 3 left_alone $CHROME page
    config "{\"$YT\":{\"site\":\"ALL\"}}"
    soon "which returns without the break" up page
}
