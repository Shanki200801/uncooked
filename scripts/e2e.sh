#!/usr/bin/env bash
# End-to-end tests against the fixture apps on the emulator. Usage: e2e.sh [group...]
# Groups: leave covers dms panels scroll browser lift navigation split service screens tile
# Starts the emulator if it is not up, and leaves it up; stop it with emu.sh stop.
# E2E_CLEAN=1 uninstalls the app and the fixtures first. E2E_SHOTS names the screenshot directory.
# E2E_BUILD=releaseTest tests the R8 build. UNCOOKED_SLOT=2 uses the second emulator (see guard.sh).
set -uo pipefail
cd "$(dirname "$0")/.."
. scripts/guard.sh

ALL_GROUPS="leave covers dms panels scroll browser lift navigation split service screens tile"
. scripts/e2e-lib.sh

groups=${*:-$ALL_GROUPS}
for group in $groups; do
    [[ " $ALL_GROUPS " == *" $group "* ]] || fail "unknown group $group"
    . "scripts/e2e/$group.sh"
done

scripts/emu.sh start >/dev/null || fail "no emulator"
require_emulator
trap restore_device EXIT
prepare_device
failed=0
total=$SECONDS
for group in $groups; do
    echo "== $group"
    start=$SECONDS
    FAILS=0 PASSES=0
    fresh
    "group_$group"
    echo "== $group: $PASSES passed, $FAILS failed, $((SECONDS - start)) s"
    failed=$((failed + FAILS))
done
echo "TOTAL failed: $failed, $((SECONDS - total)) s"
[ "$failed" = 0 ]
