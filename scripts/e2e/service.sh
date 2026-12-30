# The service being killed, switched off and on, and what it listens to when it has nothing to do.

pid() { adbx shell pidof $APP | tr -d '\r'; }
kill_app() {
    local before
    before=$(pid)
    # With no process there is nothing to kill, and any process found afterwards would seem to be a new one.
    [[ $before =~ ^[0-9]+$ ]] || { miss "the app has a process to kill (pidof gave '$before')"; return 1; }
    # run-as works only on a debuggable build; releaseTest is killed by the emulator image's root instead.
    adbx shell "run-as $APP kill -9 $before 2>/dev/null || su 0 kill -9 $before"
    soon "the process is killed and Android brings it back" eval "[ -n \"\$(pid)\" ] && [ \"\$(pid)\" != '$before' ]"
}

group_service() {
    local cover='{"com.instagram.android":{"feed":"COVER"},"com.google.android.youtube":{"fullBlock":true}}'
    config "$cover"
    launch $IG home --ez tick true
    soon "a cover is up" up cover
    local box
    box=$(frames)
    kill_app
    soon "rebound, the cover returns in the same place" eval "bound && overlay cover && window_is '$box'"

    disable_service
    soon "switching the service off removes the cover" no_window
    enable_service
    soon "switching it on brings the cover back" up cover

    launch $YT home --ez tick true
    soon "a panel is up" up panel
    kill_app
    soon "rebound, the panel returns" up panel
    disable_service
    soon "switching the service off removes the panel" no_window
    enable_service
    soon "and on brings it back" up panel
    home

    adbx shell am start -W -n com.android.settings/.Settings >/dev/null
    soon "in an app that is not guarded nothing is up" gone
    check "and its events are not asked for" \
        eval "dump | jq -e '.scope != \"all\" and (.scope | index(\"com.android.settings\") | not)' >/dev/null"
    config '{"com.instagram.android":{"shorts":false,"hideHomeReels":false},"com.google.android.youtube":{"shorts":false},"com.facebook.katana":{"shorts":false},"com.reddit.frontpage":{"shorts":false},"com.snapchat.android":{"shorts":false},"com.zhiliaoapp.musically":{"shorts":false}}'
    check "with nothing switched on, only our own are" state '.scope | join(" ")' "$APP"
}
