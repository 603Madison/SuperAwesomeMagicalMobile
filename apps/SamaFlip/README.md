# SamaFlip: our apps for the flip companion phone (D85)

Apps for the TCL Flip 2 / Dumbphone 2, installed on its own Android 11 over USB (no ROM: its
bootloader can't be unlocked). Our own code, Apache-2.0. Lexend is SIL OFL (`assets/fonts`).

- `home/`: **SAM Home for flip phones**. D-pad-only home screen and app list. No internet
  permission at all.

Rules for everything here: works with D-pad, OK, soft keys and number keys alone, with a highlight
you can clearly see; minSdk 30; framework views only (no AppCompat/Compose) to stay light on 1 GB.

Build with `build/build-flip`, test with `build/flip-emulator`, install with `build/flip-setup`.
Guide: [docs/flip2.md](../../docs/flip2.md).
