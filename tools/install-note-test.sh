#!/usr/bin/env bash
# What Check Wren keeps of a failed install's error: short, no folder of the phone, nothing that signs in (InstallNote).
#   tools/install-note-test.sh     needs a JDK (javac and java, 8 or newer)
set -eu
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
javac -encoding UTF-8 -d "$out" app/src/main/java/dev/nithish/wren/InstallNote.java tools/InstallNoteTest.java
java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -cp "$out" dev.nithish.wren.InstallNoteTest
