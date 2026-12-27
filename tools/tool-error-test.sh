#!/usr/bin/env bash
# Changed for Wren from Buddy 3.1.0 by Hamdi Ghorbel (Apache-2.0); see NOTICE.
# What an agent is told of a tool that failed (ToolError) on a computer: never just "null", and no tool's answer is put
# together from an error's own words alone, which may be missing.
#   tools/tool-error-test.sh     needs a JDK (javac and java, 8 or newer)
set -eu
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
javac -encoding UTF-8 -d "$out" app/src/main/java/dev/nithish/wren/ToolError.java tools/ToolErrorTest.java
java -cp "$out" dev.nithish.wren.ToolErrorTest
if grep -nE '"(Error|FAILED): " \+ e\.getMessage\(\)' app/src/*/java/dev/nithish/wren/*.java \
    mcp-app/src/main/java/dev/nithish/wren/*.java; then
  echo "FAIL an error without a message would read \"null\" there (ToolError.said)"
  exit 1
fi
