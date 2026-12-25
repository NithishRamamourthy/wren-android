#!/usr/bin/env bash
# Changed for Wren from Buddy 3.0.0 by Hamdi Ghorbel (Apache-2.0); see NOTICE.
# The header of a SKILL.md (SkillText): the skill's name and description, however the file writes them.
#   tools/skill-text-test.sh     needs a JDK (javac and java, 8 or newer)
set -eu
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
javac -encoding UTF-8 -d "$out" app/src/main/java/dev/nithish/wren/SkillText.java tools/SkillTextTest.java
java -cp "$out" dev.nithish.wren.SkillTextTest
