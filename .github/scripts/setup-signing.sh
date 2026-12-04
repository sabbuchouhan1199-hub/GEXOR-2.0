#!/usr/bin/env bash
# Run once in an owner-controlled terminal. The original key is retained for backup.
set -euo pipefail
umask 077
repo=sabbuchouhan1199-hub/GEXOR-2.0
dir="${XDG_DATA_HOME:-$HOME/.local/share}/gexor-signing"
mkdir -p "$dir"
key="$dir/device-updates.p12"
# The secret is the entire PKCS12 blob. This container password is not a security boundary.
# Store the blob only in protected storage.
if [[ ! -e "$key" ]]; then
    keytool -genkeypair -storetype PKCS12 -keystore "$key" -alias device-updates \
        -storepass gexor-container -keyalg RSA -keysize 3072 -sigalg SHA256withRSA \
        -validity 10000 -dname 'CN=GEXOR Personal Device Updates'
fi
keytool -exportcert -keystore "$key" -alias device-updates -storepass gexor-container |
    sha256sum | cut -d' ' -f1 > "$dir/certificate.sha256"
if ! names=$(gh secret list --repo "$repo" --json name --jq '.[].name'); then
    echo "Use a GitHub CLI session with repository secret-management access. Local key retained for retry." >&2
    exit 1
fi
if grep -Fxq GEXOR_DEVICE_KEYSTORE <<< "$names"; then
    echo "Signing secret already exists. Leaving the installed identity untouched." >&2
    exit 1
fi
base64 -w0 "$key" | gh secret set GEXOR_DEVICE_KEYSTORE --repo "$repo"
echo "Back up $key securely outside this workspace before deleting it."
gh workflow run android-build.yml --repo "$repo" --ref main
