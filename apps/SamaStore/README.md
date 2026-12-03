# SAM Store, one app store (D75)

> **TL;DR**
> - One store instead of F-Droid + Aurora Store. Apps come from F-Droid repositories first; **Google Play is off** until you turn it on in the store's Settings.
> - Every app shows an **Open source** or **Closed source** tag.
> - It's a fork of the official F-Droid client 2.x, with Google Play through Aurora OSS's `gplayapi` library. **License: GPL-3.0-or-later**, unlike the rest of this repo (Apache-2.0). This folder is the published source of our changes.

## What's here

| File | What |
|---|---|
| `UPSTREAM` | The F-Droid client release we build on: URL, tag and full commit hash (checked at build time). |
| `patches/` | Our changes, as `git format-patch` files, applied in order. |
| `LICENSE` | GPL-3.0, F-Droid's license, which covers SAM Store. |

## Our changes

1. **Our name, app id and icon.** F-Droid's name and logo are trademarks, so it's *SAM Store* (`org.superawesomemagical.store`), a white bag with a green arrow on SAM purple. The About screen credits F-Droid and Aurora OSS. Crash reports never go to F-Droid.
2. **Open source / Closed source tags.** A repository app is open source when its metadata links to its source code. A Google Play app is closed source unless a repository lists the same package with its source code.
3. **Google Play, off by default.** Settings → Google Play → *Show apps from Google Play*. Turning it on first explains that searches and downloads then go to Google. With it on, search shows Play results under their own heading; an app's page installs it (base APK and splits for this phone, each checked against Play's checksum). No Google account is used: search and details use Play's web endpoints, downloads an anonymous device check-in. Nothing goes to Aurora's or any other server.
4. **Follows the phone's colours** (Settings → Display → Colour scheme, D74) by default.

## Still to do

- Updates for apps installed from Google Play (bulk version check, then the same install path).
- Optional sign-in with a Google account (for paid apps and your Play library).
- Replace F-Droid as the preinstalled store (D7) once it's tested, with the same install permissions.

## Build

`build/build-store` (or `build/sama-build store` once wired in): clones the pinned release, applies the patches, and builds the release APK with Gradle in a container, like AARE.
