#!/usr/bin/env bash
# Changed for Wren from Buddy 3.1.0 by Hamdi Ghorbel (Apache-2.0); see NOTICE.
# What Wren's settings hold of its chats, as a backup takes it (BackupWords): nothing of an incognito chat. And a
# backup's chats as a restore puts them on the phone (BackupChats), from any version.
#   tools/backup-words-test.sh     needs a JDK (javac and java, 8 or newer)
# It takes the org.json that tools/get-json.sh fetches from Maven Central.
set -eu
cd "$(dirname "$0")/.."
jar=${XDG_CACHE_HOME:-$HOME/.cache}/wren-tests/json-20240303.jar
[ -f "$jar" ] || bash tools/get-json.sh
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
javac -encoding UTF-8 -cp "$jar" -d "$out" app/src/main/java/dev/nithish/wren/BackupWords.java \
  app/src/main/java/dev/nithish/wren/BackupChats.java tools/BackupWordsTest.java
java -cp "$out:$jar" dev.nithish.wren.BackupWordsTest
