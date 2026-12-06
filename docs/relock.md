# Re-locking the Pixel 7's bootloader (Phase 5)

> **TL;DR**
> - Locking the bootloader makes the phone refuse any system that isn't signed with **our** key. Google's checks (and anyone who gets hold of the phone) see a locked, verified phone, like a GrapheneOS one.
> - **Locking erases the phone.** Back up first.
> - The one real way to brick a Pixel is to lock it while it holds a system it won't accept. Every step below exists to make sure that can't happen, and there's a way back if it does.
> - Do this **with Claude, step by step**, not from memory. Never run `fastboot flashing lock` outside this procedure.

## What changes

| | Unlocked (now) | Locked with our key |
|---|---|---|
| Boot screen | Orange warning: "bootloader is unlocked" | Yellow warning: "loading a different operating system", with an ID |
| What the phone will boot | Anything | Only systems signed with our key |
| Updates | Updater, as now | Updater, as now (same key) |
| Google's device check | "Unlocked" | "Locked, custom key" (as on GrapheneOS) |
| Flashing with fastboot | Allowed | Refused |

## Part 1: done on the build computer (Claude)

- [x] Every release is checked by `build/verify-avb`: all signatures are ours (SHA256-RSA4096, key `c9ab98eb…`), every system partition is covered, and every hash checks out.
- [x] Verification switched **on** in the build (`WITH_AVB=true` in `sama-build pixel`). Before this, LineageOS's setting switched it off ("vbmeta flags 3"), and a locked phone would have refused to boot. Releases up to panther-20261206-0835 are **not lockable**.
- [x] A release that isn't lockable is never published (`sama-build pixel` and `publish-ota` both refuse).
- [~] Two lockable releases published, so both halves of the phone's A/B system hold one. First: panther-20261206-1529 (installed 2026-12-06). Second: in testing.

## Part 2: before the day (you)

- [ ] The phone has installed **two lockable updates in a row** (Claude tells you which). The phone keeps two copies of the system (A and B); after two updates, both are lockable, so if one won't start, the phone can fall back to the other.
- [ ] **Settings → System → Developer options → OEM unlocking is ON.** This is the way back. Leave it on for at least a month after locking.
- [ ] **Back up everything.** Locking erases the phone:
  - [ ] Photos and videos (Immich backup finished, or copied to a computer).
  - [ ] Signal / WhatsApp chat backups.
  - [ ] 2-factor codes: export from your authenticator app, or check you can sign in another way.
  - [ ] Passwords: Bitwarden is in the cloud; check you can sign in on another device.
  - [ ] Files in Downloads and Documents.
- [ ] eSIM: erasing doesn't normally remove an eSIM, but have your carrier's eSIM reinstall details handy (remember the Tello trouble on 2026-12-02).
- [ ] The computer you flash from has `fastboot` working (`fastboot --version`) and a good USB cable.
- [ ] Charged to at least 50%.
- [ ] 1 hour free, no rush.

## Part 3: rehearsal (no risk; do this first, together)

1. Claude checks over Wireless debugging (read-only) that the phone runs the lockable release: `ro.boot.vbmeta.digest` must equal the digest in that release's `verify-avb.txt`.
2. Restart into the bootloader: power off, then hold **Power + Volume Down**. Connect USB. On the computer: `fastboot devices` shows the phone.
3. Give the phone our key (harmless while unlocked; `fastboot erase avb_custom_key` undoes it):
   ```
   fastboot flash avb_custom_key avb_pkmd.bin
   ```
   (`avb_pkmd.bin` from the release folder; Claude checks its SHA-256 with you first: `c9ab98eb…3e94f46`.)
   Expected output: a `Warning: skip copying avb_custom_key image avb footer` line (normal with recent fastboot), then `(bootloader) avb custom key: flash done`, `OKAY`, `Finished`.
4. `fastboot reboot`. The phone starts normally (still unlocked, still orange). Rehearsal done.

**Done 2026-12-06** on the owner's Pixel 7 running panther-20261206-1529 (vbmeta digest `593f39a5…` matched the release; dm-verity enforcing): the key checksum matched and the bootloader took the key.

## Part 4: the lock (only after Parts 1–3)

1. Back in the bootloader (Power + Volume Down), USB connected.
2. On the computer:
   ```
   fastboot flashing lock
   ```
3. The phone asks to confirm. Use **Volume** to pick "Lock the bootloader", **Power** to confirm. It erases and restarts.
4. The **yellow** screen appears with an **ID**. Write the ID down and tell Claude; it's compared with our key. It pauses there a few seconds every start; that's normal.
5. Set the phone up again. Turn Wireless debugging back on so Claude can check: `ro.boot.verifiedbootstate` must be `yellow` and `ro.boot.flash.locked` must be `1`.

## If it doesn't start after locking

Don't panic; nothing is lost that the lock hadn't already erased.
1. Hold **Power + Volume Down** until the bootloader menu appears.
2. On the computer: `fastboot flashing unlock`, confirm on the phone (Volume, then Power).
3. The phone erases and starts our system again, unlocked (orange), as before. Then tell Claude what the screen said.

This works only while **OEM unlocking is on**, which is why it stays on.

## After locking

- Updates keep coming through the Updater; they're signed with the same key.
- Reinstall your apps from SAM Store, and Play services and Messages with Claude (the APKs are kept on the build computer).
- RCS: redo the checklist in `port/sandboxed-play/README.md` (Play Store, Phone permissions, ICC authentication).
- Later (Hardened preset): an optional prompt to turn OEM unlocking off.
