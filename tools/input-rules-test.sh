#!/usr/bin/env bash
# Changed for Wren from Buddy 3.1.0 by Hamdi Ghorbel (Apache-2.0); see NOTICE.
# What comes in from outside: a file another app shares (FilesProvider.theirs), text pasted in the Terminal
# (TermSession.pasted), the addresses of a download server of one's own (Mirrors.address, npm).
#   tools/input-rules-test.sh     needs a JDK (javac and java, 8 or newer)
set -eu
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
J=app/src/main/java/dev/nithish/wren
{ # only these methods: the rest of their classes needs Android
  echo 'package dev.nithish.wren; class Rules {'
  sed -n '/ static boolean theirs(/,/^    }$/p' $J/FilesProvider.java
  sed -n '/ static String pasted(/,/^    }$/p' $J/TermSession.java
  sed -n '/ static String \(address\|npm\)(/,/^    }$/p' $J/Mirrors.java
  echo '}'
} > "$out/Rules.java"
javac -encoding UTF-8 -d "$out/classes" "$out/Rules.java" tools/InputRulesTest.java
java -cp "$out/classes" dev.nithish.wren.InputRulesTest
