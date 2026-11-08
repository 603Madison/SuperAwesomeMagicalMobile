# SuperAwesomeMagicalAndroid

> *Codename.* The public name will drop "Android", which is a Google trademark. See [decisions](docs/DECISIONS.md).

A **de-Googled, FOSS-first Android ROM built on LineageOS.** It's private by default, easy to use out of the box for autistic and ADHD people, deeply customizable, and built for people who self-host.

**Status:** 🧠 Planning. No code yet. **Start with the [Roadmap](ROADMAP.md).**

## What makes it different

- **No Google by default.** Sandboxed Google Play is available as an opt-in, for people who need it.
- **Neurodivergent-first.** Calm, predictable, plain language, undo for settings, Lexend as the default font.
- **Homelab-native.** One QR code connects the phone to your servers: DAV, ntfy, WireGuard or Headscale, DNS, backups.
- **Bring-your-own AI.** Claude API, LibreChat, OpenWebUI, Ollama, or nothing at all.
- **Tinkerer-friendly.** Unlocked APN editing (including the hotspot APN), manual network selection, optional hardened root.
- **Security borrowed from GrapheneOS,** with the obstructive parts off by default.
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
| [docs/features.md](docs/features.md) | Feature designs (de-Googling, cellular, camera, root, ND UX, homelab, AI) |
| [docs/grapheneos-features.md](docs/grapheneos-features.md) | What we borrow from GrapheneOS, and when |
| [docs/sandboxed-google-play.md](docs/sandboxed-google-play.md) | The opt-in Google Play plan, and RCS |
| [docs/messaging.md](docs/messaging.md) | Messages app, RCS landscape, Matrix plan |
| [docs/devices.md](docs/devices.md) | Pixel 7 and Communicator research |
| [docs/testing-and-safety.md](docs/testing-and-safety.md) | Emulator plan, build VM, how not to brick the phone |
| [docs/licensing.md](docs/licensing.md) | Why Apache-2.0, and the license of every component |

## License

[Apache-2.0](LICENSE), the same license as AOSP and LineageOS. Bundled apps and the kernel keep their own licenses; see [docs/licensing.md](docs/licensing.md).
