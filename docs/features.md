# Feature design notes

The detailed "what and how" behind each roadmap item. These are early designs; details will change once we're in the code. Anything marked *(verify)* needs checking against the actual source at kickoff.

## Contents

- [De-Googling](#de-googling)
- [Fonts](#fonts)
- [Design system and theme](#design-system-and-theme)
- [Stock apps](#stock-apps)
- [Cellular tinkering](#cellular-tinkering)
- [Camera](#camera)
- [Root](#root)
- [Security presets](#security-presets)
- [Neurodivergent-first design](#neurodivergent-first-design)
- [Homelab integration](#homelab-integration)
- [Trusted networks and auto-VPN](#trusted-networks-and-auto-vpn)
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
| A-GPS (SUPL) | Your carrier's server, or `supl.google.com` | Off by default, except in emergency calls (D88). A proxy we run: maybe later |
| GNSS assistance data (PSDS/XTRA) | On the Pixel: Broadcom, the GPS chip's maker | Not replaced yet (D88). A mirror we run, or off |
| DNS fallback | Google DNS | None, or a homelab resolver |
| Network location | None (or Google with GApps) | Off by default. BeaconDB, or self-hosted (D88) |
| WebView | Chromium (open source) | Keep LineageOS's WebView for now; Vanadium is in the backlog |

**Verification:** Phase 1's privacy check boots every build and fails if *any* Google domain is contacted.

## Fonts

- **Default: Lexend** (OFL-1.1), designed to make reading easier.
- **Alternatives** in setup and Settings: Atkinson Hyperlegible, OpenDyslexic, and Roboto (the AOSP default).
- **Where:** Settings > Display > Font, and a page of the setup wizard (`SamaFonts`, D90).
- **When it changes:** apps you open afterwards use the new font. A restart changes everything.
- **What it can't change:** most websites, and apps that bring their own font or read Android's font list themselves. Those that ask for the phone's default font that way get Lexend.
- **Roboto** is the closest to what apps were designed for. **OpenDyslexic** is tall, so some text may be cut off.

## Design system and theme

**The rule: Lexend sets the design language.** The owner wants to standardize on Lexend's look and feel, so every visual choice starts from the font's own traits. The launcher, lock screen, SystemUI, Settings, our apps and (where possible) the car screen all share one design.

### What Lexend is like, and what that means for the UI

| Lexend trait | Design rule |
|---|---|
| Round, geometric-feeling letterforms with open shapes | **Rounded shapes everywhere:** generous corner radii, pill-shaped buttons and chips, round icons and avatars. No sharp corners. |
| Wide letters and generous built-in spacing (it grew out of research on spacing and reading fluency) | **Generous spacing in layouts:** roomy padding, comfortable line height, more whitespace, fewer things per screen. |
| Low stroke contrast and an even weight | **Icons with an even stroke weight that matches the text.** One icon style; no mixed styles. |
| Large x-height, very legible | **Slightly larger default text.** Hierarchy comes from weight and color, not big jumps in size. |
| No italic styles | **No italics for emphasis.** Use weight or color instead, which is also easier to read. |
| A variable weight axis (100–900) | **One font family for everything:** light for big display text (the clock), regular for body text, medium or semibold for headings and labels. |

### Signature touches

- **A letter-spacing setting:** Lexend comes in progressively wider variants (Lexend Deca, Exa, Giga, Mega, Peta, Tera, Zetta; all OFL). A system-wide "Letter spacing" setting switches between them. It's a reading-comfort control almost no other OS has. The default is standard Lexend.
- **Icons:** Material Symbols Rounded (Apache-2.0). Its variable weight axis can follow the text weight, so icons and Lexend always look like they belong together. The same style is used in SystemUI, Settings, the launcher and our apps, and the launcher offers matching themed (monochrome) app icons.
- **Color:**
  - Calm by default: softer saturation and no harsh pure-black-on-pure-white glare, while still meeting WCAG AA contrast.
  - A few hand-made palettes, plus AOSP dynamic color from your wallpaper ("Material You") for people who want it.
  - Low-stimulation mode switches to a grayscale palette. Dark mode is fully supported, not an afterthought.
- **Motion:** like SuperAwesomeMagicalLinux (D67): a gentle overshoot that settles (500 ms, cubic-bezier 0.38, 1.21, 0.22, 1; 350 ms for small things), colour changes in 300 ms, nothing surprising or random. "Reduce motion" is respected everywhere and scales durations to 0.3×.

### Where it applies

| Surface | How |
|---|---|
| SystemUI | Status bar, quick settings, notification shade, volume, power menu |
| Settings and setup wizard | Same tokens, same type scale |
| Launcher | A fork of LineageOS's Trebuchet (Launcher3), so recents and gesture animations keep working |
| Lock screen | Clock faces in Lexend (e.g. a big, light-weight clock), plus the calm "now and next" glance |
| SuperAwesomeMagical apps | A shared Jetpack Compose theme library, so every SAM app looks like part of the OS |
| Android Auto | Only our accent colors and icons carry over, because the car draws its own fonts. With AARE, the full design including Lexend. See [android-auto.md](android-auto.md). |

### Implementation sketch

- **Design tokens** (colors, type scale, shapes, spacing, motion) are defined once in this repo. They generate both Android resource overlays (for the OS) and the Compose theme library (for SAM apps).
- **Font overlay** for Lexend and its width variants. Material Symbols ships as an icon font.
- **A "Wallpaper & style" page** for wallpaper, color scheme, font, icon shape and lock screen clock (D98).
- **Foundation in Phase 2** (tokens, Lexend, icons in SystemUI and Settings). **The full new look in Phase 6** (launcher, lock screen, picker).

## Stock apps

| Role | App | Notes |
|---|---|---|
| App store | **F-Droid** + Privileged Extension | Our SuperAwesomeMagical repo pre-added. Obtainium could cover apps only released on GitHub (evaluate). |
| Weather | **SuperAwesomeMagicalWeather** | GPL-3.0 |
| Maps | **SuperAwesomeMagical-Maps** | GPL-3.0 |
| Music | **SuperAwesomeMagicalMusic** | GPL-3.0 |
| Browser | Firefox-based: **Fennec F-Droid** or **IronFox** | Decide in Phase 2. IronFox is more hardened but breaks more sites. |
| Camera | **Open Camera**, later **SuperAwesomeMagical Camera** | Preinstalled from f-droid.org in place of LineageOS's Aperture (D46). See [Camera](#camera). |
| PDF, calendar, sound recorder, drawing | None preinstalled | The owner left out LineageOS's (D46). Any app from F-Droid works. |
| Messages | LineageOS default until Phase 7 | Then **SuperAwesomeMagical Messages**; see [messaging.md](messaging.md). |
| Keyboard | **FUTO Keyboard** | Replaces LineageOS's keyboard (D50). Source-first license, not FOSS; HeliBoard is the fallback. |
| Contacts/calendar sync | **DAVx⁵** (Phase 3) | |
| Push notifications | **ntfy** as the UnifiedPush distributor (Phase 3) | |
| Backups | **Seedvault** (already in LineageOS) | Targets: Nextcloud, WebDAV, USB. |
| Calendar, clock, files, calculator, contacts | **Fossify** apps | D56. The phone app stays LineageOS's (private, with visual voicemail). |
| Gallery | **Immich** | D43. |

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
- **Mobile data speed limit** (D61): Settings → Network & internet → SIMs → *Mobile data speed limit*. One cap for downloads **and** uploads on mobile data, hotspot included; Wi-Fi isn't affected. Pick 64 kbps to 50 Mbps, or *Custom…* and type a speed like `750k` or `1.5m` (64k to 1000m).
- **"Satellite" in Preferred network type** (D62): the last choice in the list. After a confirmation, the phone uses only a satellite network (the carrier's own, or T-Mobile's T-Satellite) until you restart it or pick another type. No satellite in view means no service; emergency calls still use any network in range.
- Every change is recorded in **settings history with undo** (Phase 6), so tinkering is safe.

### Carrier config overrides (the engine)

Most features carriers hide aren't missing. They're switched off in carrier config. So instead of one-off hacks:

- Our Settings app (a privileged system app) applies **per-SIM, persistent carrier config overrides** through Android's system API (`CarrierConfigManager.overrideConfig(subId, bundle, persistent)` *(verify)*).
- Friendly toggles are **presets** built on this engine. The first two are below.
- Overrides survive reboots and carrier config updates.
- All overrides are listed in one place, with a **"Reset this SIM to carrier defaults"** button.
- Every change goes into settings history.
- **Later (backlog):** a raw key/value editor in Tinkerer mode.
- **Hard rule: no override may change emergency-call behavior.**

### Satellite as regular LTE

**What the toggle does:** when the phone connects to a carrier's satellite direct-to-cell network (e.g. T-Mobile T-Satellite with Starlink), it's treated as a normal LTE connection:

- No satellite icon. The status bar shows LTE.
- No satellite data restrictions. Every app can use data, not just the carrier's "satellite-optimized" list.
- Hotspot works.
- The data-roaming setting doesn't block it.

The network's own limits still apply. If the carrier blocks something on its end, the toggle can't override that. The owner tested this on a Pixel 9: T-Mobile currently doesn't block it.

**How Android restricts satellite today (Android 15–17):**

- The framework decides a connection is satellite ("carrier roaming NTN") from two signals: the modem's non-terrestrial flag, and the carrier's list of satellite networks in carrier config.
- It then shows a satellite icon and marks the network as satellite and bandwidth-constrained, so only apps that declare satellite support can use it.
- How much data is allowed is set per carrier by `KEY_SATELLITE_DATA_SUPPORT_MODE_INT`. The values are restricted-only (the default), bandwidth-constrained, and all.

**Our implementation (two layers):**

1. **Carrier config preset:**
   - satellite data support → *all*
   - ignore the data-roaming setting while on satellite
   - treat the satellite network as home, not roaming *(verify key names)*
2. **Framework patch:** a "treat satellite as terrestrial" flag. It hides satellite status from:
   - the status bar
   - network capabilities (no satellite transport, not bandwidth-constrained)
   - tethering checks
   - the APIs apps can see

**Safety rule:** the hiding happens only in the UI and the data rules. **The emergency-call and satellite-SOS logic still sees the real connection type**, so the phone never attempts a 911 call as if satellite were normal LTE voice.

**Defaults and UX:**
- Off by default, set per SIM, labelled "Experimental".
- A one-time plain-language explanation when you turn it on.
- An optional "Data Saver while on satellite" sub-toggle (off by default) for people who want apps to go easy on the limited bandwidth and battery.

**Testing:**
- The emulator can test the logic with a simulated satellite connection *(verify Android's satellite test hooks / mock modem)*.
- **Pixel 7: should be able to connect.** T-Mobile's official list starts at the Pixel 9. The owner reports, though, that T-Mobile doesn't block unofficial phones as long as they support LTE band 25, and the Pixel 7 does.
- **First test on the Pixel 7:** what does our ROM see when connected? Stock Android may not even recognize the connection as satellite on a Pixel 7; that depends on the modem's flag and the carrier's satellite network list. If it shows up as a roaming network instead, the "treat as home network" part of the preset is what matters.
- **The owner's Pixel 9 (stock)** is the reference for how stock Android handles satellite.
- **Communicator:** unknown. Check its band 25 support.

### Force-enable backup calling and SMS

**What the toggle does:** turns on Android's built-in "Backup calling" (cross-SIM calling) for carriers that leave it off, like AT&T. With two lines active, when one SIM has no signal, its calls and texts go over the *other* SIM's mobile data.

**Why it should work:** backup calling *is* Wi-Fi calling (IMS over IWLAN, through the carrier's ePDG gateway), except the internet connection is another carrier's mobile data instead of Wi-Fi. A carrier that supports Wi-Fi calling, as AT&T does, already accepts those connections from any internet provider.

**How:** a carrier config preset sets `KEY_CARRIER_CROSS_SIM_IMS_AVAILABLE_BOOL = true` on that SIM, plus related keys as needed *(verify)*. The AOSP default is false, so carriers have to opt in. Android's own "Backup calling" switch is gone (see below), so we'd build the switch too. **⏳ Not built: it can change how a 911 call is sent, so the owner decides first (D86).**

**Texts:**
- **Plain SMS: yes, in principle.** Texts can travel over the same IMS connection as calls ("SMS over IMS"). That's how texting works over Wi-Fi calling with no cell signal, and backup calling uses the same path.
  - Android treats a backup-calling connection as its own registration type (`REGISTRATION_TECH_CROSS_SIM`). The phone's IMS software reports, for each type, whether texting is available.
  - On Pixels that's Google's proprietary IMS service, so we confirm by testing. Users with backup calling report that both calls and texts work.
- **MMS (picture messages, group chats): less certain.**
  - MMS doesn't use the calling channel. It uses a separate data connection to the carrier (the MMS APN).
  - With no signal on that SIM, MMS only works if that connection can also go through the carrier's Wi-Fi-calling gateway. Some carriers allow that and some don't.
  - We can try routing the MMS connection that way as part of the preset *(verify)*, but the carrier has the final say.
  - Group chats with iPhone users are MMS, so they're affected.

**Evidence and unknowns:**
- Stock Pixel users report turning it on with the community "Pixel IMS" app (via Shizuku), which applies the same kind of override.
- GrapheneOS users report mixed results: the toggle was missing on one Pixel 7 Pro, and some calls connected while later ones didn't.
- Pixel's proprietary IMS service may have its own per-carrier rules we can't change. We'll find out in testing.
- **Checked in the source (2026-12-22):** Android's Backup calling switch is gone. Settings now ties it to automatic data switching, behind a build option (`config_auto_data_switch_enables_cross_sim_calling`) that is off in our tree. The cross-SIM plumbing itself is still in Android's telephony code.

**Prerequisites:**
- Wi-Fi calling set up and working on that line. AT&T requires an emergency address for Wi-Fi calling.
- Two active lines (physical SIM + eSIM on the Pixel 7).

**Safety rule:** emergency calls keep normal Android routing and use any reachable cellular network first. If a 911 call ever does go over backup calling, the dispatcher may get your Wi-Fi-calling emergency address rather than your actual location, the same as with Wi-Fi calling.

**Defaults and UX:** off by default, set per SIM, labelled "Experimental", with an explanation on first use.

**Testing:** the emulator covers the settings logic. The real test is on the Pixel 7 with both lines active (Phase 2).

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

**Where it is (2026-12-23):** tested on the emulator, not on a real phone yet. The new-app question is a notification, not a pop-up, so it never interrupts. Uninstalling the chosen app brings the built-in camera back.

**The built-in camera on a locked phone (fixed; tested on the emulator 2026-12-24, not on a real phone yet):** Open Camera has its own setting, "Show camera when locked", and it starts switched off. So pressing power twice on a locked phone opened the camera *behind* the lock screen, and you only saw the wallpaper.

- Our fix switches that setting on the first time Open Camera starts. If you've set it yourself in the app, your choice stays.
- Your photos stay private: opening the gallery or the camera's settings from a locked phone still needs your PIN. Photos you take while it's locked are saved as normal.
- **On releases without the fix:** open Open Camera's settings and turn on "Show camera when locked".

**If the chosen app crashes (tested on the emulator 2026-12-23):**

- **Camera button or lock screen shortcut:** if the app crashes within 10 seconds of opening, the built-in camera opens instead, with a short message saying why. On a locked phone it's the locked-down kind that can't show older photos.
- **Photo requests from other apps:** Android has already told the other app "no photo", so nothing can be reopened for it. A message says to try again, and the built-in camera answers for the next 5 minutes.
- Your choice isn't changed. Next time, the button tries your app again.
- **Not covered:** an app that freezes instead of crashing.

## Root

**Principle:** users can turn it on, it's off by default, and it's as safe as we can make it.

**The detailed design is in [root.md](root.md)** (2026-12-26, D115). It recommends a small tool of our own over KernelSU, and waits for the owner's answers. The goals below still hold.

- **Built into our signed build, not patched in afterwards.** Magisk-style root modifies the boot image, so the bootloader has to stay unlocked. Building root support in means the Pixel can keep a **locked bootloader with our keys**, so verified boot still catches tampering. That's the biggest single win.
- **Candidate: KernelSU** (root in the kernel). Its per-app profiles can confine an app's root to specific capabilities and SELinux rules. Evaluate it against a minimal root tool of our own.
- **Off by default.** It's turned on from an advanced settings page with a plain explanation of the risks.
- **Each grant needs your PIN or fingerprint.** Grants can be **time-limited** (e.g. 15 minutes) instead of permanent.
- **Always-visible indicator** while any app holds root. A **log** records every grant, and one tap **revokes everything**.
- **Root modules off by default.** They load from writable storage at boot, which is exactly the kind of hidden persistence verified boot exists to prevent.
- **Root is never available in secondary profiles or the Google box.**
- **Honest caveat:** an app granted root can still do anything. These measures shrink the risk; they don't remove it.

## Security presets

Chosen in the setup wizard, or later in Settings > Security & privacy > More security & privacy > **Protection level** (our app `SamaProtection`, D89). Every individual setting can still be changed afterwards.

| Setting | Relaxed | Balanced (default) | Hardened |
|---|---|---|---|
| Restart when locked | Never | After 72 hours | After 18 hours |
| Mix up the PIN keys | Off | Off | On |
| Motion sensors for new apps | Allowed | Allowed | Blocked |
| Turn off unused Wi-Fi | Never | Never | After 15 minutes |
| Turn off unused Bluetooth | Never | Never | After 15 minutes |

- **You see every change first,** and one tap undoes the last one.
- **Offered, never turned on for you:** Wipe PIN, Fingerprint PIN, and a new Wi-Fi address every time you connect.
- **Not part of it yet,** because the ROM doesn't have them: hardened_malloc and secure app spawning. Limits on dynamic code exist, but only as a switch per app (App info > *Only run the code it came with*, D112).

Full mapping in [grapheneos-features.md](grapheneos-features.md).

## Neurodivergent-first design

This is what sets the ROM apart; nobody else owns this niche.

- **Predictability:** no surprise UI changes after updates. A plain-language "what changed" screen, and an option to put off visual changes until you're ready.
- **Settings history with undo:** "You changed the APN at 3:12pm. Revert?" This makes tinkering safe instead of scary.
- **"What does this do?"** under every toggle, especially advanced ones, in plain language with no jargon. *Written 2026-12-23 ([D99](DECISIONS.md)) as a question mark button on each settings page, tested on the emulator 2026-12-24. LineageOS's extra pages got it on 2026-12-25.*
- **One-tap low-stimulation mode:** grayscale, no badges, reduced motion, quieter sounds and vibration.
- **Sensory controls:** easy control over haptics, animation speed and notification sounds, with no surprise vibrations.
- **Notification batching:** non-urgent notifications arrive as a digest at times you pick. Urgent ones (calls, chosen contacts) still come through.
- **Focus tools that use friction, not hard blocks:** a pause, a breath, a "still want to open this?" prompt. Digital Wellbeing is Google-proprietary and not in AOSP, so this is our own implementation. It has rules per app and per group, Focus and Bedtime (D49, D91).
- **Help with time blindness:** visible countdown timers, and reminders that keep nagging until done or dismissed.
- **Setup presets:** *Just make it work* / *Max privacy* / *Tinkerer*. Short, skippable, with a progress indicator and no dark patterns. *Written 2026-12-23 ([D94](DECISIONS.md)). The presets are tested on the emulator 2026-12-24, the step counter isn't yet.*
- **Phone anxiety:** unknown callers can stay quiet, with quick "reply with a text" answers (D107).
- **Two phones, one number:** calls to your main phone ring on both phones, and the other one can call from the main number (D108, [how to set it up](calls-on-both-phones.md)).
- **Messages extras:** templates, scheduled send, an undo-send window, "read later" ([messaging.md](messaging.md)).
- **Crashes explained in plain language** instead of apps silently vanishing (🔒 GrapheneOS crash reporting).

## Homelab integration

### Homelab profile (one QR code or config file)

*Written 2026-12-23 (D93). Tested on the emulator 2026-12-23 and 2026-12-24: the list, choosing what to set up, all the settings, reading the profile from a file, a picture, pasted text and a QR code in front of the camera, and joining a Wi-Fi network from the profile (with the home check and Private DNS that go with it). Not tested yet: scanning with a real phone's camera. How to make one: [homelab.md](homelab.md).*

Scan once during setup (or later), and the phone is configured for:

| Service | Used by |
|---|---|
| CalDAV/CardDAV | DAVx⁵ (Nextcloud, Radicale, etc.) |
| Push notifications | ntfy as the UnifiedPush distributor. This fixes the biggest pain point of de-Googled phones. |
| VPN | WireGuard, or Tailscale with a Headscale control server, plus your trusted home network and its home check ([Trusted networks and auto-VPN](#trusted-networks-and-auto-vpn)) |
| Private DNS | Your AdGuard Home / Pi-hole / resolver |
| AI endpoint | The system AI provider ([AI integration](#ai-integration)) |
| Backups | A Seedvault target (Nextcloud/WebDAV) |
| Location | A self-hosted location service, or BeaconDB |
| OS updates | Your own mirror of our update server |
| Matrix | Messages' SMS sync ([messaging.md](messaging.md)) |

Later, auto-discovery from just your domain (via `.well-known` files or DNS records) could replace the QR code.

The calendar, push, Headscale, AI, backup and Matrix addresses are shown for you to fill in. The phone sets up the rest by itself.

### Self-hosting docs

In [homelab.md](homelab.md):

- Running a mirror of our update (OTA) server.
- Running your own F-Droid repo.
- Making a homelab profile (`tools/homelab-profile.py`).

## Trusted networks and auto-VPN

**What it does:** you mark networks as **trusted** (home, work) or **untrusted** (everything else). On an untrusted network your VPN connects automatically, and nothing leaves the phone until it's up. On a trusted network it switches off, or stays on if you prefer. Written and tested on the emulator 2026-12-23 (D92).

### How it works for the user

- It lives in **SAM Network**, under "Trusted networks and exceptions".
- **Every Wi-Fi network is untrusted unless you say otherwise,** and follows the Wi-Fi rule (which can also be "No VPN"). Open (passwordless) Wi-Fi is always untrusted.
- **Trusting a network takes one tap:**
  - a one-time "Is this your home or work Wi-Fi?" notice when you first join a secured network
  - a "Trust this network" quick-settings tile
  - the list in SAM Network
- **Mobile data has its own choice, per SIM.**
  - Default (Balanced): trusted, so the VPN stays off and saves battery.
  - Hardened preset: untrusted.
  - Roaming can be set to untrusted separately.
- **Which VPN:**
  - **built-in WireGuard profiles:** import a `.conf` file or scan a QR code (the homelab profile can include one), or
  - **any VPN app** (Tailscale with Headscale, OpenVPN, Mullvad, Proton…), which the system switches on and off for you.
  - One default VPN for untrusted networks, plus optional overrides per network (e.g. café Wi-Fi uses Mullvad, mobile data uses Tailscale).
- **It's always clear what's happening:** a quick settings tile shows "Trusted" or "Not trusted". A shield in the status bar comes later.

### Settings that follow the trust state

| Setting | Trusted | Untrusted |
|---|---|---|
| VPN | Off (or on, your choice) | On |
| Block all traffic until the VPN is up (kill switch) | On if you keep the VPN on here; can be turned off | On (one switch for all) |
| Private DNS | Your choice: don't change it, the network's own (e.g. Pi-hole, AdGuard Home), or a provider | Your normal setting |
| Wi-Fi MAC address | Stable, so DHCP reservations keep working | A new random address each connection, if you turn that on |
| Local network access (casting, KDE Connect, file sharing) | Allowed | Blocked *(later; verify how far Android allows this)* |

### Smart trust: stopping look-alike networks

**The problem:** anyone can broadcast a Wi-Fi network called "HomeWiFi". Trusting by name alone isn't safe.

Our checks, from basic to strongest:

1. **Trust follows the saved network, not just the name.** Android already won't treat an open "HomeWiFi" as your saved, password-protected one, so trust is tied to the name, the security type together, and forgetting the network forgets its trust.
2. **Optional router pinning:** remember the access point's hardware address (BSSID), and ask if it changes.
3. **Home check (the strongest):** a network only counts as trusted if a server on it (your router or homelab) answers with the key you confirmed. An impostor network can't fake that. The homelab QR code can set this up (D93).

If any check fails, the network is treated like any other Wi-Fi, so your Wi-Fi rule applies.

### Things that need special handling

- **Captive portals** (hotel and café login pages): the kill switch would block the login page itself. Plan: let the login page through on its own, then bring the VPN up, with a plain-language note ("Log in to this Wi-Fi first. Your VPN connects right after.") *(verify how Android's captive-portal login behaves with VPN lockdown)*.
- **The VPN server can't be reached:** never leave the user stuck with no internet and no explanation. A notification offers **[Try again]** and **[Use this network without VPN once]**.
- **Wireless Android Auto:** it talks to the car over a direct Wi-Fi link. Exclude Android Auto from the tunnel and allow its local connection, as WG Tunnel's docs recommend.
- **No location permission needed:** apps normally need location access to read Wi-Fi names. As part of the OS, ours doesn't, so location can stay off.
- **Networks that block WireGuard:** optional AmneziaWG (obfuscated WireGuard) support, later.

### Implementation sketch

- **A privileged system service** watches network changes and classifies each network.
- **It controls Android's always-on VPN setting** (which VPN app, and whether lockdown is on) through the system API *(verify: the always-on VPN system API in `VpnManager`/`ConnectivityManager`, permission `CONTROL_ALWAYS_ON_VPN`)*.
- **Built-in WireGuard** uses the official `wireguard-android` tunnel library (Apache-2.0) with the **kernel WireGuard backend**. A system component can use that without root, and it's faster and easier on the battery.
- **Prior art: WG Tunnel** (MIT) already does auto-tunneling by Wi-Fi name, mobile-data rules and a kill switch, as an app. We borrow its ideas, and its code where it fits (keeping its MIT notice).
- **What building it into the OS adds:** no location permission, works with any VPN app, smart trust checks, settings that follow the trust state, and settings-history undo.
- **It pairs with GrapheneOS's VPN leak blocking** (Phase 3, wave 2).

## AI integration

- **One system-wide AI provider setting:**
  - **OpenAI-compatible** endpoints, which cover LibreChat, OpenWebUI, Ollama, LM Studio and vLLM
  - the **Anthropic API** natively
  - local on-device models, as a stretch goal
- **Off by default.** Nothing is sent anywhere until you configure a provider.
- **Per-app permission:** apps request access to the system AI service, and a log shows exactly what was sent where.
- **Default assistant:** register as Android's assistant, so long-pressing power opens *your* AI.

*The first four (without on-device models) were written 2026-12-23 ([D95](DECISIONS.md)). Asking questions, your own server and the assistant button are tested on the emulator; the log page isn't yet.*

**Set it up:**

1. Open Settings > System > AI > AI provider.
2. Pick your own server or the Anthropic API, and type the address and key.
3. Pick a model.
4. Optional: make it the phone's assistant, and turn on "hold power for the assistant". Both rows are on the same page.

**Let the assistant do things (D105):** on the same page, open "Do things on the phone" and turn it on. Then you can ask for a timer, an alarm, the flashlight, an app, a settings page, a text message to send yourself, or another volume. It asks you before each thing, unless you change that. It can never call, send, pay, delete or install.

**Talk instead of typing (D106):** tap "Speak", say your question, check the words, then tap Send. The phone understands them by itself: only the finished text goes to your AI. The microphone buttons in other apps work the same way. English only for now.

**For app developers:** ask for the permission `org.superawesomemagical.permission.USE_AI`, then bind to the action `org.superawesomemagical.ai.SERVICE` in the package `org.superawesomemagical.ai`. The interface is in [`IAiService.aidl`](../rom/vendor/sama/packages/SamaAi/src/org/superawesomemagical/ai/IAiService.aidl). Text only for now.

**Still to come:**

- **The phone as an MCP server:** so an AI on your computer can use the phone's actions, too. This needs a decision first (D105).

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

## Sources (satellite and backup calling)

- [T-Mobile T-Satellite device support](https://www.t-mobile.com/support/coverage/test-drive)
- [T-Mobile: T-Satellite data-ready app expansion](https://www.t-mobile.com/news/network/t-satellite-data-ready-app-expansion)
- [Android API diff: CarrierConfigManager (satellite data support mode)](https://developer.android.com/sdk/api_diff/37/changes/android.telephony.CarrierConfigManager)
- [KEY_SATELLITE_DATA_SUPPORT_MODE_INT reference](https://learn.microsoft.com/en-us/dotnet/api/android.telephony.carrierconfigmanager.keysatellitedatasupportmodeint?view=net-android-37.0)
- [Cross-SIM configuration API commit](https://gerrit.omnirom.org/plugins/gitiles/android_frameworks_base/+/d16108783ce03733ef45141599e8af6bcd77bae0%5E%21)
- [Howard Forums: backup calling via Pixel IMS](https://www.howardforums.com/posts/17297280/)
- [GrapheneOS forum: backup calling feature request](https://discuss.grapheneos.org/d/4415-feature-request-vocrosssim-aka-backup-calling/3)
- [GrapheneOS forum: carrier config overriding](https://discuss.grapheneos.org/d/27251-applying-support-for-carrierconfig-overriding/19)
- [Google: dual SIMs on Pixel](https://support.google.com/pixelphone/answer/9449293?hl=en)
- [AOSP: Introduce IMS cross-SIM registration](https://gerrit.omnirom.org/plugins/gitiles/android_frameworks_base/+/64f05b101d158568da90c7d4c464443755d8d63d%5E%21)
- [GrapheneOS forum: backup calling option in carrier config](https://discuss.grapheneos.org/d/29481-backup-calling-option-in-carrier-config)

## Sources (trusted networks and auto-VPN)

- [WG Tunnel: auto-tunneling docs](https://wgtunnel.com/docs/auto-tunneling)
- [WG Tunnel: FAQ (Android Auto split tunneling, F-Droid build)](https://wgtunnel.com/docs/faq)
- [WG Tunnel source (MIT)](https://github.com/wgtunnel/android)
