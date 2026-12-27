#!/usr/bin/env bash
# Changed for Wren from Buddy 3.1.0 by Hamdi Ghorbel (Apache-2.0); see NOTICE.
# What an agent is told of a chat it takes over or of its team (ChatWords), and what the reviewer of its steps is asked
# (ReviewWords): no text in there passes for another speaker's or for the user's own.
#   tools/chat-words-test.sh     needs a JDK (javac and java, 8 or newer)
set -eu
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
src=app/src/main/java/dev/nithish/wren
javac -encoding UTF-8 -d "$out" tools/test/untrusted/android/content/Context.java tools/test/untrusted/dev/nithish/wren/WrenApp.java \
  $src/Untrusted.java $src/LinuxPath.java $src/ChatWords.java $src/ReviewWords.java tools/ChatWordsTest.java
java -cp "$out" dev.nithish.wren.ChatWordsTest
