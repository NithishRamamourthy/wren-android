#!/usr/bin/env bash
# Changed for Wren from Buddy 3.1.0 by Hamdi Ghorbel (Apache-2.0); see NOTICE.
# Which settings a restore takes from a backup (BackupKeys), against the ones Wren has (Prefs): a new one that is on
# neither list fails here.
#   tools/backup-keys-test.sh     needs a JDK (javac and java, 8 or newer)
set -eu
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
src=app/src/main/java/dev/nithish/wren
javac -encoding UTF-8 -d "$out" $src/BackupKeys.java tools/BackupKeysTest.java
java -cp "$out" dev.nithish.wren.BackupKeysTest $src/Prefs.java
