#!/usr/bin/env bash
# Changed for Wren from Buddy 3.1.0 by Hamdi Ghorbel (Apache-2.0); see NOTICE.
# On which Wi-Fi access points Wireless debugging is switched on again (DebugRetry).
#   tools/retry-test.sh     needs a JDK (javac and java, 8 or newer)
set -eu
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
javac -encoding UTF-8 -d "$out" app/src/full/java/dev/nithish/wren/DebugRetry.java tools/RetryTest.java
java -cp "$out" dev.nithish.wren.RetryTest
