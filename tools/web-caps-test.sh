#!/usr/bin/env bash
# Changed for Wren from Buddy 3.0.0 by Hamdi Ghorbel (Apache-2.0); see NOTICE.
# The web page for other devices (app/src/main/assets/web/index.html): the phone says what the app has (T.caps, from
# WebDevices.page). This draws it as a browser gets it, in Node with stand-ins for the browser and the phone
# (tools/web_caps_test.js), with phone control on and off: every view, and what each button there does.
#   tools/web-caps-test.sh [<commit>]
# With a commit it also checks that every view is drawn, and asks the phone, exactly as the page of that commit does.
set -uo pipefail
cd "$(dirname "$0")/.."
ref=${1:--}
dir=$(mktemp -d "${TMPDIR:-/tmp}/web-caps.XXXXXX") || exit 1
trap 'rm -rf "$dir"' EXIT
before=()
if [ "$ref" != - ]; then
  git show "$ref:app/src/main/assets/web/index.html" >"$dir/index.html" || exit 1
  before=("$dir/index.html")
fi
pids=()
for app in on off; do
  node tools/web_caps_test.js "$app" ${before[@]+"${before[@]}"} >"$dir/$app.log" 2>&1 &
  pids+=($!)
done
failed=0
for pid in "${pids[@]}"; do wait "$pid" || failed=1; done
cat "$dir"/{on,off}.log
[ "$failed" = 0 ] && echo "Web caps passed" || echo "Web caps FAILED"
exit "$failed"
