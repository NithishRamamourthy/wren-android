#!/usr/bin/env bash
# Changed for Wren from Buddy 3.0.0 by Hamdi Ghorbel (Apache-2.0); see NOTICE.
# Which phone commands are refused (ShellGuard) and which apps count as Wren's own (Ids), with the full Wren's real list
# of its apps. And that no screen, rule, notification or picture check goes back to knowing only the app it runs in.
#   tools/shell-guard-test.sh     needs a JDK (javac and java, 8 or newer)
set -eu
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
list=$(grep -E '^ *static final String\[\] OWN_APPS = ' app/src/full/java/dev/nithish/wren/Edition.java)
mkdir "$out/src"
printf 'package dev.nithish.wren;\nfinal class Edition {\n%s\n}\n' "$list" > "$out/src/Edition.java"
javac -encoding UTF-8 -d "$out" "$out/src/Edition.java" app/src/main/java/dev/nithish/wren/Ids.java \
  app/src/full/java/dev/nithish/wren/ShellGuard.java tools/ShellGuardTest.java
java -cp "$out" dev.nithish.wren.ShellGuardTest
main=app/src/main/java/dev/nithish/wren screen=app/src/screen/java/dev/nithish/wren
for f in "$main"/{Tools,WebPlaces,StepLog,PhoneTools,NotificationWatcher,RulesActivity,WebSettings}.java; do
  grep -q 'Ids\.ours(' "$f" || { echo "FAIL $f doesn't ask Ids.ours"; exit 1; }
  if grep -nE 'equals\(([a-z]+\.)?getPackageName\(\)\)' "$f" | grep -v '!pkg\.equals(s\.getPackageName())'; then
    echo "FAIL $f compares with one app only: use Ids.ours"; exit 1
  fi
done
grep -q 'Ids\.ours(best) && !Prefs\.agentsTapWren' "$screen/ScreenTools.java" &&
  grep -q 'Ids\.ours(to\.activityInfo\.packageName)' "$screen/ScreenTools.java" || { echo "FAIL open_app or open_url"; exit 1; }
echo "own-app checks: OK"
