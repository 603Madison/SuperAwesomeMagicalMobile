# Licensing

> **This repo is licensed Apache-2.0** (switched from AGPL-3.0 on 2026-11-08, decision D12). Components we bundle or fork keep their own licenses; see the table below.

## Why Apache-2.0

- **It matches the ecosystem.** AOSP and LineageOS are Apache-2.0, so our patches can go back to LineageOS, and other ROMs can borrow our features (and we theirs) without friction.
- **AGPL's extra clause does nothing useful here.** It targets software people use over a network, like servers.
- **AGPL or GPL would block upstreaming.** LineageOS can't accept GPL-family patches to its Apache-licensed code.
- **Apache-2.0 includes an explicit patent grant.**
- **The alternative we turned down:** GPL-3.0 would match the SuperAwesomeMagical apps and stop anyone taking the ROM closed-source. The cost is that features couldn't flow back to LineageOS.

## What keeps its own license

| Component | License | Notes |
|---|---|---|
| Forked AOSP / LineageOS repos | Apache-2.0 | Keep upstream headers. |
| Linux kernel and kernel patches | GPLv2 | Must stay GPLv2. |
| SuperAwesomeMagical apps (Weather, Maps, Music) | GPL-3.0 | Separate programs. Bundling GPL apps in an Apache ROM is fine. |
| Open Camera, Fossify apps, DAVx⁵ | GPL-3.0 | Separate programs. |
| GrapheneOS standalone apps (PdfViewer, Camera, GmsCompat) | MIT | Keep their notices. |
| GrapheneOS framework changes | Apache-2.0 | In AOSP repos. |
| GrapheneOS Messaging | **No license** (as of 2026-11-08) | Can't fork until they add one; see [messaging.md](messaging.md). |
| matrix-rust-sdk | Apache-2.0 | |
| Element X app code | AGPL-3.0 | **Don't copy** it into Messages. |
| KernelSU | GPL-3.0-or-later (kernel part GPL-2.0-only) | Not used. D115 recommends our own Apache-2.0 tool instead (pending). |
| Lexend (incl. its width variants Deca–Zetta), Atkinson Hyperlegible, OpenDyslexic | SIL OFL-1.1 | |
| Material Symbols (icons) | Apache-2.0 | |
| AARE (open-source Android Auto phone side) | GPL-3.0 | A separate app, if we ship it. |
| Google Android Auto | Proprietary | Not bundled. Installed by opted-in users on top of sandboxed Play. |
| Vendor firmware, HALs, blobs | Proprietary | Unavoidable (D4). Not ours to relicense. |
| Docs in this repo | Same as the repo | Could use CC BY-SA 4.0 instead if preferred. |

## Things we can't redistribute (or must be careful with)

- **GCam:** Google's proprietary app. Not bundled; users can install a port themselves.
- **Google Play APKs** (for sandboxed Play): mirroring them is a legal grey area. GrapheneOS does it. See [sandboxed-google-play.md](sandboxed-google-play.md).
- **"Android" in the name:** a Google trademark. The public name must avoid it (D13).
- **GrapheneOS's name and branding:** never use them, even when borrowing their code.
- **Google's Android Auto certificates and keys:** never ship, download, or help extract them (D25).

## Preinstalled third-party apps

| App | License | How it ships |
|---|---|---|
| F-Droid | GPL-3.0-or-later | The official APK from f-droid.org, unmodified (signature checked by `build/fetch-apps`) |
| Immich | AGPL-3.0 | The official signed release from github.com/immich-app/immich, unmodified. Its source is at the release tag recorded in `versions.txt` |
| WireGuard tunnel library (inside SAM Network) | Apache-2.0 (wireguard-go: MIT) | `com.wireguard.android:tunnel` from Maven Central |
| ZXing (inside SAM Network) | Apache-2.0 | From the LineageOS tree (`external/zxing`) |

These are separate programs (or Apache/MIT libraries), so shipping them doesn't change this repo's Apache-2.0 license.
