# Devices

> **TL;DR:** develop on the **Pixel 7** now. The **Clicks Communicator** is the end goal, but we wait until someone else publishes a working ROM or device tree for it.
> Research date: 2026-11-08.

## Pixel 7 (`panther`): development device

- **Chip:** Google Tensor G2 (Cortex-X1, A78, A55; Armv8.2).
- **Security updates** until about **October 2027** (5 years from launch). Enough for development, not forever.
- **Supported by LineageOS** through its own device tree. That matters because Google stopped publishing Pixel device trees and driver binaries with Android 16, and AOSP's reference target is now the Cuttlefish virtual device.
- **Kernel source:** an August 2026 report says Google replaced public Pixel kernel source downloads with a manual request form. That could slow custom ROM work.
- **Hardware security:** the Titan M2 secure element, and support for re-locking the bootloader with our own verified-boot keys. **No** MTE (Pixel 8 and newer) and **no** BTI/PAC (needs Armv9 or Armv8.3+).
- **Satellite:** T-Mobile's official T-Satellite list starts at the Pixel 9 (the Pixel 10 for data). The owner reports that T-Mobile doesn't block unofficial phones that support LTE band 25, and the Pixel 7 does, so it should be able to connect.
- **The owner also has a Pixel 9 (stock)** to use as the reference for satellite behavior.
- **Dual SIM:** physical SIM + eSIM, so it can test backup calling with two lines.
- **Before the first flash:** see the [safety rules](testing-and-safety.md#pixel-7-safety-rules).

## Clicks Communicator: target device

**Specs** (from Wikipedia and Clicks press releases):

| | |
|---|---|
| Chip | MediaTek **Dimensity 8300** (MT8883), 4nm. Cortex-A715 + A510 (Armv9), Mali-G615 MC6 GPU |
| RAM / storage | 12 GB (upgraded from 8 GB in Sept 2026) / 256 GB + microSD up to 2 TB |
| Display | 4.03" AMOLED, about 415 ppi |
| Input | Backlit physical keyboard (QWERTY, QWERTZ, AZERTY, Korean, Arabic), capacitive keys with swipe scrolling, **fingerprint sensor in the space bar** |
| Special hardware | **Signal Light** in the **Prompt Key** (color-coded by contact or app), a **privacy switch** (DND, airplane mode, or light off) |
| Other | 4,350 mAh, 15W Qi2, 3.5mm headphone jack, nanoSIM + eSIM, 50 MP rear / 24 MP front cameras |
| Software | Ships with **Android 17**. Update reports conflict: Wikipedia says 4 OS upgrades and 5 years of security patches, while other coverage cites a shorter OS commitment |
| Ships | Q4 2026 (reportedly December) |

**Unknowns that decide everything:**
- **Bootloader:** community posts say Clicks has stated it can be unlocked. **Unconfirmed officially.**
- **Re-locking with custom keys:** unknown. This is common on Pixels and rare on MediaTek phones.
- **Kernel source:** Clicks owes it under the GPL. Watch for the release.
- **LineageOS:** no port exists yet.
- **GrapheneOS:** reportedly said it will **never** support the device, citing the update commitment and missing hardware security features.
- **MediaTek** phones are historically harder to build custom ROMs for than Qualcomm ones.
- **Satellite direct-to-cell support** (e.g. T-Satellite): unknown. Check its LTE band 25 support.

**Signals to watch for (any of these starts Phase 9):**
- A LineageOS (or other) device tree for the Communicator.
- Clicks publishing kernel source, plus confirmation that the bootloader unlocks.
- XDA threads with working custom builds.

**Stopgap: GSI.** A Generic System Image boots on most unlocked Treble devices without a device tree. It's less polished, but it could run our ROM early.

**Hardware-security outlook:** see the table in [grapheneos-features.md](grapheneos-features.md#features-that-depend-on-the-hardware). Notably, its Armv9 cores probably give it **BTI/PAC, which the Pixel 7 lacks.**

## Sources

- [Clicks Communicator (Wikipedia)](https://en.wikipedia.org/wiki/Clicks_Communicator)
- [Clicks Communicator official page](https://clicks.tech/communicator)
- [Clicks spec upgrade press release, Sep 2026](https://www.globenewswire.com/news-release/2026/09/18/3364666/0/en/clicks-communicator-gets-upgraded-specs-and-expanded-ecosystem.html)
- [Communicator processor revealed](https://shanecraig.tech/news/clicks-communicator-processor-revealed)
- [Bootloader comment (Lemmy, unofficial)](https://lemmy.snowgoons.ro/post/455/1033)
- [HelenTech: GrapheneOS on the Communicator](https://helentech.jp/news-80375/)
- [Open Source For You: Google makes Pixel kernel source harder to access](https://www.opensourceforu.com/2026/08/google-makes-pixel-kernel-source-harder-to-access/)
- [Android Authority: AOSP changes and custom ROMs](https://www.androidauthority.com/google-not-killing-aosp-3566882/)
- [gHacks: AOSP changes and Pixel device trees](https://www.ghacks.net/2025/06/13/googles-aosp-changes-may-make-custom-roms-harder-to-build-for-pixel-devices/)
