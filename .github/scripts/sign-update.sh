#!/usr/bin/env bash
set -euo pipefail
source_apk=$1
target_apk=$2
key=$3
tools_dir="$ANDROID_HOME/build-tools/35.0.0"
"$tools_dir/zipalign" -f 4 "$source_apk" "$target_apk.aligned"
"$tools_dir/apksigner" sign --ks "$key" --ks-type PKCS12 \
    --ks-key-alias device-updates --ks-pass pass:gexor-container \
    --out "$target_apk" "$target_apk.aligned"
rm "$target_apk.aligned"
"$tools_dir/apksigner" verify --verbose --print-certs "$target_apk"
