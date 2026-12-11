# RomBridge

**English** · [Português (Brasil)](README.pt-BR.md) | Make a donation: [PayPal](https://www.paypal.com/donate/?business=michaelps100@gmail.com&currency_code=USD) · [Pix (Brazil)](#support-the-project)

Mount SMB network shares (TrueNAS, Samba, Windows) as local folders on the internal storage of
**Retroid** and **AYN** Android handhelds, **no root required**. Emulators, front-ends and
GameHub see the files on your NAS as if they were on the device, with read and write access.

![Home screen](docs/img/01-home.png)

📖 **[Setup guide with screenshots](docs/SETUP.md)**: every screen and option explained.

## Features

- Multiple mount blocks, each linking a server folder to a folder in `/sdcard`
- Network discovery (mDNS `_smb._tcp` + port 445 scan) or manual address
- 4-step wizard: server → credentials → folder → destination
- Saved servers are reused when creating new blocks
- Read/write (local write cache) or read-only
- Optional per-block local cache (reads chunks into the device storage), with adjustable max size
- Optional per-block limit of simultaneous connections (useful with Windows servers)
- Per-block auto-mount on boot
- rclone log on the block screen, to diagnose stalls
- Portuguese (default) and English interface, switchable in the app
- Full-screen, controller-friendly UI: carousel, D-pad focus and shortcuts
  - **A** open · **Y** mount/unmount · **X** edit · **Start** mount all · **Select** unmount all

> The app is available in **Portuguese** (default) and **English**: switch with the 🌐 button at the top right of the home screen.

## How it works

The Android 15 kernel (GKI) **has no SMB/CIFS support**, but it does have **FUSE**. The app bundles
[rclone](https://rclone.org), which speaks SMB in user space and mounts through FUSE.

Mounting requires root. Retroid and AYN firmwares ship a system service, `PServerBinder`
(the `pservice` daemon), that runs commands as root in the global mount namespace. The app uses that
service to run a script it generates. The script:

1. starts `rclone mount` of the remote `m_<id>` at `/mnt/nasmount/<id>`
2. bind-mounts that point at `/data/media/0/<destination>`, which every app sees as `/sdcard/<destination>`

The password is never stored in plain text. It is only kept *obscured* (rclone format) in the
app's private storage.

> ⚠️ `PServerBinder` runs any command as root and is reachable by any app on the device.
> That is a property of the firmware, not of this app. Use at your own risk.

## PC games and Windows servers

File sharing on client editions of Windows (Home, Pro) accepts at most
**20 simultaneous connections**, and the share's "Maximum users" setting does not change that.
rclone opens one SMB connection per open file. PC games running in Wine/GameHub often keep dozens of
files open (`.pak`, `.dll`), go over the limit and stall. The rclone log shows
*"No more connections can be made to this remote computer"*.

For those cases, enable on the block:

- **Local cache** (`--vfs-cache-mode full`): a connection is only busy while a chunk is downloaded,
  and later reads come from the device storage
- **Simultaneous connections** (`--max-connections`), for example 8: rclone waits instead of opening new connections endlessly

Samba servers (TrueNAS, Linux) have no such limit, but the same two options also help on Wi-Fi mesh
networks, where switching nodes briefly stalls every open connection.

## Requirements

- Retroid or AYN device with `PServerBinder` (tested on the **Retroid Pocket G2**, Android 15). It does not work on devices without that service.
- Android 12+ (minSdk 31), arm64
- An SMB2/3 share reachable on the local network

## Building

Requirements: JDK 17 and the Android SDK (platform 34, build-tools 34).

```powershell
# 1. download rclone and fusermount3 (arm64) and verify their SHA-256
scripts\fetch-binaries.ps1      # Windows
# ./scripts/fetch-binaries.sh   # Linux/macOS

# 2. point to the SDK (or set ANDROID_HOME)
echo sdk.dir=C:/path/to/android-sdk > local.properties

# 3. build
.\gradlew assembleRelease
```

The APK is written to `app/build/outputs/apk/release/app-release.apk`.

> The `release` build is signed with the debug key so it installs directly. To distribute it,
> configure your own signing key in `app/build.gradle.kts`.

## Project layout

| File | Purpose |
|---|---|
| `PServer.kt` | call to `PServerBinder` (transaction 0, `int 2`, command, `"0"`) |
| `MountManager.kt` | generates the per-block root mount/unmount scripts, reads status from `/proc/self/mounts` and fetches the rclone log |
| `FullscreenActivity.kt` | base class for the full-screen activities |
| `Ui.kt` | colors, cards, pills, badges and controller hints |
| `Rclone.kt` | runs the bundled rclone without root: obscure password, list shares and folders |
| `Discovery.kt` | server discovery (mDNS + port 445) |
| `Prefs.kt` | `MountCfg` model and block storage |
| `MainActivity` / `MountActivity` / `WizardActivity` | carousel, block screen and wizard |
| `BootReceiver.kt` | auto-mount after boot |

## Support the project

If RomBridge is useful to you, consider making a donation. It helps keep the project going.

<table>
  <tr>
    <th>Worldwide (PayPal)</th>
    <th>Brasil (PIX)</th>
  </tr>
  <tr>
    <td align="center"><a href="https://www.paypal.com/donate/?business=michaelps100@gmail.com&currency_code=USD"><img src="docs/img/donate-paypal.png" alt="PayPal QR code" width="260"></a></td>
    <td align="center"><img src="docs/img/donate-pix.png" alt="Pix QR code" width="260"></td>
  </tr>
  <tr>
    <td align="center"><a href="https://www.paypal.com/donate/?business=michaelps100@gmail.com&currency_code=USD">Donate with PayPal</a></td>
    <td align="center">Pix key: <code>f5d5757c-16d9-4204-b270-88655e006deb</code></td>
  </tr>
</table>

Pix "copia e cola" (for paying from the same phone):

```
00020126580014br.gov.bcb.pix0136f5d5757c-16d9-4204-b270-88655e006deb5204000053039865802BR5921MICHAEL PEREIRA SILVA6009SAO PAULO62070503***630474F8
```

## Credits and licenses

- **RomBridge**: MIT (see [LICENSE](LICENSE))
- **PServerBinder protocol**: documented from [ClusterTune](https://github.com/AurelioB/ClusterTune) by Aurelio Bernal (MIT)
- **rclone**: [rclone/rclone](https://github.com/rclone/rclone), MIT
- **fusermount3**: part of [libfuse](https://github.com/libfuse/libfuse), GPL-2.0
- The arm64 rclone and fusermount3 binaries come from Termux packages, as distributed in the
  [karilaa-dev/rclone-mount-magisk](https://github.com/karilaa-dev/rclone-mount-magisk) v1.15 module.
  They are not stored in this repository: `scripts/fetch-binaries.*` downloads them.
- Details, license texts and the GPL corresponding source for fusermount3:
  [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)
