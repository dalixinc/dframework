#!/usr/bin/env bash
# Checks a built image, as a cloud host would run it: ./container/check.sh image7-app-decks
# For each App Deck: it refuses to start without an owner's password or lasting storage, refuses anyone who isn't logged in,
# does its main job for someone who is, and keeps its users and work when the container is replaced. It needs Docker, curl
# and bash, uses only containers and volumes of its own, and removes them.
set -eu   # not pipefail: head ends some of these pipes early, on purpose

image="${1:?Say which image to check, such as image7-app-decks}"
only="${2:-}"
address=deck.example.com
password='only for this check'

one() {
  local deck="$1" api header name box volume port cookie answer
  name="appdeck-check-$$-$deck"
  volume="$name"
  # shellcheck disable=SC2064
  trap "docker rm -f $name $name-2 >/dev/null 2>&1; docker volume rm $volume >/dev/null 2>&1" EXIT

  say() { echo "$deck: $1"; }
  fail() { say "FAILED: $1"; docker logs "$name" 2>&1 | tail -5; exit 1; }
  settings=(-e "DFRAMEWORK_APP_DECK=$deck" -e "DFRAMEWORK_ADDRESSES=$address" -e DFRAMEWORK_OWNER_NAME=dana)

  # Runs it where it should stop by itself, and looks for the reason.
  refuses() {
    local why="$1" status=0; shift
    answer="$(timeout 40 docker run --rm --name "$name-2" "$@" "$image" 2>&1)" || status=$?
    [ "$status" != 0 ] && [ "$status" != 124 ] || fail "it started, and should have said: $why"
    grep -q "$why" <<<"$answer" || fail "it should have said '$why', not: $answer"
  }
  start() {
    docker run -d --name "$name" -p 127.0.0.1::8080 -v "$volume:/data" -e "DFRAMEWORK_OWNER_PASSWORD=$password" "$@" "${settings[@]}" "$image" >/dev/null
    port="$(docker port "$name" 8080 | head -1 | sed 's/.*://')"
    for _ in $(seq 1 120); do
      [ "$(status /health -H 'Host: 10.0.0.1:8080')" = 200 ] && return
      sleep 0.5
    done
    fail "the health check never answered"
  }
  stop() { docker stop "$name" >/dev/null; docker rm "$name" >/dev/null; }
  # Asks as the host's proxy does.
  ask() { curl -s -m 60 --resolve "$address:$port:127.0.0.1" -H "Host: $address" -H 'X-Forwarded-For: 203.0.113.7' \
            -H 'X-Forwarded-Proto: https' "http://$address:$port$1" "${@:2}"; }
  status() { curl -s -m 10 -o /dev/null -w '%{http_code}' "http://127.0.0.1:$port$1" "${@:2}" || true; }
  # curl won't send a Secure cookie over plain HTTP, which is right, so the check carries it.
  log_in() {
    cookie="$(ask "$1" -i -H "$header: check" --data "$2" | sed -n 's/^[Ss]et-[Cc]ookie: \([^;]*\); Path=\/; HttpOnly; SameSite=Strict; Secure.*/\1/p' | tail -1)"
    [ -n "$cookie" ] || fail "logging in gave no secure cookie"
  }
  as() { ask "$1" -H "Cookie: $cookie" -H "$header: check" "${@:2}"; }
  has() { grep -q -- "$2" <<<"$1" || fail "$3: $(head -c 300 <<<"$1")"; }

  case "$deck" in
    tracker-three) api=/tracker-api header=X-Tracker-Three page=/tracker/ ;;
    dscribbler) api=/dscribbler-api header=X-DScribbler page=/dscribbler/ ;;
    dvisualiser) api=/dvisualiser-api header=X-DVisualiser page=/dvisualiser/ ;;
    dpaint) api=/dpaint-api header=X-DPaint page=/dpaint/ ;;
    office) api=/office-api header=X-Office page=/office/ ;;
  esac
  enter() {
    if [ "$deck" = tracker-three ]; then
      log_in "$api/page/login/action" "{\"key\":\"login\",\"values\":{\"name\":\"dana\",\"password\":\"$password\"}}"
    else
      log_in "$api/login" "{\"button\":\"in\",\"typed\":{\"name\":\"dana\",\"password\":\"$password\"}}"
    fi
  }

  docker volume create "$volume" >/dev/null
  refuses 'Set DFRAMEWORK_OWNER_PASSWORD' -v "$volume:/data" "${settings[@]}"
  refuses 'no lasting storage' -e "DFRAMEWORK_OWNER_PASSWORD=$password" "${settings[@]}"

  start
  [ "$(status /health)" = 200 ] || fail "the health check"
  [ "$(curl -s "http://127.0.0.1:$port/health")" = OK ] || fail "the health check says more than OK"
  [ "$(status "$page")" = 421 ] || fail "it answers an address that isn't its own"
  has "$(ask "$page")" '<div id="root">' "its page"
  case "$deck" in tracker-three) work=bar ;; dscribbler) work=notes ;; dvisualiser) work=graph ;; dpaint|office) work=fonts ;; esac
  [ "$(ask "$api/$work" -o /dev/null -w '%{http_code}')" = 401 ] || fail "it answers someone who isn't logged in"
  docker top "$name" -o pid,uid,comm | grep -Eq '^ *[0-9]+ +10001 +java' || fail "it doesn't run as the ordinary user: $(docker top "$name" -o pid,uid,comm)"
  refuses 'Another copy' -v "$volume:/data" -e "DFRAMEWORK_OWNER_PASSWORD=$password" "${settings[@]}"

  enter
  case "$deck" in
    tracker-three)
      has "$(as "$api/bar")" 'my-calls' "the bar"
      as "$api/page/report-customers/open" --data '{}' >/dev/null
      action="$(as "$api/page/report-customers/open" --data '{}' | grep -o '"actions":\[{[^}]*}' | grep -o '"key":"[^"]*"' | head -1 | cut -d'"' -f4)"
      report="$(as "$api/page/report-customers/action" --data "{\"key\":\"$action\",\"values\":{}}")"
      has "$report" '"report":{' "a report"
      id="$(grep -o '"report":{[^}]*}' <<<"$report" | grep -o '"id":[0-9]*' | cut -d: -f2)"
      [ "$(as "$api/report/$id/0.png" | head -c 4 | tail -c 3)" = PNG ] || fail "a report's picture"
      ;;
    dscribbler) has "$(as "$api/add" --data '{"kind":"notebook","name":"Kept here"}')" 'Kept here' "adding a notebook" ;;
    dvisualiser) has "$(as "$api/graph" --data '{"equations":[{"text":"y = x^2"}],"letters":{},"x":{"from":"","to":""},"y":{"from":"","to":""}}')" '"curves":\[{' "a graph" ;;
    dpaint)
      id="$(as "$api/start" --data '{}' | head -c 4000 | tr -d '\0' | grep -ao '"id":"[0-9a-f-]*"' | grep -aE '[0-9a-f]{8}-' | head -1 | cut -d'"' -f4)"
      [ -n "$id" ] || fail "no picture"
      has "$(as "$api/fonts")" 'DejaVu Sans' "fonts"
      as "$api/write?id=$id" --data '{"words":"Hello","font":"DejaVu Sans","size":40,"bold":false,"italic":false,"outline":0,"outlineColour":-16777216,"colour":-65536,"x":20,"y":20}' -o /dev/null -w '%{http_code}' | grep -q '^200' || fail "words"
      [ "$(as "$api/file?id=$id&kind=PNG" --data '{}' | head -c 4 | tail -c 3)" = PNG ] || fail "saving a picture"
      ;;
    office)
      id="$(as "$api/start?name=Kept" --data '{}' | grep -o '"id":"[0-9a-f-]*"' | head -1 | cut -d'"' -f4)"
      [ -n "$id" ] || fail "no document"
      has "$(as "$api/do?id=$id" --data '{"actions":[{"do":"type","text":"Written on a host"}],"first":0,"last":0,"have":{}}')" 'Written' "typing"
      has "$(as "$api/file?id=$id&as=RICH" --data '{}')" 'Written on a host' "saving a document"
      [ "$(as "$api/pdf?id=$id" --data '{}' | head -c 4)" = %PDF ] || fail "a PDF"
      ;;
  esac
  [ "$(as "$api/export" -o /dev/null -w '%{http_code}')" = 403 ] || fail "it offers an export"
  used="$(docker exec "$name" cat /sys/fs/cgroup/memory.peak 2>/dev/null || echo 0)"

  # A new container, and storage that belongs to root, as some hosts give it. The password in the settings has changed.
  stop
  docker run --rm --user 0 --entrypoint chown -v "$volume:/data" "$image" -R 0:0 /data
  refuses "can't be written to" -v "$volume:/data" -e "DFRAMEWORK_OWNER_PASSWORD=$password" "${settings[@]}"
  start --user 0 -e DFRAMEWORK_OWNER_PASSWORD='another, for this check'
  docker top "$name" -o pid,uid,comm | grep -Eq '^ *[0-9]+ +10001 +java' || fail "started as root, it stays root"
  enter
  [ "$deck" != dscribbler ] || has "$(as "$api/notes")" 'Kept here' "the notes after the container was replaced"
  [ "$deck" != tracker-three ] || has "$(as "$api/info")" '"loginName":"dana"' "the database after the container was replaced"
  ! docker logs "$name" 2>&1 | grep -q 'for this check' || fail "a password is in the log"
  say "all right. The most memory it used was $((used / 1048576)) MB"
}

if [ -n "$only" ]; then
  one "$only"
  exit
fi
failed=0
running=()
for deck in tracker-three dscribbler dvisualiser dpaint office; do
  "$0" "$image" "$deck" & running+=($!)
done
for each in "${running[@]}"; do
  wait "$each" || failed=1
done
exit $failed
