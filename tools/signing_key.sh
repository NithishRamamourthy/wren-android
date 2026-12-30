#!/bin/bash
# For the build workflow: puts the signing key from the repository's secrets into the file $1, and checks it, so that a
# wrong secret stops the build here with its reason. Prints nothing secret.
# KEYSTORE_B64: the key file as base64 text. WREN_KEYSTORE_PASSWORD: its password.
set -uo pipefail
out=$1
stop() { rm -f "$out"; echo "::error::$1 See Signing in README.md."; exit 1; }
[ -n "${WREN_KEYSTORE_PASSWORD:-}" ] || stop "The secret WREN_KEYSTORE_PASSWORD is missing."
printf %s "$KEYSTORE_B64" | tr -d '[:space:]' | base64 -d > "$out" 2>/dev/null && [ -s "$out" ] || stop "The secret WREN_KEYSTORE_B64 isn't base64 text."
said=$(LC_ALL=C keytool -J-Duser.language=en -list -keystore "$out" -storepass:env WREN_KEYSTORE_PASSWORD -alias wren 2>&1) && exit 0
case $said in
    *password*incorrect*) stop "WREN_KEYSTORE_PASSWORD isn't the password of the key in WREN_KEYSTORE_B64." ;;
    *"does not exist"*) stop "The key file in WREN_KEYSTORE_B64 has no key named wren (-alias wren)." ;;
    *) stop "WREN_KEYSTORE_B64 isn't a whole key file: copy it again." ;;
esac
