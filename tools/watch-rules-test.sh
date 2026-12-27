#!/usr/bin/env bash
# Changed for Wren from Buddy 3.1.0 by Hamdi Ghorbel (Apache-2.0); see NOTICE.
# What a watch is shown and may do, how its messages go once, the words of what is said to it, what waits to be sent to it,
# and when a run's end needs a notice (WatchRules).
#   tools/watch-rules-test.sh     needs a JDK (javac and java, 8 or newer)
set -eu
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
javac -encoding UTF-8 -d "$out" app/src/watch/java/dev/nithish/wren/WatchWire.java \
  app/src/main/java/dev/nithish/wren/WatchRules.java app/src/main/java/dev/nithish/wren/MicRules.java tools/WatchRulesTest.java
java -cp "$out" dev.nithish.wren.WatchRulesTest
