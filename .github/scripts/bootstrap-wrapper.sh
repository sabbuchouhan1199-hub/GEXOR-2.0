#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../.."
mkdir -p gradle/wrapper
jar=gradle/wrapper/gradle-wrapper.jar
expected=621008afc4f5d59357fcf06ffa644dd5aade5e091bdc363742710445f73cdaf8
if [[ ! -f "$jar" ]]; then
    tmp=$(mktemp)
    trap 'rm -f "$tmp"' EXIT
    curl --fail --silent --show-error --location --retry 3 \
      https://raw.githubusercontent.com/gradle/gradle/v9.9.3/gradle/wrapper/gradle-wrapper.jar -o "$tmp"
    printf '%s  %s\n' "$expected" "$tmp" | sha256sum -c -
    mv "$tmp" "$jar"
fi
printf '%s  %s\n' "$expected" "$jar" | sha256sum -c -
