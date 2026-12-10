# linuxbox-android

A rootless Linux sandbox for Android: a self-contained app that boots an Ubuntu 24.04
userspace through a separate `proot` process, ships a current toolchain (Node, npm,
Python, git, compilers), and renders a lightweight graphical desktop.

No root. No Termux dependency. One app.

## Status

| Milestone | Scope | State |
|---|---|---|
| M0 | Image build pipeline on GitHub Actions (arm64 rootfs + signed Release) | done (skeleton) |
| M1 | App: proot exec, image download/verify/extract, terminal | done (skeleton) |
| M2 | Desktop: Xvfb + LXQt + x11vnc + WebView(noVNC), fcitx5, PulseAudio | planned |
| M3 | Updater: dual-slot, rollback, multi-source download, Node/Python hot upgrade | planned |
| M4 | Optional hardware-accelerated display backend (separate APK, GPL-3.0) | planned |

## Architecture

```
App process (MIT)
├─ jniLibs/arm64-v8a/proot        # standalone executable, exec'd as a child process
├─ /data/data/<pkg>/files/
│   ├─ rootfs/versions/<ver>/     # extracted Ubuntu rootfs, `current` symlink
│   ├─ home/                      # bind-mounted to /root in the guest
│   └─ projects/                  # bind-mounted to /workspace in the guest
├─ Foreground service             # keeps proot + guest alive
└─ Display backend (pluggable)    # v1: VNC + WebView, v2: optional GPL plugin APK
```

Design notes:

- `proot` is distributed as a **separate executable** and started with `execve`, never
  `dlopen`/JNI-linked. That keeps the app MIT while satisfying GPL-2.0 for the binary.
- Project files live in the app's private f2fs directory, never on `/sdcard` (FUSE adds
  another metadata penalty on top of proot's).
- The image is a full snapshot. `dsh`, `mcode` and other agent tooling are **not** bundled;
  users install them inside the guest, because they drive toolchain requirements.

## Build

Image (CI, arm64 runner):

```bash
bash image/build.sh          # produces image/out/rootfs-ubuntu2404-arm64-<ver>.tar.zst
```

App:

```bash
./gradlew assembleDebug
```

`app/src/main/jniLibs/arm64-v8a/` binaries are fetched by `scripts/fetch-native.sh`
and are not committed.

## License

App code: MIT (see LICENSE). Third-party binaries run as separate programs and keep
their own licenses (see THIRD_PARTY.md).

## Image verification

Release images are signed with minisign. The public key ships in
`app/src/main/assets/minisign.pub`:

```
RWQ1oRZrAE/TAhUgvAyoJB5b2z10ZDIO1lq1Ve/BvcWZGfRfiHcFrIqq
```

Check a downloaded manifest before trusting an image:

```bash
minisign -Vm manifest.json -P RWQ1oRZrAE/TAhUgvAyoJB5b2z10ZDIO1lq1Ve/BvcWZGfRfiHcFrIqq
```

The signature is published next to the manifest as `manifest.json.minisig`.
