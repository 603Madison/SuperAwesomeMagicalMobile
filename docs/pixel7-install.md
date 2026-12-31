# Installing SuperAwesomeMagicalMobile on the Pixel 7

> **TL;DR**
> - About 30 minutes. **It wipes the phone**, so back up first.
> - You need: the Pixel 7, a USB cable, and a PC with `adb` and `fastboot` (Android platform-tools).
> - Steps: update stock Android → unlock the bootloader → flash 4 boot images → wipe in recovery → sideload our zip.
> - **Never re-lock the bootloader** (`fastboot flashing lock`) on this build. That comes later, in Phase 5, as a rehearsed procedure.

This follows LineageOS's official Pixel 7 (`panther`) install steps, with our own files.

## Before you start

- [ ] **Back up** anything you want to keep: photos, Signal/WhatsApp backups, 2-factor app codes, files. Unlocking erases everything.
- [ ] **eSIM?** Wiping the phone doesn't normally remove an eSIM, but have your carrier's eSIM reinstall details handy just in case. A physical SIM is unaffected.
- [ ] **Update stock Android to its newest Android 17 update** (Settings → System → Software updates) until it says you're up to date. LineageOS requires Android 17 firmware before installing.
- [ ] Bookmark **flash.android.com** (Google's Android Flash Tool). It puts stock Android back if anything goes wrong.
- [ ] On the PC, check the tools work: `adb version` and `fastboot --version`.

## Coming from LineageOS (or another custom ROM)?

Your bootloader is already unlocked, but your **firmware** (bootloader and modem) is probably older than Android 17, and our recovery and kernel need Android 17 firmware. So first put stock Android 17 back with Google's factory image. It's the exact version our build is made from, and it's already on the VM. Your data is wiped either way (our build is signed with different keys from LineageOS, so it can't install over it).

1. **Back up** first (see above).
2. Copy the factory image to your PC and unpack it:
   ```bash
   mkdir -p ~/sama && cd ~/sama
   scp madison@10.151.4.123:projects/android/factory/panther-cp3a.261005.002.a1-factory-857f0cec.zip .
   sha256sum panther-cp3a.261005.002.a1-factory-857f0cec.zip
   unzip panther-cp3a.261005.002.a1-factory-857f0cec.zip
   ```
   The checksum must be `857f0cec92b68893942b0dbaf44d26e43617be1ab4639b896268260f379555bf`.
3. Put the phone in the bootloader (power off, then hold **Volume Down + Power**), plug it in, and check `fastboot devices` shows it.
4. Flash stock Android 17 (this wipes the phone and leaves the bootloader **unlocked**):
   ```bash
   cd panther-cp3a.261005.002.a1
   ./flash-all.sh
   ```
   It reboots several times; let it finish and boot into stock Android.
5. In stock Android, skip through setup, then turn on **Developer options → USB debugging** again.
   **Don't** take any system update offered: our build matches this exact version.
6. Carry on from **step 1** below. In step 2, skip the unlock: just check `fastboot getvar unlocked` says `yes`.

## 1. Copy the files to your PC

The first release is on the build VM in `~/projects/android/release/panther-20261128-0558/`. Copy just the 5 files you need (about 1.9 GB) plus the checksum list. From your PC:

```bash
mkdir -p ~/sama && cd ~/sama
R='madison@10.151.4.123:projects/android/release/panther-20261128-0558'
scp "$R/SHA256SUMS" "$R/boot.img" "$R/dtbo.img" "$R/vendor_kernel_boot.img" "$R/vendor_boot.img" \
    "$R/SuperAwesomeMagicalMobile-panther-20261128-0558-ota.zip" .
sha256sum -c --ignore-missing SHA256SUMS
```

All 5 lines must say **OK**. If any says FAILED, stop and copy it again.

(The folder also has `images.zip` and `signed-target_files.zip`. You don't need those; they're for later updates.)

## 2. Unlock the bootloader (once per phone, wipes it)

1. On the phone: Settings → About phone → tap **Build number** 7 times. Then Settings → System → Developer options:
   - turn on **OEM unlocking**,
   - turn on **USB debugging**.
2. Plug the phone into the PC and accept the "Allow USB debugging?" prompt.
3. On the PC:
   ```bash
   adb -d reboot bootloader
   fastboot devices
   ```
   `fastboot devices` should show one serial number. If it's empty, try another cable or USB port.
4. Unlock:
   ```bash
   fastboot flashing unlock
   ```
   On the phone, use the volume keys to pick **Unlock the bootloader** and press Power. The phone wipes itself and returns to the bootloader screen.

## 3. Flash the boot images

Still in the bootloader (fastboot mode), from the `~/sama` folder:

```bash
fastboot flash boot boot.img
fastboot flash dtbo dtbo.img
fastboot flash vendor_kernel_boot vendor_kernel_boot.img
fastboot reboot bootloader
fastboot flash vendor_boot vendor_boot.img
```

`vendor_boot` holds our recovery, signed with the same keys as the zip.

## 4. Install

1. On the phone, use the volume keys to pick **Recovery Mode** and press Power.
2. In recovery: **Factory reset** → **Format data / factory reset** → confirm. Then go back.
3. **Apply update** → **Apply from ADB**.
4. On the PC:
   ```bash
   adb -d sideload SuperAwesomeMagicalMobile-panther-20261128-0558-ota.zip
   ```
   It can pause at about 47%: that's normal. When it finishes, the phone may say "Total xfer: 1.00x".
5. Back in recovery: **Reboot system now**.

The first boot takes a few minutes. You'll see a yellow or orange warning at every boot saying the bootloader is unlocked. That's expected.

## Updating a phone that already runs SuperAwesomeMagicalMobile

> **TL;DR:** every build up to and including `panther-20261222-2326` needs **one** sideload to get to a newer one. After that, phones update themselves: Settings → System → System update. **Nothing is wiped**: same keys, same firmware.
>
> **Why:** those builds find new updates but can't download them ("Download error"). The folder the updater downloads into was missing. *Install local update* has the same problem, so use the steps below.

**From `panther-20261222-2326` or older:**
1. Get the newest `SuperAwesomeMagicalMobile-panther-…-ota.zip`, in **one** of these ways:
   - **Easiest:** download it whole from `https://ota.603norton.org/<release>/<zip name>` (the same link the phone's System update uses; it's in the `ota` branch's `panther.json`).
   - **From [GitHub Releases](https://github.com/603Madison/SuperAwesomeMagicalMobile/releases):** updates over 2 GiB come in parts. Download `….part0` and `….part1`, then join them: `cat SuperAwesomeMagicalMobile-panther-…-ota.zip.part0 SuperAwesomeMagicalMobile-panther-…-ota.zip.part1 > SuperAwesomeMagicalMobile-panther-…-ota.zip`
   - **From the VM:** `scp madison@10.151.4.123:projects/android/release/panther-…/SuperAwesomeMagicalMobile-panther-…-ota.zip .`

   Then check it: `sha256sum SuperAwesomeMagicalMobile-panther-…-ota.zip` must match the SHA-256 in the release notes.
2. Turn on USB debugging, plug in, then:
   ```bash
   adb -d reboot recovery
   ```
3. In recovery: **Apply update** → **Apply from ADB**. **Don't** factory reset.
4. On the PC: `adb -d sideload SuperAwesomeMagicalMobile-panther-…-ota.zip` (it can pause around 47%; that's normal).
5. **Reboot system now.** Your apps and data stay.

**From then on** (once the phone runs a build newer than `panther-20261222-2326`): Settings → System → System update checks our update list every so often and offers each new build; tap to download and install. A new build appears after the monthly Android security update (D60).

**After the first update with the new F-Droid presets:** open Settings → Apps → F-Droid → Storage → **Clear storage** once, so F-Droid reloads its repos (it only reads the presets on a fresh start).

## What's signed with what

Checked on the VM before release: verified boot (vbmeta, boot) uses our 4096-bit AVB key; the OTA zip and recovery use our release key; 150 system apps and all 40 of our APEX components use our keys. Apps that come signed by their makers keep their own signatures (Google's Pixel hardware apps, Fossify, F-Droid, Immich, our GitHub apps), and so do Google's 6 Pixel hardware APEXes.

## 5. After the first boot

- [ ] Go through setup. Check calls, texts, mobile data, Wi-Fi, camera, fingerprint.
- [ ] Dial **933** (not 911) to check emergency-call routing: it reads back your 911 address.
- [ ] Send me a log from the first boot (USB debugging on again in Developer options):
  ```bash
  adb logcat -b all -d > first-boot-logcat.txt
  ```

## If something goes wrong

- **Stuck on the boot logo for more than 10 minutes:** hold Power + Volume Down to get back to the bootloader, then send me what you saw. The A/B slots usually let the phone fall back by itself.
- **To go back to stock Android:** flash.android.com with the phone in the bootloader. Leave the bootloader unlocked until stock Android has booted.
- **Don't** run `fastboot flashing lock` on this build.
