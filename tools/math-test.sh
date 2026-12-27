#!/usr/bin/env bash
# Changed for Wren from Buddy 3.1.0 by Hamdi Ghorbel (Apache-2.0); see NOTICE.
# MathText (formulas in the chat, issue #110) on a computer: what is a formula, what stays text, what the engine gets.
#   tools/math-test.sh     needs a JDK (javac and java, 8 or newer)
set -eu
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
javac -encoding UTF-8 -d "$out" app/src/main/java/dev/nithish/wren/MathText.java tools/MathTextTest.java
java -cp "$out" dev.nithish.wren.MathTextTest
