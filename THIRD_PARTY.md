# Third-party components

This repository is MIT licensed. The components below are distributed **as separate
programs or assets** and keep their own licenses. None of them is linked into the app
binary; `proot` in particular is started with `execve` from `jniLibs/`, never `dlopen`ed.

| Component | Version | License | Source | How it is used |
|---|---|---|---|---|
| proot (Termux build) | 5.1.x | GPL-2.0 | https://github.com/termux/proot | standalone executable in `jniLibs/arm64-v8a/` |
| talloc | 2.4.x | LGPL-3.0 | https://github.com/samba-team/samba | shared library required by proot |
| noVNC | 1.5.x | MPL-2.0 | https://github.com/novnc/noVNC | WebView client for the VNC display backend |
| x11vnc | 0.9.x | GPL-2.0 | https://github.com/LibVNC/x11vnc | VNC server running in the guest image |
| LXQt | 1.x | LGPL-2.1+ | https://github.com/lxqt/lxqt | desktop environment in the image |
| fcitx5 | 5.x | LGPL-2.1+ | https://github.com/fcitx/fcitx5 | Chinese input method in the image |
| PulseAudio | 16/17 | LGPL-2.1 | https://gitlab.freedesktop.org/pulseaudio/pulseaudio | audio in the image |
| Node.js | pinned in `image/versions.env` | MIT | https://nodejs.org | runtime in the image |
| Ubuntu base | 24.04 | mixed free licenses | https://ubuntu.com | guest rootfs |

## GPL obligations

For every GPL-licensed binary shipped in a release (`proot`, `talloc`, `x11vnc`):

- the corresponding source is available at the URL above;
- the build scripts used to produce the Android ARM64 binaries are reproducible and
  documented in `scripts/fetch-native.sh` and `image/build.sh`;
- any patch applied by this project is published in this repository under the same
  GPL version as the component.

No GPL code is compiled into the app's own dex or native libraries.

## Trademarks

"Ubuntu" is a trademark of Canonical Ltd. This project redistributes an unmodified
Ubuntu base userspace and is not affiliated with or endorsed by Canonical.
