#!/usr/bin/env bash
# What may be a note of Wren's memory (MemoryRules): passwords, codes and card numbers stay out, and it stays short.
#   tools/memory-test.sh     needs a JDK (javac and java, 8 or newer)
set -eu
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
J=app/src/main/java/dev/nithish/wren
javac -encoding UTF-8 -d "$out" $J/MemoryRules.java $J/SecretField.java tools/MemoryTest.java
java -cp "$out" dev.nithish.wren.MemoryTest
