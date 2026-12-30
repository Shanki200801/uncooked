# Another app on screen beside the guarded one, in split screen or floating: full-screen panels cover both,
# feed covers and Shorts blocking keep to the guarded app's own window.

task_of() { adbx shell am stack list | grep -m1 "taskId=.*: $1/" | sed -E 's/.*taskId=([0-9]+).*/\1/'; }
# The guarded app of the last split or freeform.
BESIDE=$YT
# Both apps have a task, and neither is the size of the screen.
is_split() {
    local w h tasks
    read -r w h <<<"$(screen_size)"
    tasks=$(adbx shell am stack list | grep -E "taskId=.*: ($BESIDE|com.android.settings)/")
    [ "$(grep -c bounds= <<<"$tasks")" = 2 ] && ! grep -q "bounds=\[0,0\]\[$w,$h\]" <<<"$tasks"
}
# split <half 0|1> [package]: the app in that half (YouTube unless named), Settings in the other.
split() {
    BESIDE=${2:-$YT}
    home
    adbx shell am force-stop $BESIDE
    adbx shell am force-stop com.android.settings
    adbx shell am start -W -n com.android.settings/.Settings >/dev/null
    open $BESIDE home --ez tick true
    adbx shell dumpsys activity service SystemUIService WMShell splitscreen moveToSideStage "$(task_of $BESIDE)" "$1" >/dev/null
    soon "split screen, $BESIDE in half $1" is_split
}
panel_is_steady() { # <what>
    local before
    soon "$1: the panel opens" up panel
    before=$(value .adds)
    stays "$1: it stays, with the other app beside it" 4 up panel
    check "$1: without reopening" state .adds "$before"
}

# freeform [package]: two floating windows over the launcher, the app (YouTube unless named) in front.
freeform() {
    BESIDE=${1:-$YT}
    home
    adbx shell am force-stop $BESIDE
    adbx shell am force-stop com.android.settings
    adbx shell am start -W --windowingMode 5 -n com.android.settings/.Settings >/dev/null
    adbx logcat -c
    adbx shell am start -W --windowingMode 5 -n $BESIDE/$ACTIVITY --es screen home --ez tick true >/dev/null
    soon "two freeform windows" is_split
}

# window_of <package>: "l t r b" of its task.
window_of() {
    adbx shell am stack list | grep -m1 -E "taskId=.*: $1/" |
        sed -E 's/.*bounds=\[([0-9-]+),([0-9-]+)\]\[([0-9-]+),([0-9-]+)\].*/\1 \2 \3 \4/'
}
# inside <box> <box>: the first lies wholly in the second. A missing box proves nothing.
inside() {
    local al at ar ab bl bt br bb box='^-?[0-9]+ -?[0-9]+ -?[0-9]+ -?[0-9]+$'
    [[ $1 =~ $box && $2 =~ $box ]] || return 1
    read -r al at ar ab <<<"$1"
    read -r bl bt br bb <<<"$2"
    ((al >= bl && at >= bt && ar <= br && ab <= bb))
}

feed_cover_keeps_to_its_window() { # <what>
    open $IG home --ez tick true
    soon "$1: the Home feed is covered" up cover
    soon "$1: from the Stories row to the bottom bar" cover_at feed_box
    check "$1: inside Instagram's window" inside "$(frames)" "$(window_of $IG)"
    check "$1: off the other app" apart "$(frames)" "$(window_of com.android.settings)"
}
shorts_are_left() { # <what>
    open $YT shorts
    soon "$1: Shorts are left" on_screen $YT home
    check "$1: by Back" eval '(($(logged "$YT back screen=shorts") > 0))'
    check "$1: still beside the other app" is_split
}

# tall_enough <package> <view id>: that view is at least 75 % as high as the app's window.
tall_enough() {
    local t b wt wb
    t=$(edge "$1" "$2" t) b=$(edge "$1" "$2" b)
    read -r _ wt _ wb <<<"$(window_of "$1")"
    (((b - t) * 100 >= (wb - wt) * 75))
}
dialog_closed() { (($(logged "$YT dialog closed") > 0)); }

# dialog_stays <what> <true for one that fills most of the window, else false>
dialog_stays() {
    open $YT dialog --ez big "$2"
    stays "$1" 3 eval 'left_alone $YT dialog && ! dialog_closed'
}

# What a part window must not take for a Short: a square video of a feed, and a player in a dialog.
left_alone_in_part_windows() {
    local half big
    for big in false true; do
        config '{}'
        launch $YT home
        dialog_stays "full screen: a dialog (big: $big) stays" $big
        for half in 0 1; do
            config '{}'
            split $half
            dialog_stays "half $half: a dialog (big: $big) stays" $big
        done
        adbx shell 'settings put global enable_freeform_support 1; settings put global force_resizable_activities 1'
        config '{}'
        freeform
        dialog_stays "freeform: a dialog (big: $big) stays" $big
        adbx shell 'settings delete global enable_freeform_support; settings delete global force_resizable_activities' >/dev/null
    done
    for half in 0 1; do
        config '{}'
        split $half $RD
        open $RD square
        check "half $half: the square video is over 75 % of the window" tall_enough $RD player_view
        stays "half $half: a Reddit feed with a square video stays" 3 left_alone $RD square
    done
}

# Covers and Shorts with the guarded app in half the screen: top and bottom, left and right, floating.
part_windows() {
    local rotation half
    for rotation in 0 1; do
        for half in 0 1; do
            config "{\"$IG\":{\"feed\":\"COVER\"}}"
            rotate $rotation
            split $half $IG
            feed_cover_keeps_to_its_window "rotation $rotation, half $half"
            shot split-cover-$rotation-$half
            config '{}'
            split $half
            shorts_are_left "rotation $rotation, half $half"
        done
    done
    rotate 0

    adbx shell 'settings put global enable_freeform_support 1; settings put global force_resizable_activities 1'
    config "{\"$IG\":{\"feed\":\"COVER\"}}"
    freeform $IG
    # Floating windows overlap, so only the first of the two boxes is checked.
    open $IG home --ez tick true
    soon "freeform: the Home feed is covered" up cover
    check "freeform: inside Instagram's window" inside "$(frames)" "$(window_of $IG)"
    shot split-cover-freeform
    config '{}'
    freeform
    shorts_are_left freeform
    adbx shell 'settings delete global enable_freeform_support; settings delete global force_resizable_activities' >/dev/null
}

group_split() {
    local half
    for half in 0 1; do
        config '{}'
        split $half
        config "{\"$YT\":{\"fullBlock\":true}}"
        panel_is_steady "full block, half $half"
        shot split-panel-$half
        check "off the navigation bar" apart "$(frames)" "$(nav_frame)"
        adbx shell am start -W -n $CHROME/$ACTIVITY --es screen page >/dev/null
        soon "a further app opened takes it away" gone
        home

        config '{}'
        split $half
        config "{\"$YT\":{\"fullBlock\":true}}"
        panel_is_steady "full block again, half $half"
        press 0
        soon "its Leave button works" at_home
        soon "and closes it" gone

        config '{}'
        split $half
        config "{\"$YT\":{\"mindfulOpen\":true}}" '{mindfulSeconds: 3}'
        panel_is_steady "Mindful Open, half $half"
        soon "Continue enables" button_enabled 1
        press 1
        soon "Continue works" gone
        stays "and it stays closed" 3 eval 'gone && in_front $YT'
        reconnect
    done

    adbx shell 'settings put global enable_freeform_support 1; settings put global force_resizable_activities 1'
    config '{}'
    freeform
    config "{\"$YT\":{\"fullBlock\":true}}"
    panel_is_steady "full block over freeform windows"
    shot split-panel-freeform
    adbx shell am start -W -n $CHROME/$ACTIVITY --es screen page >/dev/null
    soon "a further app opened takes it away" gone
    config '{}'
    freeform
    config "{\"$YT\":{\"fullBlock\":true}}"
    panel_is_steady "freeform again"
    press 0
    soon "its Leave button works" at_home
    soon "and closes it" gone
    adbx shell 'settings delete global enable_freeform_support; settings delete global force_resizable_activities' >/dev/null

    part_windows
    left_alone_in_part_windows
}
