#!/usr/bin/env bash
# Starts and stops the test emulator, headless. Usage: emu.sh start|stop|status
# The default is AVD "uncooked" on port 5580; UNCOOKED_SLOT=2 is AVD "uncooked2" on 5582 (see guard.sh).
set -euo pipefail
. "$(dirname "$0")/guard.sh"

IMAGE="system-images;android-36;default;x86_64"
STATE=$HOME/.android/avd/$AVD.run
EMU_PID=$STATE/emulator.pid
ADB_PID=$STATE/adb.pid
mkdir -p "$STATE"

# ours <pid file> <argument>...: the process in the file is alive and has exactly these arguments, in a row.
ours() {
    local file=$1 args
    shift
    [ -f "$file" ] && args=$(tr '\0' '\n' 2>/dev/null <"/proc/$(cat "$file")/cmdline") || return 1
    [[ $'\n'$args$'\n' == *$'\n'"$(printf '%s\n' "$@")"$'\n'* ]]
}

server_pid() { ss -ltnpH "sport = :$ADB_PORT" | grep -o 'pid=[0-9]*' | head -1 | cut -d= -f2; }

start() {
    if [ -z "$(server_pid)" ]; then
        "$ADB" start-server </dev/null >/dev/null 2>&1
        server_pid >"$ADB_PID"
    fi
    if ours "$EMU_PID" -avd "$AVD"; then
        echo "already running, pid $(cat "$EMU_PID")"
    else
        [ -z "$(ss -ltnH "( sport = :$EMU_PORT or sport = :$((EMU_PORT + 1)) )")" ] || fail "port $EMU_PORT is taken by a process this did not start"
        if ! "$ANDROID_HOME/emulator/emulator" -list-avds | grep -qx "$AVD"; then
            echo no | "$ANDROID_HOME/cmdline-tools/latest/bin/avdmanager" create avd -n "$AVD" -k "$IMAGE" -d pixel_5 >/dev/null
        fi
        nohup "$ANDROID_HOME/emulator/emulator" -avd "$AVD" -port "$EMU_PORT" -no-window -no-audio -no-boot-anim \
            -memory 2048 -gpu swiftshader_indirect -no-snapshot -no-metrics </dev/null >"$STATE/emulator.log" 2>&1 &
        echo $! >"$EMU_PID"
    fi
    for _ in $(seq 180); do
        ours "$EMU_PID" -avd "$AVD" || { tail -20 "$STATE/emulator.log"; fail "the emulator exited"; }
        if [ "$(adbx shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ]; then
            require_emulator
            echo "$SERIAL booted"
            return
        fi
        sleep 1
    done
    fail "$SERIAL did not boot in 180 s"
}

stop() {
    if ours "$EMU_PID" -avd "$AVD"; then
        local pid
        pid=$(cat "$EMU_PID")
        adbx emu kill >/dev/null 2>&1 || true
        for _ in $(seq 60); do kill -0 "$pid" 2>/dev/null || break; sleep 0.5; done
        ! kill -0 "$pid" 2>/dev/null || kill "$pid"
    fi
    rm -f "$EMU_PID"
    # The adb server of this slot, only if this script started it. kill-server is never used.
    if ours "$ADB_PID" -L "tcp:$ADB_PORT" fork-server server; then kill "$(cat "$ADB_PID")"; fi
    rm -f "$ADB_PID"
    echo stopped
}

case ${1:-} in
    start) start ;;
    stop) stop ;;
    status) ours "$EMU_PID" -avd "$AVD" && echo "running, pid $(cat "$EMU_PID")" || echo "not running" ;;
    *) fail "usage: emu.sh start|stop|status" ;;
esac
