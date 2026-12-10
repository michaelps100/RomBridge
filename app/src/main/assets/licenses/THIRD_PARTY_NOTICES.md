# Third-party notices

RomBridge is licensed under the MIT License (see [LICENSE](LICENSE)).

The RomBridge APK also bundles the following third-party programs. They are not stored in this
repository; `scripts/fetch-binaries.*` downloads them (SHA-256 verified). Their license texts are
included inside the APK under `assets/licenses/`.

## rclone

- File in the APK: `lib/arm64-v8a/librclone.so`
- Version: v1.72.1 (Termux build for Android aarch64)
- Project: https://github.com/rclone/rclone
- License: MIT. Copyright (C) 2012 by Nick Craig-Wood.
  Full text: [`app/src/main/assets/licenses/rclone-LICENSE.txt`](app/src/main/assets/licenses/rclone-LICENSE.txt)

## fusermount3 (libfuse)

- File in the APK: `lib/arm64-v8a/libfusermount3.so`
- Version: libfuse 3.16.2 (Termux package 3.16.2-1, Android aarch64)
- Project: https://github.com/libfuse/libfuse
- License: GNU General Public License v2.0.
  Full text: [`app/src/main/assets/licenses/libfuse-GPL-2.0.txt`](app/src/main/assets/licenses/libfuse-GPL-2.0.txt)
- **Corresponding source:** each RomBridge release on GitHub includes
  `libfuse-3.16.2-source.tar.gz`, with the upstream source
  ([fuse-3.16.2.tar.gz](https://github.com/libfuse/libfuse/archive/refs/tags/fuse-3.16.2.tar.gz),
  SHA-256 `1bc306be1a1f4f6c8965fbdd79c9ccca021fdc4b277d501483a711cbd7dbcd6c`) and the Termux build
  recipe and patches
  ([termux-packages@91fad586, root-packages/libfuse3](https://github.com/termux/termux-packages/tree/91fad586ce5408b89711f478cc5e16598403e653/root-packages/libfuse3)).

fusermount3 runs as a separate program; RomBridge does not link against it.

## Binary source

Both binaries are the Termux builds as distributed in the
[karilaa-dev/rclone-mount-magisk](https://github.com/karilaa-dev/rclone-mount-magisk) v1.15 module
(MIT).

## PServerBinder protocol

The way RomBridge talks to the firmware's `PServerBinder` service was documented from
[ClusterTune](https://github.com/AurelioB/ClusterTune) by Aurelio Bernal (MIT). No ClusterTune code
is included.
