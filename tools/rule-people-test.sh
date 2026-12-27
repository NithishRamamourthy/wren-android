#!/usr/bin/env bash
# Whom a notification rule knows (RulePeople): conversations with the same name stay apart, one from before Wren kept
# ids goes on as it was, and nobody else gets its chat.
#   tools/rule-people-test.sh     needs a JDK (javac and java, 8 or newer)
# It takes the org.json that tools/mcp-wire-test.sh fetches from Maven Central.
set -eu
cd "$(dirname "$0")/.."
jar=${XDG_CACHE_HOME:-$HOME/.cache}/wren-tests/json-20240303.jar
[ -f "$jar" ] || bash tools/mcp-wire-test.sh
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
javac -encoding UTF-8 -cp "$jar" -d "$out" app/src/main/java/dev/nithish/wren/RulePeople.java tools/RulePeopleTest.java
java -cp "$out:$jar" dev.nithish.wren.RulePeopleTest
