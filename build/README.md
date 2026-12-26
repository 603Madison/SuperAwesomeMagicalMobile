# Build scripts

> **TL;DR:**
> - `build/sama-build start all` downloads LineageOS, builds the emulator image, and boot-tests it. It runs in the background.
> - `build/sama-build status` shows how it's going.
> - `build/sama-build start view` lets you use the emulator from a web browser on your home network. See [Viewing the emulator in your browser](#viewing-the-emulator-in-your-browser).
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
| `sama-build start <job>` | Runs a job in the background. Its log goes to `~/projects/android/logs/<job>-latest.log`. |
| `sama-build <job>` | Runs a job in the foreground (not `view`). |
| `sama-build stop <job>` | Stops a background job. If it's running the emulator, the emulator is shut down properly first. |
| `sama-build status` | Shows running jobs, the viewer's address if it's on, the end of the newest log, and free disk. |
| `sama-build password` | Shows the browser viewer's password. |
| `sama-build shell` | Opens a shell inside the build container. |
| `sama-build image` | Rebuilds the container image. Run it after editing `Containerfile`. |
| `sama-build apps` | Downloads our apps' newest APKs (`fetch-apps`). The next `apply`/`emu` puts them in the ROM. |
| `build/auto-update` | The monthly security update, unattended (D60): sync, and if there's a new security patch or Pixel firmware, fetch the factory image, build, run the boot test and privacy check, build and sign the Pixel release, and publish it. `--force` builds even if nothing is new; `--install` sets up the weekly timer. Log: `logs/auto-update-latest.log`. |
| `SAMA_DEVICE=<codename> sama-build start pixel` | Builds and signs a release for another Pixel (list: `build/devices`). It fetches the phone's LineageOS trees and Google's factory image itself. Only the files you install are kept; `SAMA_KEEP_BUILD=1` keeps everything. |
| `build/build-devices [codename ...]` | Builds several Pixels one after another (no names: every one marked `builds`). It publishes nothing. Results: `logs/build-devices-latest.txt`. |
| `SAMA_DEVICE=communicator sama-build start gsi` | The generic image for the Clicks Communicator (`docs/clicks-communicator.md`). Untested. |
| `build/fetch-factory <codename> <firmware>` | Downloads a Pixel factory image from Google and checks its SHA-256. The builds call it themselves. |
| `build/publish-ota <release folder>` | Publishes a signed Pixel release: a GitHub release with the OTA zip, and the update list on the repo's `ota` branch that phones' Updater reads. Only for phones in its `TESTED_DEVICES` list. |
| `build/publish-ota --test <release folder>` | For phones nobody has tried our build on (D100): a GitHub pre-release marked UNTESTED, with the files for a first install. No phone is offered it as an update. |
| `sama-build aare` | Builds our AARE (the car system) from upstream plus `apps/AARE/patches`, in a Gradle container (`aare/Containerfile`). The next `apply`/`emu` puts it in the ROM. |

| Job | What it does |
|---|---|
| `sync` | Downloads the LineageOS source (shallow, `lineage-24.0`). Retries up to 3 times. |
| `emu` | Builds the emulator image: `breakfast sdk_phone_x86_64 eng`, then `mka`. |
| `boot` | Boot test: starts the emulator with no window, waits for boot, saves a screenshot, version info and logcat to `~/projects/android/logs/boot-<time>/`. |
| `all` | `sync`, then `emu`, then `boot`. |
| `view` | Runs the emulator so you can use it from a web browser. Background only. The phone keeps its data between runs. |

Only one job can use the emulator at a time (`boot`, `all` or `view`), and `emu` won't rebuild while the emulator runs. The script tells you which job to stop.

If a background job has finished, starting it again just works. The old run's log stays in `logs/`.

**Settings** (environment variables): `SAMA_ROOT` (default `~/projects/android`), `LINEAGE_BRANCH` (default `lineage-24.0`), `JOBS` (default: all CPUs), `SYNC_JOBS` (default 8), `CCACHE_SIZE` (default 30G), `VIEW_PORT` (default 6080), `WIPE=1` (with `view`: factory-reset the phone first).

**Done means:** the log ends with `job '<name>' finished OK`. Any failure prints a line with `ERROR`.

## Viewing the emulator in your browser

> **TL;DR:** run `build/sama-build start view`, wait 2 minutes, open `https://10.151.4.123:6080` on any device at home, accept the certificate warning the first time, and enter the password from `build/sama-build password`.

**One-time setup:** open the port in the build VM's firewall (needs `sudo`):
```bash
sudo firewall-cmd --permanent --add-port=6080/tcp && sudo firewall-cmd --reload
```

**Each time:**
- [ ] `build/sama-build start view`
- [ ] Wait about 2 minutes for the phone to boot. Until then the page shows a black screen.
- [ ] Open `https://10.151.4.123:6080` in a browser. A phone at home works too.
- [ ] The first time on each device, the browser warns about the certificate (it's our own, not from a public authority). Choose to continue: "Advanced", then "Proceed" or "Accept the risk".
- [ ] Enter the password. To see it, run `build/sama-build password`.
- [ ] When you're done: `build/sama-build stop view`.

**Using it:**
- Click or tap the phone screen to touch it. Typing on your keyboard types on the phone.
- The strip on the right has the emulator's buttons: power, volume, rotate, screenshot, back, home and recent apps.
- The phone keeps its apps and settings between runs. To start fresh: `WIPE=1 build/sama-build start view`. The `boot` test also resets it.
- Typed the password wrong? Press **Connect** and try again.
- One viewer at a time: opening it on a second device disconnects the first, so nobody can watch silently.

**Want your own password?** Put up to 8 characters in `~/projects/android/.viewer/password`, then stop and start the viewer. VNC passwords can't be longer than 8 characters.

**How it works and how safe it is:** see D30 in [`docs/DECISIONS.md`](../docs/DECISIONS.md). In short:
- the page needs the password,
- only port 6080 is reachable from your network,
- the connection is encrypted (HTTPS, a self-signed certificate made once and kept in `~/projects/android/.viewer/`), so the screen, your typing and the login can't be read off the network,
- still keep it on your home network. Don't forward the port on your router. To reach it from outside your home, use your VPN instead.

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
- **A crashed emulator leaves a lock file** (`out-emu/target/product/emu64x/multiinstance.lock`) that stops the next start. The boot test deletes it first.
- **Two output folders (2026-12-02):** the emulator jobs (emu, boot, view, privacy, m) build into `out-emu/`, the Pixel job into `out/`. With one shared folder, each switch between them deleted the other's files as stale and rebuilt almost everything (4-5 hours each way); apart, both stay incremental. They need about 150 GB each.
- **The emulator's usage reporting is off** (`-no-metrics`), so the boot test sends nothing to Google.
- **The viewer opens the emulator window 100 pixels in from the corner,** and the emulator ignores settings that say otherwise. The viewer moves it to the corner with `xdotool`.
- **The emulator warns about running inside a VM** ("nested virtualization") in a pop-up. The viewer turns that off with `-no-nested-warnings`. It runs fine.
- **The viewer's emulator crashed at start-up** (from 2026-11-15): drawing the extended controls' map over the virtual screen took ~18 s, longer than the emulator's 15 s hang detector, which then killed it ("detected a hanging thread", then a segfault). The viewer now starts it with `-no-location-ui` and tries up to three times; the log says "try 2 of 3" when that happens. The headless boot test never had this problem.
- **The viewer's rotate button cuts the phone off.** The virtual screen is sized for portrait. Rotation inside apps is fine; only the emulator's rotate button causes this.
- **The viewer's address only works with IPv4.** Use `10.151.4.123`, not a name that resolves to IPv6. On the VM itself, use `127.0.0.1` rather than `localhost`.
