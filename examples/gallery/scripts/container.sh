#!/usr/bin/env bash
# The command of the Docker image: runs the app and the Node server for the first HTML, and stops both when one ends.
set -u

node frontend/dist-ssr/ssr.js &
node_server=$!

SERVER_PORT="${PORT:-8080}" java ${JAVA_OPTS:-} -XX:AOTCache=gallery.aot -jar gallery.jar &
app=$!

stop_both() {
  kill "$node_server" "$app" 2>/dev/null
  wait "$node_server" "$app"
}

trap 'stop_both; exit 0' TERM INT

while kill -0 "$node_server" 2>/dev/null && kill -0 "$app" 2>/dev/null; do
  sleep 1 &
  wait $!
done

stop_both
exit 1
