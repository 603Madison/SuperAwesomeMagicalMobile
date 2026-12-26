# AARE, our car system (D55)

> **TL;DR**
> - AARE is an open-source replacement for the phone side of Android Auto. It talks to the car's screen directly, with **no Google software on the phone**.
> - We build upstream AARE plus our patches into the ROM as a privileged app, so car audio (including navigation voice) works **without root**.
> - **License:** AARE and everything in this folder's `patches/` are **GPL-3.0-or-later**, unlike the rest of this repo (Apache-2.0). This folder is the published source of our changes.

## What's here

| File | What |
|---|---|
| `UPSTREAM` | The AARE release we build on: URL, tag and full commit hash (checked at build time). |
| `patches/` | Our changes, as `git format-patch` files, applied in order. |
| `etc/privapp-permissions-net.prototux.aare.xml` | The one privileged permission AARE gets: `MODIFY_AUDIO_ROUTING`. `CAPTURE_AUDIO_OUTPUT` is denied. |

## Our changes

1. **No certificate downloading (D25).** The "Download certificate" action, the daily automatic update and every prompt that offered them are gone, along with every string (in all languages) that pointed to where to get one.
2. **A warning before every certificate import.** Importing a certificate is still allowed (any certificate the user chooses), but first the app says that using one taken from another company's app is at the user's own risk.
3. **No update check.** AARE is part of the system and updates with our OTAs, so it never asks GitHub.
4. **Wireless adapters with a wrong address.** If an adapter sends an access point address that isn't really there, AARE joins it by its name instead.
5. **Driving is a mode of the phone (D96).** While the car is connected, notifications that aren't urgent wait out of sight. You can change the mode in Settings > Modes.

Planned next (see ROADMAP Phase 4): our design on the car screen (Lexend), our apps in the car, and wireless that starts by itself.

## Building

```bash
build/sama-build aare     # clone upstream at UPSTREAM, apply patches/, build in a container
build/sama-build start emu   # 'apply' copies the result into the tree; the ROM build signs it
```

The first run downloads the Android SDK and Gradle libraries into `~/projects/android/aare-sdk` and `aare-gradle` (a few GB). The result lands in `~/projects/android/prebuilt-aare`.

## Changing AARE

1. Work in a clone at `~/projects/android/work/AARE` (branch `sama`, based on the `UPSTREAM` tag).
2. Commit there, then export: `git format-patch -q --zero-commit --no-signature -o <repo>/apps/AARE/patches <tag>..HEAD` (clear `patches/` first).
3. Run `build/sama-build aare`.

**To move to a new upstream release:** rebase the `sama` branch onto the new tag, re-export, and update `UPSTREAM` (tag, full commit, version name and code).

## Testing without a car

AARE has its own desktop head unit (a pretend car). In the VM, it can run headless and save screenshots of the car screen; see `docs/android-auto.md#testing`.

## Credit

AARE is by prototux and contributors (<https://github.com/prototux/AARE>), GPL-3.0-or-later. SuperAwesomeMagicalMobile isn't affiliated with the AARE project, and neither is affiliated with Google. Android Auto is a trademark of Google LLC.
