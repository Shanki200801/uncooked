# Shared by emu.sh, e2e.sh and measure.sh; source it first. A real phone may be paired with the default adb
# server, and the fixtures use the package names of real apps, so everything here goes to a separate adb
# server and to one emulator only.
#
# There are two fixed slots, so that two checkouts can test at once: UNCOOKED_SLOT=1 (the default) or 2.
fail() { echo "FATAL: $*" >&2; exit 1; }

case ${UNCOOKED_SLOT:-1} in
    1) EMU_PORT=5580 ADB_PORT=5038 AVD=uncooked ;;
    2) EMU_PORT=5582 ADB_PORT=5039 AVD=uncooked2 ;;
    *) fail "UNCOOKED_SLOT must be 1 or 2" ;;
esac
SERIAL=emulator-$EMU_PORT
export ANDROID_HOME=${ANDROID_HOME:-$HOME/Android/Sdk}
export ANDROID_ADB_SERVER_PORT=$ADB_PORT
export ADB_MDNS_AUTO_CONNECT=0
unset ADB_SERVER_SOCKET
ADB=$ANDROID_HOME/platform-tools/adb

[ "${ANDROID_SERIAL:-$SERIAL}" = "$SERIAL" ] || fail "ANDROID_SERIAL is $ANDROID_SERIAL; only $SERIAL is allowed"
export ANDROID_SERIAL=$SERIAL

# Every adb call goes through here. Stdin is closed so that adb shell cannot swallow a script's.
adbx() { "$ADB" -s "$SERIAL" "$@" </dev/null; }

# Call before anything that installs, changes settings or sends input.
require_emulator() {
    case $ANDROID_ADB_SERVER_PORT/$SERIAL in
        5038/emulator-5580 | 5039/emulator-5582) ;;
        *) fail "$SERIAL on adb server port $ANDROID_ADB_SERVER_PORT is not one of the two test slots" ;;
    esac
    local qemu
    qemu=$(adbx shell 'getprop ro.boot.qemu; getprop ro.kernel.qemu' 2>/dev/null | tr -d '\r')
    grep -qx 1 <<<"$qemu" || fail "$SERIAL is not an emulator"
}
