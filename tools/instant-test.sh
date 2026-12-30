#!/usr/bin/env bash
# Instant commands: which messages Wren does itself at once (a timer, the torch, Wi-Fi), and which go to the agent.
#   tools/instant-test.sh     needs a JDK (javac and java, 8 or newer)
set -eu
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
javac -encoding UTF-8 -d "$out" app/src/main/java/dev/nithish/wren/Instant.java tools/InstantTest.java
java -cp "$out" dev.nithish.wren.InstantTest
