# Testing and safety

> **The rule:** nothing goes on the Pixel until it has booted in the emulator and passed the automated checks.

## Who does what

| Claude | Owner |
|---|---|
| Writes code, overlays, patches, build scripts, tests and docs | Provides and runs the build VM |
| Sets up the emulator and automated checks | Flashes the Pixel 7 |
| Debugs from logs and screenshots | Sends back `logcat`, screenshots and bug reports |
| Keeps decisions and status in this repo | Makes the final calls on ⏳ decisions |

Each Claude session starts fresh. **This repo is the memory.** Keep [ROADMAP.md](../ROADMAP.md) and [DECISIONS.md](DECISIONS.md) up to date.

## Build VM requirements

- **CPU:** x86_64, as many cores as you can spare (16+ is comfortable).
- **Nested virtualization:** the emulator needs KVM *inside* the VM (`/dev/kvm` must exist). On Proxmox, set the VM's CPU type to `host` and make sure nested virtualization is enabled on the host (`kvm_intel nested=1` or `kvm_amd nested=1`).
- **RAM:** 64 GB is ideal.
- **Disk:** 1–2 TB. One LineageOS source tree plus build output and ccache is several hundred GB, and a second branch doubles it.
- **OS:** Fedora Server (the owner's choice) or Ubuntu LTS.
  - LineageOS's build guide is written for Ubuntu. We build inside an Ubuntu container instead of translating packages (D29). Setup and commands: [`build/README.md`](../build/README.md).
  - Cuttlefish's host packages are Debian/Ubuntu-only, so on Fedora, run Cuttlefish in a container or use the classic Android Emulator *(verify at kickoff)*.
- **Network:** GitHub, LineageOS mirrors, `android.googlesource.com`, and package registries.
- **GPU:** not required (software rendering works). GPU passthrough makes the emulator snappier.
- Build x86_64 emulator targets. Emulating arm64 on an x86 host is very slow.

### The owner's build VM (EPYC 7313 host, Cockpit)

The host has 16 cores / 32 threads (Zen 3).

| Setting | Value | Why |
|---|---|---|
| Mode | `host-passthrough` | Full CPU speed and every CPU feature. Also passes the `svm` flag the emulator needs. |
| vCPU maximum / count | **28 / 28** | Builds use every thread they get. Leaves 4 threads for the host and other VMs. Use 24 if other busy VMs share the host. |
| Sockets / cores per socket / threads per core | **1 / 28 / 1** | Simple and honest topology. Without CPU pinning, faking SMT pairs doesn't help. |
| Memory | 48 GiB + 32 GB swap (64 GiB if the host can spare it) | Fedora's default zram swap is capped at 8 GB. Heavy build steps can spike past 48 GiB with 28 jobs. If builds still get OOM-killed, use `m -j20`. |

- **CPU changes need a full shutdown and start from Cockpit.** A reboot from inside Fedora keeps the old settings.
- **Nested virtualization check on the host:** `cat /sys/module/kvm_amd/parameters/nested` should print `1` or `Y`.
- **Inside the VM:** `grep -c svm /proc/cpuinfo` should print the vCPU count, and `/dev/kvm` should exist and be usable by your user.
- **As built (2026-11-12):** 24 vCPUs, 48 GiB RAM, 32 GB swap as its own LVM volume, 500 GB disk. The first emulator build peaked around 25 GB of RAM and never touched swap. Source (133 GB) plus emulator output (114 GB) used about half the disk.

## Emulator plan

**First milestone:** an *unmodified* LineageOS emulator image builds and boots. Only then do we add our changes.

| Option | Good for | Notes |
|---|---|---|
| **Cuttlefish** (Google's virtual device) | Automated tests, OTA testing, running several instances | Headless, viewed in a browser (WebRTC). AOSP's reference target since Android 16. Check how well LineageOS builds for it. |
| **Android Emulator** (goldfish) | Hands-on UI work | ✅ Works. Target `sdk_phone_x86_64` boots to the setup wizard. Run it headless with `-gpu swangle_indirect` (other GPU modes crash). ✅ Usable from a browser at home: `build/sama-build start view` (D30). |

Pick whichever builds cleanly from LineageOS's current branch. Ideally use both: Cuttlefish for automation, the emulator for poking around.

### What the emulator can test

- Settings, SystemUI, launcher, setup wizard, fonts.
- F-Droid integration and the Privileged Extension.
- The AI service and the Messages app (including Matrix sync).
- Camera-button *routing logic* (not image quality).
- APN and network-selection *screens* and carrier-config overrides (the emulator has a fake cell modem).
- The "satellite as LTE" logic, using a simulated satellite connection *(verify Android's satellite test hooks)*.
- Android Auto and our car apps, using Google's **Desktop Head Unit (DHU)** from the Android SDK. It emulates a car screen and connects over adb.
- Trusted and untrusted network rules and VPN switching, using the emulator's virtual Wi-Fi.
- OTA updates (Cuttlefish).
- The privacy check.

### What only real phones can test

- Camera image quality.
- Real carrier behavior (APNs, the hotspot APN, manual network selection, VoLTE).
- Backup calling with two active lines (Pixel 7: physical SIM + eSIM). Test calls, plain SMS and MMS separately.
- Android Auto in the owner's car, wired and wireless. AARE as well, once we test it.
- Auto-VPN on real networks: a café or hotel captive portal, a VPN server that's down, wireless Android Auto with the VPN on.
- Satellite as LTE, on the Pixel 7 first (it supports LTE band 25, which the owner reports is all T-Mobile requires in practice). The owner's stock Pixel 9 is the reference for how stock Android behaves.
- Battery life and performance.
- Verified boot, bootloader re-locking, USB-C port control.
- Fingerprint, the secure element, other Pixel hardware.

## Automated checks (on every build)

1. **Boot test:** boot, wait for the home screen, take screenshots, collect logs. Fail on boot loops or crashes. ✅ `build/sama-build boot`.
2. **Privacy check:** boot with all traffic captured (e.g. tcpdump on the host), click through setup, idle for a while, then **fail if any Google domain was contacted**. Publish the domain list as a report.
3. **VPN leak test:** connect to an untrusted network and capture traffic. Fail if anything goes anywhere except the VPN server, including in the seconds before the tunnel comes up.
4. **Smoke tests:** key settings screens open, the default font is Lexend, F-Droid is the default store, the camera button resolves correctly.

## Pixel 7 safety rules

A Pixel is very hard to brick permanently if you follow these:

1. **Never re-lock the bootloader** (`fastboot flashing lock`) on a custom build until Phase 5's re-lock procedure is deliberately rehearsed. **A locked bootloader plus an OS it refuses to boot is the one real way to brick a Pixel.**
2. **Leave "OEM unlocking" switched on** in Developer options during development.
3. **Bookmark the undo button:** Google's Pixel 7 factory images and the Android Flash Tool (`flash.android.com`) restore stock.
4. **Before the first install,** update to the stock firmware version that LineageOS's Pixel 7 install guide asks for.
5. **Back up first.** Unlocking the bootloader wipes the phone.
6. **A/B slots are a safety net:** OTA updates install to the inactive slot, and if a new build won't boot, the phone falls back to the previous one.
7. **Never flash** bootloader or radio images from anywhere except Google's official factory images.

## First-flash checklist (Phase 2)

- [ ] The build passed the boot test and the privacy check in the emulator.
- [ ] Phone backed up.
- [ ] Stock firmware matches the version LineageOS requires.
- [ ] Factory image downloaded and Android Flash Tool bookmarked.
- [ ] OEM unlocking on; bootloader unlocked.
- [ ] Flash via recovery per LineageOS's `panther` install guide, adapted for our build: **[pixel7-install.md](pixel7-install.md)**.
- [ ] Capture `logcat` from the first boot and send it back.
