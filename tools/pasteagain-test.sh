#!/usr/bin/env bash
# Changed for Wren from Buddy 3.0.0 by Hamdi Ghorbel (Apache-2.0); see NOTICE.
# When type_text pastes a second time into a web page's field (PasteAgain), on a computer: only when nothing at all came
# of the first paste.
#   tools/pasteagain-test.sh     needs a JDK (javac and java, 8 or newer)
set -eu
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
javac -encoding UTF-8 -d "$out" app/src/screen/java/dev/nithish/wren/PasteAgain.java tools/PasteAgainTest.java
java -cp "$out" dev.nithish.wren.PasteAgainTest
