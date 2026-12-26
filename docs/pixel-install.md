# Installing on a Pixel 7 Pro, 8, 9 or 10

> **TL;DR**
> - **We have never run these builds on a real phone.** They pass our signature checks, and that's all we know. Use a phone you can afford to lose for a day.
> - The steps are the same as for the [Pixel 7](pixel7-install.md). Only the files are different.
> - **It wipes the phone. Never re-lock the bootloader** (`fastboot flashing lock`).

## Find your phone

| Phone | Codename |
|---|---|
| Pixel 7 Pro | `cheetah` |
| Pixel 8 / 8 Pro / 8a | `shiba` / `husky` / `akita` |
| Pixel 9 / 9 Pro / 9 Pro XL / 9 Pro Fold / 9a | `tokay` / `caiman` / `komodo` / `comet` / `tegu` |
| Pixel 10 / 10 Pro / 10 Pro XL / 10 Pro Fold / 10a | `frankel` / `blazer` / `mustang` / `rango` / `stallion` |

**Wrong codename = wrong build.** Check with `fastboot getvar product` before you flash.

A phone sold by a carrier may not let you unlock it. If **OEM unlocking** is greyed out, stop there.

## Install

1. [ ] Put stock Android **CP3A.261005.005** on the phone with [flash.android.com](https://flash.android.com). Our build is made from exactly that version. (Pixel 7 Pro: **CP3A.261005.002.A1**.)
2. [ ] Follow the [Pixel 7 guide](pixel7-install.md) from its step 1, using the newest folder for your codename in `~/projects/android/release/`. These builds aren't published yet. If one is, its files are on the [releases page](https://github.com/603Madison/SuperAwesomeMagicalMobile/releases), marked **UNTESTED**.
3. [ ] After it starts, check these before anything else:
   - [ ] Calls and texts
   - [ ] Wi-Fi and mobile data
   - [ ] Camera
   - [ ] Fingerprint
   - [ ] Speakers and microphone

**Emergency calls:** the build doesn't change them, but nobody has checked them on these phones. Don't make one of these your only phone yet.

**Going back:** use [flash.android.com](https://flash.android.com). It puts stock Android back.

**Updates:** none yet. Monthly updates are only published for the Pixel 7.
