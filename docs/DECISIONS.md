# Decision log

Every decision made so far, with the reasoning, so nobody has to re-argue it later. Newest decisions go at the bottom.

**Statuses:** ✅ Accepted · ⏳ Pending (needs the owner's call) · 🔀 Conditional (depends on something outside our control)

## Summary

| # | Decision | Status |
|---|---|---|
| D1 | Fork LineageOS, don't build from raw AOSP | ✅ |
| D2 | Pixel 7 is the dev device; the Communicator waits for a community device tree | ✅ |
| D3 | De-Googled by default; **no microG** | ✅ |
| D4 | Proprietary firmware and drivers are acceptable | ✅ |
| D5 | Apps that need Play Integrity (banking, Wallet tap-to-pay) are allowed to break | ✅ |
| D6 | Lexend is the default font | ✅ |
| D7 | F-Droid is the default store (Privileged Extension dropped: F-Droid 2.x removed it) | ✅ |
| D8 | Camera: Open Camera bundled, GCam not bundled, camera-button picker | ✅ |
| D9 | Root: user-enableable, off by default, hardened design | ✅ |
| D10 | Sandboxed Google Play: port it, **opt-in only** | ✅ |
| D11 | Messages: GrapheneOS Messaging as the default once it's licensed (still unlicensed 2026-12-03), else Fossify Messages; Google Messages for RCS as an opt-in switch; Matrix is required | 🔀 |
| D12 | Repo license: Apache-2.0 | ✅ |
| D13 | Public name without "Android": renamed to SuperAwesomeMagicalMobile | ✅ |
| D14 | Emulator first; nothing reaches the phone untested | ✅ |
| D15 | The owner provides the build VM | ✅ |
| D16 | The GrapheneOS feature borrowing plan | ✅ |
| D17 | Security presets, with Balanced as the default (obstructive features off) | ✅ |
| D18 | Bring-your-own AI, off by default | ✅ |
| D19 | Stock apps: SuperAwesomeMagical apps first, FOSS apps for the gaps | ✅ |
| D20 | "Satellite as regular LTE" toggle | ✅ |
| D21 | "Force-enable backup calling and SMS" toggle | ✅ |
| D22 | Android Auto must work: through AARE first (D55), opt-in sandboxed Google Play as the fallback | ✅ |
| D23 | Sandboxed Play, Android Auto and RCS move up to Phase 4 | ✅ |
| D24 | Lexend sets the design language for the whole OS | ✅ |
| D25 | Car strategy: AARE is our car system; we never ship or point to Google's keys, but users may import their own certificate | ✅ |
| D26 | Trusted and untrusted networks, with auto-VPN, built into the OS | ✅ |
| D27 | Build VM: Fedora Server on the owner's EPYC 7313 host | ✅ |
| D28 | LineageOS base branch: `lineage-24.0` (Android 17) | ✅ |
| D29 | Build inside an Ubuntu container (rootless podman) on the Fedora VM | ✅ |
| D30 | View the emulator in a browser on the home network, behind a password | ✅ |
| D31 | Aurora theme (SuperAwesomeMagicalLinux's colours) is the system default | ✅ |
| D32 | Tinkerer cellular settings are forced on for every carrier | ✅ |
| D33 | Satellite networks (e.g. T-Satellite) are listed in manual network selection | ✅ |
| D34 | "Hide from apps": hide developer mode and mock location from chosen apps | ✅ |
| D35 | TTL rewrite and per-app root need our own kernel (Phase 5) | ✅ |
| D36 | Our own code lives in vendor/sama + patches/, applied by the build script | ✅ |
| D37 | SAM Network: built-in WireGuard, per-app VPN, and a VPN rule per network | ✅ |
| D38 | A custom MAC address for each saved Wi-Fi network | ✅ |
| D39 | Restart after 72 hours locked, and a 1-second pause on permission prompts | ✅ |
| D40 | MadsNetwork isn't preinstalled; Health ships as its signed release | ✅ |
| D41 | Lock screen clock and date like SuperAwesomeMagicalLinux's: Lexend, extra-bold, purple hours and green minutes, "SATURDAY • 14 NOV" | ✅ |
| D42 | On a locked phone, network quick tiles ask for the PIN first | ✅ |
| D43 | Our apps replace LineageOS's (Music, Browser); Immich replaces the gallery | ✅ |
| D44 | The privacy check records traffic inside the phone and fails on any Google contact | ✅ |
| D45 | Google endpoints replaced: our own network-check server, Cloudflare/NTP Pool time, RKP off, no LineageOS stats or Updater | ✅ |
| D46 | Recorder, Calendar (Etar), Canvas and the PDF viewer are left out; Open Camera replaces Aperture | ✅ |
| D47 | Hotspot "Route as phone data": TTL/hop-limit 64 via the tethering eBPF, carrier tethering checks skipped | ✅ |
| D48 | "Bypass satellite data restrictions": a satellite connection is treated as LTE for data and the status bar | ✅ |
| D49 | Digital Wellbeing ("with balls"): per-app schedules, limits, block modes, dashboard; loosening waits | ✅ |
| D50 | FUTO Keyboard is the standard keyboard (replaces LatinIME); its license is "source first", not FOSS | ✅ |
| D51 | Android Auto and the Wi-Fi sign-in page skip the built-in VPN; the kill switch stays on during sign-in | ✅ |
| D52 | Security review, 2026-11-19: findings and fixes in [security-review-2026-11-19.md](security-review-2026-11-19.md) | ✅ |
| D53 | Sandboxed Play port: upstream commits staged in `port/`, internal names kept, user-visible names ours, config ships in our OTAs | ✅ |
| D54 | Where Google's apps are installed from: bring your own, installed once over adb (walked through); the Play Store updates them after | ✅ |
| D55 | AARE, built in, replaces Google's Android Auto as the plan; the sandboxed Play port is paused as a fallback | ✅ |
| D56 | Fossify Calendar, Clock, File Manager, Calculator and Contacts are the standard apps; LineageOS's Phone app stays | ✅ |
| D57 | The Pixel 7 build leaves out Google's AI, Now Playing and hotword apps; release keys and our own AVB key | ✅ |
| D58 | SAM Mock Location: a built-in developer tool that feeds chosen coordinates through Android's own mock-location feature | ✅ |
| D59 | Our F-Droid repos are served through fdroid.603norton.org (works around an F-Droid 2.0.3 bug); Health and FUTO's repos are preset | ✅ |
| D60 | Automatic monthly security updates: the VM syncs, builds, tests and publishes them to GitHub Releases; the phone's updater installs them | ✅ |
| D61 | Mobile data speed limit: one cap for downloads and uploads on mobile data (64 kbps to 50 Mbps, or a typed speed) | ✅ |
| D62 | "Satellite" in Preferred network type: use only a satellite network (e.g. T-Satellite) until restart | ✅ |
| D63 | Hotspot "Connected devices": each device's name, IP and MAC address | ✅ |
| D64 | SAM Voice: an offline text-to-speech engine (sherpa-onnx + Kokoro), Heart and Nicole voices | ✅ |
| D65 | Fossify Clock starts with notifications allowed and battery Unrestricted (both changeable) | ✅ |
| D66 | A much bigger wallpaper pack (public domain/CC0 only), an offline "daily spotlight", and animated aurora and fluid wallpapers with an unlock animation | ✅ |
| D67 | UI overhaul toward SuperAwesomeMagicalLinux: lock screen first, Linux's gentle-overshoot motion | ✅ |
| D68 | "Carrier name": show any name for a SIM's carrier (e.g. "Cingular") | ✅ |
| D69 | Calm mode: a one-tap quick settings tile for grayscale, calmer motion, no badges, no touch sounds | ✅ |
| D70 | Settings history: Settings > System > Recent changes, in plain words, with Undo | ✅ |
| D71 | What's new: one notification after each update, plain-language notes, patch level | ✅ |
| D72 | Reminders that keep coming back until you tap Done | ✅ |
| D73 | Notification digest: chosen apps' notifications arrive together at set times | ✅ |
| D74 | SuperAwesomeMagicalLinux's colour schemes for the whole phone (Settings → Display → Colour scheme) | ✅ |
| D75 | SAM Store: one store for F-Droid repos and (opt-in) Google Play, with Open source / Closed source tags | ✅ |
| D76 | Sandboxed Google Play per app: each app's "Allow Google Play services" switch, off by default | ✅ |
| D77 | The Pixel ships as a **user** build (not userdebug) | ✅ |
| D78 | Phase 5 re-lock: only lockable releases are published; the lock follows docs/relock.md | ✅ |
| D79 | Free Wi-Fi spots: opt-in auto-join and terms acceptance for chosen open Wi-Fi | ✅ |
| D80 | Fennec (Firefox built by F-Droid) is the browser until SuperAwesomeMagicalBrowser is ready | ✅ |
| D81 | AARE follows upstream's main at the touchscreen calibration merge until 1.7.0 is tagged | ✅ |
| D82 | GSI builds (lineage_gsi_arm64) for Treble phones beyond the Pixel 7 | 🏗 |
| D86 | Carrier overrides: a short fixed list, applied live, one reset per SIM (backup calling: ⏳) | 🏗 |
| D87 | No carrier remote management (OMA-DM) on the Pixel (My Verizon Services: ⏳) | 🏗 |
| D88 | "Servers this phone uses": ours, yours or off; network location off by default (own A-GPS server: ⏳) | 🏗 |
| D89 | "Protection level": Relaxed, Balanced or Hardened in one tap, with a preview and undo | 🏗 |
| D90 | Font picker: the system font service swaps the font, not an overlay | 🏗 |
| D91 | Wellbeing groups, Focus and Bedtime: the strictest rule wins; phone, texts and alarms are never paused by them | 🏗 |
| D92 | Trusted networks: trust follows the saved network, with optional router and home checks; a failed check means the normal Wi-Fi rule | 🏗 |
| D93 | Homelab profile: one QR code or file, previewed first; updates can come from your own server | 🏗 |
| D94 | Setup presets: "Just make it work", "Max privacy", "Tinkerer"; every setup page shows "Step 3 of 9" | 🏗 |
| D95 | AI: one provider for the whole phone, apps ask first, everything sent is listed; a plain chat as the assistant | 🏗 |
| D96 | Driving mode: AARE turns on an Android mode; non-urgent notifications wait until you arrive | 🏗 |
| D97 | Next up on the lock screen: the next event or reminder, with how long until it starts | 🏗 |
| D98 | Four lock screen clocks, and one "Wallpaper & style" page for everything about the look | 🏗 |
| D99 | "What does this do?": a question mark button on settings pages, with plain-language texts | 🏗 |
| D102 | The weather on the lock screen, when nothing is next | 🏗 |
| D103 | Putting off visual changes: a switch for each new look in What's new, and "Ask me before the look changes" | 🏗 |
| D105 | The assistant can do things on the phone: eight things, asks before each one, off by default | 🏗 |
| D106 | Speech to text on the phone itself, for the microphone buttons in apps and for our assistant (Parakeet, English) | 🏗 |
| D107 | Quiet unknown callers: no ringing, a calm notification with "Reply with a text"; no AI, off by default | 🏗 |
| D108 | Calls on both phones: the main phone carries calls for your other phone, over your own Matrix account | 🏗 |
| D109 | Finding a town or ZIP code by name without Google: a list on the phone, for all apps | 🏗 |
| D116 | Google in its own space: use Android's Private Space instead of building our own; fix the missing switch and the texts, and write a guide | 🏗 |
| D119 | "Needs Google Play services" notifications from apps: ask once, then never again | 🏗 |

---

### D1: Fork LineageOS ✅
- **Why:** LineageOS has the widest device support, maintains its own Pixel 7 device tree (Google stopped publishing Pixel device trees with Android 16), already ships Seedvault, an APN editor and per-app network restrictions, and contains no Google apps by default.
- **Consequence:** we inherit LineageOS's release cadence and branch structure. De-Googling it comes down to replacing a short, known list of endpoints.

### D2: Pixel 7 now, Communicator later ✅
- **Why:** the Communicator ships around December 2026. Its MediaTek chip, bootloader policy and kernel source are all unknowns. The owner will wait until someone else publishes a working ROM or device tree.
- **Consequence:** all early work targets the Pixel 7 (`panther`). Its security updates end around October 2027, which is enough for development but not forever. See [devices.md](devices.md).

### D3: No microG ✅
- **Why:** the ROM is de-Googled by default. microG can be reconsidered later if it's ever really needed.
- **Consequence:** apps that need Google services only work for users who opt in to sandboxed Google Play (D10).

### D4: Proprietary blobs are acceptable ✅
- **Why:** every phone needs closed firmware and drivers (modem, GPU, camera HAL). "FOSS-first" applies to everything we control.

### D5: Banking apps may break ✅
- **Why:** the owner banks in the browser. Play Integrity checks fail on custom ROMs.
- **Consequence:** we tell users this clearly in the setup wizard and docs. No hacks to get around it.

### D6: Lexend is the default font ✅
- Lexend (OFL-1.1) was designed to make reading easier. We'll also offer Atkinson Hyperlegible and OpenDyslexic.

### D7: F-Droid is the default store ✅
- F-Droid is bundled as the default store, and our own F-Droid repos (Music and Weather) are pre-added and enabled.
- **Update 2026-11-12:** F-Droid 2.0 **removed** the Privileged Extension (it now installs through Android's own installer), so we don't bundle it; with it present, F-Droid 2.x shows a permanent "grant unknown sources" notification, which fights the calm/no-nagging goal. Instead:
  - F-Droid is the **update owner** of the preinstalled apps it publishes (an `update-ownership` sysconfig file), so their updates install **silently**.
  - **Update 2026-11-13 (owner's request):** F-Droid gets "Install unknown apps" access at first boot (`SamaInstallSourcesService`, packages listed in `ro.sama.install_sources_allowed`), so there's no prompt to grant it. It only fills in the default: if the person turns it off, it stays off. Brand-new installs still confirm once each, which is Android's design for a non-privileged installer.
- Our apps are preinstalled from the owner's GitHub (release APKs where signed, else CI builds); see [features.md](features.md#stock-apps). Debug-signed CI apps (Health, Email, MadsNetwork) can't be updated over until those repos sign releases with a stable key. The Browser's Android releases are signed with the owner's key since 161.0 (pinned in `build/fetch-apps`, 2026-11-29), so its GitHub updates now install over the preinstalled copy; Android keeps its data across the key change.

### D8: Camera ✅
- **Bundle Open Camera** (GPL-3.0). Its HDR (with alignment and ghost removal), noise reduction and night mode, and DRO all run *inside the app*, so they work on any phone. Fork it later as SuperAwesomeMagical Camera with a cleaner UI and better defaults.
- **GCam is not bundled.** It's Google's proprietary software, so redistributing it is legally risky, and it conflicts with FOSS-first.
- **A "Camera button" default-app picker:** double-pressing power opens the user's chosen camera, even one installed later. Falls back to the built-in camera, with a lock-screen option. Details in [features.md](features.md#camera).
- Runner-up worth testing on real hardware: MA Camera (GPL-3.0).

### D9: Root ✅
- Users can turn it on, it's **off by default**, and it's as secure as we can make it. It's built into our signed build so the bootloader can stay locked, with PIN or fingerprint per grant, time limits, an indicator, a log, and revoke-all. Design in [features.md](features.md#root).

### D10: Sandboxed Google Play, opt-in ✅
- **Why:** it's the only realistic way to get RCS soon, and it helps users who need a particular Google-dependent app.
- **Rules:** nothing Google is installed by default. Setup asks, with **No** as the default, and offers a Private Space "Google box". Details in [sandboxed-google-play.md](sandboxed-google-play.md).

### D11: Messages app 🔀
- **Preferred base:** GrapheneOS Messaging. It's modern, standalone, and will get RCS. **Blocker:** as of 2026-11-08 it has no license file, and most of its code has no license headers.
- **Fallback:** Fossify Messages (GPL-3.0).
- **Requirement:** Matrix built in, starting with SMS sync through your homeserver. Details in [messaging.md](messaging.md).
- **Owner, 2026-12-03:** the default SMS app should be GrapheneOS Messaging; people who want RCS can switch to Google Messages on sandboxed Google Play (D10). **Re-checked the same day:** still no LICENSE file (latest commit 2026-12-02), so it can't go in a ROM we publish yet. Until it's licensed the default stays LineageOS's Messaging (the AOSP app it started from). Switching to Google Messages is Android's own *Default apps → SMS app* choice; nothing extra is needed.

### D12: Repo license: Apache-2.0 ✅
- **Decided 2026-11-08** (switched from AGPL-3.0). It matches AOSP and LineageOS, lets features flow both ways, and includes a patent grant. AGPL's network clause doesn't mean much for a phone OS.
- Relicensing was clean: before the switch, the repo held only the owner's initial commit and planning docs, with no outside contributions.
- **Consequence:** forked upstream code keeps its own license; the kernel stays GPLv2; AGPL code (e.g. Element X) must not be copied in. Details in [licensing.md](licensing.md).

### D13: Public name ✅
- "Android" is a Google trademark, so the name must not contain it. **Renamed from SuperAwesomeMagicalAndroid to SuperAwesomeMagicalMobile on 2026-11-14** (repo `603Madison/SuperAwesomeMagicalMobile`). The internal `sama` / `Sama` code prefix is kept as-is; it doesn't spell out "Android".

### D14: Emulator first ✅
- Every build boots in the emulator and passes the privacy check before it goes near the phone. Rules in [testing-and-safety.md](testing-and-safety.md).

### D15: The owner provides the build VM ✅
- Terabytes of disk and 64 GB of RAM are available. Claude writes and debugs code; the owner flashes and sends back logs.

### D16: GrapheneOS borrowing plan ✅
- Features come in four waves, tied to Phases 2, 3, 4 and 5. Some things are deliberately skipped (e.g. Vanadium for now). Full table and reasoning in [grapheneos-features.md](grapheneos-features.md).
- **Ground rules:** respect the licenses and give credit; never use GrapheneOS's name, branding or servers.

### D17: Security presets ✅
- Three presets: **Relaxed**, **Balanced** (the default) and **Hardened**. Balanced keeps the obstructive features off (duress PIN, scrambled PIN, per-connection MAC, secure spawning and so on). Details in [features.md](features.md#security-presets).

### D18: Bring-your-own AI ✅
- One system-wide provider setting, supporting OpenAI-compatible endpoints and the Anthropic API. Off by default, with per-app permission and an audit log. Details in [features.md](features.md#ai-integration).

### D19: Stock apps ✅
- SuperAwesomeMagical apps where they exist (Weather, Maps, Music, all GPL-3.0). Established FOSS apps for the gaps. List in [features.md](features.md#stock-apps).

### D20: "Satellite as regular LTE" toggle ✅
- **What:** a per-SIM toggle that makes a satellite direct-to-cell connection (e.g. T-Mobile T-Satellite) look and behave like normal LTE: no satellite icon, no app data restrictions, hotspot works.
- **Why:** the owner wants full use of satellite data where the carrier allows it. They report T-Mobile doesn't block it on the network side.
- **Rules:** off by default, labelled experimental. The hiding happens only in the UI and the data rules. **Emergency-call and satellite-SOS logic always sees the real connection type.**
- **Testing:** the Pixel 7 supports LTE band 25. The owner reports that's all T-Mobile requires in practice, so the Pixel 7 is the first test phone. The owner's stock Pixel 9 is the reference. Design in [features.md](features.md#satellite-as-regular-lte).

### D21: "Force-enable backup calling and SMS" toggle ✅
- **What:** a per-SIM toggle that turns on Android's cross-SIM "Backup calling" for carriers that leave it off (e.g. AT&T).
- **Why:** backup calling is Wi-Fi calling over the other SIM's mobile data. Carriers that support Wi-Fi calling should be able to handle it.
- **Rules:** off by default, labelled experimental. **Emergency calls keep normal routing.** Results may depend on Pixel's proprietary IMS service and the carrier's gateway.
- **Texts:** plain SMS should work over it (the same path as texting over Wi-Fi calling). MMS is less certain, because it uses a separate carrier data connection. Design in [features.md](features.md#force-enable-backup-calling-and-sms).

### D22: Android Auto must work ✅
- **Why:** the owner uses Android Auto all the time.
- **How:** Google's Android Auto app needs Play services, so it runs on top of opt-in sandboxed Google Play (D10). We port GrapheneOS's Android Auto support, which runs Android Auto as a normal sandboxed app with a few opt-in permission toggles. Details in [android-auto.md](android-auto.md).
- **Consequence:** users who never opt in to Google apps don't get Google's Android Auto. AARE (D25) is the long-term Google-free route.
- **Updated 2026-11-19:** AARE is now the plan, not the long-term option (D55). Sandboxed Play with Google's Android Auto is the paused, opt-in fallback.

### D23: Sandboxed Play moves up to Phase 4 ✅
- **Why:** Android Auto (D22) and RCS both depend on it. Leaving it near the end would mean months without Android Auto on the owner's daily driver.
- **New order:** 0 Foundations, 1 Emulator, 2 Pixel 7 MVP, 3 Setup and homelab, **4 Sandboxed Play + Android Auto + RCS**, 5 Hardening and root, 6 Neurodivergent UX and the new look, 7 Messages, 8 AI, 9 Communicator. GrapheneOS waves 3 and 4 swapped to match.
- **Until Phase 4:** the owner keeps the Pixel 9 for driving.

### D24: Lexend sets the design language ✅
- **Why:** the owner loves Lexend and wants to standardize on that kind of design.
- **What it means:**
  - rounded shapes, generous spacing, larger default text
  - icons whose stroke weight matches the text (Material Symbols Rounded)
  - no italics; hierarchy through weight and color
  - calm colors and gentle motion
  - a letter-spacing setting built on Lexend's wider variants
- Applies to SystemUI, Settings, the launcher, the lock screen, our apps, and the car screen where possible. Details in [features.md](features.md#design-system-and-theme).

### D25: Car strategy ✅
- **Now:** make Google's Android Auto more useful through our own apps, via the official Car App Library and media/messaging APIs. That covers Music, Messages, Maps, Weather and homelab controls. Google's own Android Auto screen can't be reskinned.
- **Long term:** evaluate AARE, an open-source replacement for the phone side of Android Auto. It's the only route to a full redesign of the car screen. Contribute upstream, and build our own car UI if it matures.
- **Hard line:** we never ship, download, or help extract Google's Android Auto certificates or keys, and our app and docs never point users to them.
- **Clarified 2026-11-19 (owner):** our AARE has a generic **"Phone certificate → Import…"** setting, so a user can use a certificate of their own choosing (Google's or any other) for car connections. That's allowed because we don't distribute it, download it, or say where to get one. Rules for that setting:
  - It's generic: not labelled or built as a "Google key" slot. It also serves open-source head units and self-built setups.
  - AARE's own "download Android Auto's certificate" option is removed, and no key, extraction tool or how-to ships with the ROM or appears in our docs.
  - An imported certificate is never updated by us; replacing an expired one is up to the user.
  - The import screen shows a **"proceed at your own risk"** warning before anything is imported (wording in [android-auto.md](android-auto.md#aare-certificate-import)).

### D26: Trusted networks and auto-VPN ✅
- **What:** users mark networks as trusted or untrusted. On untrusted networks, a WireGuard profile or any VPN app connects automatically, and traffic is blocked until it's up.
- **Why build it into the OS, not just ship an app:** no location permission needed, it works with any VPN app, trust checks are smarter than matching a Wi-Fi name, and DNS and MAC settings can follow the trust state.
- **Defaults (Balanced):** Wi-Fi is untrusted unless marked trusted, and open Wi-Fi is always untrusted. Mobile data is trusted (untrusted in Hardened). The kill switch is on for untrusted networks, always with a one-tap "use without VPN once" escape hatch, so it's never a dead end.
- **Rule:** trust is never based on a Wi-Fi name alone. Phase 3. Design in [features.md](features.md#trusted-networks-and-auto-vpn).

### D27: Build VM is Fedora Server on the EPYC 7313 host ✅
- **Owner's choice.** It runs under Cockpit (libvirt) with `host-passthrough`, 28 vCPUs (1 socket × 28 cores × 1 thread), 48 GiB RAM plus swap.
- **Consequence:** LineageOS's Ubuntu-oriented build docs need translating to Fedora packages, and Cuttlefish may need a container. Details in [testing-and-safety.md](testing-and-safety.md#build-vm-requirements).
- **Update 2026-11-12:** the package translation is avoided by building in a container (D29). The VM ended up with 24 vCPUs, not 28.

### D28: Base branch is `lineage-24.0` (Android 17) ✅
- **Rule applied:** the latest stable LineageOS branch that supports the Pixel 7 (`panther`) at kickoff (Phase 0).
- **Checked 2026-11-12:** the Pixel 7 build guide on the LineageOS wiki uses `lineage-24.0`. Build ID `CP2A.260605.016`.
- **First result:** the unmodified emulator image builds and boots.

### D29: Build inside an Ubuntu container ✅
- **What:** the build runs in an Ubuntu 24.04 container under rootless podman on the Fedora build VM. Scripts and setup are in [`build/`](../build/README.md).
- **Why:** LineageOS only tests its build on Ubuntu. A container keeps the VM on Fedora (D27), needs no `sudo` for build tools, and gives every build machine the same tools.
- **Trade-off:** the build's own `nsjail` sandbox can't nest inside a rootless container, so it's turned off. Builds work without it.

### D31: Aurora theme is the system default ✅
- **What:** the system colours are SuperAwesomeMagical's Aurora theme, matching SuperAwesomeMagicalLinux and the SAM apps: purple primary, green secondary, blue tertiary, over cool slate neutrals. Dark by default. The exact values come from the Linux distro's `tools/schemes.py` ("BRAND").
- **How:** a SystemUI patch (`AuroraTheme`) feeds those palettes into the Material colour engine, so every app that uses dynamic colour matches, and the main colour roles get the brand's exact values. A framework overlay sets Lexend, dark mode and the aurora wallpaper (in every screen-density variant, or LineageOS's own wins). A Settings overlay puts the category icons in aurora-green circles, as in the Linux distro's Settings.
- **Still the user's choice:** the "Wallpaper and style" picker can switch to wallpaper colours or a preset; a new wallpaper doesn't override Aurora on its own.
- **Why:** the owner wants the whole phone UI to feel like SuperAwesomeMagicalLinux, not just share a colour.

### D32: Tinkerer cellular settings forced on for every carrier ✅
- **What:** manual network selection and a fully editable APN list (including the hotspot/DUN APN) are available on every carrier, regardless of the carrier profile.
- **How:** a `CarrierConfigLoader` patch overrides the hide/lock carrier-config keys after the carrier's own values are merged, before explicit runtime overrides. Only what Settings shows and allows changes.
- **Hard line:** no emergency-calling or satellite-SOS behaviour is touched (D20's rule).

### D33: Satellite networks listed in manual network selection ✅
- **What:** satellite networks such as T-Mobile's T-Satellite (PLMN 310830) appear in the network-operator scan, labelled "Satellite", and can be selected by hand.
- **How:** a Settings patch stops filtering satellite PLMNs out of the list and, when the user picks one, applies the same temporary carrier-config overrides NetworkSwitch uses (attach allowed, no entitlement check) so the modem accepts the registration. Overrides are not persistent; a reboot restores the carrier's values.
- **Relation to D20:** D20 hides an *active* satellite connection so it behaves like LTE. D33 is the other direction: making satellite networks *visible and selectable*. They share the carrier-config approach.

### D34: "Hide from apps" for developer mode and mock location ✅
- **What:** a per-app list; apps on it see developer options, USB/wireless debugging and the legacy mock-location switch as off, and get locations without the "mock" flag even when a GPS-emulator app is feeding them.
- **How:** reads in `SettingsProvider` return 0 for those keys to a listed caller; `LocationProviderManager` clears the mock flag on locations delivered to a listed caller. Everyone else sees the truth.
- **Honest caveat:** this defeats casual checks. A determined app has other signals (root checks, timing, SafetyNet/Play Integrity), which we don't try to beat.
- **Settings UI (2026-11-14):** Settings > Security & privacy > More security & privacy > (Privacy) "Hide developer options from apps" is a per-app picker that writes `sama_hide_debug_packages` (was adb-only). Mock location stays Android's built-in feature; we don't add our own location spoofing (owner's choice, 2026-11-14).

### D35: TTL rewrite and per-app root need our own kernel ✅
- **What:** two requested features depend on kernel options the stock GKI kernel doesn't ship:
  - **Hotspot TTL 64/65** (to bypass tethering limits) needs the netfilter HL/TTL *target* (`CONFIG_NETFILTER_XT_TARGET_HL`); the stock kernel has only the match.
  - **Per-app root** needs a kernel root solution (KernelSU is the candidate, D9).
- **Decision:** both wait for our own kernel build (Phase 5). The kernel config fragment is staged in `vendor/sama/kernel/`, and the Settings toggles will say "needs the SuperAwesomeMagical kernel" until then. They can't be tested in the prebuilt-kernel emulator.

### D36: Our own code lives in vendor/sama plus patches ✅
- **What:** everything we add is either a new file under `rom/vendor/sama/` (our product tree) or a patch under `patches/<project>/` against the LineageOS manifest revision. `build/sama-build apply` copies the former in and `git am`s the latter before each build; `build/sama-build export <project>` regenerates a project's patches from a worktree.
- **Why:** keeps our changes reviewable and re-appliable on each LineageOS release, and keeps APKs out of git.

### D37: SAM Network (built-in WireGuard and per-network VPN rules) ✅
- **What:** a built-in app, shown in Settings → Network & internet as "VPN and network rules":
  - **WireGuard profiles**, added by pasting a config or opening a `.conf` file, and editable as text.
  - **Per-app VPN** for each profile: all apps, only chosen apps, or all except chosen apps (WireGuard's `IncludedApplications`/`ExcludedApplications`).
  - **A rule for each network**: mobile data, Wi-Fi, and Wi-Fi exceptions (saved networks with their own rule). A rule is No VPN, a WireGuard profile, or any installed VPN app.
  - **Kill switch** (on by default): on networks that use a VPN, nothing leaves the phone outside it.
- **How:** a persistent, platform-signed system app (`vendor/sama/packages/SamaNetwork`). It drives Android's own always-on VPN setting, so the kill switch is the system's lockdown mode and Settings → VPN shows what's in force. Tunnels use the official WireGuard tunnel library (Apache-2.0) with its userspace backend. Wi-Fi rules match the saved network (name *and* security type), never the name alone (D26's rule).
- **It only undoes what it did:** an always-on VPN the person set by hand stays unless a rule replaces it.
- **Added 2026-11-14:** QR-code import (camera, or a picture of a QR code), a VPN quick settings tile (in the default layout), and a rule per SIM when there are two or more.
- **Changed 2026-11-19 (D51):** sign-in pages no longer pause the VPN. Pausing it turned the kill switch off for every network, which the security review rated High. Now only Android's sign-in page skips the VPN, and a notice points to it.
- **Changed 2026-12-03 (owner's request):** one **Wi-Fi** rule covers every Wi-Fi network, and **Add an exception (+)** picks a saved network to give its own rule (usually No VPN for home). The old screen listed every saved network, each one twice: Android lists a network saved as WPA2 *and* WPA3 once per security type. Those now count as one network, and a rule saved under either name is kept. Adding the first WireGuard profile makes it the Wi-Fi rule, unless a Wi-Fi rule was already picked; existing rules don't change.
- **Added 2026-12-03, the "VPN can't connect" escape hatch:** WireGuard has no "connected" state, so SAM Network watches the tunnel's traffic. When the phone keeps sending and nothing comes back (and there's been no handshake for 3 minutes), a notice says "VPN can't connect on <network>", with **Try again** and **Pause for 1 hour**. Pausing turns the VPN off on *that network only*, needs the phone unlocked (so nobody can do it from the lock screen), and ends by itself; *Turn back on* ends it early. The main screen has the same pause and resume.
- **Fixed 2026-12-23 (found testing on the emulator):** a pause could last up to 1 hour 45 minutes, because Android ran its alarm late, and a restart lost the alarm. It now ends on time, also after a restart, and setting the clock back ends it instead of making it longer.
- **Fixed 2026-12-03 (found testing the escape hatch):** when Android started SAM Network as the always-on VPN, the rules re-applied and restarted the tunnel that was already up, which could close it, leaving the network with no internet under the kill switch. Re-applying the same profile with the same config now does nothing, and a tunnel that stopped counts as "can't connect" right away (notice, Try again).
- **Later:** the kernel WireGuard backend (faster, easier on the battery), the status-bar shield, and the smarter trust checks from D26 (router pinning, the homelab certificate check). *(The trust checks are D92.)*

### D38: A custom MAC address for each saved Wi-Fi network ✅
- **What:** each saved Wi-Fi network gets a "Custom MAC address" setting. When it's set, that network sees exactly that MAC instead of the randomized or device MAC.
- **Why:** the owner asked for it, for example to keep a DHCP reservation or match a device a router already allows.
- **How:** Settings stores the MACs in the global setting `sama_wifi_custom_macs`; the Wi-Fi module (`SamaCustomMacs`) applies one when its network connects. It doesn't have to be locally administered (that's what lets it match a real device), but group and all-zero addresses are refused.

### D39: Restart after staying locked, and a pause on permission prompts ✅
- **Restart when locked** (from GrapheneOS): after 72 hours locked by default (8 to 72 hours, or off, in Settings → Display → Lock screen), the phone restarts, so its data is fully encrypted again until the next unlock. Google ships this through Play services, so we need our own. Phones without a secure lock never restart.
- **Permission prompts** (from GrapheneOS): for one second after a request appears, taps on its buttons are ignored, so an impulsive or accidental tap can't answer it.

### D40: Which of the owner's apps are preinstalled ✅
- **Not preinstalled:** MadsNetwork (the owner doesn't want it in the ROM).
- **Health** ships as its signed GitHub release, never a CI debug build.

### D41: Lock screen clock like SuperAwesomeMagicalLinux's ✅
- **What:** the lock screen clock is Lexend at weight 800 (it was Google Sans Flex at 500). The hours (and colon) are the theme's primary colour (aurora purple) and the minutes its secondary colour (aurora green), in both the big two-line clock and the small one-line clock shown when there are notifications. Over a light wallpaper it uses the light-theme tones. The always-on display stays one calm colour.
- **How:** patches to SystemUI's default clock (`DefaultClockProvider`, `FlexClockController`, `FlexClockViewGroup`, `FlexClockTextView`). The small clock is one piece of text, so it's drawn into a layer and each part is recoloured where there are glyphs; the font animations are untouched.
- **Date line (2026-11-14):** the line under the clock reads "SATURDAY • 14 NOV" like the Linux lock screen (`dddd • d MMM`, capitals, semi-bold) instead of "Sat, Nov 14". Same layout in every language; only the names are translated. Patch: `KeyguardSliceProvider` and its text style.

### D42: Network quick tiles need an unlock on a locked phone ✅
- **What (from GrapheneOS):** on a phone with a PIN, pattern or password, tapping the airplane mode, Wi-Fi, internet, mobile data, Bluetooth or NFC tile on the lock screen asks to unlock first, then does what was tapped. A thief can't cut a stolen phone off the network from the lock screen. Location and Hotspot already worked this way.
- **How:** one check in SystemUI's `QSTileImpl` (the tiles Android 17 uses for these are the classic ones; checked on the running phone).

### D43: Our apps replace LineageOS's ✅
- **What:** the owner's Music and Browser replace LineageOS's Twelve and Jelly, and **Immich** (immich-app/immich, AGPL-3.0, upstream-signed releases) replaces LineageOS's gallery, Glimpse. Owner's request, 2026-11-14.
- **How:** each preinstalled app's module declares the LineageOS app it replaces (Soong `overrides`, generated by `build/fetch-apps`), so the build leaves those out.
- **Licensing:** Immich is shipped unmodified as its own app; `versions.txt` records the exact release and source commit.
- **The other LineageOS apps:** decided in D46.

### D44: The privacy check ✅
- **What:** `build/sama-build privacy` boots a wiped phone, records all of its network traffic while it sits idle (half in the setup wizard, half after setup; 15 minutes by default), and lists every name it looked up, every TLS server name and every outside address. It **fails if anything Google-owned was contacted**. The report is in `logs/privacy-<time>/report.md`.
- **How:** `tcpdump` on every interface inside the phone, started as soon as adb answers (the emulator's own `-tcpdump` only sees its cellular-style link, not Wi-Fi). `build/privacy-report.py` reads the capture with the Python standard library.
- **Rule (D14):** nothing goes to the phone until this passes. Until Phase 2's de-Googling, the failures are the to-do list.

### D45: Replacing the Google endpoints ✅
**TL;DR:** the first privacy check (D44) found five things calling Google and two calling LineageOS. Each now goes to us, to a neutral service, or nowhere. Owner's go-ahead and domain, 2026-11-14.

| What called home | Why | Now |
|---|---|---|
| `connectivitycheck.gstatic.com`, `www.google.com` | "Does this Wi-Fi reach the internet, or need a login page?" | **Our server**, `connectivitycheck.603norton.org`: a Cloudflare Worker on the owner's domain (`infra/connectivitycheck`). No fallbacks. |
| `www.gstatic.com` | Android 17 downloads Google's Certificate Transparency log list | **Through our server**, which passes those five files through. They stay signed by Google and the phone only accepts keys built into it, so the mirror can't change what it trusts. |
| `time.android.com` | Setting the clock | **Cloudflare** (`time.cloudflare.com`), then the **NTP Pool** |
| `remoteprovisioning.googleapis.com` | Remote key provisioning (RKP): attestation certificates for Google's integrity checks | **Off.** Those checks fail on custom ROMs anyway (D5). |
| `stats.lineageos.org` | LineageOS usage statistics, on by default in setup | **Removed**, with its setup switch |
| `download.lineageos.org` | LineageOS's Updater looking for LineageOS builds, which can't install over ours | **Removed.** It returns, pointed at our server, with OTA updates. |
| `8.8.8.8`, `8.8.4.4` (not seen, found in the code) | The hotspot's DNS when the upstream network gives none | **Cloudflare**, `1.1.1.1` and `1.0.0.1`. An empty list would stop the hotspot. |

- **Yours or off:** the network check and the time server can be pointed at a homelab or turned off without a rebuild (global settings `captive_portal_http_url`, `captive_portal_https_url`, `captive_portal_mode`, `ntp_server`, `auto_time`). We changed the built-in *defaults*, not the overlay hooks, because the hooks would win over those settings. The Settings screen for it is D88.
- **How:** patches to `packages/modules/NetworkStack` and `packages/modules/Connectivity` (both build from source here), `config_ntpServers` in SamaFrameworkOverlay, `init.sama.rc` clears `remote_provisioning.hostname` at boot (a product build property would clash with the device's), and patches to `packages/apps/LineageParts`, `packages/apps/SetupWizard` and `vendor/lineage`.
- **The server's setup:** it must answer plain HTTP without redirecting, so the zone's *Always Use HTTPS* must leave this hostname alone. Steps in `infra/connectivitycheck/README.md`.
- **Still open:** A-GPS (SUPL) and GNSS assistance (PSDS) live in the Pixel's vendor config, so they're done with the Pixel 7 build.

### D46: Which LineageOS apps stay ✅
- **Left out (owner's choice, 2026-11-14):** Recorder, Calendar (Etar), Canvas (drawing) and Camelot (PDF viewer). The calendar storage stays, so any calendar app from F-Droid works.
- **Replaced:** Aperture by **Open Camera** (D8), f-droid.org's own build, so F-Droid updates it silently (it's in the update-ownership list).
- **Kept:** AudioFX (equalizer), Profiles, the wallpaper picker, Seedvault (backups) and the rest of the system apps.
- **How:** a patch to `vendor/lineage`'s product config for the four, and Soong `overrides` on Open Camera (`build/fetch-apps`) for Aperture, its lens launcher and AOSP's Camera2.

### D47: Hotspot "Route as phone data" ✅
- **What:** a switch on Hotspot & tethering. When on, tethered traffic leaves the phone looking like the phone's own: TTL (IPv4) and hop limit (IPv6) 64, and the carrier's "tethering not supported" and entitlement checks are skipped. Off by default. Owner's request, 2026-11-14.
- **How:** the tethering module's own eBPF programs (which already run on the hotspot's traffic) set TTL/hop limit to 65 on the way in; forwarding subtracts one, so packets leave at 64 like the phone's own. This needs **no custom kernel** — it supersedes the TTL part of D35 (the netfilter HL target the stock GKI kernel lacks). Traceroute (TTL ≤ 32), multicast, broadcast, IPv6 link-local and neighbour-discovery packets are left alone. Global setting `sama_route_as_phone_data`.
- **Note:** this release's Tethering never uses a separate DUN APN (`checkDunRequired` returns false), so hotspot traffic already uses the phone's own APN.
- **Limit:** the TTL rewrite can't be exercised in the emulator (no second device); it's verified to build and plumb. First real test on the Pixel 7.

### D48: "Bypass satellite data restrictions" ✅
- **What:** a per-SIM, experimental, off-by-default toggle on the mobile network screen. When on, a carrier satellite direct-to-cell connection (carrier roaming NTN, e.g. T-Mobile T-Satellite) is treated like ordinary LTE: apps can use data (not only the carrier's satellite list), the hotspot may use it, and the status bar shows LTE instead of a satellite icon. The network's own limits still apply. Owner's request, 2026-11-14.
- **Safety (hard rule):** only the data-capability and status-bar paths read the toggle. The real satellite state (`ServiceState.isUsingNonTerrestrialNetwork`, `SatelliteController.isInSatelliteModeForCarrierRoaming`, and all emergency / SOS code) is unchanged, so **emergency calling and satellite SOS still see the true connection type**.
- **How:** a helper `SamaSatelliteBypass` (global setting `sama_satellite_as_terrestrial_<subId>`) read in `DataNetwork` (publishes cellular transport, skips the satellite restricted/constrained block), `DataNetworkController` (`isUsingNtnForData()` gates), `CellularNetworkValidator`, `SatelliteController` (UI-notify + suppress the "connected to satellite" notice) and `DisplayInfoController`. Applied live via a settings observer in `DataNetworkController`.
- **Verified** in the emulator with a simulated T-Satellite registration: the toggle flips the status-bar NTN state (`isNtn`, `mCarrierRoamingNtnMode`) while the real `isUsingNonTerrestrialNetwork` stays true. Full app-data use needs a real phone.

### D49: Digital Wellbeing, "with balls" ✅
- **What:** our own screen-time tool (`SamaWellbeing`), since Google's Digital Wellbeing is proprietary and not in AOSP. First slice: per-app allowed-hours schedules, per-app daily time limits, a screen-time dashboard, and a per-app choice of how a blocked app behaves — **hard block, unlock with a PIN, or unlock after a countdown**. Owner's answers, 2026-11-14.
- **Not nagging by default:** the "take a break" friction prompts are a separate switch, **off by default**.
- **Can't undo on impulse:** making a rule stricter applies at once; **relaxing or removing a rule only takes effect after a delay** (default 24 h).
- **How:** a platform-signed system_ext app holding signature-level `SUSPEND_APPS`, `OBSERVE_APP_USAGE` and `PACKAGE_USAGE_STATS`. The engine blocks an app by suspending it with a custom pause dialog; it's driven by schedule-boundary alarms, daily-limit usage observers and a direct-boot `BootReceiver`, so blocks hold from boot. State is JSON in device-protected storage.
- **Verified** in the emulator: an app opened outside its allowed window is paused at boot with "… is outside its allowed hours. Available again at …".
- **Next slice:** app groups, Focus and Bedtime: see D91.
- **Hardened 2026-11-19 (security review):** the "Open with PIN / after a wait" button works (it never opened before); every kind of loosening waits (moving an allowed window, a shorter wait time, a weaker block mode, a shorter delay setting); time comes from the network clock, so changing the phone's clock doesn't open apps; the PIN needs 4+ digits, slows down after 5 wrong tries, and changing it needs the old one; Wellbeing's data can't be wiped with "Clear storage".

### D50: FUTO Keyboard is the standard keyboard ✅
- **What:** FUTO Keyboard (`org.futo.inputmethod.latin`) is preinstalled and replaces LineageOS's keyboard (LatinIME). It has glide typing, offline voice typing and offline predictions. Owner's request, 2026-11-19. Replaces the "evaluate HeliBoard / FlorisBoard" note in features.md.
- **How:** `build/fetch-apps` downloads the newest `keyboard-<version>.apk` from FUTO's GitHub releases and checks its signing certificate against a pinned fingerprint. The module `overrides` LatinIME. FUTO doesn't mark itself as a default keyboard, so a SettingsProvider default (`def_input_method`) makes a new phone start with it enabled and selected; without that, a fresh phone had **no** keyboard.
- **License note:** the FUTO Source First License 1.1 is **not open source**. It allows free, non-commercial redistribution of unmodified copies, so we ship it untouched, keep its notices and payment screens, and never charge for the ROM with it inside. If the ROM is ever sold, or the license changes, revisit this (HeliBoard is the FOSS fallback).

### D51: Android Auto and the sign-in page skip the built-in VPN ✅
- **What:** when SAM Network's VPN is on, wireless Android Auto bypasses it, so the phone can reach the car over the car's own Wi-Fi without erroring out. Android's "Sign in to network" page bypasses it too. Owner's request, 2026-11-19.
- **How:** the apps (`com.google.android.projection.gearhead`, AARE `net.prototux.aare` since 2026-12-02, `com.android.captiveportallogin`) are added to every WireGuard profile's excluded apps (only if installed, since WireGuard fails the tunnel on a missing app) and to the always-on VPN's lockdown allowlist. Installing or removing Android Auto re-applies the rules.
- **Limits:** a VPN *app* (not one of our WireGuard profiles) decides its own excluded apps; we can only add Android Auto to the lockdown allowlist for it.

### D53: How the sandboxed Play port is done ✅
- **What:** GrapheneOS's sandboxed Google Play layer and Android Auto support, ported from their Android 17 branch (same base as ours). Started 2026-11-19 ("Start the port now"). Status and stages: [port/sandboxed-play/README.md](../port/sandboxed-play/README.md).
- **Staged, not built:** the upstream commits sit in `port/sandboxed-play/` with their authors intact, outside `patches/`, so they can't break a build until they compile and pass the tests. They move into `patches/` at stage 6.
- **Names:** internal class names stay as upstream wrote them (simpler rebases, and it credits the source). Everything a user can see is ours: package names (`org.superawesomemagical.gmscompat`), labels and links.
- **No upstream servers:** the compat config is built into the system image and updated with our OTAs. Their app store's update call is removed.
- **Credit:** in [NOTICE](../NOTICE) and each commit's author line.
- **Restarted 2026-12-03 (owner's request, for RCS through Google Messages):** the 64 framework commits rebased cleanly onto our current patches (0001-0020), plus one of ours with our package names. Upstream had no newer compat fixes. The app (MIT) is pinned in `apps/GmsCompat/UPSTREAM` with our patch; `build/build-gmscompat` stages it for the tree. AppSearch needs upstream's small SafeParcel visibility change (in `port/sandboxed-play/packages/modules/AppSearch`). Everything moves into the build after the colour-scheme and VPN release is out.
- **Builds and runs, 2026-12-04:** in the build since panther-20261204-0706's successor; the first compile needed upstream's libcore hooks, two AIDL changes, the ContentProvider redirector, coarse-location and LocationManager hooks, and a few fixups (port/sandboxed-play/README.md). In the emulator, Play services (installed as shell, as people will) runs as an ordinary app and Google Settings opens through Settings → Apps → Sandboxed Google Play.

### D54: Where Google's apps are installed from ✅ (decided 2026-12-03)
- **The question:** the compat layer only lets Play be installed or updated from one "first-party app source", from the shell, or by Play itself (after the first install, Play keeps itself updated).
- **Options:** (a) our own mirror of Google's APKs in our app repo; (b) "bring your own": a small system installer screen that accepts Play, Play services and Android Auto APKs only if they're signed with Google's key. Option (b) avoids redistributing Google's apps.
- **Needed by:** stage 6 of the port.
- **2026-12-03:** the owner restarted the port for RCS through Google Messages ("I gotta have it"). Asked again, recommending (b) in its simplest form: download Google's APKs, install them once with adb (the compat layer always allows the shell), and from then on the Play Store updates them (`gmscompat_play_store_can_install_<package>` defaults to 1 here). The "first-party source" is a reserved name (`org.superawesomemagical.gmsinstaller`) for a later installer screen. **Owner's answer (2026-12-03): "take the recommended path for now, you'll just have to walk me through the process."** So: bring your own APKs, installed once over adb with Claude walking the owner through it; the Play Store updates them after. An installer screen can come later.

### D55: AARE is our car system ✅
- **What:** the owner doesn't want Google software on the phone (2026-11-19). So the plan is now **AARE** (open source, GPL-3.0), preinstalled as a system app, instead of Google's Android Auto.
- **Car audio without root:** AARE's best audio mode (all phone sound to the car, including navigation voice) needs the `MODIFY_AUDIO_ROUTING` permission. On other phones that takes root (a Magisk module that moves it into `/system/priv-app`), Shizuku or `adb root`. We ship it in `/system_ext/priv-app` with a privileged-permission allowlist granting exactly that permission, so it gets the same routing with **no root**. The owner asked for root here (2026-11-19); this gives the same result with a smaller attack surface, since AARE talks to the car's head unit over USB and Wi-Fi, and per-app root (D35) only arrives with our own kernel in Phase 5.
- **Our changes to AARE:** the generic certificate import with its warning (D25), no Google-key download, our design (Lexend, D24) where AARE draws the car screen, and our apps through its car-app host. Our modified source is published, as GPL-3.0 requires; it stays a separate app from our Apache-2.0 code (D12).
- **The catch:** most factory head units only accept Google's certificate. Reports for GM units (2022 Bolt EUV, 2025 Trax) show they reject AARE's own. The owner's **2017 Chevy Volt (MyLink)** is untested: first step is a 10-minute wired test with AARE's own certificate.
- **The sandboxed Play port is paused**, not dropped: stage 1 stays in `port/sandboxed-play/` as an opt-in fallback for people whose cars need Google's Android Auto and who don't want to import a certificate. D54 waits until then.
- **Built 2026-11-19:** AARE 1.5.0 + our patches (`apps/AARE`), built by `build/sama-build aare` and installed in `/system_ext/priv-app`. Checked in the emulator: only `MODIFY_AUDIO_ROUTING` is granted (`CAPTURE_AUDIO_OUTPUT` denied); AARE reports "System audio routing (like Android Auto)"; no download button, and the warning shows before import; AARE's desktop head unit connects and shows our Maps and Music on the car screen. The owner chose to go ahead before the Volt test.
- **Wireless via a smartbox (2026-11-29/12-02):** the owner's car uses a wireless adapter ("smartbox"); AARE reported it couldn't join the adapter's Wi-Fi. Some adapters send a BSSID that isn't their access point's, so a join pinned to it never matches. Our AARE now joins by name when a scan shows the name at another address, and after a pinned join fails it joins that network by name from then on. AARE also skips SAM Network's VPN (D51). Wired is still to be tested.
- **Driving mode (2026-12-03):** AARE's own driving mode (Do Not Disturb "priority only" while connected, put back afterwards; optional auto-reply) needs Do Not Disturb access. New phones grant it to AARE by default (`config_defaultDndAccessPackages`); a phone that updates grants it once from AARE's setup checklist.
- **The owner's car tastes** carry over to AARE: our apps in the car, driving mode on the phone, starting by itself (Bluetooth bootstrap, then Wi-Fi), and the Lexend look in the car, which AARE makes possible.

### D56: Fossify apps as the standard apps ✅
- **What:** Fossify (GPL-3.0, no tracking, one consistent look) replaces LineageOS's Clock (DeskClock), Calculator (ExactCalculator) and Contacts, and adds Calendar and File Manager. Owner's request, 2026-11-26; more Fossify integration may come later.
- **How:** `build/fetch-apps` downloads Fossify's official signed GitHub releases (all signed with one Fossify key, pinned). F-Droid ships the same developer-signed APKs, so F-Droid can update them.
- **Kept:** Android's built-in file picker (DocumentsUI), which apps need to open and save files, and the contacts and calendar databases.
- **Phone: LineageOS's Phone app stays, and Fossify Phone is not added.** The owner wanted exactly one phone app. LineageOS's was audited: it contacts no Google services (its only network use is fetching voicemail from the carrier), and it has visual voicemail built in (OMTP, CVVM, VVM3). Emergency calling is unchanged.
- **Visual voicemail on the owner's carrier (US Mobile "Dark Star", AT&T network via MVNX): not possible for now.** Checked 2026-11-26/27: the stock Pixel 9's Android carrier settings have no visual voicemail values; Google's Pixel carrier files never turn it on for any carrier (7 files turn it off); stock Pixels get the settings from inside Google's Phone app, which we won't reverse-engineer (Google's terms forbid it). US Mobile support (2026-11-27) declined to share the settings for Dark Star, Warp or Light Speed. **What works:** dial-in voicemail (press and hold 1) and the network's "new voicemail" notification. **Revisit** if US Mobile or the open-source community publishes the settings; AOSP's own carrier settings do turn on visual voicemail (CVVM) for T-Mobile itself.

### D57: The Pixel 7 release ✅
- **Keys:** our own release keys (releasekey, platform, shared, media, networkstack, nfc, bluetooth, sdk_sandbox), a 4096-bit key per APEX (made on first use), and a 4096-bit AVB key for every verified-boot image. Stored outside the repo in `~/projects/android/.android-certs`; the owner backs them up offline. They make a bootloader re-lock possible later (Phase 5, rehearsed first; until then the bootloader stays unlocked).
- **De-Googled blobs:** the vendor files come from Google's factory image (CP3A.261005.002.A1, the owner downloaded it under Google's terms), minus Android System Intelligence, Private Compute Services, Now Playing (always-listening music detection) and the "OK Google" hotword apps. The framework services and system roles that pointed at the AI app are cleared. Hardware apps (modem, IMS/VoLTE, eSIM, camera, display, carrier settings) stay; the carrier device-management apps (OMA-DM, Verizon) are a later roadmap item.
- **Known, left alone (2026-12-02):** `com.google.euiccpixel` (Google's updater for the eSIM chip's own software) needs Google services and crashes quietly at each start. Downloading, switching and using eSIM profiles go through `com.google.android.euicc` instead, which runs. It stays in, because removing part of the eSIM stack is riskier than a harmless background crash; the eSIM chip's software just doesn't update on this ROM.
- **How:** `build/sama-build start pixel` (see build/README.md).

### D58: SAM Mock Location ✅
- **What:** a small built-in developer tool (owner's request, 2026-11-28): type or paste coordinates (plain numbers, a `geo:` link or a map link), or share a place to it from a maps app, and tap Start. It feeds that position to the GPS, network and fused location providers once a second until Stop, with a notification while it runs. The owner's usual app refused to run without Google Play services.
- **How:** Android's own mock-location feature only (`LocationManager` test providers). It works only after the user picks it in Developer options → Select mock location app; the app says so and links there. No special permissions, no Google services.
- **With D34:** apps on the "Hide developer options from apps" list don't see that the location is mocked.

### D59: F-Droid repos through fdroid.603norton.org ✅
- **Problem (2026-11-28):** F-Droid 2.0.3 (the newest) checks a repo index with a HEAD request; GitHub Pages answers with `content-encoding: gzip` and no body, and F-Droid fails unpacking it ("Not enough data available, required 10 bytes"). F-Droid's own repo and FUTO's don't compress those answers, so only GitHub Pages repos break.
- **Fix (owner's choice):** a small Cloudflare Worker (`infra/fdroid-proxy`) serves our three repos at `fdroid.603norton.org/<repo>/…`, asking GitHub for uncompressed files and marking its answers no-transform. Only those repos, GET and HEAD only.
- **Presets:** Music, Weather and (new) Health through the proxy, plus FUTO's own repo (`app.futo.org/fdroid/repo`, certificate SHA-256 `39d47869…fa6d6d`) so FUTO Keyboard and Immich can update. F-Droid reads presets only on its first start.

### D60: Automatic security updates ✅
- **What (owner, 2026-11-28):** Android security updates must arrive without Claude Code. Owner's choices: updates are hosted on **GitHub Releases** of the (public) SuperAwesomeMagicalMobile repo; a new build is **published automatically when its tests pass**; the VM may **download Google's Pixel factory images automatically** (the owner accepts Google's terms for this).
- **Pipeline (to build):** a monthly timer on the VM: sync LineageOS → fetch the factory image the Pixel tree asks for (checksum checked) → re-extract blobs → build and sign → emulator boot test and privacy check → create the GitHub release with the OTA zip and update the update list.
- **Phone:** LineageOS's Updater comes back (D45 removed it), pointed at our update list instead of LineageOS's servers; it checks on a schedule and downloads in the background, and installing is one tap.
- **Bug found 2026-12-24, fixed in the build after `panther-20261222-2326`:** the Updater came back without the start-up file that makes its download folder, so phones on any build up to that one see updates but can't download them. They need one sideload ([pixel7-install.md](pixel7-install.md)). The boot test now fails if the folder is missing.
- **Big updates (owner, 2026-11-29):** GitHub refuses release files of 2 GiB or more, and a full Pixel update with SAM Voice and the wallpaper pack is ~2.1 GiB. `build/publish-ota` uploads such an update to the same GitHub release in parts, and the update list points at **ota.603norton.org** (`infra/ota-proxy`), a Cloudflare Worker that serves the parts back to back as one file (with range requests, no logs, nothing stored). Before any phone is told, publish-ota checks the joined file's size and its bytes at the start, across each join and at the end. Smaller updates still come straight from GitHub.

### D61: Mobile data speed limit ✅
- **What (owner, 2026-11-28):** a cap on mobile data speed, to save data. The owner uses 1 Mbps, but everyone picks their own. It covers **downloads and uploads**. Settings → Network & internet → SIMs → *Mobile data speed limit*: Off, 64 kbps, 128, 256, 512 kbps, 1, 1.5, 2, 3, 5, 10, 15, 25, 50 Mbps, or **Custom…**, where you type a speed (`750k`, `1.5m`; 64k to 1000m) and it shows what that means as you type.
- **Scope:** every SIM's mobile data, hotspot included. Wi-Fi isn't affected, and neither is a VPN's own network (its traffic still goes out over mobile data, so it's capped there).
- **How:** the global setting `sama_cellular_rate_limit_bytes_per_second` (-1 = off). ConnectivityService puts tc police filters on each mobile network's interface: one on ingress (Android's own download-limit filter; the stricter of Android's developer limit and ours applies) and one on egress, which we added to tcutils. Hotspot and IPv4-over-IPv6 (clat) uploads are redirected to that interface's egress, so they're capped too. Packets over the cap are dropped, and TCP slows down to match.
- **Why a list plus Custom, not a slider:** a slider can't hit exact values like 1.5 Mbps on a phone screen, and the speeds people want span 64 kbps to 50 Mbps.
- **Known trade-off:** uploads dropped at the cap were already counted in Android's data usage, so usage can read slightly high while capped.

### D62: "Satellite" in Preferred network type ✅
- **What (owner, 2026-11-28):** a *Satellite* choice at the bottom of Preferred network type that makes the phone use only a satellite direct-to-cell network: the carrier's own if its config names one, otherwise T-Mobile's T-Satellite (310830).
- **How:** after a confirmation that says what it means, it picks that network by hand with the same temporary carrier-config overrides as D33. The choice isn't saved, so a **restart ends it** (the overrides end at restart too). Picking another type, or turning automatic network selection back on, also ends it. If no satellite network answers, the phone goes back to automatic and says so.
- **Rules:** emergency-call code is untouched. In manual network selection the modem still uses any network in range for an emergency call (standard phone behaviour). The confirmation says that, and that there's no service with no satellite in view.
- **Incident (2026-11-29) and the fix (2026-12-02):** the owner's test SIM, a Tello eSIM (a T-Mobile MVNO whose plan has no satellite), was pointed at T-Satellite and then switched back. Afterwards the modem stack for that SIM wouldn't search for any network, even after restarts, a network-settings reset and a power-off; the SIM's records, the radio and our settings all checked out. **Tello re-provisioning the eSIM fixed it.** Since then:
  - *Satellite* only appears when the SIM's carrier config lists a satellite network; there's no T-Satellite fallback for other SIMs.
  - In *Choose network*, satellite networks are still labelled, but one the carrier doesn't list can't be picked; a dialog explains why ("Not part of your plan").
  - The saved per-SIM "satellite attach" switch is no longer touched (the old code turned it on and never back off).
- **Notes:** whether a SIM may use T-Satellite is the network's decision (T-Mobile plans, or T-Satellite added to another carrier). D48's *Bypass satellite data restrictions* toggle still decides what apps may do over it. A restart ends it, so *Restart when locked* (D39) ends it too.

### D63: Hotspot "Connected devices" ✅
- **What (owner, 2026-11-28):** the Wi-Fi hotspot screen lists every device using the phone's connection (Wi-Fi hotspot, USB, Bluetooth or Ethernet tethering): the name it gave, its IP address, its MAC address and how it's connected. Tapping one copies its details.
- **How:** a Settings controller listens to TetheringManager's client list (Settings holds NETWORK_SETTINGS, so the MAC addresses are included). A note explains that phones and laptops often use a private MAC per network.

### D64: SAM Voice, offline text-to-speech ✅
- **What (owner, 2026-11-28):** a calm, natural text-to-speech voice for guided meditations, all on the phone. The owner picked **Heart** (warm) and **Nicole** (soft) from samples; Heart is the default at a 0.85× pace, and every voice can be chosen by name.
- **How:** sherpa-onnx's Android TTS engine (Apache-2.0), built from source by `build/build-voice` with our patches (`apps/SamaVoice`), speaking with **Kokoro v1.0** (Apache-2.0 weights). ONNX Runtime is Microsoft's official Android package. The model (about 340 MB) lives in `/product/usr/share/sama-voice/`, not in the APK. No internet permission. It's the phone's only TTS engine, so it's the default.
- **Fixes over upstream:** Kokoro silently skips any word missing from its word list (even "supported", and all digits). The build adds ~220,000 words (misaki's word rules, then espeak-ng's, at build time only) plus a meditation word list, and the engine writes out numbers, times, money and units. Android's speech rate scales the chosen pace instead of replacing it, and Stop interrupts a long reading.
- **Licences:** no GPL code ships (piper-phonemize is left out; espeak-ng only runs at build time).
- **No app icon (owner, 2026-11-29):** the meditations play in an app that uses the system voice, so SAM Voice has no icon in the app list. Its voice and pace screen opens from Settings → Text-to-speech output → the engine's gear.
- **Your own words (2026-12-02):** a list of words and names with how they sound in everyday spelling ("Thich Nhat Hanh" → "tick not hawn"), applied to everything SAM Voice reads, including apps using the system voice. Whole words, any case, longest first. Settings → Text-to-speech output → the engine's gear → *Your own words*, with Listen for each.
- **Loads in the background, keeps quiet (2026-12-24, 2.0.3-sama4, not built yet):** the voice takes seconds to load, and that used to happen where Android expects an instant answer ("SAM Voice isn't responding" on a busy phone). It now loads on its own thread and reading waits for it. The text being read, and unknown words (often names), are no longer written to the system log.

### D65: Fossify Clock defaults ✅
- **What (owner, 2026-11-28):** Clock starts with **notifications allowed** and **battery Unrestricted**, so alarms and timers are reliable. Both stay changeable.
- **How:** a default-permissions file grants POST_NOTIFICATIONS (not fixed). A framework patch adds `config_samaDefaultUnrestrictedBatteryApps` to the *user* battery allowlist once per app (remembered in deviceidle.xml), so it also reaches phones that update, and a later "Restricted" choice sticks. A sysconfig allowlist would have locked it.

### D66: Wallpapers and daily spotlight ✅
- **What (owner, 2026-11-28):** many more wallpapers: SAM "orbs" in many colourways, calm gradients, nature photos, space photos and classic artwork. Plus a **daily spotlight** that picks a new one from the pack each day, **offline** (the owner chose no internet for it).
- **Licence rule:** only public domain or CC0 images (US federal agencies such as NPS, NOAA and NASA; museum open-access collections such as The Met, Art Institute of Chicago and Rijksmuseum), or images we make. "Royalty-free" stock sites forbid repackaging, so none of theirs. Every image is credited.
  - **Unsplash exception:** photos Unsplash published **before its June 2017 licence change** were CC0, and CC0 can't be withdrawn. Use one only after checking an archived copy of its Unsplash page shows the earlier date (the evidence is kept in `wallpaper-sources/licence-evidence/`).
- **Like the owner's Vestrahorn photo (owner, 2026-11-29):** the photo's licence is unknown, so it isn't bundled. No free photo of Vestrahorn with an aurora exists. The two closest free ones are **Þórsmörk aurora reflection** and **Þórsmörk aurora ridge** (Jonatan Pie, CC0, 2017): sharp peaks, green aurora and still water.
- **How:** a SamaWallpapers package that the system wallpaper picker reads (it replaces LineageOS's Backgrounds and carries its designs). The images stay out of git: `build/build-wallpapers` draws the orbs and gradients (`tools/make-wallpaper-pack.py`, our own code) and fits the photos and art listed in `apps/SamaWallpapers/pack.json` (checked by SHA-256). The daily rotation is a job in the same app ("Wallpapers" in the app list), offline, with a choice of collections and home/lock screen.
- **Live wallpapers (owner, 2026-11-28):** four animated ones, drawn by shaders (no images): **Aurora over the mountains** (inspired by the owner's Vestrahorn photo: aurora curtains, a jagged ridge with mist, a pink horizon glow, wet sand reflecting it), **Aurora ribbons**, **Drifting orbs** and **Fluid** (coloured ink that swirls where you touch). Each has an **unlock animation**: the light brightens and the scene settles with SAM Linux's gentle overshoot (650 ms), and it fades in as the screen wakes.
- **Battery:** drawn at a third to half of the screen's resolution and 20 to 30 frames a second, and not at all while hidden or with the screen off. Nothing animates on the always-on display.

### D67: UI overhaul toward SuperAwesomeMagicalLinux ✅
- **What (owner, 2026-11-28):** the phone should feel unique and like SuperAwesomeMagicalLinux. **Lock screen first**, then the shade and quick settings, home screen, and power/volume menus.
- **Motion:** the owner chose **Linux's gentle overshoot** (500 ms, cubic-bezier 0.38, 1.21, 0.22, 1) over "no bounce"; reduce-motion scales it to 0.3×. This replaces the earlier "no bouncy animations" rule.
- **Done so far:** the lock screen (two-tone clock, date line, greeting). Shade and menus (2026-11-29): the power button and Power off in red (Emergency stays the only filled red button, so they can't be confused), the shade's time and date in blue, and "You're all caught up" with a purple double tick in a soft circle. Lock screen (2026-12-02): "You're all caught up" with the tick under the date when there are no notifications (a keyguard slice row, so the notification list's layout, the always-on display and the PIN screen are untouched). The volume and brightness sliders already match (purple fill). Home screen (2026-12-02): themed (single-colour) icons are on until the person turns them off, in SAM green (the theme's secondary colour: green on a dark slate circle in dark mode), and a new **SAM greeting** widget (SAM Home app: "Good morning, Sam" with the name in purple, the date in blue, the next alarm; tap for alarms) sits where Google's search bar was on a new phone's first screen. Phones that update keep their layout; the widget is in the widget list under *SAM*. Dock and app drawer (2026-12-26, compiles; not built or tested on the emulator yet): the dock icons sit on a rounded panel that matches the greeting card, and the drawer's search field (already a pill) has a purple icon with more room around it. The panel is only for phones with the dock at the bottom, and not when the dock has a search bar. One switch in *What's new* turns both off (D103).
- **Design source:** the Linux shell's colour grammar (purple for names and active things, green for icons and fills, blue for the clock, red for power), Lexend Bold headings and Medium body text, and its signature pieces (greeting card, "You're all caught up", SAM shapes). Brand data is carried over; the Linux shell's GPL code is not copied.

### D68: Carrier name of your choosing ✅
- **What (owner, 2026-11-28):** each SIM's page gets **Carrier name**: type anything (the owner's example: "Cingular") and it shows as that SIM's carrier on the lock screen, in the shade and on the mobile data tile. "Use carrier's name" goes back.
- **How:** Settings writes `sama_carrier_name_<subId>`; our CarrierConfigLoader patch applies it as the carrier's display name (`KEY_CARRIER_NAME_OVERRIDE_BOOL`/`KEY_CARRIER_NAME_STRING`) after the carrier's values, then telephony reloads that SIM's settings. An opt/telephony patch (0005) shows the new name at once; before, it waited for the phone to reconnect.
- **Rule:** display only. The network, calls and emergency calling don't change.

### D69: Calm mode, one-tap low stimulation ✅
- **What (2026-12-02, ROADMAP Phase 6):** a *Calm mode* quick settings tile. On: grayscale, calmer motion (animations at 0.3x, the SAM Linux reduce-motion speed), no app badges, no touch sounds or touch vibration. Off: every one of those goes back to exactly what it was before.
- **How:** the SAM Home app (platform-signed) changes Android's own settings (colour correction, animation scales, notification badging, sound effects, haptic feedback) and remembers the previous values. Ringtones, alarms and notification sounds aren't touched (use the volume keys or Do Not Disturb).

### D70: Settings history with undo ✅
- **What (2026-12-02, ROADMAP Phase 6):** *Settings → System → Recent changes* lists the settings changed lately, newest first, in plain words ("Mobile data speed limit: Off → 1 Mbps · 3:12 PM · by Settings"), each with **Undo** (after a confirmation).
- **What's recorded:** only settings people change on purpose: airplane mode, Wi-Fi, Bluetooth, mobile data and roaming, Private DNS, location, Do Not Disturb, Battery Saver, screen timeout, text size, auto-rotate, colour correction, keyboard, touch sounds and vibration, animation speed, developer options and USB debugging, and our own (speed limit, carrier name, satellite bypass, lock screen greeting). Not volume or brightness (they change all the time), and nothing private. The last 200 changes, kept on the phone.
- **How:** Android's settings storage (SettingsProvider) notes each change with the app that made it, writing its small file in the background; every failure is caught so settings keep working. SAM Home reads it through a call that needs the protected-settings permission, and Undo writes the old value back.
- **APNs too (2026-12-23, tested on the emulator 2026-12-24):** adding, changing, deleting, choosing or resetting an APN shows up as "APN: <name>", with what changed.
  - **Undo:** the Settings app puts the APN back itself, because only it kept the old one (the last 50 changes). A deleted APN comes back, and so do your own APNs after "Reset to default".
  - **Private:** the list never shows a user name or password, only that it changed. The old values stay in the Settings app's own storage on the phone.
  - **Emergency:** changes to an APN used for emergency calls are listed, but have no Undo button.

### D71: What's new after an update ✅
- **What (2026-12-02, ROADMAP Phase 6, predictable updates):** after each update, one quiet notification, "Your phone updated", opens a plain-language list of what changed, with the security patch level. Also in Settings → System → *What's new*. A security-only update says just that. A new phone's first start says nothing.
- **How:** the notes are `rom/vendor/sama/packages/SamaHome/res/raw/whats_new.txt` (first line `id: <date>`), written for each release with features in plain words. SAM Home compares the build time after each start; automatic security updates reuse the last notes' id, so they only show the patch level.
- **Rule:** **update `whats_new.txt` (and its id) whenever a release changes something people can see.** New looks also need a switch (D103).

### D72: Reminders that nag until done ✅
- **What (2026-12-02, ROADMAP Phase 6, help with time blindness):** a *Reminders* app (in SAM Home). Type what, pick a time, choose how often to nag (5, 10, 15 or 30 minutes), optionally every day. At the time it rings with **Done** and **Snooze 10 min**; ignored or swiped away, it comes back every few minutes until Done. Daily ones then move to tomorrow.
- **How:** exact alarms (allowed while idle), a high-importance "Reminders" notification channel the person can tune, saved on the phone and set again after a restart; an overdue one rings at once.
- **Visible countdown:** the SAM greeting widget shows the next reminder due within 12 hours with a live countdown ("Take meds in 24:59"), or "Now: Take meds" while it's ringing.

### D73: Notification digest ✅
- **What (2026-12-02, ROADMAP Phase 6, notification batching):** *Settings → Notifications → Notification digest*. Pick apps and delivery times (default 9:00, 13:00, 18:00); their notifications wait quietly and arrive together at the next time. One silent line says how many are waiting and until when.
- **Never held:** calls, alarms, reminders, navigation, transport, ongoing and full-screen notifications, and apps not picked.
- **How:** a notification listener in SAM Home snoozes them with Android's own snooze until the next delivery time; nothing is copied or stored. SAM Home grants itself notification access only while the digest is on, and gives it back when it's switched off.

### D74: SuperAwesomeMagicalLinux's colour schemes ✅
- **What (2026-12-03, ROADMAP Phase 6, "Wallpaper and style" palettes):** *Settings → Display → Colour scheme* offers SAM Linux's eight schemes: SuperAwesomeMagical (the default, purple, green and blue), Aurora, Clear sky, Driftwood, Evergreen, Harbor, Lupine and Maple. Each has light and dark colours; the picker shows four swatches for each, in the current mode.
- **Where it shows:** quick settings, the shade, the lock screen, Settings and every app that follows the system's colours (Material You).
- **How:** `tools/gen-color-schemes.py` turns SAM Linux's scheme files into a table in SystemUI (`SamaColorSchemes.java`, all 29 Material colour roles) and the picker's swatches in SAM Home. SystemUI's theme (`AuroraTheme`, D41) uses the scheme in the secure setting `sama_color_scheme`, and changes it the moment the setting changes. The default scheme is exactly the old Aurora theme.
- **Wallpaper colours:** a scheme only applies to SAM colours. Picking one switches *Wallpaper & style* back from wallpaper colours to SAM colours.
- **Settings history (D70)** records scheme changes, so they can be undone.

### D75: SAM Store, one app store ✅
- **What (owner's request, 2026-12-03):** "an app store that blends F-Droid and Aurora Store together. I'm tired of having 2 app stores." One store, **SAM Store**, replaces F-Droid as the preinstalled store (D7) once it's tested.
- **F-Droid repos by default.** Google Play is **off** until the person turns it on in the store's settings and signs in (their Google account, straight to Google; or anonymous, through Aurora OSS's token dispenser, which the screen says plainly).
- **Tags on every app:** **Open source** when an F-Droid-format repo lists it with its source code; **Closed source** for Play apps that no such repo lists.
- **How:** a fork of the official F-Droid client 2.x (GPL-3.0; Kotlin and Compose; actively maintained), with Google Play through Aurora OSS's `gplayapi` library and sign-in code adapted from Aurora Store (both GPL-3.0). Kept as patches on pinned upstream commits in `apps/SamaStore`, like AARE; the app stays GPL-3.0.
- **Why this base:** F-Droid is already our store and FOSS comes first, so Play is an add-on to it rather than the other way round. Droid-ify was the other candidate, but it's on hold through 2026; Aurora Store's screens all assume Play.
- **Names:** F-Droid's name and logo are trademarks, so the app is SAM Store (`org.superawesomemagical.store`) with our icon. f-droid.org stays the default repo, next to our own.
- **In the ROM (2026-12-05, emulator-tested):** `sama-build store` stages it in `prebuilt-store`, `apply` copies it in, and its module **overrides F-Droid**, so a build without it falls back to F-Droid. It takes F-Droid's place as the install source (`ro.sama.install_sources_allowed`, preinstalled copies only) and as update owner of our repos' preinstalled apps (`sama-store-update-ownership.xml`). It reads the same repo list (`/product/etc/fdroid/additional_repos.json`). The D76 prompt also asks after SAM Store installs apps built with Google's client library, while Play services is installed.
- **Emulator test, 2026-12-05:** SAM Store in `/product/app`, F-Droid gone; install access `allow`; update owner of Music, Weather and Open Camera; first start loads f-droid.org's catalogue; with Play services installed, a SAM Store install of an app with Google's client library got the prompt and a plain app didn't. Privacy check passed.
- **On phones that had F-Droid:** the update removes the preinstalled F-Droid (a self-updated copy stays as an ordinary app; uninstall it). Apps F-Droid installed update from SAM Store; each asks once, then SAM Store owns it. Aurora Store, if installed, can be uninstalled.

### D76: Sandboxed Google Play per app, off by default ✅
- **What (owner's request, 2026-12-03):** "an 'enable sandboxed Google Play' option for any apps, off by default." (For the Wendy's app, and Google Messages.)
- **How it works for people:** with Play services installed, each app has an **Allow Google Play services** switch in its App info, **off** by default. With it off, the app can't see Google's apps at all, so it behaves exactly as on a phone without them: no Google sign-in, push, location or Play Integrity through Play services. Turn it on only for the apps that need it.
- **After a Play Store install:** one quiet notification asks "Let <app> use Google Play services?" with **Allow**. Ignoring it leaves the switch off.
- **How:** a per-app switch on the ported per-app state (`AppSwitch`, `GosPackageState`). Android's app-visibility filter (`AppsFilter`) hides Play services and the Play Store from apps whose switch is off. System apps aren't affected, and Google's own apps that the compat layer knows by their Google signature (Play services, the Play Store, Android Auto, **Google Messages**, ...) can always use them, so RCS needs no extra switch.
- **Done, emulator-tested 2026-12-04:** a test app saw Play services hidden (package and services) with the switch off, and visible with it on. The switch is on Settings' Compose App info page under "Google Play". Hidden Play services also can't be resolved as an instant-app-visible service or started as an activity.


### D77: User builds for the Pixel ✅
- **What (owner, 2026-12-05):** "switch to a user-build now." The Pixel release is built as `user` instead of `userdebug` (`PIXEL_VARIANT` in `build/sama-build`).
- **Why:** Google refused RCS activation with a 24-hour "disabled" config after number verification succeeded. Its device checks can read `ro.build.type`, and a debug build type is one of the two signals that stand out (the other is the unlocked bootloader, which Phase 5 addresses). User builds are also the safer default.
- **What changes for the owner:** no Rooted debugging and no `adb root`; updates go through the Updater (Claude can't install them over adb any more). Wireless debugging as the normal shell user still works. We don't spoof anything to Play services: the hardware's signed key attestation would contradict it.
- **Testing:** the emulator stays `eng` for feature tests and the privacy check (which needs root inside the emulator). `EMU_VARIANT=user` builds the emulator as `user` to check that variant boots before a release.
### D30: View the emulator in a browser on the home network ✅
- **What:** `build/sama-build start view` runs the emulator in a window on a virtual screen (TigerVNC), and noVNC shows that screen as a web page on port 6080. Any device on the home network can open `https://10.151.4.123:6080`. Decided 2026-11-12; HTTPS and one-viewer-at-a-time added 2026-11-19 after the security review.
- **Why:** the owner picked this over an SSH tunnel (safer, but awkward from a phone) and access from anywhere (more setup; can come later through the VPN).
- **Safety:** the page asks for a password, made at random the first time and stored outside the repo in `~/projects/android/.viewer/` (only the owner can read it). Only port 6080 leaves the container; the emulator's own control ports (adb, console, gRPC) stay inside. The firewall opens just that one port.
- **Trade-offs:** VNC passwords are at most 8 characters. Since 2026-11-19 the page and its WebSocket use HTTPS (a self-signed certificate, accepted once per device), so the password and screen can't be sniffed on the network, and only one viewer can be connected at a time. It still must not be forwarded to the internet; off-network access should go through the VPN.
- **Why not Cuttlefish's built-in web viewer:** it would need a second 4-hour build of a different target, and the regular emulator already works.

### D78: Lockable releases and the re-lock procedure ✅
- **What (owner, 2026-12-06):** "let's work on the phase 5 locked bootloader." The re-lock follows [relock.md](relock.md), step by step with Claude, never from memory.
- **Found:** our releases set vbmeta `--flags 3` (LineageOS's gs201 default without `WITH_AVB=true`): verification and dm-verity off. An unlocked phone ignores that; a locked one refuses to boot. Signatures and coverage were otherwise complete (key `c9ab98eb…`, SHA256-RSA4096).
- **Rules:** `WITH_AVB=true` for the Pixel; every release passes `build/verify-avb` (LOCKABLE yes) or isn't published; both A/B slots hold lockable releases before locking; OEM unlocking stays on for at least a month after.

### D80: Fennec is the browser for now ✅
- **What (owner, 2026-12-06):** "SuperAwesomeMagicalBrowser isn't good enough yet. Swap it for Firefox until the browser's problems are worked out."
- **Which Firefox:** Fennec (`org.mozilla.fennec_fdroid`), Firefox as F-Droid builds it from Mozilla's source: same engine, add-ons and Firefox Sync, but without Mozilla's telemetry, the Adjust install tracker and Google's Firebase libraries. Mozilla's own Firefox APK has all three, which goes against the ROM's privacy rules and would trip the privacy check. Mozilla's Firefox can still be installed from SAM Store with Google Play on.
- **How:** `build/fetch-apps` pins F-Droid's arm64-v8a and x86_64 APKs (each its own versionCode and SHA-256, F-Droid's Fennec signer `06665358…`), presigned in `/product`, overriding Jelly. SAM Store updates it from f-droid.org. SuperAwesomeMagicalBrowser is left out of `APPS` (one commented line brings it back).
- **On the owner's phone:** the update removes the built-in SuperAwesomeMagicalBrowser along with its tabs and history (a copy updated as an ordinary app would stay; uninstall it). Fennec becomes the default browser.

### D81: AARE at upstream's calibration merge ✅
- **What (owner, 2026-12-08):** AARE works in the 2017 Volt, but taps land too high: with three options, tapping the bottom one selects the top one, and the bottom edge can't be tapped. Horizontal is fine.
- **Why this fix:** the same offset is upstream's open issue #97 (2022 Bolt EUV, another GM unit, and two Opel IntelliLink units). Upstream's answer is a **touchscreen calibration** tool (PR #172: tap a few targets on the car screen; saved per head unit), merged 2026-11-24 for 1.7.0, after the 1.6.0 tag. It also brings 1.6.0's fix for panels reported in the car's native resolution (#269).
- **How:** `apps/AARE/UPSTREAM` pins commit `52ce9f67` (the merge) with an empty tag, which `build/build-aare` now accepts; versionName `1.6.0.172`, versionCode 10601. Our two patches were rebased onto it (the certificate-download removal re-resolved in all 22 string files). Move to v1.7.0 when it's tagged.
- **Owner's step:** parked, with AARE connected to the car: AARE → Car screen → Touchscreen calibration → Start calibration. Set the visible area from the phone, then touch the 4 targets on the car screen. It is saved for that car.

### D79: Free Wi-Fi spots ✅
- **What (owner's request, 2026-12-06):** like Google Fi, "automatically find, connect, and approve access to Hannaford wifi, or McDonald's wifi. To save data!"
- **How it works for people (Passpoint-style, owner 2026-12-15):** SAM Network → **Free Wi-Fi spots** → one switch, **Join free Wi-Fi automatically**, **off** by default. Switching it on explains plainly what it does and asks once. From then on the phone joins every known spot in range and accepts its terms page with nothing to do. Each spot has its own switch (on) to skip it. **Add a spot** picks from the open Wi-Fi nearby.
- **Known spots:** McDonald's, Starbucks ("Google Starbucks", from Google's announcement), Target ("Target Guest Wi-Fi", Target's help page), Walmart, Dunkin', Chick-fil-A (consistent public reports), plus the public open networks the owner already had saved: AT&T Wi-Fi (attwifi, att-wifi), Wendy's, REI, Breezeline, Wicked Free WiFi (Boston), Mass General Brigham guest. Left out: chains whose page asks for a name or email (Home Depot, Lowe's, Best Buy), names we couldn't confirm (Panera, Hannaford), and **xfinitywifi** (its page needs an Xfinity login, which spots never type; Passpoint is the right fix there).
- **Also try other open Wi-Fi (off by default, its own warning):** with no other Wi-Fi in use, the phone saves the strongest unknown open network nearby (−70 dBm or better) so Android joins it, and handles its page like a spot's. A network whose page asks for details or has no Accept button is forgotten quietly and never tried again; ones not seen for a day are forgotten too. Off by default because anyone can run open Wi-Fi with any name.
- **What it does:** keeps a saved open network for each switched-on spot, so Android joins it in range. When the spot shows a sign-in page, a helper (its own process, bound to that Wi-Fi) loads it off-screen, ticks only boxes about terms or policies (never offers, newsletters or partners), and presses short buttons like Accept, Agree or Connect (never social sign-ins, sign-ups or paid plans), up to 5 pages, until Android sees the Wi-Fi work. A quiet notice says so, or says why not.
- **Safety:** it never types anything: a page that requires details stops it, and Android's own sign-in notice takes over. Anyone can name a network "McDonalds Free WiFi", so the Wi-Fi VPN rule stays in force; SAM Network is exempt from the VPN only so the sign-in page can load (like Android's sign-in app).
- **Later:** "teach once" (record the person's taps on a page the automatic way can't handle, and replay them).

### D82: GSI builds 🏗
- **What (owner, 2026-12-17):** a Generic System Image, so the ROM runs on Treble-capable phones beyond the Pixel 7.
- **How:** `build/sama-build gsi` builds LineageOS's `lineage_gsi_arm64` target into its own `out-gsi` folder (so it stays incremental next to the emulator and Pixel builds). Our framework patches and product packages attach automatically: `lineage_gsi_arm64` inherits LineageOS's `common.mk`, which inherits `vendor/extra/product.mk` → `vendor/sama/config/sama.mk`. No device tree, blobs or kernel needed; the phone keeps its own vendor partition.
- **Result:** `out-gsi/target/product/generic_arm64/system.img`, flashed to an unlocked Treble phone's system partition (`fastboot flash system`), or booted dynamically.
- **Limits:** arm64 A/B-dynamic first (the most common). No verified boot or our own signing on a GSI (the host ROM owns the bootloader); that's Pixel-only. Device-specific features (satellite, hotspot TTL, custom MAC) may not work where the phone's vendor stack differs.

### D83: Messages forks Fossify Messages 🏗
- **What (owner, 2026-12-17):** "RCS is not going to work, let's move forward with our own messaging app" — SMS/MMS now, with Matrix and XMPP support.
- **RCS dropped (updates D11):** the owner abandoned RCS. The sandboxed-Play / Google Messages path is no longer the plan for messaging (it stays available as Android's own *Default apps → SMS app* choice for anyone who wants it, but we don't build toward it). This unblocks the base choice: GrapheneOS Messaging is **still unlicensed** (re-checked 2026-12-17), so we fork **Fossify Messages** (GPL-3.0, the documented fallback) now rather than wait.
- **How:** `apps/SamaMessages` (UPSTREAM pin + patches, like AARE and SAM Store), `build/build-messages` builds it in the AARE jdk21 image into `$SAMA_ROOT/prebuilt-messages`. The applicationId becomes `org.superawesomemagical.messages` via a `-PAPP_ID` Gradle override; the namespace stays `org.fossify.messages` so the generated R class and source imports still resolve. The module overrides LineageOS Messaging.
- **Licensing:** Fossify Messages is GPL-3.0, a separate app, fine beside the Apache-2.0 ROM. Our fork's source is `apps/SamaMessages`. Matrix uses matrix-rust-sdk (Apache-2.0); XMPP backend library TBD (must be Apache/MIT/BSD-compatible or kept as a separate GPL app).
- **Plan:** (1) rebrand fork builds and ships as the SMS/MMS app; (2) Matrix stage 1 (SMS sync to the homeserver); (3) full Matrix in the same inbox; (4) XMPP backend. Details in [messaging.md](messaging.md).
- **Replies from Matrix (2026-12-22):** a separate switch, off by default, because it lets anyone in your Matrix account text from your number. Only plain messages you typed, in rooms the app made. Replies older than an hour aren't sent. A reply is marked handled before sending, so a crash can lose one but never double it. The switch goes back to off every time you sign in, and signing in with a different account forgets the old account's rooms.
- **End-to-end encryption (2026-12-22, sama7):** matrix-rust-sdk's crypto library (`crypto-android`, Apache-2.0) does the cryptography; our own small HTTP code carries its requests. **Verified first:** nothing is copied until the phone and Element have compared emoji. Keys go only to devices the owner verified, and only encrypted messages from those devices can become texts. Phone numbers (room names) and times stay visible to the homeserver.
- **Copies wait instead of getting lost (2026-12-22, sama7):** each copy is saved first and removed once the homeserver has it. Texts that arrive during a pause (identity reset) wait for the next verification; a phone that was never verified keeps no copies.
- **Undo send (2026-12-22):** off by default. Emergency numbers always skip the wait.
- **Late scheduled texts are sent, not deleted (2026-12-26):** Fossify deleted an overdue scheduled text without sending it or saying so. SAM Messages sends it as soon as it can, however late it is.

### D84: GrapheneOS wave-4 hardening ⏸
- **What (owner, 2026-12-17):** "let's start adding these GrapheneOS features." Phase 5 wave 4 (grapheneos-features.md): hardened_malloc first, then the crash reporter, dynamic-code-loading block, zero-on-free, USB-while-locked, and the rest.
- **hardened_malloc plan:** [hardened-malloc.md](hardened-malloc.md). Bring in `external/hardened_malloc` (GrapheneOS, version matched to Android 17 bionic), point bionic's libc at it, raise `vm.max_map_count` to 1048576, boot-test on the emulator **before any phone**. On in Balanced/Hardened, OS-only in Relaxed.
- **Status (2026-12-19): on the backlog (owner).** The first Pixel build bootlooped the Pixel 7 (not published; recovered by sideloading the previous release). **Cause:** the stock Pixel kernel is `CONFIG_ARM64_VA_BITS=39` (512 GiB per process); hardened_malloc's default `CONFIG_CLASS_REGION_SIZE` (32 GiB x 2 x 49 size classes) reserves about 3 TiB, so every 64-bit process failed at start. Its README says the defaults need a 48-bit kernel (GrapheneOS builds its own). The emulator passed because x86_64 gives 128 TiB. The patches are out of the build; the fix plan is in [hardened-malloc.md](hardened-malloc.md#the-39-bit-problem-and-the-fix).
- **First small batch (2026-12-22, being tested):** ported from GrapheneOS, original authors kept in each patch:
  - The **Allow** button in the USB debugging pop-up waits a moment before it can be pressed.
  - SystemUI and the system server clear leftovers (like your PIN) from memory after the phone locks.
  - Wi-Fi and Bluetooth can turn themselves off when nothing is connected. **Off by default**; the switches are ours, in the Wi-Fi and Bluetooth settings.
  - **Network** and **Sensors** get their own permission screens in App info.
    - *Fixed 2026-12-23, not built yet:* the Sensors switch had no effect, because the sensor service never checked it. It does now. Apps installed before the permission existed keep their sensors (one-time step), unless someone said no.
  - Browsers that come with the phone no longer get location without asking.
- **USB while locked (2026-12-22):** we use LineageOS's own Trust setting and change its default to "only when unlocked". Charging always works, and a connection made while unlocked stays up after locking. **Wired Android Auto:** unlock the phone once when you plug it in. Not tested on a real phone yet.
- **Second batch (2026-12-22, tested on the emulator 2026-12-24 except the Wipe PIN, which isn't tested yet):**
  - **SAM Logs** (`rom/vendor/sama/packages/SamaLogs`): our own app in Settings > System. It explains crashes and freezes in plain language and shows the system log. Crash pop-ups get a **Show details** button that opens it. It has no internet permission, so nothing leaves the phone unless you share it yourself. We didn't use GrapheneOS's LogViewer because it has no license file.
  - **Notification forwarding:** one user can send a "you have a notification" note to the user currently on screen. **Off by default**, switched on per user.
  - **Wipe PIN** (GrapheneOS calls it a duress PIN): typing it wherever the phone asks for your PIN erases the phone's keys and eSIMs, then powers it off. **It can't be undone.** Off until you set it up. If it ever matches your real PIN, the real PIN wins. We call it "Wipe PIN" so nobody confuses it with emergency calling, which it doesn't touch.
  - **Fingerprint PIN** (GrapheneOS calls it a second factor PIN): the lock screen asks for a short PIN after your fingerprint. **Off** until you set it, in the fingerprint settings. Your normal PIN or password still works by itself, and the Wipe PIN works here too. We left out GrapheneOS's scrambled keypad because LineageOS already has one.
- **Third batch (2026-12-22, tested on the emulator 2026-12-24):** ported from GrapheneOS with our own wording, original authors kept in each patch:
  - **Storage Scopes:** an app thinks it can see all your files, but sees only its own plus the ones you pick. **Off** until you turn it on for an app.
  - **Contact Scopes:** an app thinks it can see your contacts, but sees only the numbers, emails, people or labels you pick, and can never change them. It also gets an empty SIM card phonebook. **Off** until you turn it on for an app.
  - **Folder names:** apps without a storage permission can no longer read the names of folders that aren't theirs. This one is on for every app. If it breaks something: `adb shell settings put global sama_hide_folder_names 0`.
  - **End session:** the user switcher can sign a user out, which locks away that user's files again.
  - **LTE only:** one more choice in Preferred network type, off unless you pick it. Normal calls then need VoLTE. It only sets the preferred network and doesn't touch emergency calling.
- **Wi-Fi privacy (2026-12-22, tested on the emulator 2026-12-24):** ported from GrapheneOS, with a different default.
  - **New choice for each network:** "New random address every time you connect". The network can't recognize the phone next time. It also asks for a fresh IP address instead of reusing the old one.
  - **The default stays one random address per network.** GrapheneOS's default is a new one each time, but then hotel and cafe Wi-Fi asks you to log in again on every connection.
  - **The phone no longer tells new networks its name** (the "send device name" switch starts off). Networks you already saved keep their setting.
  - A custom MAC address you typed in still wins over all of this.
  - Passpoint networks (sign-in by SIM or profile) don't get the new choice, because Android can't save it for them.
- **Background activity (2026-12-22, was called "What's running in the background", which got cut off; opens and lists apps, parts of Android and sensors on the emulator, real battery numbers need a phone):** our own app, `SamaBackground`, in Settings > Battery.
  - It shows what each app and part of Android did since the last charge: battery with the screen off, time it kept the phone awake, sensors, and background use of the microphone, camera or location.
  - It only reads Android's own records. It has no internet permission and never reads a sensor itself.
  - **Stopping an app happens in Android's own battery page**, one tap away, because that page already knows which apps must not be restricted.
- **Emergency alerts (2026-12-22, tested on the emulator 2026-12-24 with made-up alerts):** ported from GrapheneOS. Every type of alert can be turned off, including presidential alerts. **All of them stay on until you turn them off.** This only covers alerts sent *to* the phone. It doesn't touch emergency calls or satellite SOS.
- **Rule:** every hardening feature passes the emulator boot test, ships alone (not bundled with other risky work), and stays behind the Balanced preset so it can be turned off.

### D86: Carrier config overrides 🏗
- **What (2026-12-22, tested on the emulator 2026-12-24, not on a real SIM yet):** a change to a SIM's carrier settings applies right away, also when you press Undo in Recent changes. The SIM's page gets **"Your changes to this SIM"**, which lists what you changed and puts it back.
- **A short fixed list, not an open editor.** The phone process only accepts the settings on its own list. Today that's the carrier name. (The satellite bypass, D48, has its own code and is on the same reset.)
- **Never on the list:** anything emergency calling or satellite SOS reads. That includes the switches that say whether a carrier has VoLTE or Wi-Fi calling.
- **⏳ Owner question: backup calling (D21).** We planned a switch that forces it on. Android's code shows a catch:
  - When a 911 call finds no cell signal, Android can send it over Wi-Fi calling, and it counts backup calling as Wi-Fi calling (`maybeDialOverWlan` in `EmergencyCallDomainSelector`, for carriers set up that way).
  - So forcing it on can add a 911 route the carrier didn't set up. It's only used after the normal search for a cell network, but the dispatcher may get your saved Wi-Fi calling address instead of where you are.
  - That breaks our rule that overrides never change emergency calls. **Not built until the owner decides:** leave it out, or allow this one exception.

### D87: No carrier remote management on the Pixel 🏗
- **What (2026-12-22, written, not built or tested yet):** Google's Pixel files include apps that let a carrier's server read and change phone settings over the network (OMA-DM). We leave them out.
- **Gone:** Carrier Provisioning Service (`DMService`) with its helpers (`ConnMO`, `DCMO`, `DiagMon`, `OemDmTrigger`), and Verizon's `AppDirectedSMSService`, which hands some texts to an app instead of your inbox. The accounts built into Carrier Provisioning Service are for Sprint, Verizon and US Cellular.
- **Kept, because calling needs it:** Wi-Fi calling setup, eSIM, carrier settings, and the calling service itself. We found nothing in them that uses the removed apps.
- **Small known risk:** a few carriers' settings say VoLTE must be switched on by the carrier first. One of them, Mediacom Mobile (US, runs on Verizon), lists no other way to do that. If VoLTE stays off there, this is the first thing to check. Verizon itself doesn't need it.
- **⏳ Owner question: My Verizon Services.** It's Verizon's own app, so it's junk for everyone else. But it's also where a Verizon customer enters the address used for 911 over Wi-Fi. Removing it could change emergency calling, so it stays until the owner decides.
- **Building:** `sama-build` now pulls the Pixel files out again whenever our list of files changes, not only when Google's image does.
- **Other Pixels (2026-12-24, written, not built yet):** the same apps are left out on the 7 Pro, 8, 9 and 10 families (branch `claude/more-devices-omadm`).

### D88: "Servers this phone uses" 🏗
- **What (2026-12-22; the location service works on the emulator, using your own update server isn't tested yet):** a screen in Settings > Network & internet that says which servers the phone talks to by itself, and lets you pick **ours, yours or off**. Our own app, `SamaServers`.

| Row | Default | Choices |
|---|---|---|
| Internet check | Ours | Ours, yours, off |
| Clock | Cloudflare, then the NTP Pool | That, yours, off |
| Location from Wi-Fi and cell towers | **Off** | BeaconDB, yours, off |
| GPS help (A-GPS) | Off (Android's own switch) | Shown here, changed in Location settings |
| GPS satellite forecasts (Pixel) | Broadcom | Shown only |
| System updates | GitHub and `ota.603norton.org` | Ours, yours (D93) |

- **Your server is tried before it's saved** (internet check and clock). You can save it anyway.
- **Clock off** needed a small patch to `NtpTrustedTime`: the word `off` as the server name means "ask nobody". The mobile network can still set the clock.
- **Network location** is our own code, not microG:
  - It asks only while an app you allowed wants your location, at most every 30 seconds, and not again while the same networks are around.
  - It sends the hardware addresses, signal strength and frequency of nearby Wi-Fi networks. Cell towers only if there are too few networks. **Never network names.**
  - Left out: hidden networks, names ending in `_nomap`, and made-up addresses (mostly phone hotspots). One network alone is never sent.
  - Always https, no redirects, and the server is told not to guess from your internet address.
  - **It never answers emergency location requests,** so emergency calls find the phone exactly as before.
- **GPS fills in when this has no answer** (fixed 2026-12-24, patch 0148). Android uses GPS for "balanced" requests only if the phone has no network location service. Ours is always there but starts switched off, so apps like Fennec waited for a place that never came. Now GPS answers until network location gives a place. Tested on the emulator both ways: off (GPS answers) and on (GPS stops).
- **BeaconDB's own words (read 2026-12-22):** it doesn't record what's asked, but keeps server logs (internet address, time, app name) for 28 days. The screen says so before you turn it on. We send a plain app name with nothing about the ROM.
- **A-GPS** is already off by default. When it's on, it asks the carrier's server, or Google's if the carrier has none. Android sends no SIM number with it, except in an emergency.
- **⏳ Owner question: an A-GPS server of our own.** It would need a server that's always up, and the same setting is used during emergency calls. Not built.
- **Still open: GPS satellite forecasts.** The Pixel's GPS chip downloads them from Broadcom over plain http. It can only be changed when building, by turning it off (GPS starts slower) or pointing it at a mirror we'd have to run.

### D85: Flip companion phone: our apps on the stock OS, not a ROM 🏗
- **What (owner, 2026-12-19):** put our launcher, apps and feature set on the TCL Flip 2 / Dumbphone 2 (the companion phone in the main + mini setup) without wiping it. A full ROM if possible. Everything must work with the D-pad, because there's no touchscreen.
- **No ROM:** the Flip 2's bootloader can't be unlocked (no OEM unlock path), so nothing can be flashed. It's also Android 11 Go with 1 GB of RAM, far below what our build targets. Unless that changes, this phone gets our apps, not our OS.
- **What we do instead:** ordinary apps installed over adb (`build/flip-setup`), with our D-pad-only launcher set as the home screen. Nothing that came with the phone is removed or disabled, and `--restore` puts back the phone's own home screen and texting app.
- **Flip apps** live in `apps/SamaFlip` (a Gradle project, our own code, Apache-2.0, minSdk 30). `build/build-flip` builds them and signs them with a **separate flip key** (`$SAMA_ROOT/flip-keys`, never the ROM's release keys). `build/flip-emulator` is the test phone: stock Android 11, 240x320, no touchscreen, 1 GB of RAM.
- **D-pad rule:** everything we put on the phone must work with D-pad, OK, the soft keys and the number keys alone, with a highlight you can clearly see. Each app is tested on `flip-emulator` with key presses only before it ships.
- **Key helper (2026-12-22):** the phone opens its own app for the mail key before any app sees the press, so catching it needs an accessibility service that filters keys. Ours asks for keys only (it can't read the screen), acts only on taught keys, stores nothing, and does nothing while the phone is locked. Call, end call, numbers, power, volume, D-pad, OK, soft keys, Back and Home can never be taught. Setup asks before turning it on, and `--restore` turns it off.
- **Reminders and app limits (2026-12-22):** both live inside SAM Home. A reminder opens itself when the phone is closed or on the home screen; in another app it stays a banner, because a pop-up would take key presses meant for that app. Limits follow D49 (stricter now, easier a day later; calls and texts never held), but only SAM Home enforces them, and the docs say so.
- **What can't move over:** anything that needs platform signing or our system patches (SAM Wellbeing's app pausing, location spoofing, the telephony/satellite/hotspot changes, system-wide theming).
- **Status (2026-12-19):** SAM Home (flip) built and tested on the emulator with keys only. SAM Messages installs and becomes the texting app, but needs the focus ring and the Commons fix (see [flip2.md](flip2.md#known-problems)) before it's usable without a touchscreen.

### D89: "Protection level" 🏗
- **What (2026-12-22, tested on the emulator 2026-12-24):** the three levels from D17, as our own app `SamaProtection`. It's in Settings > Security & privacy > More security & privacy, and a page of the setup wizard after the screen lock.
- **Levels only change settings that have their own switch elsewhere.** There's no hidden "mode". If your settings match no level, the screen says "Your own mix".
- **Balanced is exactly what the ROM starts with.** If a default changes, `Levels.kt` has to change too.
- **Preview and undo:** picking a level lists each old and new value first. Undo puts back only what that level changed.
- **Only what works today is listed.** hardened_malloc, secure app spawning and dynamic code limits join when the ROM has them. See the table in [features.md](features.md#security-presets).
- **Never automatic:** Wipe PIN (it erases the phone), Fingerprint PIN, and a new Wi-Fi address per connection (that's set for each network).
- **Only the phone's main user** can change the level. Skipping the setup page changes nothing.

### D90: Font picker 🏗
- **What (2026-12-22, tested on the emulator 2026-12-24):** Lexend, Atkinson Hyperlegible, OpenDyslexic or Roboto (D6), in our own app `SamaFonts`. It's in Settings > Display > Font, and a page of the setup wizard after the protection level. Each choice is written in its own font.
- **How:** all four are named families in the system's font list. The system's font service makes the chosen one the default "sans-serif" (`SamaFont.java`). An overlay would miss apps that ask for "sans-serif" by name.
- **Restart:** apps opened afterwards use the new font right away. Things that are already running, like the lock screen, need a restart. The screen says so and has a "Restart now" button.
- **Google's font names (2026-12-23):** setup, fingerprint, battery and many other pages ask for "google-sans" or "variable-…" by name, so they showed Google Sans. Those names now give Lexend, or the font you picked. The Google Sans file is left out of the image.
- **Limits:** web pages, and some apps, read Android's font list themselves, so their default stays Lexend.
- **One font for the whole phone.** Only its main user can change it. Lexend stays the default, and skipping the setup page changes nothing.
- **Files are unchanged from their makers:** Atkinson Hyperlegible Next 2.001 and OpenDyslexic 0.990, both OFL-1.1.
- **Tall fonts:** OpenDyslexic lines are about half again as tall as Lexend's. That cut off the digits on the PIN pad and some buttons and cards. Fixed 2026-12-24 (frameworks/base patch 0147 and our own apps); the fixes still need a full build to confirm.

### D91: Wellbeing groups, Focus and Bedtime 🏗
- **What (2026-12-22, tested on the emulator 2026-12-23):** the second slice of D49, in `SamaWellbeing`.
  - **Groups:** several apps share one time limit, or the same allowed hours.
  - **Focus:** pauses the apps you picked, for 15 minutes to 2 hours or until you end it. It has a quick settings tile.
  - **Bedtime:** pauses the apps you picked during your bedtime hours.
  - **Focus and Bedtime can also** turn on Do Not Disturb and make the screen gray.
- **If several rules cover an app, the strictest one wins.**
- **Never paused by a group, Focus or Bedtime:** the phone and texting apps, alarm apps, Settings, the home screen and emergency info. Alarms ring during their Do Not Disturb.
- **Changing your mind:**
  - Groups and Bedtime follow D49: stricter applies now, looser waits.
  - Focus can be edited freely while it's off. While it's on, it can't be made easier. Ending it early takes the PIN or the wait.
  - "No way in" Focus always has an end time, so it can't lock you out for good.
- **Off until you set it up**, like the rest of Wellbeing.
- **How:** `Planner.kt` makes the decisions without touching Android, so it has its own tests (`tests/`). Do Not Disturb and gray go through Android's own modes, so they show up in Settings > Modes.

### D92: Trusted networks 🏗
- **What (2026-12-23, tested on the emulator, not on a phone yet):** in SAM Network, a saved Wi-Fi network can be marked as **trusted** (home, work). It adds to the rules from D37 and doesn't replace them. No VPN rule changes by itself.
- **Three ways to trust a network:** a one-time notice when you first join one (only if other Wi-Fi uses a VPN), a quick settings tile, and the list in SAM Network. All of them need an unlocked phone.
- **Trust follows the saved network** (name and security type), not just the name. Networks without a password can't be trusted. Forgetting a network in Settings also forgets its trust and its rule.
- **On a trusted network you can choose:** the VPN (off unless you pick one), the kill switch, and Private DNS (don't change it, the network's own, or a provider). Private DNS goes back to what it was when you leave.
- **Two optional checks that it's really your network:**
  - **Routers:** only trust routers you've added. A new one asks first. This stops simple copies only, because a router's address can be faked.
  - **Home check:** a server on the network must answer with the key you confirmed. A copy of your network can't fake that. The server has to be on the local network, and shouldn't be reachable from the internet. A new key on the server means setting the check up again.
- **If a check fails or is still running,** the network gets the same VPN rule as other Wi-Fi. If that rule is "No VPN", a failed check changes only the DNS and the Wi-Fi address.
- **Wi-Fi address:** an optional switch gives the phone a new address each time it joins a network you don't trust. Off by default (D17), because some networks then ask you to sign in again. An address you picked yourself (D38) always wins.
- **Roaming** can have its own rule. Without one it follows mobile data.
- **Existing exceptions with "No VPN"** count as trusted, because that's what they were for. Others don't.
- **Known limit:** when the phone moves to a router that has passed the home check before, trust stays on for the few seconds the check takes to run again. Otherwise the connection would drop in every room of the house.
- **How:** `TrustLogic.kt` makes the decisions without touching Android, so it has its own tests (`tests/`). The home check looks names up with the network's own DNS, so names like `nas.lan` work.
- **Later:** a shield in the status bar, and blocking local network access on networks you don't trust.
- The home check can also come from a homelab profile (D93).

### D93: Homelab profile 🏗
- **What (2026-12-23, tested on the emulator with a file; not yet: scanning, and joining its Wi-Fi):** one QR code or file that sets the phone up for your own servers. It's in SAM Network, and [homelab.md](homelab.md) has the format and the how-to.
- **The phone sets up:** a WireGuard VPN and its rules, your trusted home Wi-Fi with its home check, Private DNS, the network check, clock, location and update servers.
- **Shown for you to finish:** calendar, push, Headscale, AI, backups and Matrix. Those belong to other apps, or have no setting yet.
- **A profile is never trusted by itself,** because anyone can print a QR code. You see every change first (now and new), each with its own switch. It can't be opened by another app, and the page can't be in screenshots.
- **What can't be used is listed, not ignored.** A home check that can't be read drops the whole Wi-Fi part, so a network is never trusted without the check it was meant to have.
- **Plain JSON, not signed or encrypted.** Easy to make by hand, with `tools/homelab-profile.py`, or in a browser with `tools/homelab-profile.html`. The price: a profile with a VPN key in it has to be kept private.
- **Updates from your own server:** a small patch to the Updater reads the address from the global setting `sama_update_server` (https only). Updates still have to carry our signature, so a server can hold them back but can't change them. `tools/mirror-updates.py` keeps the copy.
  - *Tested on the emulator 2026-12-24* with a made-up https server: the list loads, a signed update downloads and verifies, an unsigned one is refused and deleted. It found two bugs, both fixed: the Updater wasn't allowed to reach the home network (Updater patch 0002), and its download folder was missing (D60). Not in a full build yet. The test certificate needed Android's certificate-transparency check turned off, which a public certificate doesn't.
- **The web page (2026-12-25)** is one file without a server part, so your VPN key never leaves your browser. It makes the QR code itself. Tested in Chromium: its codes match those of a second QR program in all 40 sizes, and the phone's own code reads its profiles. *Not tested yet: scanning it with a real phone, and other browsers.*
- **Later:** a page in the setup wizard, and finding the servers from just your domain.

### D94: Setup presets and a step counter 🏗
- **What (2026-12-23; the presets were tested on the emulator 2026-12-24, the step counter not yet):** right after the language, setup asks "How do you want to use this phone?" There are three answers, or Skip.

| | Protection level | Also changes | Setup pages left out |
|---|---|---|---|
| **Just make it work** | Balanced | Nothing | Protection level, font, colors, navigation |
| **Max privacy** | Hardened | Location off, notification text hidden on the lock screen | Protection level |
| **Tinkerer** | Balanced | Developer options and the advanced restart menu on | Protection level |

- **Nothing is marked in advance.** Next only works after you pick a card. Skip keeps our usual settings and shows every page.
- **Changing your mind is safe.** Go back and pick another one: what the first one changed is put back, except settings you changed yourself in between.
- **Tinkerer doesn't turn on USB debugging.** That stays your own choice, because it lets a computer into the phone.
- **Max privacy doesn't touch emergency calls or assisted GPS.** It only sets the ordinary location switch, which the location page then shows as off.
- **Developer options are always turned off again** when you drop Tinkerer. Android 17 tells every app except its own core that they are off, so we can't check whether you changed that one yourself.
- **"Step 3 of 9"** in the corner counts only the pages your phone will really show. Since 2026-12-25 the pages from Android's own Settings (Internet, screen lock) show it too. The total can change when a SIM is found or after you pick a preset.
- **How:** the page is in `SamaProtection`; SetupWizard patch 0004 opens it, leaves pages out and counts. Patch 0005 passes the step to Settings (Settings patch 0046) and makes Back work between two pages from other apps.
- **Waiting:** "Do you need Google apps?" isn't asked yet. Google's apps can only be put on the phone from a computer for now (D54), so a "yes" would lead nowhere.

### D95: The AI provider, its permission, its log and the assistant 🏗
**TL;DR:** you pick one AI in Settings > System > AI. Apps have to ask before they may use it. A list shows exactly what was sent. Off until you set it up (D18).

- **What (2026-12-23, tested on the emulator with our own server; not yet: the log page and a real Anthropic key):** a new app, `SamaAi`, with four parts.
  1. **The provider.** Your own server (anything "OpenAI-compatible": Ollama, OpenWebUI, LibreChat, LM Studio, vLLM) or the Anthropic API. You give an address and a key, and pick a model from the server's own list. AI turns on only after that.
  2. **A permission, "ask your AI".** It's a normal Android permission, so Android's own pop-up asks, and Android's own page takes it back.
  3. **What was sent.** The exact text, the app, the time, the server and the model. It's written *before* sending: if it can't be written, nothing is sent. Kept for 7 days at most, only on the phone. The key is never in it.
  4. **Ask the AI.** A plain chat that can be the phone's assistant (hold the power button). It can't see the screen. It can do a few things on the phone if you turn that on (D105).
- **We never make it the default assistant or change the power button for you.** Two rows open Android's pages for that.
- **Plain http:// only at home:** private addresses, names like `ai.lan`, and Tailscale/Headscale numbers. Everywhere else it must be https, because the key and the questions would be readable.
- **No redirects.** Otherwise a server could send your key and question somewhere else.
- **If the AI declines a question,** the assistant says so and leaves that question out of the rest of the chat. We don't use Anthropic's option to let another model answer instead: you picked the model, so only that one answers.
- **Limits:** two questions at a time for each app, and 200,000 letters for each question.
- **The assistant's standing instructions** ("plain words, short sentences") go along with every question you ask there. You can read and change them.
- **The key** is in the app's own storage, encrypted until you unlock the phone, and left out of backups.
- **Later:** models on the phone itself, and filling in the AI address from a homelab profile (D93).

### D96: Driving mode 🏗
**TL;DR:** when the car connects, the phone goes quiet and dim. What isn't urgent waits out of sight and shows up when you arrive.

- **What (2026-12-23, written, not tested yet):** AARE turns on an Android mode called "Driving" when the car connects, and turns it off when the drive ends. If AARE crashes mid-drive, the mode ends the next time AARE starts.
- **Still comes through:** calls from anyone, alarms, reminders, calendar events, media, texts from starred people, and priority conversations.
- **Your texts still show on the car screen.** They only stay off the phone's screen. Navigation stays visible too.
- **The lock screen** dims the wallpaper, doesn't light up by itself, and says "Quiet while you drive".
- **You can change it.** The mode is in Settings > Modes. AARE never overwrites your changes. The switch in AARE turns it off completely.
- **On by default** where AARE already has Do Not Disturb access: new phones have it, updated phones give it once from AARE's checklist. If you ever used AARE's switch, your choice stays.
- **Why a mode and not our notification digest (D73):** the digest puts notifications away completely, so your texts would disappear from the car screen as well.
- **Also fixed:** the lock screen no longer says "All caught up" while a mode hides notifications, because some may be waiting.
- **Only AARE does this for now.** Google's own Android Auto (in the Play sandbox) doesn't turn it on.
- **How:** AARE patch 0003 and frameworks/base patch 0136.

### D97: Next up on the lock screen 🏗
**TL;DR:** the lock screen tells you what's next and how long you have: "In 25 min: Dentist".

- **What (2026-12-23, tested on the emulator 2026-12-24; the always-on display isn't checked yet):** one calm line under the date, for calendar events and our Reminders app.
- **What it picks, in this order:**
  1. Something that starts within 30 minutes.
  2. An event that's on now: "Until 3:00 PM: Meeting". Events longer than 4 hours don't count, so a work shift doesn't sit there all day.
  3. Something that starts within 2 hours.
  4. The weather, if there is any (D102). Otherwise there's nothing there.
- **Why "in 25 min" and not just the time:** it helps with time blindness. The always-on display shows the start time instead ("2:30 PM: Dentist"), so it stays still.
- **Left out:** all-day events, events you declined, cancelled events and hidden calendars.
- **Private:** names show only if you let the lock screen show sensitive notifications. Otherwise it says "In 25 min: calendar event". Events marked private never show their name. Nobody else can read it: only the system may ask SAM Home, and SAM Home has no internet access.
- **On by default.** Settings > Display > Lock screen > *Greeting and next up* turns it off. The greeting finally has its switch there too.
- **Timers** already show as a notification, so they aren't repeated. **Weather** came later (D102).
- **How:** SAM Home (`NextUp.kt`) reads the calendar and reminders; frameworks/base patch 0137 picks one and draws the line.

### D98: Lock screen clocks, and one page for the look 🏗
**TL;DR:** pick from four clocks. Everything about how the phone looks is now in Settings > Wallpaper & style.

- **What (2026-12-23, tested on the emulator 2026-12-24):** four lock screen clocks.
  1. **Two colors** (the default): Lexend, purple hours and green minutes.
  2. **One color:** the same clock in a single colour, for less going on.
  3. **Easy to read:** Atkinson Hyperlegible, where similar digits look clearly different.
  4. **OpenDyslexic:** heavier at the bottom, so digits don't seem to flip.
- **How thick:** a slider sets the thickness. OpenDyslexic has only one, so it has no slider.
- **Fixed:** the clock ignored the colour you picked for it. Now a picked colour wins over purple and green.
- **One page:** wallpaper and clock, daily wallpaper, colour scheme, font, app icons, dark theme, text size, and the lock screen greeting. Each row opens the page that was already there, so nothing moved.
- **Holding a finger on the home screen** still opens Android's own picker directly.
- **How:** frameworks/base patch 0138 (clocks), SAM Home's `LookActivity` (the page), Settings patch 0037 (opens it, or Android's picker if SAM Home is switched off).

### D99: "What does this do?" on settings pages 🏗
**TL;DR:** tap the question mark at the top of a settings page. It says in plain words what each setting there does.

- **What (2026-12-23, tested on the emulator 2026-12-24):** 131 settings have a text: network, SIM, security, privacy, notifications, sound, screen, battery, app pages and developer options.
- **Each text says** what the setting does, then when you'd want to change it. No jargon.
- **One button, not a line under every switch.** Extra text under every switch makes the pages longer and busier. This way the help is there when you want it.
- **Only settings you can see** on the page are listed. A page with no texts has no button.
- **LineageOS's extra pages too (2026-12-25):** status bar, network traffic monitor, buttons, power menu, LiveDisplay, rotation, Trust and charging. Tested on the emulator, except charging: that page needs hardware the emulator doesn't have.
- **Left out:** our own apps. They already explain themselves on the page.
- **Can be switched off (2026-12-26, compiles, not tested on the emulator yet):** at the bottom of What's new (D103). Settings patch 0050 and LineageParts patch 0004.
- **How:** Settings patch 0038, and LineageParts patch 0003 for the extra pages. The texts are in `res/values/sama_explanations.xml`, and `res/xml/sama_explanations.xml` says which text goes with which setting. To add one, add a line to each.

### D116: Google in its own space 🏗
**TL;DR:** if you want Google's apps but away from everything else, put them in Android's Private Space. It already worked almost completely, so we don't build our own. We fixed what was missing and wrote a [guide](sandboxed-google-play.md#keep-google-in-its-own-space-d116).

- **What already worked** (emulator, 2026-12-26, real Play services and a small test app): Google is invisible to the main side, stops when the space locks with the phone, and is gone when you delete the space. The per-app switch (D76) and the location reroute work in there too.
- **What we fixed:**
  - App info didn't show "Allow Google Play services" for apps in the space, because it looked for Google on the main side.
  - The Sandboxed Google Play page said Google wasn't on the phone, even when it was in the space. It now talks about this side only, and has a button to the Security settings.
  - Android's setup screen for the space told people to make a Google account. Ours says you don't need one.
- **The lock setting stays Android's default:** the space locks with the phone. That's the most private choice, but apps in there get no messages while it's locked. The guide says how to change it.
- **Still about Google accounts:** the setup's "learn more" link opens Google's help page, and one leftover message ("Sign in to an account to use with your private space") wasn't changed. The new texts are English only.
- **Not decided here:** where Google's apps come from. For now you install them from a computer.
- **Not tested yet:** the Play Store, signing in, real apps, a real phone, and the new setup wording on screen. Needs a full build.
- **How:** Settings patch 0049 and GmsCompat patch 0006.

### D109: Finding places without Google 🏗
**TL;DR:** type a town or a ZIP code in an app and it's found. The list is on the phone, so nobody sees what you look for. Street addresses don't work yet.

- **The gap:** Android has a place search for apps, but a Google app does the work. Without Google it found nothing, for example in the weather app.
- **What (2026-12-26, tried on the emulator with the real weather app; not yet: a full build, a real phone):** a small app, SAM Places, answers instead. Apps don't need changes.
- **What it finds:** towns with 1,000 or more people in the US and Canada, and 5,000 or more elsewhere. US ZIP codes, and the first half of Canadian postal codes. "Concord NH", "Paris, France" and "München" all work.
- **The other way round:** apps can ask which town a spot is in. The ZIP code it gives is the nearest one, so it can be wrong near a border.
- **Private:** SAM Places has no internet permission, or any other. Nothing you type is saved or logged.
- **It doesn't guess.** For a street address it finds nothing, instead of the middle of the town.
- **What it costs:** about 9 MB of storage and 15 MB of memory while it's in use. An answer took up to 0.03 seconds on the emulator, and the very first one 1.3 seconds.
- **The list** comes from GeoNames (CC BY 4.0, credited in `NOTICE` and on the phone). It only changes with a system update.
- **⏳ Open question for the owner:** street addresses. A list of all addresses is too big for this. A server could do it, but it would see every address you look for. Options: leave it out (as now), your own server (Nominatim or Photon), or a public one. Map apps like Organic Maps search addresses by themselves, in the maps you download.
- **How:** `SamaPlaces` (`PlaceBook.kt` does the searching, with unit tests). `build/places-data` makes the list.

### D108: Calls on both phones 🏗
**TL;DR:** a call to your main phone also rings on your other phone. Calls you make on the other phone come from the main phone's number. Off until you turn it on.

- **Owner's choice (2026-12-25):** build it into the ROM and SAM Messages right away, without a separate test app, and try it live on the Pixel 7.
- **Why:** living with two phones is easier when people only know one number. Texts already work that way (D83).
- **How it works:** the main phone does the real call, on its own SIM. It passes the sound to the other phone and back. Matrix is only used to ring and to set up the connection. The sound goes straight between your phones, or through your own relay.
- **The first phone to answer gets the call.** The main phone always rings as normal. You can take a call back on the main phone.
- **Private:** only devices you verified on your own Matrix account can ring or answer. The sound is encrypted between your phones. Nothing is recorded.
- **Emergency calls never use this.** They always go straight out from the phone in your hand. Each side checks this by itself.
- **If the connection between your phones breaks,** they try to reconnect. If that fails, the call ends, so nobody is left in a silent call.
- **What it costs:** the main phone has to be on, charged and online. There's a small delay when you talk. SAM Messages gets 6 to 13 MB bigger, for WebRTC.
- **Away from home** you usually need a relay (TURN) server. See [calls-on-both-phones.md](calls-on-both-phones.md).
- **Where:** main phone: Settings > Connected devices > *Calls on both phones*. Both phones: SAM Messages > Settings > Mirror texts to Matrix.
- **Status (2026-12-25):** written. The rules have unit tests. On the emulator, a pretend call reached our service on the main phone's side. **Not tested:** the two phones talking to each other, sound, a full build, a real call.
- **How:** `SamaCalls` (`SharedCallService.kt`, `Bridge.kt`) holds the call and its sound, Dialer patch 0002 shows "on your other phone", and SAM Messages patch 0012 does the rest (`BridgeCore.kt` is the rule).

### D107: Quiet unknown callers 🏗
**TL;DR:** when someone who isn't in your contacts calls, the phone stays quiet. You get a calm notification with "Reply with a text" and "Call back". Off until you turn it on.

- **What (2026-12-25, owner's choice; in a full build on the emulator, tested with pretend calls 2026-12-26; not yet: a real phone):** no ringing, no buzzing, and the screen stays off. The caller hears normal ringing, then voicemail.
- **No AI.** Nobody is recorded, and nothing leaves the phone. The other option was an AI that answers and talks. The owner picked the quiet one.
- **You're still in charge.** You can answer from the notification while it rings.
- **"Reply with a text"** offers four texts you can change. It opens the messages app with the text filled in. You send it.
- **These still ring:** your contacts, numbers you called in the last 30 days (can be turned off), and, if you want, anyone who calls twice within 15 minutes.
- **Emergency calls aren't touched.** Android doesn't screen emergency callbacks it knows about. On top of that, we let every call ring for 24 hours after a call to an emergency number, and while Android's own pause on blocking lasts.
- **When in doubt, it rings:** no permission, no answer in time, a crash, or a phone that hasn't been unlocked since it started.
- **No beep during another call** either: Android skipped the ringtone for a silent call but not the call waiting tone. (Compiled only: the emulator can't do two calls at once.)
- **Where:** Phone app > Settings > *Quiet unknown callers*, and Settings > Notifications.
- **Later:** numbers you texted could ring too. That needs permission to read messages.
- **How:** new app `SamaCalls` (`Ring.kt` is the rule, with unit tests), Dialer patch 0001 for the notifications, Telecomm patch 0001 for the tone.

### D106: Speech to text on the phone itself 🏗
**TL;DR:** tap the microphone in an app, talk, and the words appear. It all happens on the phone. English only for now.

- **The gap:** the keyboard could already type what you say (D50). But the microphone buttons *inside* apps had nothing to talk to, because on other phones Google does that part.
- **What (2026-12-26, in a full build on the emulator, tested with recordings; not yet: a real microphone or a real phone):** SAM Voice (D64) can now listen, too. Apps can use it in two ways: with their own microphone button, or with a "Listening…" card from us that says which app gets the words.
- **Private:** SAM Voice has no internet permission. The sound is only kept in memory while you talk. Neither sound nor words are saved or logged.
- **Apps still need the Microphone permission** to use their own button. With our card they don't, because you see the card and it only gives them the words.
- **It waits for slow talkers:** it stops after 1.6 quiet seconds, not 1. In a test with 150 recordings, 1 second cut off up to 3 of them, and 1.6 seconds cut off none. Apps can ask for a different wait. You can talk for up to 3 minutes.
- **The assistant** has a "Speak" button. Your words land in the question box, so you can check them before you send them.
- **The model:** NVIDIA's Parakeet TDT 110M (CC BY 4.0, so we credit it in `NOTICE` and on the phone). It got 2.6% of the words wrong in 200 recordings of people reading aloud, and 3.1% with noise added. Moonshine base got 3.4% and 4.1%. It also stays silent when nobody talks, while the smallest Moonshine made up words from hiss. This was measured on the build computer, not on a phone.
- **What it costs:** 137 MB of storage. While it listens it can use up to about 700 MB of memory (measured on the build computer), so it runs in its own process and lets go of the memory a minute later. On the emulator it used about 440 MB while listening, and 220 MB a minute later.
- **SAM Voice can see which apps are installed.** It has to: Android checks the asking app's Microphone permission by name. Without this, every normal app was refused (fixed in sama6, not rebuilt yet).
- **Not included:** other languages, and reading commands like "new line".
- **How:** `apps/SamaVoice/patches/0005` and `0006`, with the rules for when someone is done talking in `SpeechEnds.kt` (unit-tested). Two values in `SamaFrameworkOverlay` make SAM Voice the phone's speech recognizer, which also gives it the Microphone permission.

### D105: The assistant can do things on the phone 🏗
**TL;DR:** ask the assistant for a timer, an app or the flashlight, and it does it. It asks you before each thing. Off until you turn it on.

- **What (2026-12-25, in a full build on the emulator, tested with a stand-in AI server 2026-12-26; not yet: a real AI model, a real phone):** eight things: flashlight, timer, alarm, open an app, open a settings page, write a text message, media volume, and the phone's status (date and time, battery, silent or not).
- **It asks each time.** A card says what will happen, with "Don't" and "Do it". For each thing you can pick "Ask me every time", "Do it without asking" or "Never".
- **"Without asking" only counts while you're looking at the chat.** If you switched to something else, it waits and asks.
- **What it can never do:** call anyone, send a message, pay, delete or install things, or change security settings. It can't read your messages, contacts, notifications or screen. For a text message it only opens the messages app with the text filled in. You send it.
- **What the AI finds out:** whether each thing worked. That goes to your AI's server like everything else, so it's in the list of what was sent. It never gets the list of your apps: it says a name, and the phone looks for it.
- **Only our own chat.** Other apps that ask the AI can't do any of this.
- **Limits:** five things at a time, and eight rounds for each question. After that it stops by itself.
- **No accidental taps:** the card closes the keyboard, and its buttons work only after a moment. They don't work while another app covers them.
- **Not every AI model can do this.** The error says so, and what to do about it.
- **About MCP:** the eight things have a name, a description and a list of inputs, the same three parts as a tool in MCP. But today only our own assistant can use them.
- **⏳ Owner decision:** should the phone also be an MCP server, so an AI on your computer or homelab can use it? That means the phone listens for connections on the network, so it isn't built.
- **How:** `SamaAi`: `ActionList.kt` is the list and its checks (with unit tests), `Phone.kt` does the things, `AskActivity.kt` asks you, `ActionsActivity.kt` is the settings page.

### D103: Putting off visual changes 🏗
**TL;DR:** when an update changes how the phone looks, *What's new* has a switch for each change. Turn on "Ask me before the look changes", and new looks wait until you want them.

- **What (2026-12-25, tested on the emulator with a pretend update; not with a real one yet):** *What's new* ends with "How your phone looks": one switch per new look, so you can undo it right there.
- **"Ask me before the look changes"** is off by default. When it's on, new looks stay off after an update, and the update notification says they're waiting.
- **Your choices win.** If you already switched something on or off yourself, an update leaves it alone. A new phone has nothing "new", so it only lists switches that no other page has.
- **Never put off:** fixes and security updates.
- **First two:** the next event or reminder on the lock screen (D97), and the weather there (D102).
- **Third (2026-12-26, compiles, not tested on the emulator yet):** the question mark on settings pages (D99). No other page has this switch, so What's new always shows it.
- **Fourth (2026-12-26, compiles, not tested on the emulator yet):** the dock panel and purple search icon on the home screen (D67). Also only in What's new.
- **Rule:** **a change people see without asking for it needs a Settings.Secure switch and a line in `LookChanges.kt`.** Without that it can't be put off. Changes LineageOS or Android make themselves aren't covered.
- **How:** SAM Home: `LookPlan.kt` decides (with unit tests), `LookChanges.kt` holds the list, `WhatsNewActivity.kt` shows the switches.

### D102: Weather on the lock screen 🏗
**TL;DR:** when no event or reminder is coming up, the "next up" line shows the weather: "54°. Rain from 3 PM".

- **What (2026-12-25):** the same single line as D97. Events and reminders always win, so the lock screen never gets busier.
- **The text** comes from SuperAwesomeMagicalWeather: the temperature now, and its one-sentence summary of what's coming. It's for the place you chose there.
- **Private:** the place's name is never shown, so the line shows even when notifications are hidden. Only the system may ask the weather app. SAM Home still has no internet access.
- **It uses some data:** while this is on, the weather app gets a new forecast about once an hour, like its widget does. Without a place set, it does nothing.
- **Old forecasts disappear** instead of showing wrong weather.
- **On by default.** Settings > Display > Lock screen > *Greeting and next up* > *Weather when nothing is next* turns it off.
- **If the weather app is missing, stuck or crashes,** the line is empty, and events and reminders still work.
- **Tested on the emulator** with a stand-in for the weather app: a new text shows right away, a too-old one goes away, and a stuck app doesn't hold anything up. The always-on display isn't checked yet.
- **The weather app's own side** (`app.northvane.weather.glance`) is written and passed on the emulator 2026-12-26. It isn't released yet. Until a version with it is on the phone, nothing shows.
- **How:** SAM Home (`WeatherGlance.kt`) asks the weather app and adds the text to its list; frameworks/base patch 0149 shows it.

- **SAM Wi-Fi is its own app (2026-12-22):** free Wi-Fi spots (D79) need internet access, and SAM Home promises it has none. It uses Android 11's Wi-Fi suggestions and the same page helper as the Pixel. No VPN rule yet, so the consent screen says plainly that free Wi-Fi isn't private.
- **Pop-ups only act on keys pressed inside them (2026-12-22):** letting go of the key that opened a pop-up used to count as Save or Close.

### D101: Matrix sign-in by browser or QR code 🏗
- **What (owner, 2026-12-25):** the owner uses SSO. On a full-size phone: type the server address, press Continue, sign in in the browser. On the flip phone: scan a QR code to pair. The server is Tuwunel.
- **Browser:** Matrix's own SSO sign-in (`m.login.sso`), which most homeservers have. The page opens in the browser, never inside the app, so the app can't see the password.
- **QR code:** the OAuth device grant (RFC 8628). The flip shows the code and the other phone approves it. This isn't Element's own "Link new device" QR code, because that one needs the new phone to have a camera or a much bigger protocol. The two phones still have to be verified by emoji afterwards.
- **Only what the server offers is shown.** If QR pairing isn't offered, the app says so.
- **Tuwunel 2.1.1:** it refuses to register an app that can only pair. So the app also lists a return address on the phone itself (`http://127.0.0.1/`), which pairing never uses.
- **Tokens:** sign-ins made by QR code run out and are renewed by the app, one at a time, because a server may treat an old renewal token as stolen and sign the phone out. Signing out also ends the sign-in on the server.
- **Accepted risk:** another app on the phone could claim the browser's return link and catch the one-time code in it. The code works once, for two minutes, and a random value makes sure we only accept a sign-in we started. A thief would still get no texts, because an unverified device is never sent keys.

### D110: Push for SAM Messages ⏳
**TL;DR:** push through ntfy can't replace the open connection for what SAM Messages does today. The app stays as it is until you choose.

- **The idea:** instead of SAM Messages keeping its own connection open, the homeserver would wake it through your ntfy server.
- **Why it doesn't work:** a homeserver never sends a push for something your own account did. Your replies from Element, and both ends of a call between your phones, are all your own account. Call signals never cause a push at all.
- **Checked (2026-12-26)** on Tuwunel 2.1.1 with a stand-in for ntfy, and in Tuwunel's code: a message from *another* account sent a push. One from your own account, and a call signal, didn't. Turning on Tuwunel's "push everything" setting changed nothing. (Tuwunel sometimes sends a bare unread count after your own message, but not every time, so it can't be used.)
- **Battery:** the ntfy app keeps a connection open too. Push only saves battery if other apps on the phone also use ntfy.
- **What a push shows:** the room, the message's ID, the unread count and the time, but not the text. The ntfy server sees that.
- **⏳ Question for the owner:**
  1. **Leave it (recommended).** Add push together with stage 2, where messages come from other people and push does work.
  2. **Give the phone its own Matrix account.** Your Element replies would then cause a push. It needs a second account on your server and new rooms, and that account can read your texts. Calls still need the open connection.
  3. **Let the phones wake each other for calls:** the phone that starts the call pings your ntfy server itself. It does nothing for replies from Element.
- **If push is added later:** by default Tuwunel refuses to send pushes to a private address like 192.168.x.x. An ntfy server at home needs an exception in Tuwunel's `ip_range_denylist`.

### D117: Verifying SAM Messages, and approving devices from it 🏗
- **Problem (owner, 2026-12-27):** SAM Messages couldn't be verified. Element on the computer showed "Verification failed" every time. Element X can't approve new devices, so only Element on the computer could.
- **Likely causes (no phone log yet):** (1) "Verify session" pressed in Element only worked while the phone's verify screen was open: nothing listened in the background. (2) The phone asked *all* your devices at once. The library ends the whole request if any one device turns it down, so Element X could end it before the computer accepted.
- **Done (Messages patch 0016):**
  - **Pick the device** to compare emoji with (a request to that device only), or "Ask all my devices" as before.
  - **Recovery key:** type the key Element showed when you set up recovery. It unlocks your account's signing keys (Matrix secret storage, `m.secret_storage.v1.aes-hmac-sha2`), checked against the identity your account publishes, and the phone vouches for itself. The key isn't saved. Tested against values made independently with Python's `cryptography`.
  - **Background:** while the phone waits to be verified it keeps a connection open, so "Verify session" in Element shows a notification on the phone.
  - **Approve my new devices** (switch, on by default): once the phone has the signing key (from the recovery key, or sent by Element after verifying; it asks again hourly), a new device's request shows "Approve …?". Matching emoji makes your account vouch for it, and the phone then answers its request for the backup key.
- **Logging:** every step logs under the `SamaMatrix` tag, so the next failure can be read with `adb logcat -s SamaMatrix`.

### D118: Texts on both phones, clearer copies in Element, flip call fixes 🏗
- **Owner (2026-12-27):** both phones run SAM Messages, but texts didn't show on the flip at all. In Element every copy looked written by the owner. Closing the flip during a call didn't hang up, and the call was then hard to find, so it had to be ended on the Pixel.
- **Texts on the other phone (Messages patch 0019):** new switch **Texts from my main phone**, for the flip. It reads the Pixel's encrypted copies and puts them in the flip's own inbox (received ones notify). What you type on the flip goes into Matrix, and the Pixel sends it from the main number. The flip's own number is never used, and the flip copies none of its own texts. A new conversation from the flip starts its own room, carrying the number (`org.superawesomemagical.to`), and the Pixel takes that room on. Replies typed in Element show on the flip as sent. **Not yet:** group texts and pictures, which the flip refuses to send rather than use its own number. Only texts from when the switch is on, no history. The two switches ("send replies" and "show texts") turn each other off.
- **Copies in Element (patch 0017):** "Name: text" for received texts (the number if not a contact) and "You: text" for sent ones, name in bold. Each copy also carries the plain text, sender and time for the flip. A proper per-contact look needs a server-side bridge (an appservice with an account per contact). Not planned.
- **Flip calls (patch 0018):** the call service watches for the lid for the whole call. The phone reporting its keys as hidden counts, and so does the screen going off while the call screen shows. A screen that only times out elsewhere doesn't hang up. Opening **Main number** or Messages during a call goes back to it. Logged under `SamaBridge`.
- **Later the same day (patches 0020–0025):** the left soft key opens the main menu on keypad phones. Reactions show as a small badge on the message, from either phone and in Element. A bridged call is now a real Android (Telecom) call, because the TCL's red key otherwise just goes to the home screen. The caller also shows on the flip's outer screen.
- **Tried on the owner's phones (2026-12-27):** the red key and closing the phone both hang up, and the outer screen shows the caller. Ships as sama14.

### D119: Apps that nag about Google Play services 🏗
**TL;DR:** some apps keep saying they "won't run without Google Play services", even when they work fine. The phone now asks you once per app, and the app's own message no longer shows.

- **Why (owner, 2026-12-31):** Fidelity's message "pops up constantly", and Fidelity works fine. "Let's just have it ask once and not nag after that."
- **If Google Play is on the phone but off for the app:** one notification, "Let Fidelity use Google Play services?", with **Allow**. Swipe it away and it never comes back. The switch stays in App info (D76).
- **If Google Play isn't on the phone:** nothing shows, because there's nothing to allow.
- **If the app may use Google Play:** nothing changes. Google's messages, for example about an old version, still show.
- **How it's recognized:** Google's library posts it in its own notification category, `com.google.android.gms.availability`. We checked this in the Wendy's app. An app that puts the message in a category of its own isn't caught, and neither is a message inside the app.
- **How:** frameworks/base patch 0157 (`SamaMissingPlayNotice`) drops it and tells our Google Play app, which asks (GmsCompat patch 0007).
- **Status:** written. The system part was compiled by hand, the question wasn't. Not tried on the emulator or a phone yet.

### D121: Less delay in calls on both phones 🏗
- **Owner (2026-12-31):** the main number feature has a significant delay in the audio. "It feels like talking on an iridium phone right now lol."
- **Not the relay:** the server has none, so the phones talked straight to each other. That points at the phones themselves.
- **Found by reading the code, not measured yet:**
  - The Pixel's sound into the real call used Android's standard buffer, and we kept it full. Now 40 ms, or the least Android allows (`CallSound.kt`).
  - Two queues between SAM Messages and Calls could stay 120 ms behind for a whole call. Now 60 ms at most.
  - The other phone's speaker used the ordinary, slower way. Now WebRTC's low-latency mode.
  - Wi-Fi was free to doze between packets. Now both phones ask it not to. On the Pixel, Android may ignore that while the screen is off.
  - After a hiccup, WebRTC now catches up faster.
- **Can't be removed:** the phone network's own delay, and the hop between your phones. A call through two phones is always a little later than a normal one.
- **The price:** less waiting sound means less room for hiccups. If it crackles, `TRACK_MS`, `LATE` and `MAX_FRAMES` are the numbers to raise.
- **Measure it:** `adb logcat -s SamaBridge SamaCalls` during a call. Every 10 seconds SamaBridge says where the delay is.
- **How:** Messages patch 0026 (sama15) on both phones, and `SamaCalls` on the Pixel.
- **Status:** not built or tried yet.

### D120: Aurora pictures on the flip's home screen 🏗
- **Owner (2026-12-31):** "let me set an aurora on home screen as a background! maybe add one that looks good OOB".
- **What:** four aurora photos, or plain, in SAM Home settings. The hot spring one is the default: purple and green like the rest of SAM. All are public domain or CC0 (`apps/SamaFlip/home/BACKGROUND-CREDITS.md`).
- **Readable:** `tools/make-flip-backgrounds.py` dims only what's bright behind the text, and stops if any text drops below WCAG AA (4.5:1).
- **Only the home screen.** Lists keep a plain background.
- **Status:** SAM Home 0.6.0. Not built or tried on the phone yet.

### D123: Typing a number on the flip opens Main number 🏗
- **Owner (2026-12-31):** typing a number on the home screen opens the phone's own dialer, "but i really want it to open the main number dialer, or at least give me a choice".
- **What:** it opens Main number when calls are shared between the phones. SAM Home settings → *Typing a number* has Main number, This phone, or Ask each time. Codes with * or # always go to this phone. The green key still opens the phone's own dialer.
- **Emergency numbers:** the moment one is typed in Main number, the phone's own dialer takes over with the number filled in. So 911 takes the same keys as before: the number, then Call. SAM Home only prefers Main number with a SAM Messages that does this (sama15).
- **Mail key:** on a rooted flip, `flip-setup` now offers to free it with `flip-mailkey` (owner, 2026-12-31: using Magisk is fine). `flip-mailkey --report` writes down what the phone does with the key, for if it still opens the wrong app.
- **Updates:** SAM Store on the flip reads our combined repo (D122), so SAM Home, Store, Wi-Fi and Messages can update without a cable.
- **Status:** SAM Home 0.6.0. Not built or tried yet.
