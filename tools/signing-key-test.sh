#!/bin/bash
# tools/signing_key.sh with keys made here and thrown away.
set -euo pipefail
cd "$(dirname "$0")"
d=$(mktemp -d); trap 'rm -rf "$d"' EXIT
key() { keytool -genkeypair -keystore "$d/$1.jks" -alias "$1" -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Wren" -storepass 'pa$s word' 2>/dev/null; }
try() { KEYSTORE_B64=$1 WREN_KEYSTORE_PASSWORD=$2 ./signing_key.sh "$d/out.jks" || true; }
is() { [[ $2 == *"$3"* ]] || { echo "FAIL $1: $2"; exit 1; }; }
key wren; key other
b64=$(base64 -w0 "$d/wren.jks")
is good "[$(try "$b64" 'pa$s word')]" "[]"
cmp "$d/wren.jks" "$d/out.jks"
is "text in lines" "[$(try "$(base64 "$d/wren.jks")"$'\r\n' 'pa$s word')]" "[]"
is "no password" "$(try "$b64" "")" "WREN_KEYSTORE_PASSWORD is missing"
is "wrong password" "$(try "$b64" nonsense)" "isn't the password"
is "no base64" "$(try 'C:\Users\me\wren.jks' 'pa$s word')" "isn't base64"
is "half a key" "$(try "${b64:0:1000}" 'pa$s word')" "isn't a whole key file"
is "other name" "$(try "$(base64 -w0 "$d/other.jks")" 'pa$s word')" "no key named wren"
[ ! -e "$d/out.jks" ]
echo "signing key: ok"
