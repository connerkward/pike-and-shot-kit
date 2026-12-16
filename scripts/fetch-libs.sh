#!/bin/sh
# Fetch the compile-only Curios jar (LGPL-3.0-or-later) from the Modrinth CDN into libs/ (gitignored) and check its SHA-1
# against the core-pins.json pin (section pikeshot). Run before ./gw build.
set -eu
D="$(cd "$(dirname "$0")/.." && pwd)/libs"; mkdir -p "$D"
F="$D/curios-neoforge-9.6.1+1.21.1.jar"; SHA1=0655348ff267e114dff016332ea7ed4527b43284
[ -f "$F" ] || curl -sfL -o "$F" 'https://cdn.modrinth.com/data/vvuO3ImH/versions/8lywiRts/curios-neoforge-9.6.1%2B1.21.1.jar'
[ "$(shasum -a 1 "$F" | cut -d' ' -f1)" = "$SHA1" ] || { echo "curios sha1 mismatch" >&2; rm -f "$F"; exit 1; }
echo "$F"
