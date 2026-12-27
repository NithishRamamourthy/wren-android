#!/usr/bin/env bash
# Changed for Wren from Buddy 3.1.0 by Hamdi Ghorbel (Apache-2.0); see NOTICE.
# Which types the background service runs as, and what it falls back to when Android refuses one (ServiceTypes).
#   tools/service-types-test.sh     needs a JDK (javac and java, 8 or newer)
set -eu
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
mkdir -p "$out/stub"
cat > "$out/stub/ServiceInfo.java" <<'JAVA'
package android.content.pm;
public class ServiceInfo {
    public static final int FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE = 1 << 4, FOREGROUND_SERVICE_TYPE_MICROPHONE = 1 << 7,
            FOREGROUND_SERVICE_TYPE_SPECIAL_USE = 1 << 30;
}
JAVA
javac -encoding UTF-8 -d "$out" "$out/stub/ServiceInfo.java" app/src/main/java/dev/nithish/wren/ServiceTypes.java \
  tools/ServiceTypesTest.java
java -cp "$out" dev.nithish.wren.ServiceTypesTest
