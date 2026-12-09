# server-mirror: what goes onto the server, and where

This folder holds a 1:1 copy of the download mirror on the server (the folder `server.http.mirrorPath` points to, e.g. `/opt/gc-mirror`). Only this README is in the repository; the files themselves stay local.

- It holds everything Android clients download from the server: about 78 GB, with all four voice languages.
- To set up a new server, copy this folder's content into its mirror folder.
- The README itself is not uploaded.

## Contents

| Folder | Size | What it is | Can it be downloaded again? |
| --- | --- | --- | --- |
| `client_game_res/7.2_live/output_49008628_644b3d946e/client/Android/` | 76.3 GB, 1742 files + lists | Graphics, models, videos, music, all four voice languages | Yes, with `mirror_res.py`, as long as the official server still offers 7.2 |
| `client_design_data/7.2_live/output_49008628_0000000000/client/General/AssetBundles/` and `.../output_48722240_0000000000/client_silence/General/AssetBundles/` | 1.26 GB, 537 files + 2 lists | Game data (533 files) and silence data (4 files) | **No.** This copy is the only one, so keep it. |

The resource folder in detail:

```text
client_game_res/7.2_live/output_49008628_644b3d946e/client/Android/
├── res_versions_external, res_versions_medium, res_versions_streaming   lists
├── patch_node_versions, base_revision                                    lists
├── ctable.dat, hardware_model_config.json, vulkan_gpu_list_config.txt, svc_catalog
├── AssetBundles/blocks/NN/*.blk             graphics and models (617 files, 20.1 GB)
├── AudioAssets/*.pck, AudioAssets/*/        music and effects (7.5 GB)
├── AudioAssets/English(US)/  Japanese/  Korean/  Chinese/    voices (≈ 8–9.5 GB each)
└── VideoAssets/Android/*.usm                cutscenes (279 files, 14.1 GB)
```

**One silence file is older.** `blocks/00/29342328.blk` of the silence data exists only in the
version that comes with the APK (752 bytes); the newer one (15 784 bytes) was never downloaded
by the Waydroid client. The mirror's silence `data_versions` therefore lists the APK version
(md5 `46a28b059aa8017751409eda49ebb32d`, hash `bf9ec4f324e5c0b6`, 752 bytes), and the region file
names that list (md5 `9919a2ed2aa58aaeaa2b1e1671b0e26a`, hash `56c0b4d5cd98a2e0`, 521 bytes).
The unchanged list is kept next to it as `data_versions.official-15784`. With the official list
the client stops with error -9011, because the file size never matches. The `hash` field is
xxHash64 of the file.

The game data folders are the paths the 7.2 client asked for on the first phone test (2026-12-08). `0000000000` is our own suffix from the region file.

## Copying it to a new server

Any server that runs Grasscutter works: Linux or Windows, a normal PC, a VM or a container.

1. **Make the mirror folder** with at least 100 GB free, e.g. `/opt/gc-mirror` (Linux) or
   `D:\gc-mirror` (Windows).
   - On Proxmox, a volume for a container is mounted right away and left out of backups:
     `pct set <ct> -mp0 local-lvm:100,mp=/opt/gc-mirror,backup=0`

2. **Copy this folder's content** (about 78 GB, roughly 15–30 minutes on a home network)
   into the mirror folder. The `README.md` is not needed there.
   - Linux server, from this PC over SSH:

     ```sh
     tar -C server-mirror --exclude=README.md -cf - . |
         ssh <user>@<server> "tar -C /opt/gc-mirror -xf -"
     ```

   - Proxmox container: the same, with `ssh root@<proxmox-host> "pct exec <ct> -- tar -C /opt/gc-mirror -xf -"`
     on the right side.
   - Windows server: copy the folders `client_game_res` and `client_design_data` with the
     Explorer, a network share or a USB disk.

3. **Point Grasscutter at the mirror.** In `config.json`, set this under `server.http`, then
   restart Grasscutter:

   ```json
   "mirrorPath": "/opt/gc-mirror"
   ```

   On Windows, e.g. `"D:/gc-mirror"`.

4. **Check it.** Open this address in a browser. It must show a short JSON text
   (2624 bytes), not an empty page:

   ```text
   http://<server>:8088/mirror/client_game_res/7.2_live/output_49008628_644b3d946e/client/Android/hardware_model_config.json
   ```

## Filling this folder again from the server

Copy the mirror back, e.g. from a Linux server:

```sh
ssh <user>@<server> "tar -C /opt/gc-mirror -cf - client_game_res client_design_data" |
    tar -C server-mirror -xf -
```

Tested so far only with a Linux server (a Debian container on Proxmox).
