# SuperAwesomeMagicalMobile

> Renamed from "SuperAwesomeMagicalAndroid" on 2026-11-14 to drop "Android", a Google trademark. See [decisions](docs/DECISIONS.md).

A **de-Googled, FOSS-first Android ROM built on LineageOS.** It's private by default, easy to use out of the box for autistic and ADHD people, deeply customizable, and built for people who self-host.

<a href="https://fdroid.link/#https://fdroid.603norton.org/SuperAwesomeMagicalMobile/repo?fingerprint=B7B76025653D8621954DF08E278737E68431F37F27D939F90EFFFDF0C2B14903"><img alt="Add to F-Droid" src="https://img.shields.io/badge/Add_to-F--Droid-1976D2?style=for-the-badge&amp;logo=fdroid&amp;logoColor=white" height="40"></a>

**All our apps in one place,** for ordinary phones and flip phones: tap the button on your phone, or [see the list and download them](https://603madison.github.io/SuperAwesomeMagicalMobile/).

**Status:** 🛠️ Phase 2: the emulator build has the SuperAwesomeMagical look, apps and network features, passes the privacy check (no Google contact), and you can use it from a browser at home. Next is the Pixel 7 build. Build scripts are in [`build/`](build/README.md). **Start with the [Roadmap](ROADMAP.md).**

![Stock LineageOS on the left; SuperAwesomeMagicalMobile's setup screen, home screen and Settings on the right: Lexend, aurora purple and green over slate, the Yellowstone aurora wallpaper](docs/screenshots/phase2-preview.png)

## What makes it different

- **No Google by default.** Sandboxed Google Play is available as an opt-in, for people who need it.
- **Neurodivergent-first.** Calm, predictable, plain language, undo for settings, Lexend as the default font.
- **Homelab-native.** One QR code connects the phone to your servers: DAV, ntfy, WireGuard or Headscale, DNS, backups. Your VPN turns on by itself on networks you don't trust.
- **Bring-your-own AI.** Claude API, LibreChat, OpenWebUI, Ollama, or nothing at all.
- **Tinkerer-friendly.** Unlocked APN editing (including the hotspot APN), manual network selection, optional hardened root.
- **Security borrowed from GrapheneOS,** with the obstructive parts off by default.
- **Its own design language built around Lexend:** rounded, roomy and calm, from the lock screen to the launcher to our apps.
- **Android Auto works** for people who opt in to sandboxed Google Play, and our apps show up in the car.
- **F-Droid** as the store, and **SuperAwesomeMagical apps** as the stock apps.

## Devices

| Device | Role |
|---|---|
| Google Pixel 7 (`panther`) | Development and test device |
| Clicks Communicator | Target, once a community device tree exists |

## Docs

| Doc | What's in it |
|---|---|
| [ROADMAP.md](ROADMAP.md) | Phases, checklists, risks |
| [docs/DECISIONS.md](docs/DECISIONS.md) | Every decision and why |
| [docs/homelab.md](docs/homelab.md) | Your own servers: homelab profile, update mirror, app repo |
| [docs/features.md](docs/features.md) | Feature designs (de-Googling, design system, cellular, camera, root, ND UX, homelab, AI) |
| [docs/grapheneos-features.md](docs/grapheneos-features.md) | What we borrow from GrapheneOS, and when |
| [docs/sandboxed-google-play.md](docs/sandboxed-google-play.md) | The opt-in Google Play plan, and RCS |
| [docs/messaging.md](docs/messaging.md) | Messages app, RCS landscape, Matrix plan |
| [docs/android-auto.md](docs/android-auto.md) | Making Android Auto work, our car apps, and the AARE redesign path |
| [docs/devices.md](docs/devices.md) | Pixel 7 and Communicator research |
| [docs/testing-and-safety.md](docs/testing-and-safety.md) | Emulator plan, build VM, how not to brick the phone |
| [docs/licensing.md](docs/licensing.md) | Why Apache-2.0, and the license of every component |

## License

[Apache-2.0](LICENSE), the same license as AOSP and LineageOS. Bundled apps and the kernel keep their own licenses; see [docs/licensing.md](docs/licensing.md).
