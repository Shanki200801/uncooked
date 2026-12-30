# No window of ours may cover the navigation bar or take its buttons and gestures away: gesture and
# three-button navigation, portrait and both landscapes.

# The centre of one of the three buttons. Portrait has Back first; turning left or right puts the bar at a side.
nav_button() {
    local l t r b first second third
    read -r l t r b <<<"$(nav_frame)"
    case $1 in
        home) first=50 ;;
        back) case $ROTATION in 0 | 3) first=25 ;; 1) first=76 ;; esac ;;
        recents) case $ROTATION in 0 | 3) first=76 ;; 1) first=24 ;; esac ;;
    esac
    if ((r - l > b - t)); then tap $((l + (r - l) * first / 100)) $(((t + b) / 2))
    else tap $(((l + r) / 2)) $((t + (b - t) * first / 100)); fi
}

# system home|back|recents, by button or gesture.
system() {
    if [ "$MODE" = threebutton ]; then nav_button "$1"; return; fi
    local w h
    read -r w h <<<"$(screen_size)"
    case $1 in
        home) adbx shell input swipe $((w / 2)) $((h - 5)) $((w / 2)) $((h / 2)) 150 ;;
        back) adbx shell input swipe 2 $((h / 2)) $((w / 2)) $((h / 2)) 150 ;;
        recents)
            # Up from the bottom edge, then held still.
            adbx shell "input motionevent DOWN $((w / 2)) $((h - 5))
                for n in 9 8 7 6; do input motionevent MOVE $((w / 2)) \$(($h * n / 10)); done
                sleep 0.6; input motionevent UP $((w / 2)) $((h * 6 / 10))" ;;
    esac
}

# A bug of the emulator's taskbar, seen with no window of ours up too: after some turns it draws the three
# buttons but keeps its touch area at the other end of the display, so no tap reaches them.
taskbar_lost_touch() {
    [ "$MODE" = threebutton ] &&
        adbx shell dumpsys input | grep -m1 -E 'name=[0-9a-f]+ Taskbar,' | grep -q 'frame=\[0,0\]'
}

turned() { # <package> <screen> [extras...]: opened upright, then turned to $ROTATION.
    local try
    for try in 1 2 3 4 5 6; do
        rotate 0
        launch "$@"
        rotate "$ROTATION" || return 1
        sleep 0.5
        taskbar_lost_touch || return 0
        echo "  note  the system taskbar lost its touch area on turning; turning again"
    done
}
# Only from Recents does one more press of its key open an app; from Home or an app it ends in the launcher.
app_opened() { local f; f=$(focused); [[ -n $f && $f != com.android.launcher3/* ]]; }
full_panel() { soon "$TAG: the panel fills the screen but for the navigation bar" panel_at above_nav; }

group_navigation() {
    local action
    config "{\"$IG\":{\"feed\":\"COVER\"},\"$YT\":{\"fullBlock\":true},\"$RD\":{\"site\":\"ALL\"}}"
    for MODE in threebutton gestural; do
        navigation $MODE
        for ROTATION in 0 1 3; do
            TAG="$MODE $((ROTATION * 90))"
            turned $IG home
            soon "$TAG: the feed cover lines up" cover_at feed_box
            check "$TAG: off the navigation bar" apart "$(frames)" "$(nav_frame)"
            shot nav-$MODE-$((ROTATION * 90))-cover
            system home
            soon "$TAG: Home works with the cover up" at_home
            soon "$TAG: and removes it" gone

            turned $YT home
            full_panel
            check "$TAG: off the navigation bar" apart "$(frames)" "$(nav_frame)"
            shot nav-$MODE-$((ROTATION * 90))-panel
            for action in home back recents; do
                [ $action = home ] || { home; turned $YT home; full_panel; }
                system $action
                soon "$TAG: $action works with a full-screen panel up" gone
                if [ $action != recents ]; then
                    soon "$TAG: and ends at Home" at_home
                    continue
                fi
                sleep 1
                adbx shell input keyevent KEYCODE_APP_SWITCH
                soon "$TAG: Recents was really showing: its key opens a task from there" app_opened
            done
            home

            turned $CHROME page --es url reddit.com
            soon "$TAG: the site panel lies between the address bar and the navigation bar" page_at page_below_bar
            check "$TAG: off the navigation bar" apart "$(frames)" "$(nav_frame)"
            check "$TAG: off the status bar" apart "$(frames)" "$(status_frame)"
            shot nav-$MODE-$((ROTATION * 90))-site-top
            system home
            soon "$TAG: Home works with the site panel up" at_home
            turned $CHROME page --es url reddit.com --es bar bottom
            soon "$TAG: with the bar at the bottom it lies above it" page_at page_above_bar
            check "$TAG: off the status bar" apart "$(frames)" "$(status_frame)"
            shot nav-$MODE-$((ROTATION * 90))-site-bottom
            system back
            soon "$TAG: Back works with the site panel up" at_home
            home
        done
        rotate 0
    done
    navigation threebutton
}
