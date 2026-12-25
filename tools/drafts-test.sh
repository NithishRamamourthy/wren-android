#!/usr/bin/env bash
# Changed for Wren from Buddy 3.0.0 by Hamdi Ghorbel (Apache-2.0); see NOTICE.
# Whose words are in the bubble's message box when another chat's card takes the panel over (Drafts), on a computer:
# words, a quote or a half-typed answer wait with their chat and come back with it.
#   tools/drafts-test.sh     needs a JDK (javac and java, 8 or newer)
set -eu
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
javac -encoding UTF-8 -d "$out" app/src/main/java/dev/nithish/wren/Drafts.java tools/DraftsTest.java
java -cp "$out" dev.nithish.wren.DraftsTest
