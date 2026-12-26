# Clicks Communicator: staged

> **TL;DR**
> - **Nobody has the phone yet.** First deliveries are planned for the end of January 2027.
> - **Ready now:** a version of our OS made for it (`SAMA_DEVICE=communicator build/sama-build gsi`), a probe script for the first day, and a checklist.
> - **Not tested on a Communicator.** It can't be until one arrives.
> - **Don't unlock or flash anything** until the "Before flashing" list is all ticked.

Facts checked: 2026-12-23.

## What we know

| | |
|---|---|
| Chip | MediaTek Dimensity 8300 (MT8883, the same family as MT6897). Armv9 cores |
| Memory / storage | 12 GB / 256 GB + microSD |
| Display | 4.03" AMOLED. Sources disagree on the size: 1080x1280 or 1080x1200 |
| Battery | 4,350 mAh |
| Radios | nanoSIM + eSIM, Wi-Fi 6E, Bluetooth 5.4 |
| Input | Physical keyboard that also senses touch, with a fingerprint reader in the space bar |
| Extras | Signal Light (RGB), Prompt key, Clicks key, a privacy switch, barometer |
| Security | StrongBox |
| Software | Android 17, with 4 OS upgrades and 5 years of security updates promised |
| Delivery | Delayed to the end of January 2027. New orders arrive in Q2 2027 |

**Still unknown:**
- **Unlocking.** People quote Clicks support saying the bootloader can be unlocked on request. Clicks hasn't published that.
- **Re-locking with our own keys.** Unknown, and rare on MediaTek phones.
- **Kernel source.** Not published. The GPL says Clicks owes it to people who have the phone.
- **Emergency calls and satellite.** They depend on Clicks' own modem software. Our image leaves both alone.

## What's staged

| Piece | Where | State |
|---|---|---|
| Our OS as a generic image, with keyboard shortcuts shown in menus | `rom/vendor/sama/products/lineage_sama_communicator.mk` | Not tested on a phone |
| Probe script: lists the phone's hardware and drivers, changes nothing | `tools/communicator-probe` | Ready |
| Full port (our own drivers, verified boot, updates) | nowhere yet | Needs a device tree and kernel source |

**Why a generic image (GSI) first:** it replaces only the system partition. The phone keeps Clicks' kernel, modem and drivers, so we don't need their source.

**What a GSI can't do:**
- No verified boot with our keys, so it only runs with the bootloader unlocked.
- No over-the-air updates from us.
- Signal Light, Prompt key and privacy switch may do nothing until we add support.
- Our satellite, hotspot and custom MAC features may not work with MediaTek's drivers.

## First day with the phone

1. [ ] Set it up as normal. Check that calls, texts and data work. That's the baseline to compare with.
2. [ ] Turn on **Developer options → USB debugging**. Plug it into a computer with `adb`.
3. [ ] Run `tools/communicator-probe`. It only reads. Keep the folder it makes.
4. [ ] In Developer options, look for **OEM unlocking**. Write down whether it's there. Don't turn it on yet.
5. [ ] Ask Clicks for three things: the kernel source, how to unlock, and a full factory image.

## Before flashing

All of these, or don't flash:

- [ ] `SUMMARY.txt` says **yes** for "Can take a GSI", "64-bit ARM" and "Dynamic partitions".
- [ ] Clicks says in writing how to unlock, and what happens to the warranty.
- [ ] We have a **full factory image** and know how to put it back. Without that, a bad flash can't be undone.
- [ ] Everything on the phone is backed up. Unlocking wipes it.
- [ ] The generic image is no more than one Android version ahead of what the phone runs.

The flashing steps get written once these answers are in, because they depend on them.

## Keyboard, light and keys: the plan

| Part | First try | If that fails |
|---|---|---|
| Keyboard | Clicks' own key layout, which stays in the vendor partition (`keylayouts.txt`) | Our own `.kl`/`.kcm` files, made from `input.txt` |
| Swiping on the keys | See if Android treats it as a touchpad | An input configuration (`.idc`) file |
| Prompt and Clicks keys | Read their key codes, then let people choose what they do | The kernel driver, once there's source |
| Signal Light | LineageOS's own light settings, if the phone reports an RGB notification light (`lights.txt`) | Control it straight from its `/sys/class/leds` entry |
| Privacy switch | See what event it sends (`input.txt`) | The kernel driver |
| Fingerprint in the space bar | Android's standard fingerprint support | Nothing: it needs the vendor's driver |

## Same chip, already running other systems

Useful for comparison. We haven't copied anything from these; check each license first.

- Xiaomi 14T: [LineageOS 23 device tree](https://github.com/degas-developers/android_device_xiaomi_degas) and an [MT6897 kernel](https://github.com/mt6897-devs/android_kernel_xiaomi_mt6897)
- [webOS Phoenix's Communicator plan](https://github.com/thebestbradley/webos-phoenix/pull/157): it also starts on the phone's own drivers, because the built-in modem has no open one

## Sources

- [Clicks Communicator (Wikipedia)](https://en.wikipedia.org/wiki/Clicks_Communicator)
- [Android Pure: the delay](https://www.androidpure.com/clicks-communicator-delay/)
- [Digital Trends: shipping slips to late January](https://www.digitaltrends.com/phones/clicks-communicator-shipments-slip-to-late-january-and-new-orders-will-wait-until-spring/)
