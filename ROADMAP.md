# Roadmap

> **Status:** Planning. No code yet. Last updated 2026-11-08.
> This file is the map. The details live in [`docs/`](docs/). Decisions live in [`docs/DECISIONS.md`](docs/DECISIONS.md).

## The vision in one breath

A **de-Googled, FOSS-first ROM built on LineageOS** that is:

- **Private by default.** No Google anything unless you opt in.
- **Easy for autistic and ADHD brains out of the box.** It's calm, predictable, uses plain language, and lets you undo things.
- **Deeply customizable,** including the cellular settings carriers usually hide.
- **Homelab-native.** One QR code connects the phone to your own servers.
- **Bring-your-own AI.** Use the Claude API, LibreChat, OpenWebUI, Ollama, or nothing at all.
- **Hardened with ideas borrowed from GrapheneOS,** with the obstructive parts off by default.

## How to read this

- Phases are roughly in order. Each has a **goal**, a **"done when"** line, and a checklist.
- **App work can run alongside the ROM phases.** Messages, Camera and the AI app are normal Android apps that can be built and tested on any phone or emulator without flashing a ROM. See [Parallel track](#parallel-track-apps).
- 🔒 marks features borrowed from GrapheneOS. The full plan is in [`docs/grapheneos-features.md`](docs/grapheneos-features.md).
- "Default" always means the **Balanced** security preset. See [Security presets](docs/features.md#security-presets).

---

## Phase 0: Foundations (before any code)

**Goal:** make the decisions that are expensive to change later, and get the build machine ready.
**Done when:** the build VM is up and every "pending" decision below is settled.

- [ ] Confirm the repo license. The recommendation is **Apache-2.0**; see [`docs/licensing.md`](docs/licensing.md).
- [ ] Pick a public name. It can't contain "Android", which is a Google trademark. "SuperAwesomeMagicalAndroid" stays as the codename.
- [ ] Provision the build VM; requirements are in [`docs/testing-and-safety.md`](docs/testing-and-safety.md#build-vm-requirements):
  - x86_64 with nested virtualization (KVM inside the VM)
  - 1–2 TB disk
  - 64 GB RAM
  - Ubuntu LTS
- [ ] Choose the LineageOS branch: the latest stable branch that supports the Pixel 7 (`panther`) at kickoff.
- [ ] Generate release signing keys and verified-boot (AVB) keys. Store them offline and back them up. **Losing these keys means users can't get updates.**
- [ ] Open an issue asking GrapheneOS to add a license to their Messaging app. This blocks Phase 6's preferred path; see [`docs/messaging.md`](docs/messaging.md).
- [ ] Decide which of your other repos belong in the ROM (e.g. NetworkSwitch?).

## Phase 1: Emulator bring-up

**Goal:** an unmodified LineageOS emulator image builds and boots in the VM, plus the automated checks we'll run on every build after this.
**Done when:** you can open the emulator from your browser, and `privacy-check` produces a report.

- [ ] Sync the LineageOS source and build its emulator / virtual-device target unmodified. Confirm the current target names at kickoff.
- [ ] Get it booting. Try Cuttlefish (headless, viewed in a browser) and the classic Android Emulator, then pick the one that builds cleanly.
- [ ] Write the build scripts: one command to sync, build, and boot.
- [ ] Write the boot smoke test: boot, wait for the home screen, take screenshots, collect logs.
- [ ] Write the **privacy check:** boot the image, capture all network traffic, and **fail if it contacts any Google domain**. This turns "de-Googled" into a tested fact.
- [ ] Set up remote viewing so you can poke at builds before anything touches the phone.

## Phase 2: Pixel 7 MVP, the de-Googled base

**Goal:** the first build you can actually use: de-Googled, Lexend, F-Droid, tinkerable cellular settings, and quick security wins.
**Done when:** it passes the privacy check in the emulator, then runs as your Pixel 7's daily driver for a week.

**Product setup**
- [ ] Create our product/vendor config: overlays, default apps, build flags.
- [ ] Set up OTA update signing and an update server. Use LineageOS's Updater, pointed at our server, with a mirror you can self-host.

**De-Googling** (details in [`docs/features.md`](docs/features.md#de-googling))
- [ ] Replace the remaining Google endpoints. Each is configurable as *ours / yours / off*:
  - captive-portal check
  - network time (🔒 with authenticated time)
  - A-GPS / SUPL
  - GNSS assistance data (PSDS)
  - DNS fallback
- [ ] Network location through BeaconDB, or a server you run.

**Look and feel**
- [ ] Make Lexend the default system font. Offer Atkinson Hyperlegible and OpenDyslexic as alternatives.

**Apps** (list in [`docs/features.md`](docs/features.md#stock-apps))
- [ ] F-Droid as the default store, with the F-Droid Privileged Extension so updates install without prompts.
- [ ] Pre-add our own F-Droid repo for the SuperAwesomeMagical apps.
- [ ] Bundle the stock apps: SAM Weather, Maps and Music; a Firefox-based browser; Open Camera; PDF Viewer (🔒).

**Cellular tinkering** (details in [`docs/features.md`](docs/features.md#cellular-tinkering))
- [ ] Manual network selection is always visible.
- [ ] The APN editor is fully unlocked: add or edit any APN, including the hotspot (DUN) APN.
- [ ] 🔒 LTE-only mode.
- [ ] 🔒 Strip carrier provisioning and remote-management (OMA-DM) junk.
- [ ] A per-SIM carrier config override engine. The friendly toggles below are presets built on it, all logged in settings history.
- [ ] **Force-enable backup calling and SMS** toggle. Experimental, off by default. Real test on the Pixel 7 with both lines active, checking calls, plain SMS and MMS separately.
- [ ] **Satellite as regular LTE** toggle. Experimental, off by default. Real test on the Pixel 7 (it supports LTE band 25), compared against the owner's stock Pixel 9.
- [ ] Rule for every override: **emergency calling is never affected.**

**Camera**
- [ ] A "Camera button" default-app picker. Double-press power opens *your* camera, including one installed later such as a GCam port. Falls back to the built-in camera, with a lock-screen option.

**🔒 GrapheneOS wave 1: quick wins** (small patches, invisible or nearly so)
- [ ] Auto-reboot after 72h locked. Google's own version ships through Play services, so de-Googled phones need ours.
- [ ] Private screenshots (strip identifying metadata).
- [ ] A 1-second delay before "Allow" can be tapped on permission prompts.
- [ ] Fingerprint limited to 5 attempts; passwords up to 128 characters.
- [ ] Native debugging (ptrace) blocked for bundled apps.
- [ ] Location indicator for *all* location access.
- [ ] Wi-Fi MAC randomization options and DHCP state flushing.
- [ ] Full control over emergency alerts.

**First flash**
- [ ] First flash on the Pixel 7, following the [safety rules](docs/testing-and-safety.md#pixel-7-safety-rules).

## Phase 3: Setup wizard and homelab

**Goal:** a first-run experience that's calm and short, and a phone that connects to your homelab in one step.
**Done when:** a fresh install can scan one QR code and end up synced with your servers.

**Setup wizard**
- [ ] Usage presets: *Just make it work* / *Max privacy* / *Tinkerer*.
- [ ] Security presets: Relaxed / **Balanced** / Hardened.
- [ ] Font picker.
- [ ] A progress indicator. Every step is skippable, with no dark patterns.

**Homelab profile** (details in [`docs/features.md`](docs/features.md#homelab-integration))
- [ ] Import from a QR code or config file. One import sets up:
  - CalDAV/CardDAV (DAVx⁵)
  - push notifications (ntfy over UnifiedPush)
  - VPN (WireGuard, or Tailscale with Headscale)
  - Private DNS
  - the AI endpoint
  - the Seedvault backup target
  - the location server
  - an update mirror
- [ ] Publish docs for self-hosting our update server and F-Droid repo.

**🔒 GrapheneOS wave 2: privacy controls**
- [ ] Network permission: apps are allowed by default, with a toggle when installing.
- [ ] Sensors permission: allowed by default, with a toggle per app.
- [ ] VPN leak blocking.
- [ ] Quick tiles require unlocking before airplane mode or network toggles change.
- [ ] Optional Wi-Fi/Bluetooth auto-off timers (off by default).

## Phase 4: Security hardening and root

**Goal:** a re-locked bootloader with our own keys, deeper hardening, and the hardened optional root.
**Done when:** the Pixel 7 runs a re-locked, verified build, and root can be turned on and off safely.

**Verified boot**
- [ ] Verified boot with our own AVB keys, then a **deliberate, rehearsed** bootloader re-lock procedure on the Pixel 7.

**🔒 GrapheneOS wave 3: hardening**
- [ ] hardened_malloc and hardened libc, on for the OS and apps by default.
- [ ] Plain-language crash reports and a log viewer. If an app crashes on a caught memory bug, a one-tap "compatibility mode for this app" prompt appears.
- [ ] Block dynamic code loading across the OS. The per-app toggles exist but are *off* by default.
- [ ] Zero freed memory, and clear credential remnants from memory after locking.
- [ ] Kernel hardening for the Pixel 7.
- [ ] Anti-downgrade protection and verified (fs-verity) system app updates.
- [ ] Block USB data while locked; charging always works.
- [ ] Duress PIN (opt-in) and two-factor fingerprint unlock (opt-in).
- [ ] Profile improvements: "end session", notification forwarding.
- [ ] Hardened preset only: secure app spawning (slower app launches) and an "OEM unlocking off" prompt.
- [ ] Stretch goal: fork Auditor and AttestationServer with our keys.

**Root** (design in [`docs/features.md`](docs/features.md#root))
- [ ] Built into our signed build so the bootloader can stay locked. Evaluate KernelSU against a minimal root tool of our own.
- [ ] Off by default.
- [ ] Each grant needs your PIN or fingerprint, and grants can be time-limited.
- [ ] An always-visible indicator, a grant log, and one-tap "revoke all".
- [ ] Modules off by default.

## Phase 5: Neurodivergent-first UX

**Goal:** the thing nobody else is doing. Details in [`docs/features.md`](docs/features.md#neurodivergent-first-design).
**Done when:** everyday use feels calm and predictable, and you never wonder "what did I just change?"

- [ ] **Settings history with undo:** "You changed the APN at 3:12pm. Revert?"
- [ ] **"What does this do?"** in plain language under every toggle, especially the advanced ones.
- [ ] **One-tap low-stimulation mode:** grayscale, no badges, reduced motion, quieter sounds and vibration.
- [ ] **Notification batching:** non-urgent notifications arrive as a digest at times you choose.
- [ ] **Focus tools** that use friction, not hard blocks. Digital Wellbeing is Google-proprietary and isn't in AOSP, so this is our own build.
- [ ] **Help with time blindness:** visible countdowns, and reminders that keep nagging until dismissed.
- [ ] **Predictable updates:** no surprise UI changes, a plain-language "what changed" screen, and the option to put off visual changes.

## Phase 6: SuperAwesomeMagical Messages

**Goal:** a great SMS/MMS app with Matrix built in. Details in [`docs/messaging.md`](docs/messaging.md).
**Done when:** you can read and reply to your texts from Element on your desktop, through your own homeserver.

- [ ] Pick the base: **GrapheneOS Messaging if it gets a license**, otherwise **Fossify Messages** (GPL-3.0).
- [ ] Rebrand fully: name, icon, package name.
- [ ] SMS/MMS extras: reply templates, scheduled send, an undo-send window, "read later".
- [ ] **Matrix stage 1, SMS sync:** mirror SMS threads into encrypted Matrix rooms on your homeserver, and send replies from any Matrix client.
- [ ] **Matrix stage 2:** full Matrix chats in the same inbox, using matrix-rust-sdk.
- [ ] Push through UnifiedPush and your own ntfy server.
- [ ] Always show the send channel ("Sending as SMS" or "Sending via Matrix"). The app never switches channels silently.
- [ ] The Matrix part stays completely off until you sign in.

## Phase 7: AI integration

**Goal:** an AI layer you control, off by default. Details in [`docs/features.md`](docs/features.md#ai-integration).
**Done when:** long-pressing power opens an assistant that talks to *your* endpoint.

- [ ] A system-wide **AI provider setting** covering OpenAI-compatible endpoints (LibreChat, OpenWebUI, Ollama, vLLM) and the Anthropic API natively.
- [ ] Apps ask permission to use the system AI service. A log shows exactly what was sent where.
- [ ] Register as the default assistant (long-press power).
- [ ] Phone actions exposed over MCP, behind permissions.
- [ ] Local speech-to-text and text-to-speech (whisper.cpp, sherpa-onnx), important for accessibility.
- [ ] Optional AI call screening through your own endpoint, for phone anxiety.

## Phase 8: Sandboxed Google Play (opt-in) and RCS

**Goal:** people who need Google apps can have them, boxed in. Details in [`docs/sandboxed-google-play.md`](docs/sandboxed-google-play.md).
**Done when:** an opted-in user gets working RCS through Google Messages, and uninstalling removes every trace.

**Port**
- [ ] 🔒 Port GmsCompat (MIT) and its framework changes (Apache-2.0), including the `android.ext` pieces they depend on.
- [ ] 🔒 Update channel for GmsCompatConfig, shipped through our own updates.

**Opt-in experience**
- [ ] Google app source: our mirror, or bring your own. The OS only accepts APKs signed with Google's key.
- [ ] Setup asks "Do you need Google apps? Most people don't." The default is **No**.
- [ ] An option to install into Private Space (a "Google box").
- [ ] 🔒 Reroute Play's location requests to our network location.

**🔒 GrapheneOS wave 4**
- [ ] Storage Scopes and Contact Scopes. They matter most once proprietary apps are on the phone.
- [ ] Secure Paste, once GrapheneOS's version has settled.

**RCS**
- [ ] First through Google Messages, for opted-in users.
- [ ] Later in our own Messages app, when GrapheneOS's RCS lands.
- [ ] Long term, carrier-only RCS where carriers support it.

## Phase 9: Clicks Communicator

**Trigger:** someone else publishes a working ROM or device tree for it, or Clicks releases its kernel source *and* the bootloader is confirmed unlockable. Details in [`docs/devices.md`](docs/devices.md).
**Done when:** our ROM is your daily driver on the Communicator.

- [ ] Before the trigger, optional: boot our ROM as a GSI (generic system image) on the Communicator.
- [ ] Device bring-up, starting from the community device tree.
- [ ] Keyboard features: type-to-act from the home screen (search, launch, actions) and system-wide shortcuts.
- [ ] Support the Signal Light, Prompt Key and privacy switch. These may need reverse-engineering.
- [ ] Re-check the hardware security table: BTI/PAC (likely yes), MTE (unknown), re-locking with our keys (unknown).
- [ ] Tune camera defaults for the Dimensity 8300.

---

## Parallel track: apps

These can start any time, because they don't need a custom ROM to develop or test:

- **SuperAwesomeMagical Camera:** an Open Camera fork with a cleaner UI and better defaults. Location and metadata are stripped by default.
- **SuperAwesomeMagical Messages:** Phase 6.
- **AI assistant app:** Phase 7's user-facing side.
- **Homelab profile generator:** a small web page or script on your server that makes the QR code.

## Backlog / later

- Revisit Vanadium (GrapheneOS's hardened browser and WebView) after Phase 4. The WebView is the biggest attack surface, but building Chromium is a big job of its own.
- Cherry-pick tighter SELinux and seccomp sandboxing from GrapheneOS where it's cheap.
- An XMPP backend for Messages, alongside Matrix.
- An optional Matrix appservice, so each SMS contact appears as their own Matrix user.
- GSI builds for broader device support.
- Upstream generally useful features back to LineageOS.

## Top risks

| Risk | Why it matters | Mitigation |
|---|---|---|
| Maintenance load | Security patches and re-applying our changes are forever | Port in waves, prefer small patches, automate builds and tests |
| Google tightening AOSP | Pixel device trees are gone and kernel source sits behind a request form | Lean on LineageOS's device support; plan for the Communicator |
| GrapheneOS Messaging has no license | Blocks the preferred Messages base | Ask them; fall back to Fossify Messages |
| Sandboxed Play rebase effort | Deep framework changes re-applied every Android version | Do it after the core ROM is stable; keep it opt-in |
| RCS checks | Google can change what it allows at any time | Opt-in only, no promises; track GrapheneOS's carrier-only work |
| Communicator unknowns | MediaTek chip, bootloader, kernel source, hardware security | Wait for a community device tree; GSI as a stopgap |
| Bricking the Pixel | Re-locking with a bad image is the one real brick | Emulator first, [safety rules](docs/testing-and-safety.md#pixel-7-safety-rules) |
