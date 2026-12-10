# RomBridge setup guide

**English** · [Português (Brasil)](SETUP.pt-BR.md) · [Back to README](../README.md)

This guide walks through every screen and option of RomBridge, using screenshots taken on a
Retroid Pocket G2.

The app is available in **Portuguese** (default) and **English**. Use the **🌐 PT / 🌐 EN** button
at the top right of the home screen to switch. The screenshots below show the Portuguese interface,
so each label is written as **Portuguese label** (*English label*).

- [1. Before you start](#1-before-you-start)
- [2. Home screen](#2-home-screen)
- [3. Creating a mount](#3-creating-a-mount)
  - [Step 1: Server](#step-1-servidor-server)
  - [Step 2: Credentials](#step-2-acesso-credentials)
  - [Step 3: Folder](#step-3-pasta-folder)
  - [Step 4: Destination and options](#step-4-destino-destination-and-options)
- [4. Block screen](#4-block-screen)
- [5. Recommended settings](#5-recommended-settings)
- [6. Using the mounted folder](#6-using-the-mounted-folder)
- [7. Troubleshooting](#7-troubleshooting)

---

## 1. Before you start

You need:

- A **Retroid** or **AYN** handheld whose firmware provides the `PServerBinder` service
  (tested on the Retroid Pocket G2 with Android 15). No root or Magisk needed.
- An **SMB share** reachable on your local network: TrueNAS, any Samba/Linux server, or a
  shared folder on a Windows PC.
- The **user name and password** that can access that share. Guest access may not work on
  every server.

Install the APK (copy it to the device and open it with a file manager, or use
`adb install RomBridge.apk`). The first time you open it, the home screen is empty except for
the **+** block.

---

## 2. Home screen

![Home screen](img/01-home.png)

| Element | What it is |
|---|---|
| Server pills at the top (`● 192.168.50.100 online`) | Every server used by your blocks, checked every 10 s. Green means the SMB port (445) answers; red means it does not. |
| Counter (`2 de 2 montado(s)`) | *2 of 2 mounted*. |
| Blocks (cards) | One per mount. The block name is the folder that appears in the device storage. |
| Badge (`NAS`, `PC`) | Initials generated from the block name, with a fixed color per name. |
| Second line | The folder on the server (`share/Games/roms`). |
| **Montado** / **Desmontado** | *Mounted* / *Unmounted*. Other states: **Montando…** (*mounting*), **Desmontando…** (*unmounting*), **Falhou** (*failed*, open the block to see the log), **Incompleto** (*incomplete configuration*). |
| **R/W** / **Só leitura** | Read/write or read-only. |
| **Cache** | The block uses the local cache. |
| **+ Nova montagem** | *New mount*: opens the wizard. |
| **🌐 PT** / **🌐 EN** | Switches the app language between Portuguese (default) and English. |

The bottom bar mirrors the controller buttons. You can press the physical button or tap the hint:

| Button | Action |
|---|---|
| **A** – Abrir | Open the selected block (or the **+** block) |
| **Y** – Montar / desmontar | Mount or unmount the selected block without opening it |
| **X** – Editar | Edit the selected block |
| **☰** (Start) – Montar todos | Mount every complete block |
| **⧉** (Select) – Desmontar todos | Unmount every mounted block |

Use the D-pad (or touch) to move between blocks; the focused block grows and gets a blue border.

---

## 3. Creating a mount

Select the **+ Nova montagem** block. A 4-step wizard opens. The step pills at the top show where
you are: green steps are done and can be tapped to go back to them.

### Step 1: Servidor (*Server*)

![Step 1, saved servers](img/04-wizard-server.png)

You can pick the server in three ways:

1. **Servidores salvos** (*saved servers*): servers already used by other blocks. Selecting one
   fills in the address, user and password **and connects right away**, jumping to step 3.
2. **Procurar servidores na rede** (*search the network*): finds SMB servers announced with mDNS
   and scans port 445 on your local /24 network. It takes up to 15 seconds.
3. **Ou digite o endereço** (*or type the address*): an IP address (`192.168.1.10`) or host name.

![Step 1, network search results](img/05-wizard-scan.png)

Found servers show up with their name when the server announces one (`truenas (192.168.50.100)`)
or just the IP address. Select one, then **Próximo** (*next*).

### Step 2: Acesso (*Credentials*)

![Step 2, credentials](img/06-wizard-access.png)

- **Usuário** (*user*) and **Senha** (*password*) of the share.
- **Conectar** (*connect*) tests the login and lists the shares. Errors are shown in plain words:
  *invalid user or password*, *server does not answer on port 445*, and so on.
- When editing a block or using a saved server, the password field says
  *"Senha salva — deixe vazio para manter"* (*saved password, leave empty to keep it*).

The password is stored only in rclone's obscured format, in the app's private storage.

### Step 3: Pasta (*Folder*)

![Step 3, share list](img/07-wizard-shares.png)

The first level lists the **shares** of the server. Select one to enter it, then keep going into
subfolders:

![Step 3, browsing folders](img/08-wizard-folders.png)

- The path at the top shows where you are (`//192.168.50.100 › share › Games`).
- **‹ Subir** (*up*) goes back one level.
- **Usar esta pasta** (*use this folder*) picks the folder you are in. You must be at least inside
  a share.

### Step 4: Destino (*Destination*) and options

![Step 4, destination](img/09-wizard-destination.png)

**Nome do bloco** (*block name*) is also the name of the folder created in the internal storage.
It is filled with the name of the folder you picked, and you can change it. The line below shows
the result, for example *"Vai aparecer em /sdcard/roms ← //192.168.50.100/share/Games/roms"*
(*will appear at /sdcard/roms*). Allowed characters: letters, numbers, space, `_`, `.` and `-`.
Two blocks cannot use the same folder, and one block cannot be inside another.

![Step 4, options](img/10-wizard-options.png)

| Option | What it does | When to use |
|---|---|---|
| **Permitir gravação** (*allow writing*) | Read/write mount. Writes go to a local cache first and are uploaded a few seconds later. Unchecked = read-only. | Keep it on if emulators save states or games next to the ROMs, or if you install games into the folder. |
| **Montar automaticamente ao ligar** (*mount automatically on boot*) | Mounts the block after the device boots, waiting up to 2 minutes for the network. | For folders you always use. |
| **Cache local** (*local cache*) | rclone reads the files in chunks and keeps them in the device storage. A connection to the server is only busy while a chunk downloads, and anything already read loads from local storage afterwards. | Strongly recommended for **PC games** (Wine/GameHub), for **Windows servers** and for **Wi-Fi mesh** networks. |
| **Tamanho máximo** (*maximum size*) | Cache size limit, 5 to 100 GB in steps of 5. The oldest data is evicted first, and the cache always leaves at least 2 GB free on the device. | 5 to 10 GB is enough for most cases. Mind the free space when several blocks have a cache. |
| **Conexões simultâneas com o servidor** (*simultaneous connections*) | **Sem limite** (*no limit*), or 4 to 16. Over the limit rclone waits in a queue instead of opening new connections. | **8** for Windows servers (which accept at most 20 connections) and for games that open many files. |

Finish with:

- **Salvar e montar** (*save and mount*): saves and opens the block screen already mounting.
- **Só salvar** (*save only*): saves without mounting.
- **‹ Voltar** (*back*) / **Cancelar** (*cancel*): goes back a step or leaves without saving.

---

## 4. Block screen

![Block screen](img/02-block.png)

On the left:

- Badge, name and status (**Montado desde 19:20** = *mounted since 19:20*) plus **R/W** or read-only.
- **▶ Montar** / **⏏ Desmontar** (*mount* / *unmount*).
- **✎ Editar** (*edit*): opens the wizard with the block's settings. The completed steps can be
  tapped, so you can jump straight to **Destino** to change only the options. Saving a mounted
  block remounts it with the new settings.
- **☰ Log do rclone** (*rclone log*): shows what rclone recorded (see below).
- **🗑 Excluir** (*delete*): asks for confirmation, unmounts and removes the block and its cache.
  Files on the server are never touched.

On the right, **Detalhes** (*details*): server, folder, user, path on the device, mode, boot
behavior, cache and connection limit. Below it, **Log** shows the result of the last mount or
unmount.

![rclone log](img/03-rclone-log.png)

**Log do rclone** shows the current mount's log and the previous mount's log (kept when the
block is remounted). It is the first thing to check when a game freezes; see
[Troubleshooting](#7-troubleshooting).

Controller shortcuts on this screen: **A** select, **B** back, **Y** mount/unmount, **X** edit.

---

## 5. Recommended settings

| Scenario | Write | Local cache | Connections |
|---|---|---|---|
| ROMs for emulators (cartridge, ISO, CHD) on a NAS | as needed | off | no limit |
| PC games in Wine/GameHub on a NAS (TrueNAS/Samba) | on | on, 5 to 10 GB | 8 |
| Anything on a **Windows** shared folder | as needed | on | **8** |
| Device moving around a **Wi-Fi mesh** network | as needed | on | 8 |
| Read-only library you never modify | off | optional | no limit |

---

## 6. Using the mounted folder

Each block appears as a normal folder in the internal storage:

- `/sdcard/<block name>`, which is the same as `/storage/emulated/0/<block name>`

Point your emulators, front-end (ES-DE, Daijishō, Beacon…) or GameHub at that path. Because it is
a regular folder for every app, no extra permission or plugin is needed.

---

## 7. Troubleshooting

Open the block and tap **Log do rclone**. The most common messages:

| Message in the log | Meaning | What to do |
|---|---|---|
| `No more connections can be made to this remote computer` | The **Windows** server reached its limit of 20 simultaneous connections. | Turn on **Cache local** and set **Conexões simultâneas** to 8. |
| `i/o timeout` | The server stopped answering for more than 20 s on a connection. Common on Wi-Fi mesh networks while switching nodes, or when too many files are read at once. | Turn on **Cache local** and limit connections to 8. On the mesh router, enable fast roaming (802.11r / Fast Transition) if available. |
| `The attempted logon is invalid` | Wrong user or password. | Edit the block, go to **Acesso** and type the password again. |
| `connection refused` / server pill red | Nothing answers on port 445. | Check the server address and that SMB is enabled. |
| Block shows **Falhou** right after mounting | The script stopped before mounting. | Read the block's **Log**; it says which step failed. |

Other tips:

- **The block stays mounted after you close the app.** The mount lives outside the app; closing or
  force-stopping RomBridge does not unmount anything.
- **After a reboot**, only blocks with *Montar automaticamente ao ligar* are mounted again.
- **Low storage**: the local cache never leaves less than 2 GB free, but several large caches add
  up. Lower **Tamanho máximo** if space is tight.
