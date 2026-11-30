#!/bin/sh
# Runs client game tests in a virtual display, never on the desktop.
#   ./client-tests.sh                               -> runClientGameTest
#   ./client-tests.sh runProductionClientGameTest
# SDL (Minecraft 26.x) prefers Wayland when WAYLAND_DISPLAY is set, so it is removed and X11 forced;
# --no-daemon makes sure the game inherits exactly this environment.
cd "$(dirname "$0")" || exit 1
[ $# -eq 0 ] && set -- runClientGameTest
exec env -u WAYLAND_DISPLAY SDL_VIDEODRIVER=x11 xvfb-run -a -s "-screen 0 1280x720x24" \
	./gradlew --no-daemon "$@"
