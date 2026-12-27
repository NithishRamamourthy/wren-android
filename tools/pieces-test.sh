#!/usr/bin/env bash
# Changed for Wren from Buddy 3.1.0 by Hamdi Ghorbel (Apache-2.0); see NOTICE.
# SpeechPieces (Parakeet's pieces of a long dictation) on a computer: where a dictation is cut, and that nothing is lost.
#   tools/pieces-test.sh     needs a JDK (javac and java, 8 or newer)
set -eu
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
javac -encoding UTF-8 -d "$out" app/src/main/java/dev/nithish/wren/SpeechPieces.java tools/SpeechPiecesTest.java
java -cp "$out" dev.nithish.wren.SpeechPiecesTest
