#!/usr/bin/env bash
# Builds the full rootfs image published as a GitHub Release asset.
# Runs on an arm64 runner (ubuntu-24.04-arm) as root-capable user (sudo).
set -euo pipefail

HERE="$(cd "$(dirname "$0")" && pwd)"
ROOT="$(cd "$HERE/.." && pwd)"
# shellcheck source=versions.env
source "$HERE/versions.env"
OUT="$ROOT/image/out"
ROOTFS="$OUT/rootfs"
STAGE="$OUT/stage"
ARCH=arm64

rm -rf "$ROOTFS" "$STAGE"
mkdir -p "$OUT" "$STAGE"

echo "==> packages"
sudo apt-get update -qq
sudo apt-get install -y -qq mmdebstrap zstd curl ca-certificates xz-utils

echo "==> debootstrap $UBUNTU_SUITE ($ARCH)"
INCLUDE="$(grep -v '^#' "$HERE/packages.txt" | grep -v '^$' | paste -sd, -)"
sudo mmdebstrap \
  --variant=apt \
  --components=main,universe \
  --arch="$ARCH" \
  --include="$INCLUDE" \
  "$UBUNTU_SUITE" "$ROOTFS" "$UBUNTU_MIRROR"

echo "==> mounting pseudo filesystems for chroot steps"
sudo mount -t proc proc "$ROOTFS/proc"
sudo mount --bind /dev "$ROOTFS/dev"
sudo mount --bind /sys "$ROOTFS/sys"
cleanup() {
  sudo umount "$ROOTFS/sys" 2>/dev/null || true
  sudo umount "$ROOTFS/dev" 2>/dev/null || true
  sudo umount "$ROOTFS/proc" 2>/dev/null || true
}
trap cleanup EXIT

echo "==> base configuration"
sudo tee "$ROOTFS/etc/hostname" >/dev/null <<<'linuxbox'
sudo tee "$ROOTFS/etc/hosts" >/dev/null <<'EOF'
127.0.0.1 localhost linuxbox
::1 localhost
EOF
sudo tee "$ROOTFS/etc/resolv.conf" >/dev/null <<'EOF'
nameserver 1.1.1.1
nameserver 8.8.8.8
EOF
sudo ln -sf /usr/share/zoneinfo/Asia/Shanghai "$ROOTFS/etc/localtime"

echo "==> locales"
sudo tee "$ROOTFS/etc/locale.gen" >/dev/null <<'EOF'
en_US.UTF-8 UTF-8
zh_CN.UTF-8 UTF-8
EOF
sudo chroot "$ROOTFS" locale-gen

echo "==> Node $NODE_VERSION"
NODE_TARBALL="node-v${NODE_VERSION}-linux-arm64.tar.xz"
curl -fsSL -o "$STAGE/$NODE_TARBALL" \
  "https://nodejs.org/dist/v${NODE_VERSION}/${NODE_TARBALL}"
sudo tar -xJf "$STAGE/$NODE_TARBALL" -C "$ROOTFS/opt"
sudo mv "$ROOTFS/opt/node-v${NODE_VERSION}-linux-arm64" "$ROOTFS/opt/node"
sudo mkdir -p "$ROOTFS/usr/local/bin"
for bin in node npm npx; do
  sudo ln -sf "/opt/node/bin/$bin" "$ROOTFS/usr/local/bin/$bin"
done
# npm is a `#!/usr/bin/env node` script: the chroot needs node on PATH.
sudo chroot "$ROOTFS" env \
  PATH=/opt/node/bin:/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin \
  /opt/node/bin/npm install -g "npm@${NPM_VERSION}"

echo "==> Python $PYTHON_VERSION via uv"
sudo chroot "$ROOTFS" /bin/bash -lc "
  curl -LsSf https://astral.sh/uv/install.sh | env UV_INSTALL_DIR=/usr/local/bin sh &&
  uv python install ${PYTHON_VERSION} &&
  uv python install --default ${PYTHON_VERSION}
"

echo "==> guest defaults"
sudo chroot "$ROOTFS" /bin/bash -lc '
  mkdir -p /root/.config /etc/profile.d
  printf "export LANG=C.UTF-8\nexport XDG_RUNTIME_DIR=/tmp/runtime-root\nexport PATH=/root/.local/bin:\$PATH\n" > /root/.bashrc
  printf "export PATH=/root/.local/bin:\$PATH\n" > /etc/profile.d/linuxbox.sh
  chmod 644 /etc/profile.d/linuxbox.sh
  chmod 700 /root
'

echo "==> unmounting pseudo filesystems before packing"
cleanup
trap - EXIT

echo "==> cleanup"
sudo chroot "$ROOTFS" /bin/bash -lc 'apt-get clean; rm -rf /var/lib/apt/lists/* /tmp/* /var/tmp/* /root/.npm/_cacache /root/.cache'
sudo rm -rf "$ROOTFS/run/*" "$ROOTFS/tmp/*" 2>/dev/null || true

# The release tag is the identity of an image build: it must be unique per build,
# otherwise two images share a version and the app cannot tell them apart.
TAG="${IMAGE_TAG:-image-$(date -u +%Y.%m.%d)-r${IMAGE_REVISION}}"
VERSION="${TAG#image-}"
NAME="${IMAGE_NAME}-${VERSION}.tar.zst"
echo "==> packing $NAME"
sudo tar -C "$ROOTFS" -cf - . | zstd -19 -T0 -o "$OUT/$NAME"
SHA="$(sha256sum "$OUT/$NAME" | cut -d' ' -f1)"
SIZE="$(stat -c%s "$OUT/$NAME")"

cat > "$OUT/manifest.json" <<EOF
{
  "version": "${VERSION}",
  "url": "https://github.com/SunsetRNE/linuxbox-android/releases/download/${TAG}/${NAME}",
  "sha256": "${SHA}",
  "size": ${SIZE},
  "mirrors": []
}
EOF

# build.sh runs under sudo; hand the artifacts back so later CI steps (signing,
# uploading) can read and write them as the runner user.
if [ -n "${SUDO_UID:-}" ]; then
  sudo chown -R "${SUDO_UID}:${SUDO_GID}" "$OUT"
fi

echo "$SHA  $NAME"
echo "image built: $OUT/$NAME (tag: $TAG)"
