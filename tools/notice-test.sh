#!/usr/bin/env bash
# Which notices get a Reply and where what is written there goes (NoticeReply).
#   tools/notice-test.sh     needs a JDK (javac and java, 8 or newer)
set -eu
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
javac -encoding UTF-8 -d "$out" app/src/main/java/dev/nithish/wren/NoticeReply.java \
  tools/NoticeReplyTest.java
java -cp "$out" dev.nithish.wren.NoticeReplyTest
