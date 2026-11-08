# Feature design notes

The detailed "what and how" behind each roadmap item. These are early designs; details will change once we're in the code. Anything marked *(verify)* needs checking against the actual source at kickoff.

## Contents

- [De-Googling](#de-googling)
- [Fonts](#fonts)
- [Stock apps](#stock-apps)
- [Cellular tinkering](#cellular-tinkering)
- [Camera](#camera)
- [Root](#root)
- [Security presets](#security-presets)
- [Neurodivergent-first design](#neurodivergent-first-design)
- [Homelab integration](#homelab-integration)
- [AI integration](#ai-integration)
- [Clicks Communicator extras](#clicks-communicator-extras)
- [Positioning: why this ROM exists](#positioning-why-this-rom-exists)

---

## De-Googling

LineageOS ships no Google apps. What's left is a short list of **endpoints** it contacts. Each becomes configurable as **ours / yours (homelab) / off**:

| What | Typical default | Our replacement |
|---|---|---|
| Captive-portal / connectivity check | Google (`connectivitycheck.gstatic.com`) | Our server, a homelab URL, or off |
| Network time (NTP) | `time.android.com` | Our server (authenticated, 🔒 GrapheneOS) or a homelab one |
| A-GPS (SUPL) | `supl.google.com` | A SUPL proxy we run, or off |
| GNSS assistance data (PSDS/XTRA) | Vendor or Google | A proxy or mirror we run |
| DNS fallback | Google DNS | None, or a homelab resolver |
| Network location | None (or Google with GApps) | BeaconDB, or self-hosted |
| WebView | Chromium (open source) | Keep LineageOS's WebView for now; Vanadium is in the backlog |

**Verification:** Phase 1's privacy check boots every build and fails if *any* Google domain is contacted.

## Fonts

- **Default: Lexend** (OFL-1.1), designed to make reading easier.
- **Alternatives** in setup and Settings: Atkinson Hyperlegible, OpenDyslexic, and Roboto (the AOSP default).
- Implemented as a font overlay, so it applies system-wide, including in apps that use the system font.

## Stock apps

| Role | App | Notes |
|---|---|---|
| App store | **F-Droid** + Privileged Extension | Our SuperAwesomeMagical repo pre-added. Obtainium could cover apps only released on GitHub (evaluate). |
| Weather | **SuperAwesomeMagicalWeather** | GPL-3.0 |
| Maps | **SuperAwesomeMagical-Maps** | GPL-3.0 |
| Music | **SuperAwesomeMagicalMusic** | GPL-3.0 |
| Browser | Firefox-based: **Fennec F-Droid** or **IronFox** | Decide in Phase 2. IronFox is more hardened but breaks more sites. |
| Camera | **Open Camera**, later **SuperAwesomeMagical Camera** | See [Camera](#camera). |
| PDF | GrapheneOS **PDF Viewer** (MIT) | |
| Messages | LineageOS default until Phase 6 | Then **SuperAwesomeMagical Messages**; see [messaging.md](messaging.md). |
| Keyboard | Evaluate **HeliBoard** / FlorisBoard | AOSP's keyboard has no glide typing. |
| Contacts/calendar sync | **DAVx⁵** (Phase 3) | |
| Push notifications | **ntfy** as the UnifiedPush distributor (Phase 3) | |
| Backups | **Seedvault** (already in LineageOS) | Targets: Nextcloud, WebDAV, USB. |
| Gallery, files, clock, notes, etc. | LineageOS defaults or Fossify apps | Choose per app. |

## Cellular tinkering

**Goal:** settings carriers usually hide are visible and editable, each with a plain-language explanation.

- **Manual network selection:** always shown, even when the carrier config tries to hide it.
- **APN editor, fully unlocked:** add and edit any APN, including the **hotspot/tethering (DUN) APN**.
- **How:** override carrier-config defaults in our overlays and add Settings UI where needed. Keys to look at *(verify names against the target Android version)*:
  - `KEY_APN_EXPAND_BOOL`
  - `KEY_ALLOW_ADDING_APNS_BOOL`
  - `KEY_READ_ONLY_APN_TYPES_STRING_ARRAY`
  - `KEY_READ_ONLY_APN_FIELDS_STRING_ARRAY`
  - `KEY_HIDE_CARRIER_NETWORK_SETTINGS_BOOL`
  - the global `tether_dun_required` setting
- 🔒 **LTE-only mode** (from GrapheneOS), plus AOSP's "Allow 2G" toggle, in one "Advanced cellular" screen.
- 🔒 Strip carrier provisioning and remote-management (OMA-DM) configuration.
- Every change is recorded in **settings history with undo** (Phase 5), so tinkering is safe.

## Camera

- **Default camera: Open Camera** (GPL-3.0). Its processing runs inside the app, so it works on any phone:
  - HDR with auto-alignment and ghost removal
  - noise reduction with a low-light night mode
  - DRO (a single-shot dynamic-range boost)
- **Later: SuperAwesomeMagical Camera,** an Open Camera fork with a calmer UI and tuned defaults. Location and metadata are stripped by default (an idea borrowed from GrapheneOS Camera).
- **Runner-up to test on real hardware:** MA Camera (GPL-3.0, newer). How it processes images is unclear.
- **Pixel 7 only:** check whether our build keeps the vendor CameraX extensions library (it gives open camera apps Google's Night mode).
- **GCam is not bundled** (proprietary, legally risky). Users can install a port themselves.

### Camera button picker

AOSP already sends double-press power to a camera app, but which app is fixed when the ROM is built *(verify the SystemUI config)*. Our version:

1. **Settings → Default apps → Camera button** lists every installed camera app, including ones installed later (e.g. a GCam port).
2. **When a new camera app is installed,** a one-time prompt asks: "Use [app] for the camera button?"
3. **Fallback:** if the chosen app is uninstalled or crashes, the built-in camera opens. The button always does *something*.
4. **Lock screen:** on a locked phone Android asks for a "secure" camera, which many GCam ports don't support. A toggle chooses between "unlock first, then open [app]" and "use the built-in camera on the lock screen".
5. **Photo requests from other apps:** since Android 11, only *preinstalled* camera apps can answer other apps' "take a photo" requests (`IMAGE_CAPTURE`). The camera-button choice also covers this, so a user-installed camera can answer those too.

## Root

**Principle:** users can turn it on, it's off by default, and it's as safe as we can make it.

- **Built into our signed build, not patched in afterwards.** Magisk-style root modifies the boot image, so the bootloader has to stay unlocked. Building root support in means the Pixel can keep a **locked bootloader with our keys**, so verified boot still catches tampering. That's the biggest single win.
- **Candidate: KernelSU** (root in the kernel). Its per-app profiles can confine an app's root to specific capabilities and SELinux rules. Evaluate it against a minimal root tool of our own.
- **Off by default.** It's turned on from an advanced settings page with a plain explanation of the risks.
- **Each grant needs your PIN or fingerprint.** Grants can be **time-limited** (e.g. 15 minutes) instead of permanent.
- **Always-visible indicator** while any app holds root. A **log** records every grant, and one tap **revokes everything**.
- **Root modules off by default.** They load from writable storage at boot, which is exactly the kind of hidden persistence verified boot exists to prevent.
- **Root is never available in secondary profiles or the Google box.**
- **Honest caveat:** an app granted root can still do anything. These measures shrink the risk; they don't remove it.

## Security presets

Chosen in the setup wizard. Every individual setting can still be changed afterwards.

| Preset | Who it's for | What it means |
|---|---|---|
| **Relaxed** | "I just want everything to work" | hardened_malloc only for the OS; auto-reboot off. |
| **Balanced** (default) | Most people | GrapheneOS-derived protections that are invisible or nearly so. Obstructive ones are off: duress PIN, scrambled PIN, a new MAC every connection, secure spawning, per-app dynamic code restrictions. |
| **Hardened** | Higher-risk users | Everything on, including the above. Shorter auto-reboot (18h). Setup offers a duress PIN and two-factor fingerprint. |

Full mapping in [grapheneos-features.md](grapheneos-features.md).

## Neurodivergent-first design

This is what sets the ROM apart; nobody else owns this niche.

- **Predictability:** no surprise UI changes after updates. A plain-language "what changed" screen, and an option to put off visual changes until you're ready.
- **Settings history with undo:** "You changed the APN at 3:12pm. Revert?" This makes tinkering safe instead of scary.
- **"What does this do?"** under every toggle, especially advanced ones, in plain language with no jargon.
- **One-tap low-stimulation mode:** grayscale, no badges, reduced motion, quieter sounds and vibration.
- **Sensory controls:** easy control over haptics, animation speed and notification sounds, with no surprise vibrations.
- **Notification batching:** non-urgent notifications arrive as a digest at times you pick. Urgent ones (calls, chosen contacts) still come through.
- **Focus tools that use friction, not hard blocks:** a pause, a breath, a "still want to open this?" prompt. Digital Wellbeing is Google-proprietary and not in AOSP, so this is our own implementation.
- **Help with time blindness:** visible countdown timers, and reminders that keep nagging until done or dismissed.
- **Setup presets:** *Just make it work* / *Max privacy* / *Tinkerer*. Short, skippable, with a progress indicator and no dark patterns.
- **Phone anxiety:** optional AI call screening through *your own* AI endpoint ([AI integration](#ai-integration)), plus quick "reply with text" templates.
- **Messages extras:** templates, scheduled send, an undo-send window, "read later" ([messaging.md](messaging.md)).
- **Crashes explained in plain language** instead of apps silently vanishing (🔒 GrapheneOS crash reporting).

## Homelab integration

### Homelab profile (one QR code or config file)

Scan once during setup (or later), and the phone is configured for:

| Service | Used by |
|---|---|
| CalDAV/CardDAV | DAVx⁵ (Nextcloud, Radicale, etc.) |
| Push notifications | ntfy as the UnifiedPush distributor. This fixes the biggest pain point of de-Googled phones. |
| VPN | WireGuard, or Tailscale with a Headscale control server |
| Private DNS | Your AdGuard Home / Pi-hole / resolver |
| AI endpoint | The system AI provider ([AI integration](#ai-integration)) |
| Backups | A Seedvault target (Nextcloud/WebDAV) |
| Location | A self-hosted location service, or BeaconDB |
| OS updates | Your own mirror of our update server |
| Matrix | Messages' SMS sync ([messaging.md](messaging.md)) |

Later, auto-discovery from just your domain (via `.well-known` files or DNS records) could replace the QR code.

### Self-hosting docs to publish

- Running a mirror of our update (OTA) server.
- Running our F-Droid repo, or adding your own.
- A homelab profile generator: a small web page or script that makes the QR code.

## AI integration

- **One system-wide AI provider setting:**
  - **OpenAI-compatible** endpoints, which cover LibreChat, OpenWebUI, Ollama, LM Studio and vLLM
  - the **Anthropic API** natively
  - local on-device models, as a stretch goal
- **Off by default.** Nothing is sent anywhere until you configure a provider.
- **Per-app permission:** apps request access to the system AI service, and a log shows exactly what was sent where.
- **Default assistant:** register as Android's assistant, so long-pressing power opens *your* AI.
- **Phone actions over MCP:** expose phone actions (with permissions) so an AI like Claude can actually do things on the phone.
- **Local speech:** speech-to-text (whisper.cpp) and text-to-speech (sherpa-onnx or similar). Without Google, AOSP has no good voice input or output, and this matters for accessibility.
- **Optional AI call screening** through your own endpoint.

## Clicks Communicator extras

(Phase 9, once a community device tree exists.)

- **Type-to-act from the home screen:** start typing on the physical keyboard to search, launch apps, or run actions, like BlackBerry 10's "Instant Actions".
- **System-wide keyboard shortcuts.**
- **Hardware support:** Signal Light (a notification LED color-coded by contact or app), Prompt Key, and the privacy switch. These likely need Clicks-specific drivers, so reverse-engineering may be required.
- Clicks' own Message Hub launcher (built with Niagara) is theirs and won't carry over.

## Positioning: why this ROM exists

- **Prior art to learn from:** /e/OS, iodéOS, CalyxOS, GrapheneOS, LineageOS.
- **Our differentiators:** neurodivergent-first UX, homelab integration, bring-your-own AI, and tinkerer access, all on a de-Googled base.
- **Google's developer verification as a selling point:** Google now requires apps on *Google-certified* devices to come from verified developers, sideloaded apps included. Enforcement began 2026-09-30 in Brazil, Indonesia, Singapore and Thailand, and goes global in 2027. It doesn't apply to a de-Googled ROM. (It does strain F-Droid's ecosystem, so watch F-Droid's response.)
