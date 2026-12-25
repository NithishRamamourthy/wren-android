#!/usr/bin/env bash
# Changed for Wren from Buddy 3.0.0 by Hamdi Ghorbel (Apache-2.0); see NOTICE.
# The automatic cleanup of the download caches (CachePolicy: what it removes, in which order, when it stops) and the
# readings of Wren's size (StoragePlan), on a computer.
#   tools/maintenance-test.sh     needs a JDK (javac and java, 11 or newer)
set -eu
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
java=app/src/main/java/dev/nithish/wren
javac -encoding UTF-8 -d "$out" $java/CachePolicy.java $java/StoragePlan.java tools/PolicyTest.java tools/PlanTest.java
java -cp "$out" dev.nithish.wren.PlanTest
java -cp "$out" dev.nithish.wren.PolicyTest "$out/files"
