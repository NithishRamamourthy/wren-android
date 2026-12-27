#!/usr/bin/env bash
# Every test that runs without a phone, side by side: what the workflow runs, and what to run before a push.
# Needs a JDK, Node, Python 3 and jq. The logs of the ones that fail are printed at the end.
set -uo pipefail
cd "$(dirname "$0")/.."
logs=$(mktemp -d)
trap 'rm -rf "$logs"' EXIT
# The helper scripts run under the phone's Linux, whose sh takes what bash takes; some systems' sh takes less.
mkdir "$logs/bin" && ln -s "$(command -v bash)" "$logs/bin/sh"
export PATH="$logs/bin:$PATH" PYTHONDONTWRITEBYTECODE=1
bash tools/get-json.sh || echo "org.json couldn't be fetched: the tests that need it will fail" # (once, not by several at a time)
# button-words-test.sh compiles against Android's classes: an installed platform's, or the ones SDK_JAR names
if [ -z "${SDK_JAR:-}" ] && [ -n "${ANDROID_HOME:-}" ]; then
  SDK_JAR=$(ls "$ANDROID_HOME"/platforms/android-*/android.jar 2>/dev/null | sort -V | tail -1); export SDK_JAR
fi
one() {
  local name; name=$(basename "$1")
  case $1 in *.py) python3 "$1" ;; *) bash "$1" ;; esac > "$2/$name.log" 2>&1 && echo "ok   $name" || { echo "FAIL $name"; touch "$2/$name.failed"; }
}
export -f one
{ echo linux/test/run.sh; echo tools/strings_check.py; ls tools/*-test.sh tools/*_test.py; } \
  | xargs -P "$(nproc)" -I{} bash -c 'one "$1" "$2"' _ {} "$logs"
failed=0
for f in "$logs"/*.failed; do
  [ -e "$f" ] || continue
  failed=1; echo; echo "── ${f%.failed}"; tail -40 "${f%.failed}.log"
done
[ $failed = 0 ] && echo "All passed"
exit $failed
