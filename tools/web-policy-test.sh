#!/usr/bin/env bash
# Changed for Wren from Buddy 3.0.0 by Hamdi Ghorbel (Apache-2.0); see NOTICE.
set -eu
cd "$(dirname "$0")/.."
out=build/web-policy
mkdir -p "$out"
javac -encoding UTF-8 -d "$out" app/src/main/java/dev/nithish/wren/WebPolicy.java tools/WebPolicyTest.java
java -cp "$out" dev.nithish.wren.WebPolicyTest
