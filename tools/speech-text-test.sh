#!/usr/bin/env bash
# Changed for Wren from Buddy 3.0.0 by Hamdi Ghorbel (Apache-2.0); see NOTICE.
# Reading replies aloud through a speech server, on a computer: how a reply is cut into pieces (SpeechText), and the
# request itself against a stub server on 127.0.0.1 (SpeechRequest).
#   tools/speech-text-test.sh     needs a JDK (javac and java, 8 or newer, with jdk.httpserver)
set -eu
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
J=app/src/main/java/dev/nithish/wren
javac -encoding UTF-8 -d "$out" $J/SpeechText.java $J/SpeechRequest.java tools/SpeechTextTest.java
java -Dfile.encoding=UTF-8 -cp "$out" dev.nithish.wren.SpeechTextTest
