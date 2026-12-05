#!/usr/bin/env bash
# Downloads the sherpa-onnx Android library (Apache-2.0) used as the on-device speech engine.
# The 47 MB file is not stored in Git. The checksum pins the exact release, so a changed or
# corrupted download fails the build instead of shipping unknown native code.
set -euo pipefail

VERSION="1.13.7"
SHA256="c4ef49e309f24fcee5c106b8a279481aaecaabb078cd37b2cd6e9a62cc8a73c8"
URL="https://github.com/k2-fsa/sherpa-onnx/releases/download/v${VERSION}/sherpa-onnx-${VERSION}.aar"
DEST="$(cd "$(dirname "$0")/.." && pwd)/app/libs/sherpa-onnx-${VERSION}.aar"

mkdir -p "$(dirname "$DEST")"
if [ -f "$DEST" ] && echo "${SHA256}  ${DEST}" | sha256sum --check --status; then
  echo "sherpa-onnx ${VERSION} already present"
  exit 0
fi
curl --fail --location --silent --show-error --retry 3 --output "$DEST.part" "$URL"
echo "${SHA256}  ${DEST}.part" | sha256sum --check
mv "$DEST.part" "$DEST"
echo "sherpa-onnx ${VERSION} downloaded and verified"
