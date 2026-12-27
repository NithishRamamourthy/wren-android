#!/usr/bin/env bash
# Changed for Wren from Buddy 3.1.0 by Hamdi Ghorbel (Apache-2.0); see NOTICE.
# What a backup leaves out of incognito chats (BackupPlan, PrivateSeen) and how a restore puts its chats in place
# (ChatsSwap), on a computer: chats of every kind, what becomes private meanwhile, and a restore cut off at each step.
#   tools/backup-plan-test.sh     needs a JDK (javac and java, 8 or newer)
set -eu
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
src=app/src/main/java/dev/nithish/wren
mkdir "$out/classes" "$out/files"
javac -encoding UTF-8 -d "$out/classes" $src/BackupPlan.java $src/PrivateSeen.java $src/ChatsSwap.java tools/BackupPlanTest.java
java -cp "$out/classes" dev.nithish.wren.BackupPlanTest "$out/files"
