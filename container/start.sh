#!/bin/sh
# Starts the App Deck that DFRAMEWORK_APP_DECK names, as an ordinary user. The Dockerfile puts this in the image.
set -eu

fail() {
  echo "$1" >&2
  exit 1
}

deck="${DFRAMEWORK_APP_DECK:-}"
case "$deck" in
  tracker-three) main=com.dframework.tracker.web.TrackerWeb ;;
  dscribbler)    main=com.dframework.dscribbler.web.DScribblerWeb ;;
  dvisualiser)   main=com.dframework.dvisualiser.web.DVisualiserWeb ;;
  dpaint)        main=com.dframework.dpaint.web.DPaintWeb ;;
  office)        main=com.dframework.office.web.OfficeWeb ;;
  *) fail "Set DFRAMEWORK_APP_DECK to tracker-three, dscribbler, dvisualiser, dpaint or office. It's '$deck'." ;;
esac

# The image has an empty folder here, so that a new volume belongs to the right user. On its own it's part of the
# container, and goes with it.
data="${DFRAMEWORK_DATA:-/data}"
if [ ! -d "$data" ] || [ "$(stat -c %d "$data")" = "$(stat -c %d /)" ]; then
  fail "There's no lasting storage at $data, so users and work would be lost at the next update. Attach a volume there."
fi

memory="${DFRAMEWORK_MEMORY_MB:-512}"
case "$memory" in
  ''|*[!0-9]*) fail "DFRAMEWORK_MEMORY_MB must be a whole number." ;;
esac

set -- java "-Xmx${memory}m" -XX:+UseSerialGC -Djava.awt.headless=true -Duser.home=/tmp -cp "/app/$deck/lib/*" "$main"

# Some hosts give the volume to root, and start this as root so that it can be handed over. That's all root does here.
if [ "$(id -u)" = 0 ]; then
  find "$data" -xdev ! -user appdeck -exec chown -h appdeck:appdeck {} +
  exec setpriv --reuid appdeck --regid appdeck --clear-groups --no-new-privs "$@"
fi
exec "$@"
