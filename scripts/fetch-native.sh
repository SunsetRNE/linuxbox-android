#!/usr/bin/env bash
# Fetches the proot executable + its talloc dependency (Termux builds) into
# app/src/main/jniLibs/arm64-v8a/. Binaries are not committed to git.
#
# Both are distributed under their own licenses; see THIRD_PARTY.md.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
TARGET="$ROOT/app/src/main/jniLibs/arm64-v8a"
BASE="https://packages.termux.dev/apt/termux-main"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT

mkdir -p "$TARGET"

echo "==> fetching package index"
curl -fsSL "$BASE/dists/stable/main/binary-aarch64/Packages" -o "$TMP/Packages"

fetch_deb() {
  local pkg="$1" out="$2"
  local filename
  filename="$(awk -v pkg="$pkg" '
    BEGIN { RS=""; FS="\n" }
    $1 == "Package: " pkg { for (i = 1; i <= NF; i++) if ($i ~ /^Filename: /) { sub(/^Filename: /, "", $i); print $i } }
  ' "$TMP/Packages")"
  if [ -z "$filename" ]; then
    echo "package not found in index: $pkg" >&2
    return 1
  fi
  echo "==> $pkg -> $filename"
  curl -fsSL "$BASE/$filename" -o "$out"
}

fetch_deb proot "$TMP/proot.deb"
fetch_deb libtalloc "$TMP/talloc.deb"

for deb in "$TMP/proot.deb" "$TMP/talloc.deb"; do
  name="$(basename "$deb" .deb)"
  mkdir -p "$TMP/$name"
  (cd "$TMP/$name" && ar x "$deb")
  mkdir -p "$TMP/$name/data"
  tar -xf "$TMP/$name"/data.tar.* -C "$TMP/$name/data"
done

install -m 0755 "$TMP/proot/data/data/com.termux/files/usr/bin/proot" "$TARGET/libproot.so"
for lib in "$TMP"/talloc/data/data/com.termux/files/usr/lib/libtalloc.so*; do
  [ -e "$lib" ] || continue
  cp -a "$lib" "$TARGET/$(basename "$lib")"
done

echo "==> installed:"
ls -l "$TARGET"
