#!/usr/bin/env bash
# Changed for Wren from Buddy 3.0.0 by Hamdi Ghorbel (Apache-2.0); see NOTICE.
# When an answer from an approval card's notice counts (NoticeAnswer), and which notices get a Reply and where what is
# written there goes (NoticeReply).
#   tools/notice-test.sh     needs a JDK (javac and java, 8 or newer)
set -eu
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
javac -encoding UTF-8 -d "$out" app/src/main/java/dev/nithish/wren/Notice{Answer,Reply}.java \
  tools/NoticeTest.java tools/NoticeReplyTest.java
java -cp "$out" dev.nithish.wren.NoticeTest
java -cp "$out" dev.nithish.wren.NoticeReplyTest
