#!/usr/bin/env bash
# Changed for Wren from Buddy 3.1.0 by Hamdi Ghorbel (Apache-2.0); see NOTICE.
# Which text fields are the user's to fill in (SecretField) on a computer: passwords, PINs, one-time codes and card
# details by what a field says of itself, and not a postcode, a promo code, a note about a pin or an editor.
#   tools/secret-field-test.sh     needs a JDK (javac and java, 8 or newer)
set -eu
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
javac -encoding UTF-8 -d "$out" app/src/main/java/dev/nithish/wren/SecretField.java tools/SecretFieldTest.java
java -cp "$out" dev.nithish.wren.SecretFieldTest
