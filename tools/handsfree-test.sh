#!/usr/bin/env bash
# Hands-free chat's rules (when it listens, reads, waits and ends; which words end it) and when "Hey Wren" is listened
# for, on a computer.
#   tools/handsfree-test.sh     needs a JDK (javac and java, 8 or newer)
set -eu
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
J=app/src/main/java/dev/nithish/wren
javac -encoding UTF-8 -d "$out" $J/HandsFreeRules.java $J/WakeRules.java $J/EndOfSpeech.java tools/HandsFreeTest.java
java -cp "$out" dev.nithish.wren.HandsFreeTest
