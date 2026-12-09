#!/usr/bin/env sh
# Baixa os binarios arm64 do rclone e do fusermount3 (builds Android/Termux usados pelo
# modulo karilaa-dev/rclone-mount-magisk v1.15) e coloca em app/src/main/jniLibs/arm64-v8a/.
# Os arquivos sao conferidos por SHA-256 antes de serem usados.
set -eu

URL="https://github.com/karilaa-dev/rclone-mount-magisk/releases/download/v1.15/rclone.mount-v1.15.zip"
RCLONE_SHA="8bbe63deff4b124b643183e3f30e2f3f6ce64bfa51c1630f912921423bee648e"
FUSE_SHA="39d23d876f871de720b8fe8d82b32f852895373eba80401fe5f9224c40fdbe44"

ROOT=$(cd "$(dirname "$0")/.." && pwd)
DEST="$ROOT/app/src/main/jniLibs/arm64-v8a"
mkdir -p "$DEST"
TMP=$(mktemp -d)
trap 'rm -rf "$TMP"' EXIT

echo "Baixando $URL ..."
curl -fL -o "$TMP/module.zip" "$URL"
unzip -q -j "$TMP/module.zip" common/binary/arm64/rclone common/binary/arm64/fusermount3 -d "$TMP"

check() { # arquivo sha destino
  got=$(sha256sum "$1" | cut -d' ' -f1)
  [ "$got" = "$2" ] || { echo "SHA-256 diferente para $1 (esperado $2, obtido $got)"; exit 1; }
  cp "$1" "$DEST/$3"
  echo "OK  $3  $got"
}
check "$TMP/rclone" "$RCLONE_SHA" librclone.so
check "$TMP/fusermount3" "$FUSE_SHA" libfusermount3.so
