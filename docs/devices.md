# Devices

> **TL;DR:** develop on the **Pixel 7**. The other Pixels up to the 10 can be built but are untested. The **Clicks Communicator** is the end goal: a generic image for it is staged, and a full port waits for a device tree.
> Research date: 2026-11-08; other Pixels and the Communicator 2026-12-23.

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

## More Pixels

> **TL;DR:** the 7 Pro and the whole Pixel 8, 9 and 10 families can be built. **None of them has been tested on a real phone.** The Pixel 11 has to wait.

The list the build scripts use is [`build/devices`](../build/devices). To build one: `SAMA_DEVICE=shiba build/sama-build start pixel`. To install one: [pixel-install.md](pixel-install.md).

| Phones | Chip | Can we build it? |
|---|---|---|
| Pixel 7, 7 Pro | Tensor G2 | Yes. The Pixel 7 is the one we test and publish |
| Pixel 8, 8 Pro, 8a | Tensor G3 | Yes, untested |
| Pixel 9, 9 Pro, 9 Pro XL, 9 Pro Fold, 9a, and the 10a | Tensor G4 | Yes, untested |
| Pixel 10, 10 Pro, 10 Pro XL, 10 Pro Fold | Tensor G5 | Yes, untested |
| Pixel 11, 11 Pro, 11 Pro XL, 11 Pro Fold | Tensor G6 | **Not yet** |

There's no "Plus" Pixel. The Pro and Pro XL are the bigger versions.

**What the Pixel 11 is waiting for:**
- **A LineageOS device tree.** There isn't one for its chip yet.
- **A newer Android base.** Google's Pixel 11 firmware is Android 17 QPR2. LineageOS 24.0 is QPR1.
- GrapheneOS has experimental support, so it can be done. Once LineageOS supports it, we add a line to `build/devices` and the patch that removes Google's AI apps.

**Removed on every Pixel:** Google's AI, Now Playing and hotword apps, and Google's Health Intelligence app on the models that have it. Carrier settings, eSIM, Wi-Fi calling and satellite SOS parts stay.

## Clicks Communicator: target device

Not delivered to anyone yet (planned for the end of January 2027). What we know, what's ready, and the first-day checklist: [clicks-communicator.md](clicks-communicator.md).

**Signals to watch for (any of these starts Phase 9):**
- A LineageOS (or other) device tree for the Communicator.
- Clicks publishing kernel source, plus confirmation that the bootloader unlocks.
- XDA threads with working custom builds.

**GrapheneOS** reportedly said it will never support the phone, citing the update commitment and missing hardware security features.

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
- [LineageOS device list](https://wiki.lineageos.org/devices/)
- [Gadget Review: GrapheneOS adds experimental Pixel 11 support](https://www.gadgetreview.com/grapheneos-adds-experimental-pixel-11-support-after-firmware-standoff)
