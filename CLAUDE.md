# Notes for Claude sessions

This repo plans (and will later contain) a de-Googled, FOSS-first ROM built on LineageOS. It targets the Pixel 7 now and the Clicks Communicator later; other Pixels can be built but are untested (`build/devices`). Read these before doing anything:

1. [ROADMAP.md](ROADMAP.md): the current phase and what's next.
2. [docs/DECISIONS.md](docs/DECISIONS.md): settled decisions. Don't re-argue ✅ ones. Ask the owner about ⏳ ones.
3. The `docs/` file for whatever area you're working on.

## Ground rules

- **Emulator first.** Nothing goes to the owner's phone without passing the boot test and privacy check ([docs/testing-and-safety.md](docs/testing-and-safety.md)).
- **Never tell the owner to re-lock the bootloader** outside the rehearsed Phase 5 procedure.
- **Never change emergency-call behavior.** Carrier config overrides and the satellite-as-LTE masking must leave emergency calling and satellite SOS untouched.
- **No Google by default.** No microG. Sandboxed Google Play is strictly opt-in.
- **Borrowing from GrapheneOS:** respect the licenses and credit them; never use their name, branding or servers.
- **The repo is Apache-2.0** (D12). Forked upstream code keeps its own license and headers. Kernel code stays GPLv2. Never copy AGPL code (e.g. Element X) into Apache-licensed parts.
- **Obstructive security features are off by default** in the Balanced preset (D17).
- **Lexend sets the design language** (D24): rounded shapes, generous spacing, no italics, icons whose weight matches the text. New UI follows the tokens in [docs/features.md](docs/features.md#design-system-and-theme).
- **Never ship, download, or help extract Google's Android Auto certificates or keys** (D25).
- **Write for the audience.** The owner and target users are autistic and ADHD, so use plain language, short sections, TL;DRs, and checklists.
- **Keep the docs current.** When a decision is made, add it to `docs/DECISIONS.md`. When work lands, tick it off in `ROADMAP.md`.
