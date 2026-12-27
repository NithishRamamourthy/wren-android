#!/usr/bin/env bash
# Changed for Wren from Buddy 3.1.0 by Hamdi Ghorbel (Apache-2.0); see NOTICE.
# How a reply's table shares the screen's width between its columns (TableFit), on a computer.
#   tools/tablefit-test.sh     needs a JDK (javac and java, 8 or newer)
set -eu
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
javac -encoding UTF-8 -d "$out" app/src/main/java/dev/nithish/wren/TableFit.java tools/TableFitTest.java
java -cp "$out" dev.nithish.wren.TableFitTest
