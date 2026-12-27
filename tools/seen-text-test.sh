#!/usr/bin/env bash
# Changed for Wren from Buddy 3.1.0 by Hamdi Ghorbel (Apache-2.0); see NOTICE.
# What a card shows of a text with characters that nobody sees or that turn the order round (SeenText), on a computer, and
# that text in every language stays as it was written.
#   tools/seen-text-test.sh     needs a JDK (javac and java, 8 or newer)
set -eu
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
javac -encoding UTF-8 -d "$out" app/src/main/java/dev/nithish/wren/SeenText.java tools/SeenTextTest.java
java -cp "$out" dev.nithish.wren.SeenTextTest
