#!/usr/bin/env bash
# Changed for Wren from Buddy 3.1.0 by Hamdi Ghorbel (Apache-2.0); see NOTICE.
# What a chat's next message runs on while an agent picked at work waits (NextAgent): the model list shows and sets that.
#   tools/nextagent-test.sh     needs a JDK (javac and java, 8 or newer)
set -eu
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
javac -encoding UTF-8 -d "$out" app/src/main/java/dev/nithish/wren/NextAgent.java tools/NextAgentTest.java
java -cp "$out" dev.nithish.wren.NextAgentTest
