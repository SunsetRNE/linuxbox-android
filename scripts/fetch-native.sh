#!/usr/bin/env bash
# Fetches the proot executable and the Termux libraries it links against into
# app/src/main/jniLibs/arm64-v8a/. Binaries are not committed to git.
#
# Every component keeps its own license; see THIRD_PARTY.md.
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
  ' "$TMP/Packages" | tail -n 1)"
  if [ -z "$filename" ]; then
    echo "package not found in index: $pkg" >&2
    return 1
  fi
  echo "==> $pkg -> $filename"
  curl -fsSL "$BASE/$filename" -o "$out"
}

unpack() {
  local deb="$1" name="$2"
  mkdir -p "$TMP/$name/root"
  (cd "$TMP/$name" && ar x "$deb")
  tar -xf "$TMP/$name"/data.tar.* -C "$TMP/$name/root"
}

# proot and everything its DT_NEEDED list references
fetch_deb proot "$TMP/proot.deb"
fetch_deb libtalloc "$TMP/talloc.deb"
fetch_deb libandroid-shmem "$TMP/shmem.deb"
fetch_deb termux-exec "$TMP/termux-exec.deb"

unpack "$TMP/proot.deb" proot
unpack "$TMP/talloc.deb" talloc
unpack "$TMP/shmem.deb" shmem
unpack "$TMP/termux-exec.deb" termux-exec

PROOT_BIN="$(find "$TMP/proot/root" -type f -name proot | head -n 1)"
if [ -z "$PROOT_BIN" ]; then
  echo "proot binary not found in package" >&2
  exit 1
fi
install -m 0755 "$PROOT_BIN" "$TARGET/libproot.so"

# Copy real files (Termux ships version symlinks) under the SONAMEs proot asks for.
copy_lib() {
  local pattern="$1" dest="$2"
  local link src
  link="$(find "$TMP" -path "*/usr/lib/$pattern" | sort | head -n 1)"
  if [ -z "$link" ]; then
    echo "library not found: $pattern" >&2
    return 1
  fi
  src="$(readlink -f "$link")"
  install -m 0755 "$src" "$TARGET/$dest"
}

copy_lib 'libtalloc.so.2*' libtalloc.so
copy_lib 'libandroid-shmem.so' libandroid-shmem.so
copy_lib 'libtermux-exec.so' libtermux-exec.so

# AGP only packages files matching *.so, so the talloc SONAME has to match the
# filename we can ship. Rewrite proot's DT_NEEDED entry in place: same .dynstr
# slot, NUL-padded, no size change. Documented in THIRD_PARTY.md.
python3 - "$TARGET/libproot.so" <<'PATCH'
import sys
path = sys.argv[1]
data = bytearray(open(path, "rb").read())
old, new = b"libtalloc.so.2\x00", b"libtalloc.so" + b"\x00" * 3
idx = data.find(old)
if idx < 0:
    print("DT_NEEDED entry not found, nothing to patch")
else:
    assert len(old) == len(new), "replacement must keep the file size"
    data[idx:idx + len(old)] = new
    open(path, "wb").write(data)
    print("patched DT_NEEDED: libtalloc.so.2 -> libtalloc.so")
PATCH

echo "==> installed:"
ls -l "$TARGET"
