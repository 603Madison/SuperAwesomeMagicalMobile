# SamaFlip: our apps for the flip companion phone (D85)

Apps for the TCL Flip 2 / Dumbphone 2, installed on its own Android 11 over USB (no ROM: its
bootloader can't be unlocked). Our own code, Apache-2.0. Lexend is SIL OFL (`assets/fonts`).

- `home/`: **SAM Home for flip phones**. D-pad-only home screen and app list. No internet
  permission at all.
- `store/`: **SAM Store**. Installs and updates apps from our trusted repos.
- `wifi/`: **SAM Wi-Fi**. Joins free Wi-Fi at shops you allow (D79).
- `house/`: **SAM House**, for Home Assistant (D124).
- `health/`: **SAM Health**, for SuperAwesomeMagicalHealth (D125).
- `photos/`: **SAM Photos**, for Immich, through its public API only (D126).
- `ui/`: the shared look, lists, dialogs and keys.
- `link/`: shared by house, health and photos: addresses, web requests, kept sign-ins, and the
  sign-in page another phone opens over Wi-Fi.

Rules for everything here: works with D-pad, OK, soft keys and number keys alone, with a highlight
you can clearly see; minSdk 30; framework views only (no AppCompat/Compose) to stay light on 1 GB.

Build with `build/build-flip`, test with `build/flip-emulator`, install with `build/flip-setup`.
Guide: [docs/flip2.md](../../docs/flip2.md).
