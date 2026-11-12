# Build scripts

> **TL;DR:**
> - `build/sama-build start all` downloads LineageOS, builds the emulator image, and boot-tests it. It runs in the background.
> - `build/sama-build status` shows how it's going.
> - Everything runs inside an Ubuntu container, so the Fedora build VM needs only `podman`.

## Why a container

LineageOS only tests its build on Ubuntu. Building inside an Ubuntu 24.04 container (rootless podman) means:
- the build VM can stay on Fedora (D27) with no package translation,
- no `sudo` is needed for build tools,
- every build machine gets the same tools.

Decision: D29 in [`docs/DECISIONS.md`](../docs/DECISIONS.md).

## One-time setup (on the build VM)

These need `sudo`. Fedora Server's installer gives root only 15 GB, so most of the disk sits unused at first.

1. Let jobs keep running after you log out:
   ```bash
   sudo loginctl enable-linger $USER
   ```
2. Add 32 GB of swap as its own LVM volume (avoids SELinux label problems with a swapfile):
   ```bash
   sudo lvcreate -y -L 32G -n swap fedora && sudo mkswap /dev/fedora/swap && sudo swapon /dev/fedora/swap && echo '/dev/fedora/swap none swap defaults 0 0' | sudo tee -a /etc/fstab
   ```
3. Give root the rest of the disk (safe while running):
   ```bash
   sudo lvextend -r -l +100%FREE /dev/fedora/root
   ```
4. Build the container image (no `sudo`):
   ```bash
   build/sama-build image
   ```

## Commands

| Command | What it does |
|---|---|
| `sama-build start <job>` | Runs a job in the background. Its log goes to `~/android/logs/<job>-latest.log`. |
| `sama-build <job>` | Runs a job in the foreground. |
| `sama-build status` | Shows running jobs, the end of the newest log, and free disk. |
| `sama-build shell` | Opens a shell inside the build container. |
| `sama-build image` | Rebuilds the container image. Run it after editing `Containerfile`. |

| Job | What it does |
|---|---|
| `sync` | Downloads the LineageOS source (shallow, `lineage-24.0`). Retries up to 3 times. |
| `emu` | Builds the emulator image: `breakfast sdk_phone_x86_64 eng`, then `mka`. |
| `boot` | Boot test: starts the emulator with no window, waits for boot, saves a screenshot, version info and logcat to `~/android/logs/boot-<time>/`. |
| `all` | `sync`, then `emu`, then `boot`. |

**Settings** (environment variables): `SAMA_ROOT` (default `~/android`), `LINEAGE_BRANCH` (default `lineage-24.0`), `JOBS` (default: all CPUs), `SYNC_JOBS` (default 8), `CCACHE_SIZE` (default 30G).

**Done means:** the log ends with `job '<name>' finished OK`. Any failure prints a line with `ERROR`.

## What the first run looked like (2026-11-12)

Build VM: 24 vCPUs, 48 GiB RAM + 32 GB swap, 500 GB disk.

| Step | Time | Notes |
|---|---|---|
| Download source | 1 h 50 m | Source tree: 133 GB |
| Build emulator image | 4 h 9 m | Output: 114 GB. RAM peaked around 25 GB; swap was never used. |
| Boot test | about 1 m | Boots to the LineageOS setup wizard |

Rebuilds after small changes are much faster.

## Known quirks

- **"Build sandboxing disabled due to nsjail error"** is expected. The build's own sandbox can't nest inside a rootless container. The build still works.
- **The emulator crashes with most GPU modes.** The emulator bundled with `lineage-24.0` (36.3.10) segfaults when run without a window using `-gpu swiftshader_indirect` or `-gpu guest`. The boot test uses `-gpu swangle_indirect`, which works.
- **A crashed emulator leaves a lock file** (`out/target/product/emu64x/multiinstance.lock`) that stops the next start. The boot test deletes it first.
- **The emulator's usage reporting is off** (`-no-metrics`), so the boot test sends nothing to Google.
