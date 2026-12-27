#!/usr/bin/env bash
# Changed for Wren from Buddy 3.1.0 by Hamdi Ghorbel (Apache-2.0); see NOTICE.
# The order a risky screen action is decided in (ApprovalOrder) on a computer: the Smart reviewer, the approval given
# just before, the chat's run rule, then the card, and what each of them covers.
#   tools/approvals-test.sh     needs a JDK (javac and java, 8 or newer)
set -eu
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
javac -encoding UTF-8 -d "$out" app/src/main/java/dev/nithish/wren/ApprovalOrder.java tools/ApprovalsTest.java
java -cp "$out" dev.nithish.wren.ApprovalsTest
