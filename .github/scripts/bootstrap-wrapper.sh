#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../.."
mkdir -p gradle/wrapper
jar=gradle/wrapper/gradle-wrapper.jar
expected=81a82aaea5abcc8ff68b3dfcb58b3c3c429378efd98e7433460610fecd7ae45f
if [[ ! -f "$jar" ]]; then
    tmp=$(mktemp)
    trap 'rm -f "$tmp"' EXIT
    curl --fail --silent --show-error --location --retry 3 \
      https://raw.githubusercontent.com/gradle/gradle/v8.13.0/gradle/wrapper/gradle-wrapper.jar -o "$tmp"
    printf '%s  %s\n' "$expected" "$tmp" | sha256sum -c -
    mv "$tmp" "$jar"
fi
printf '%s  %s\n' "$expected" "$jar" | sha256sum -c -
