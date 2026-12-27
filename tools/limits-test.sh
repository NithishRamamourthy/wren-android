#!/usr/bin/env bash
# Changed for Wren from Buddy 3.1.0 by Hamdi Ghorbel (Apache-2.0); see NOTICE.
# Auto (issue #32) on a computer: the limit recogniser against the helper's fixtures (limit_* are limits, error_* are
# not), and the switch against two stub services (429, then "ok") so no agent's quota is spent.
#   tools/limits-test.sh     needs a JDK (javac and java, 8 or newer, with jdk.httpserver)
set -eu
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
src=app/src/main/java/dev/nithish/wren
javac -encoding UTF-8 -d "$out" "$src/Limits.java" "$src/AutoPlan.java" tools/LimitsTest.java tools/AutoSwitchTest.java
java -cp "$out" dev.nithish.wren.LimitsTest linux/test/fixtures
java -cp "$out" dev.nithish.wren.AutoSwitchTest
