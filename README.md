# SuperAwesomeMagicalMobile

> Renamed from "SuperAwesomeMagicalAndroid" on 2026-11-14 to drop "Android", a Google trademark. See [decisions](docs/DECISIONS.md).

A **de-Googled, FOSS-first Android ROM built on LineageOS.** It's private by default, easy to use out of the box for autistic and ADHD people, deeply customizable, and built for people who self-host.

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
| Pixel 7 Pro and the Pixel 8, 9 and 10 families | Can be built, **not tested on real phones** ([list](docs/devices.md#more-pixels)) |
| Pixel 11 family | Waiting for LineageOS support |
| Clicks Communicator | Target. A generic image is staged ([plan](docs/clicks-communicator.md)); a full port waits for a device tree |

## Docs

| Doc | What's in it |
|---|---|
| [ROADMAP.md](ROADMAP.md) | Phases, checklists, risks |
| [docs/DECISIONS.md](docs/DECISIONS.md) | Every decision and why |
| [docs/features.md](docs/features.md) | Feature designs (de-Googling, design system, cellular, camera, root, ND UX, homelab, AI) |
| [docs/grapheneos-features.md](docs/grapheneos-features.md) | What we borrow from GrapheneOS, and when |
| [docs/sandboxed-google-play.md](docs/sandboxed-google-play.md) | The opt-in Google Play plan, and RCS |
| [docs/messaging.md](docs/messaging.md) | Messages app, RCS landscape, Matrix plan |
| [docs/android-auto.md](docs/android-auto.md) | Making Android Auto work, our car apps, and the AARE redesign path |
| [docs/devices.md](docs/devices.md) | Which phones we can build for, and what's known about them |
| [docs/pixel-install.md](docs/pixel-install.md) | Installing on Pixels other than the 7 |
| [docs/clicks-communicator.md](docs/clicks-communicator.md) | What's ready for the Communicator, and the first-day checklist |
| [docs/testing-and-safety.md](docs/testing-and-safety.md) | Emulator plan, build VM, how not to brick the phone |
| [docs/licensing.md](docs/licensing.md) | Why Apache-2.0, and the license of every component |

## License

[Apache-2.0](LICENSE), the same license as AOSP and LineageOS. Bundled apps and the kernel keep their own licenses; see [docs/licensing.md](docs/licensing.md).
