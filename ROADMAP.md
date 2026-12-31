# Roadmap

> **Status:** Phase 1 done; Phase 2 in progress. The emulator build has our look, apps and network features, and since 2026-11-14 it **passes the privacy check** (no Google contact). Next: deploy the network-check server, then the Pixel 7 build. Build scripts are in [`build/`](build/). Security review done 2026-11-19 ([results](docs/security-review-2026-11-19.md)). Last updated 2026-11-19.
> This file is the map. The details live in [`docs/`](docs/). Decisions live in [`docs/DECISIONS.md`](docs/DECISIONS.md).

## The vision in one breath

A **de-Googled, FOSS-first ROM built on LineageOS** that is:

- **Private by default.** No Google anything unless you opt in.
- **Easy for autistic and ADHD brains out of the box.** It's calm, predictable, uses plain language, and lets you undo things.
- **Good-looking and cohesive,** with its own design language across the launcher, lock screen, apps and car screen.
- **Deeply customizable,** including the cellular settings carriers usually hide.
- **Homelab-native.** One QR code connects the phone to your own servers, and your VPN turns on by itself on networks you don't trust.
- **Bring-your-own AI.** Use the Claude API, LibreChat, OpenWebUI, Ollama, or nothing at all.
- **Hardened with ideas borrowed from GrapheneOS,** with the obstructive parts off by default.
- **Android Auto works** for people who opt in to sandboxed Google Play.

## How to read this

- Phases are roughly in order. Each has a **goal**, a **"done when"** line, and a checklist.
- **App work can run alongside the ROM phases.** Messages, Camera, the AI app and our Android Auto support are normal Android apps that can be built and tested on any phone or emulator without flashing a ROM. See [Parallel track](#parallel-track-apps).
- 🔒 marks features borrowed from GrapheneOS. The full plan is in [`docs/grapheneos-features.md`](docs/grapheneos-features.md).
- "Default" always means the **Balanced** security preset. See [Security presets](docs/features.md#security-presets).

---

## Phase 0: Foundations (before any code)

**Goal:** make the decisions that are expensive to change later, and get the build machine ready.
**Done when:** the build VM is up and every "pending" decision below is settled.

- [x] Confirm the repo license: **Apache-2.0** (switched 2026-11-08); see [`docs/licensing.md`](docs/licensing.md).
- [x] Pick a public name without "Android" (a Google trademark): **SuperAwesomeMagicalMobile** (renamed 2026-11-14), D13.
- [x] Provision the build VM (done 2026-11-12: 24 vCPUs, 48 GiB RAM + 32 GB swap, 500 GB disk; enough for one source tree and the emulator target, with about 210 GB to spare); requirements are in [`docs/testing-and-safety.md`](docs/testing-and-safety.md#build-vm-requirements):
  - x86_64 with nested virtualization (KVM inside the VM)
  - 1–2 TB disk
  - 64 GB RAM
  - Fedora Server (the owner's choice) or Ubuntu LTS. The owner's VM settings are in the doc above.
- [x] Choose the LineageOS branch: the latest stable branch that supports the Pixel 7 (`panther`) at kickoff. **`lineage-24.0` (Android 17)**, D28.
- [x] Generate release signing keys and verified-boot (AVB) keys (2026-11-20, D57). **Owner: back them up offline.** Losing these keys means users can't get updates.
- [ ] Open an issue asking GrapheneOS to add a license to their Messaging app. This blocks Phase 7's preferred path; see [`docs/messaging.md`](docs/messaging.md).
- [ ] Decide which of your other repos belong in the ROM (e.g. NetworkSwitch?).

## Phase 1: Emulator bring-up ✅

**Goal:** an unmodified LineageOS emulator image builds and boots in the VM, plus the automated checks we'll run on every build after this.
**Done when:** you can open the emulator from your browser, and `privacy-check` produces a report.

- [x] Sync the LineageOS source and build its emulator / virtual-device target unmodified. Target: `breakfast sdk_phone_x86_64 eng` (product `lineage_sdk_phone_x86_64`, output in `out/target/product/emu64x`).
- [x] Get it booting. The classic Android Emulator boots it to the setup wizard in about a minute. Cuttlefish is deferred: the regular emulator already works, including in the browser (below).
- [x] Write the build scripts: one command to sync, build, and boot. `build/sama-build start all`; see [`build/README.md`](build/README.md).
- [x] Write the boot smoke test: boot, wait for the home screen, take screenshots, collect logs. `build/sama-build boot`.
- [x] Write the **privacy check:** boot the image, capture all network traffic, and **fail if it contacts any Google domain**. This turns "de-Googled" into a tested fact. `build/sama-build privacy` (D44).
- [x] Set up remote viewing so you can poke at builds before anything touches the phone. `build/sama-build start view`, then open `http://10.151.4.123:6080` from any device at home (password protected, D30).

## Phase 2: Pixel 7 MVP, the de-Googled base

**Goal:** the first build you can actually use: de-Googled, Lexend, F-Droid, tinkerable cellular settings, and quick security wins.
**Done when:** it passes the privacy check in the emulator, then runs as your Pixel 7's daily driver for a week. Android Auto only arrives in Phase 4, so keep the Pixel 9 for driving until then.

**Product setup**
- [ ] Create our product/vendor config: overlays, default apps, build flags.
- [x] Set up OTA update signing and an update server. Use LineageOS's Updater, pointed at our update list on GitHub Releases, built, tested and published automatically every month (D57, D60). *Still to come: the first automatic publish, and a mirror you can self-host.*

**De-Googling** (details in [`docs/features.md`](docs/features.md#de-googling))
- [ ] Replace the remaining Google endpoints. Each is configurable as *ours / yours / off* (D45):
  - [x] captive-portal check: our server, `connectivitycheck.603norton.org` (deploy: [`infra/connectivitycheck`](infra/connectivitycheck/README.md))
  - [x] Certificate Transparency log list: through the same server
  - [x] network time: Cloudflare, then the NTP Pool (🔒 authenticated time: later)
  - [x] remote key provisioning: off
  - [x] LineageOS's stats and Updater: removed
  - [~] A-GPS / SUPL: off unless you turn it on, and the new screen says who it asks (D88). *A server of ours: ⏳ owner.*
  - [ ] GNSS assistance data (PSDS): the Pixel's GPS chip fetches it from Broadcom by itself. Needs a mirror we run, or off at build time (D88).
  - [x] DNS fallback: the hotspot uses Cloudflare's DNS when the upstream gives none (was Google's)
  - [~] A Settings screen for *ours / yours / off*: **Servers this phone uses** (D88). *Tested on the emulator 2026-12-23: the internet check and the clock work. A-GPS needs a real phone.*
- [~] Network location through BeaconDB, or a server you run. Off until you turn it on (D88). *Android never found our location service (wrong name in its manifest); fixed 2026-12-23. Tested on the emulator with a patched app: the phone asks BeaconDB and gets an answer. 2026-12-24: with a made-up server (the test app allowed http), the place it sent reached the asking app, and the request held only the cell tower. Needs a real phone to see a real place, and to try it with Wi-Fi networks around.*

**Look and feel** (details in [`docs/features.md`](docs/features.md#design-system-and-theme))
- [x] Make Lexend the default system font. (Alternatives Atkinson Hyperlegible / OpenDyslexic: later, in the font picker.)
- [x] Lay the design system foundation: the Aurora theme (SuperAwesomeMagicalLinux's purple/green over slate), dark by default, applied system-wide through SystemUI (D31). Type scale, shapes and icon style: ongoing.

**Apps** (list in [`docs/features.md`](docs/features.md#stock-apps))
- [x] F-Droid as the default store, with the F-Droid Privileged Extension so updates install without prompts.
- [x] Pre-add our own F-Droid repos for the SuperAwesomeMagical apps.
- [~] **SAM Store (D75):** one store instead of F-Droid + Aurora Store. F-Droid repos by default, Google Play opt-in, and an Open source / Closed source tag on every app. Fork of the F-Droid client 2.x with Aurora's Play library. *Started 2026-12-03: name and icon, the tags, Play search, details and install (`apps/SamaStore`, `build/build-store`). Play app updates done. Replaces F-Droid in the ROM (2026-12-05, emulator-tested; in the next release). To come: optional Google sign-in.*
- [x] Pre-install the SuperAwesomeMagical apps from the owner's GitHub (Music, Weather, Maps, Fitness, Email, Browser, MadsNetwork). Open Camera replaces Aperture; Recorder, Calendar, Canvas and the PDF viewer are left out (D46).
- [x] FUTO Keyboard is the standard keyboard, replacing LineageOS's (D50).

**Cellular tinkering** (details in [`docs/features.md`](docs/features.md#cellular-tinkering))
- [x] Manual network selection is always visible, on every carrier (D32).
- [x] The APN editor is fully unlocked on every carrier: add or edit any APN, including the hotspot (DUN) APN (D32). The emergency APN (and IMS, where the carrier locks it) stays read-only so emergency calls can't break.
- [x] **Hotspot "Route as phone data"**: tethered traffic leaves at TTL 64 like the phone's own and skips the carrier's tethering checks, with no custom kernel (D47). Real TTL test on the Pixel 7.
- [x] **Mobile data speed limit** for downloads and uploads: 64 kbps to 50 Mbps, or type your own (D61).
- [x] **"Satellite" in Preferred network type**: use only a satellite network such as T-Satellite, until restart (D62).
- [x] 🔒 LTE-only mode: "LTE only (calls need VoLTE)" in Preferred network type. Tested in the emulator (2026-12-23): voice and data stay up, and an emergency call still connects and does not change the setting. The names in the list were wrong and are fixed in Settings 0043 (that fix still needs a build). Real network test on the Pixel 7 to come.
- [~] 🔒 Strip carrier provisioning and remote-management (OMA-DM) junk. *(Written 2026-12-22, not built or tested yet. The emulator can't show this one, it needs a Pixel build. My Verizon Services stays until the owner decides, D87.)*
- [~] A per-SIM carrier config override engine (D86). *Tested on the emulator 2026-12-24 with the carrier name; not on a real SIM yet: changes apply right away (also after Undo), and "Your changes to this SIM" lists them and resets them. Only settings that emergency calls never read are allowed.*
- [ ] ⏳ **Force-enable backup calling and SMS** toggle. *Waiting on the owner: it can change how a 911 call is sent when there's no cell signal (D86).* Experimental, off by default. Real test on the Pixel 7 with both lines active, checking calls, plain SMS and MMS separately.
- [x] **Satellite as regular LTE** toggle ("Bypass satellite data restrictions"): built and verified in the emulator (status bar flips to LTE, real satellite state kept for emergency/SOS), D48. Experimental, off by default. Real data test still to come on the Pixel 7.
- [ ] Rule for every override: **emergency calling is never affected.**

**Satellite networks**
- [x] Satellite networks (e.g. T-Satellite) are shown in manual network selection and can be selected by hand (D33).

**Hide from apps** (D34)
- [x] Hide developer options and USB/wireless debugging from chosen apps.
- [x] Hide mock locations (a GPS-emulator app) from chosen apps.

**Camera**
- [~] A "Camera button" default-app picker. Double-press power opens *your* camera, including one installed later such as a GCam port. Falls back to the built-in camera, with a lock-screen option. *(Tested on the emulator 2026-12-23. On a locked phone the built-in camera used to open behind the lock screen; fixed and tested on the emulator 2026-12-24.)*

**🔒 GrapheneOS wave 1: quick wins** (small patches, invisible or nearly so)
- [x] Auto-reboot after 72h locked (D39). Google's own version ships through Play services, so de-Googled phones need ours.
- [x] Private screenshots (strip identifying metadata).
- [x] A 1-second delay before "Allow" can be tapped on permission prompts (D39). The ADB authorization prompt: later.
- [~] Fingerprint limited to 5 attempts; passwords up to 128 characters. *Checked 2026-12-03: Android 17 already allows 64-character passwords (128 would change a public API constant, not worth it); on the Pixel 7 the fingerprint sensor's own firmware enforces lockout, so it's not an Android setting. Revisit with the Communicator.*
- [~] Native debugging (ptrace) blocked for bundled apps. *Checked 2026-12-22: Android 17 already blocks it for every app that is part of the system (platform and privileged apps). Only ordinary apps we pre-install (Music, Weather and so on) could still debug themselves, like any app you install. GrapheneOS's per-app switch needs kernel changes, so it waits.*
- [x] Location indicator for *all* location access.
- [~] Wi-Fi MAC randomization options and DHCP state flushing. *(Written 2026-12-22. Wi-Fi addresses tested on the emulator; not on a real phone yet.)*
- [x] Full control over emergency alerts. *(Tested on the emulator 2026-12-24 with made-up alerts: a type you switch off stays silent, the others still pop up. Every alert stays on until you turn it off.)*

**Battery** (owner's request, 2026-11-18; for the next release)
- [~] **"Background activity"** in Settings → Battery: every app, system service and sensor that uses battery or CPU while the screen is off, with how much, and a switch or link to stop each one. Covers what stock Android hides or lumps into "Android System", such as always-on sensors (step counting, activity recognition), always-listening features, wakelocks, alarms, jobs and network use. *(Written 2026-12-22. The list and detail pages work on the emulator; real battery numbers need a phone.)*
  - The two examples from the owner's Pixel 9, Now Playing ("listening for music") and step tracking, come from Google apps that this ROM doesn't ship. The screen should still catch anything similar, including from sandboxed Google Play (Phase 4) if it's installed.
  - Plain-language names ("Step counter (motion sensor)", not `com.android.whatever`).

**First flash**
- [x] First flash on the Pixel 7, following the [safety rules](docs/testing-and-safety.md#pixel-7-safety-rules) (2026-11-28, build panther-20261128-0558).

## Phase 3: Setup wizard and homelab

**Goal:** a first-run experience that's calm and short, and a phone that connects to your homelab in one step.
**Done when:** a fresh install can scan one QR code and end up synced with your servers, and joining café Wi-Fi brings your VPN up automatically with nothing leaking first.

**Setup wizard**
- [x] Usage presets: *Just make it work* / *Max privacy* / *Tinkerer* (D94). *Tested on the emulator 2026-12-24: each one sets what it says, and switching puts everything back.*
- [x] Security presets: Relaxed / **Balanced** / Hardened. *"Protection level" (D89): in Settings and as a setup page. All three levels tested on the emulator 2026-12-24.*
- [~] Font picker. *Written 2026-12-22 (D90): Settings > Display > Font, and a setup page. Both tested on the emulator 2026-12-24.*
- [~] A progress indicator. Every step is skippable, with no dark patterns. *Written 2026-12-23 ("Step 3 of 9", D94). Tested on the emulator 2026-12-25, forwards and backwards: all 11 pages show their step, and "Just make it work" cuts it to 7. That turned up and fixed two bugs: the Internet and screen lock pages showed no step, and going back from them could leave you on "Just a sec…". The two fixes were tested by swapping in the changed apps; they aren't in a full build yet. Setup of a second user works too: 5 steps, all shown.*

**Homelab profile** (details in [`docs/features.md`](docs/features.md#homelab-integration))
- [~] Import from a QR code or config file. *Written 2026-12-23 (D93). Tested on the emulator 2026-12-23 and 2026-12-24: the list, choosing what to set up, all the settings, reading the profile from a file, a picture, pasted text and a QR code in front of the camera, and joining a Wi-Fi network from the profile (with the home check and Private DNS that go with it). Not tested yet: scanning with a real phone's camera. The phone sets up the VPN, home network, Private DNS, location and update servers; the other addresses are shown for you to fill in. The setup wizard page comes later.* One import sets up:
  - CalDAV/CardDAV (DAVx⁵)
  - push notifications (ntfy over UnifiedPush)
  - VPN (WireGuard, or Tailscale with Headscale), plus your trusted home network and its home check
  - Private DNS
  - the AI endpoint
  - the Seedvault backup target
  - the location server
  - an update mirror
- [x] Publish docs for self-hosting our update server and F-Droid repo: [docs/homelab.md](docs/homelab.md).

**Trusted networks and auto-VPN** (details in [`docs/features.md`](docs/features.md#trusted-networks-and-auto-vpn))
- [x] A VPN rule for each network: mobile data (and each SIM), Wi-Fi, and Wi-Fi exceptions picked from saved networks (D37; exceptions 2026-12-03).
- [x] Per-app VPN for each WireGuard profile (D37).
- [x] A custom MAC address for each saved Wi-Fi network (D38).
- [x] Built-in WireGuard profiles (paste or file import; QR later), plus switching any VPN app on and off (D37).
- [x] Untrusted means the VPN goes on and traffic is blocked until it's up. Trusted means the VPN goes off (your choice). *(D92, tested on the emulator 2026-12-23)*
- [x] Settings that follow the trust state: VPN, kill switch, Private DNS, Wi-Fi MAC randomization. *(D92, tested on the emulator 2026-12-23)*
- [x] Smart trust: trust follows the saved network, with optional router pinning and the homelab certificate check. *(D92, tested on the emulator 2026-12-23; a homelab profile can set it up, D93)*
- [x] Handle captive-portal logins: the sign-in page skips the VPN; the kill switch stays on (D37, D51).
- [~] **Free Wi-Fi spots (D79):** switched-on spots (McDonald's built in; add others such as Hannaford on the spot) join by themselves and accept the sign-in page's terms, to save mobile data. Never types anything; the Wi-Fi VPN rule stays on. *Built 2026-12-06 on branch `claude/free-wifi-spots`; emulator test against a fake sign-in page next. Later: "teach once" recording for pages the automatic way can't handle.*
- [x] Keep wireless Android Auto out of the tunnel (D51).
- [x] A clear "VPN can't connect" escape hatch: a notice with Try again and Pause for 1 hour on that network (D37, 2026-12-03).
- [x] A VPN quick settings tile showing the network and VPN (D37). A status bar shield: later.

**🔒 GrapheneOS wave 2: privacy controls**
- [~] Network permission: apps are allowed by default, with a toggle when installing. *Tested on the emulator 2026-12-24, except installing through SAM Store: the install question has a "Let this app use the network" tick box, on by default. It shows for app stores too, SAM Store included. Updates don't ask again.*
- [~] Sensors permission: allowed by default, with a toggle per app. *The switch is in App info → Permissions. Testing (2026-12-23) showed that it blocked nothing: the half that enforces it (`frameworks/native`) was never ported, in the published releases too. Ported, and it blocks for real now, tested on the emulator 2026-12-24. Not in a published release yet.*
- [~] VPN leak blocking. *Written (2026-12-22) on its own branch, `claude/vpn-leaks`; it ships alone. Not built or tested yet.*
- [x] Quick tiles require unlocking before airplane mode or network toggles change (D42).
- [x] Optional Wi-Fi/Bluetooth auto-off timers (off by default). *Tested on the emulator 2026-12-23.*

## Phase 4: Sandboxed Google Play (opt-in), Android Auto and RCS

**Moved up from later in the plan,** because Android Auto needs it and the owner uses Android Auto all the time (D23).

**Goal:** people who need Google apps can have them, boxed in. Details in [`docs/sandboxed-google-play.md`](docs/sandboxed-google-play.md) and [`docs/android-auto.md`](docs/android-auto.md).
**Done when:** an opted-in user gets working Android Auto in your car (wired and wireless) and RCS through Google Messages, and uninstalling removes every trace.

**Port**
- [~] 🔒 Port GmsCompat (MIT) and its framework changes (Apache-2.0), including the `android.ext` pieces they depend on. **Started 2026-11-19, paused for AARE (D55), restarted 2026-12-03 for RCS through Google Messages.** Builds and runs (2026-12-04): Play services works sandboxed in the emulator, with the per-app switch. Next: the owner's phone (Google Messages and RCS), then Android Auto ([`port/sandboxed-play/`](port/sandboxed-play/README.md)).
- [x] 🔒 GmsCompatConfig ships in the system image and updates with our own OTAs (no upstream store), 2026-12-03.
- [x] ART: the compat library gets platform API access (fixes Messages / eSIM manager / Pixel Camera Services crashing with `NoSuchMethodError`), released panther-20261205-2132.
- [x] **Network and Sensors permissions need their screens.** *(Both switches are in App info → Permissions, tested on the emulator 2026-12-24.)* The framework port made them per-app permissions, but our permission screens (PermissionController, `packages/modules/Permission`) don't show them, so they can't be changed in Settings. Port GrapheneOS's Network and Sensors permission UI (or add switches to App info).
- [ ] **Apps installed before panther-20261205-0046 lost Network and Sensors in that upgrade** (the port only grants them at install; it had no carry-over from the old always-on behaviour). The owner's phone is the only one affected; restore with `adb shell pm grant <app> android.permission.INTERNET` (and `OTHER_SENSORS`) once the owner says so. Sensors: such apps get it back once, by themselves, in the build that starts enforcing it (2026-12-23, works on the emulator, not published yet). Network still waits for the owner. Lesson: turning an existing permission into a runtime one needs an upgrade step.

**Opt-in experience**
- [ ] Google app source: our mirror, or bring your own. The OS only accepts APKs signed with Google's key.
- [ ] Setup asks "Do you need Google apps? Most people don't." The default is **No**. *Waits for a way to get Google's apps without a computer (D94).*
- [x] **Per-app switch (D76):** "Allow Google Play services" in each app's App info, off by default; apps with it off can't see Google's apps. A notification offers it after a Play Store install.
- [~] An option to install into Private Space (a "Google box"). *(D116: Android's Private Space already does the job, tested on the emulator 2026-12-26 with real Play services. We fixed the missing per-app switch and the misleading texts, and wrote a [guide](docs/sandboxed-google-play.md#keep-google-in-its-own-space-d116). Still to do: a full build, the Play Store, and a real phone. Installing without a computer waits for the app source question above.)*
- [~] 🔒 Reroute Play's location requests to our network location. *(Comes with the GmsCompat port, on by default. Tested on the emulator 2026-12-25 with real Play services and a small test app: Android answered every location request, and Play services had no location permission. GPS gave the answers there; our network location, a real app and a real phone are still to test.)*

**Car: AARE (the plan since 2026-11-19, D55)**
- [ ] Owner's 10-minute test: does the 2017 Volt accept AARE's own certificate (wired)?
- [x] Build AARE into the ROM as a privileged system app, granted `MODIFY_AUDIO_ROUTING` (full car audio including navigation voice, no root needed), with our changes: generic certificate import with the "at your own risk" warning, no Google-key download, no update check (D25, D55). Done 2026-11-19: `build/sama-build aare`, source in [`apps/AARE`](apps/AARE/README.md).
- [ ] Our design on the car screen (Lexend, our layouts), and our apps through AARE's car-app host.
- [ ] The owner's car tastes: our apps in the car, driving mode on the phone when the car connects, and wireless that starts by itself.
- [x] Test in the VM with AARE's desktop head unit: connects, and the car screen shows our Maps and Music (2026-11-19).
- [ ] Test in the car, wired and wireless.

**Android Auto through sandboxed Play (paused: opt-in fallback, D55)**
- [ ] 🔒 Port GrapheneOS's Android Auto support. Android Auto runs as a normal sandboxed app, with a few opt-in permission toggles: USB access for wired, and the network, Bluetooth and Wi-Fi access wireless needs.
- [ ] If you say yes to Google apps in setup, offer Android Auto as a one-tap add.
- [ ] Test with Google's Desktop Head Unit (DHU) in the VM first, then in your car, wired and wireless.

**🔒 GrapheneOS wave 3**
- [~] Storage Scopes and Contact Scopes. They matter most once proprietary apps are on the phone. *Tested on the emulator 2026-12-23. The Storage Scopes link that was missing for preinstalled apps is back; tested 2026-12-24.*
- [ ] Secure Paste, once GrapheneOS's version has settled.

**RCS**
- [ ] First through Google Messages, for opted-in users.
- [ ] Later in our own Messages app, when GrapheneOS's RCS lands.
- [ ] Long term, carrier-only RCS where carriers support it.

## Phase 5: Security hardening and root

**Goal:** a re-locked bootloader with our own keys, deeper hardening, and the hardened optional root.
**Done when:** the Pixel 7 runs a re-locked, verified build, and root can be turned on and off safely.

**Verified boot**
- [~] Verified boot with our own AVB keys, then a **deliberate, rehearsed** bootloader re-lock procedure on the Pixel 7. **Started 2026-12-06:** the procedure is written ([`docs/relock.md`](docs/relock.md)); `build/verify-avb` checks every release (all signatures ours, every partition covered, verification on) and blocks publishing of unlockable ones; `WITH_AVB=true` turns verification on (LineageOS's default `--flags 3` would have made a locked phone refuse to boot). Next: two lockable releases on the phone, then the rehearsal and the lock with the owner.

**🔒 GrapheneOS wave 4: hardening**
- [ ] hardened_malloc and hardened libc, on for the OS and apps by default. *On the backlog (D84): the first Pixel build bootlooped because the default config needs a 48-bit kernel and the Pixel 7's is 39-bit. Fix plan in [hardened-malloc.md](docs/hardened-malloc.md#the-39-bit-problem-and-the-fix).*
- [~] Plain-language crash reports and a log viewer. *Written (2026-12-22): **SAM Logs**, our own app. Tested on the emulator 2026-12-24. The one-tap "compatibility mode for this app" prompt waits for hardened_malloc.*
- [ ] Block dynamic code loading across the OS. The per-app toggles exist but are *off* by default.
- [~] Zero freed memory, and clear credential remnants from memory after locking. *Written (2026-12-22): SystemUI and the system server clean up their memory after each lock. Being tested on the emulator. To come: zeroing freed memory.*
- [ ] Kernel hardening for the Pixel 7.
- [ ] Anti-downgrade protection and verified (fs-verity) system app updates.
- [~] Block USB data while locked; charging always works. Wired Android Auto keeps working. *Written (2026-12-22): new USB data connections need the phone unlocked, by default. A cable that was already connected keeps working. **Needs a test on the real Pixel** (the emulator has no USB port).*
- [~] Duress PIN (opt-in), called **Wipe PIN** in Settings. *Written (2026-12-22), not built or tested yet. It only gets tested on a throwaway emulator.*
- [~] Two-factor fingerprint unlock (opt-in), called **Fingerprint PIN** in Settings. *Written (2026-12-22) and built. Works on the emulator (2026-12-24) for phones with a PIN, password or pattern. After 5 wrong tries it asks for the normal lock instead. Not tried on a real fingerprint reader yet.*
- [x] Profile improvements: "end session", notification forwarding. *Both tested on the emulator 2026-12-23.*
- [x] Wi-Fi and Bluetooth that turn themselves off when nothing is connected, off by default (wave 2). *Tested on the emulator 2026-12-23.*
- [~] Network and Sensors permission screens for each app, in App info → Permissions (wave 2). *Written (2026-12-22). Both switches work and really block, tested on the emulator 2026-12-24.*
- [ ] Hardened preset only: secure app spawning (slower app launches) and an "OEM unlocking off" prompt. *Looked at 2026-12-22: secure app spawning needs three other GrapheneOS systems first (its SELinux app flags, changes to the native app starter, per-app memory tagging). Parked until the rest of this wave is tested.*
- [ ] Stretch goal: fork Auditor and AttestationServer with our keys.

**Root** (design in [`docs/features.md`](docs/features.md#root))
- [ ] Built into our signed build so the bootloader can stay locked. Evaluate KernelSU against a minimal root tool of our own.
- [ ] Off by default.
- [ ] Each grant needs your PIN or fingerprint, and grants can be time-limited.
- [ ] An always-visible indicator, a grant log, and one-tap "revoke all".
- [ ] Modules off by default.

## Phase 6: Neurodivergent-first UX and the new look

**Goal:** the thing nobody else is doing, wrapped in a design that's clean, calm and our own. Details in [`docs/features.md`](docs/features.md#neurodivergent-first-design) and [`docs/features.md`](docs/features.md#design-system-and-theme).
**Done when:** everyday use feels calm and predictable, you never wonder "what did I just change?", and the launcher and lock screen feel like one design.

**Behavior**
- [~] **Settings history with undo:** "You changed the APN at 3:12pm. Revert?" *Done for settings (D70): Settings > System > Recent changes, with Undo. APN changes too, with Undo, tested on the emulator 2026-12-24. Carrier setting changes have their own page, "Your changes to this SIM".*
- [x] **"What does this do?"** in plain language under every toggle, especially the advanced ones. *Written for 131 settings (D99), tested on the emulator 2026-12-24: a question mark button on each page. LineageOS's extra pages (status bar, buttons and so on) have it since 2026-12-25; the charging page still needs a look on a real phone. Our own apps explain themselves on the page.*
- [x] **One-tap low-stimulation mode:** grayscale, no badges, reduced motion, quieter sounds and vibration. *Calm mode tile (D69): touch sounds and touch vibration off; ringtones and alarms untouched.*
- [x] **Notification batching:** non-urgent notifications arrive as a digest at times you choose. *Notification digest (D73).*
- [~] **Digital Wellbeing** (our own; Google's is proprietary and not in AOSP), D49. Done: per-app schedules, daily limits, a screen-time dashboard, per-app block modes (hard / PIN / wait), "loosening waits", and an off-by-default "take a break" switch. App groups, Focus and Bedtime (D91): tested on the emulator on 2026-12-23, which turned up and fixed limits that ignored the app you were in, first rows hidden behind the title bar, and unlabeled clocks. Tested again on 2026-12-25 with the screen off and the phone asleep: an app pauses again after its 10 extra minutes, Bedtime starts and ends on time, and deleting a rule frees the app. Not used on a phone yet.
- [x] **Help with time blindness:** visible countdowns, and reminders that keep nagging until dismissed. *Done (D72): Reminders that nag until Done, and a live countdown to the next one on the SAM greeting widget.*
- [~] **Predictable updates:** no surprise UI changes, a plain-language "what changed" screen, and the option to put off visual changes. *Done: What's new after each update (D71). Putting off visual changes: a switch for each new look, and "Ask me before the look changes" (D103, tested on the emulator 2026-12-25 with a pretend update).*

**The new look**
- [~] **Launcher:** fork LineageOS's Trebuchet (Launcher3) rather than starting from scratch, so the recents screen and gesture animations keep working. *Started (D67): green themed icons by default, the SAM greeting widget on a new phone's first screen. Written 2026-12-26, not built yet: a panel behind the dock icons and a purple search icon in the app drawer, with one switch for both.*
- [~] **Lock screen:** our own clock faces, plus a calm "now and next" glance (next event, running timer, weather) that helps with time blindness. *Done so far: the default clock is Lexend, extra-bold, purple hours and green minutes (D41); the date line and a "Good morning, <name>" greeting like SAM Linux (D67). "You're all caught up" under the date when there are no notifications (2026-12-02). "Next up" with the next event or reminder: "In 25 min: Dentist" (D97, tested on the emulator 2026-12-24). Four clock faces: two colours, one colour, Atkinson Hyperlegible, OpenDyslexic (D98, tested on the emulator 2026-12-24). The weather when nothing is next: "54°. Rain from 3 PM" (D102). Tested on the emulator on 2026-12-26 with the real weather app; its new version still has to be released.*
- [~] **Shade and menus like SAM Linux (D67):** done: the power button and Power off in red, the shade's time and date in blue, "You're all caught up" with a double tick in a soft circle. The volume panel already matches. The home screen is under Launcher above.
- [x] **Wallpapers (D66):** 76 wallpapers (drawn, public domain and CC0), a daily spotlight, and four live wallpapers with an unlock animation.
- [~] **Finding a place by name without Google:** Android's own place search needs a Google app, so typing a city or ZIP in the weather app found nothing. *Written 2026-12-26 (D109): SAM Places looks it up in a list on the phone, for all apps. Works on the emulator with the weather app. Next: a full build. Open question: street addresses.*
- [~] **"Wallpaper and style" picker:** palettes, fonts, icon shapes, clock faces, in one place. *Palettes done: SAM Linux's eight colour schemes in Settings → Display → Colour scheme (D74). Fonts done (D90). Clock faces, and one page for all of it: Settings → Wallpaper & style (D98, tested on the emulator 2026-12-24). Icon shapes come with Android's own picker.*
- [~] **Driving mode:** when Android Auto connects, the phone switches to a calm driving lock screen and batches non-urgent notifications. *Written (D96), not tested yet: AARE turns on a "Driving" mode, and the lock screen says "Quiet while you drive".*

## Phase 7: SuperAwesomeMagical Messages

**Goal:** a great SMS/MMS app with Matrix built in. Details in [`docs/messaging.md`](docs/messaging.md).
**Done when:** you can read and reply to your texts from Element on your desktop, through your own homeserver.

- [x] Pick the base: **Fossify Messages** (GPL-3.0) — GrapheneOS Messaging still unlicensed; RCS dropped by the owner 2026-12-17 (D83).
- [~] Rebrand fully: name, icon, package name. *In progress (D83): apps/SamaMessages fork + build/build-messages; applicationId org.superawesomemagical.messages.*
- [~] SMS/MMS extras: reply templates, scheduled send, an undo-send window, "read later". *Written in sama6 and tested on the flip emulator with keys only. Not tried on a real phone yet. sama13 fixes scheduled texts that were silently never sent (not built or tried yet).*
- [~] **Matrix stage 1, SMS sync:** mirror SMS threads into encrypted Matrix rooms on your homeserver, and send replies from any Matrix client. *Works in sama7, end-to-end encrypted and verified by emoji: tested on the flip emulator with Element and a throwaway homeserver, not on a real phone yet. Builds before sama6 had no internet permission, so sync never worked in them. Picture and group messages are written in sama12: unit tests pass and Tuwunel takes the uploads, but it isn't built or tried yet.*
- [~] Matrix sign-in with SSO in the browser, or by scanning a QR code (D101). *In sama9. The browser way, pairing by QR code, token renewal, signing out and verifying with Element passed on the emulators (also flip-sized, keys only) against a test Tuwunel 2.1.1. Left: a real phone with the owner's server.*
- [~] Messages in the car: read aloud and answered by voice, and a reply to a group goes to the whole group. *Built in sama8; not tried on a car screen yet (see [`docs/android-auto.md`](docs/android-auto.md)).*
- [ ] **Matrix stage 2:** full Matrix chats in the same inbox, using matrix-rust-sdk.
- [ ] ⏳ Push through UnifiedPush and your own ntfy server. *Waiting on the owner (D110): a homeserver never sends a push for your own account's messages, so push can't replace the open connection yet. It fits stage 2.*
- [~] Always show the send channel ("Sending as SMS" or "Sending via Matrix"). The app never switches channels silently. *"Sending as SMS" works in sama6; the MMS line isn't tested yet, and Matrix comes with stage 2.*
- [x] The Matrix part stays completely off until you sign in. *Confirmed on the emulator: signed out, nothing is copied and nothing runs in the background.*

## Phase 8: AI integration

**Goal:** an AI layer you control, off by default. Details in [`docs/features.md`](docs/features.md#ai-integration).
**Done when:** long-pressing power opens an assistant that talks to *your* endpoint.

- [~] A system-wide **AI provider setting** covering OpenAI-compatible endpoints (LibreChat, OpenWebUI, Ollama, vLLM) and the Anthropic API natively. *Written 2026-12-23 (D95). Your own server is tested on the emulator; Anthropic's needs a real key.*
- [~] Apps ask permission to use the system AI service. A log shows exactly what was sent where. *(D95. Tested on the emulator 2026-12-24: the list, the exact text of a request, and Clear.)*
- [~] Register as the default assistant (long-press power). *(D95; you turn it on yourself. Tested on the emulator 2026-12-23.)*
- [~] Phone actions exposed over MCP, behind permissions. *(D105, written 2026-12-25: our own assistant can do eight things, and asks before each one. Tested on the emulator with a stand-in AI server. Opening them to other computers over MCP needs an owner decision.)*
- [~] Local speech-to-text and text-to-speech (sherpa-onnx), important for accessibility. *Reading aloud: SAM Voice (D64). Typing by voice: the keyboard (D50). Microphone buttons in apps and in our assistant: in a full build and tested on the emulator with recordings (D106). A fix so that every app can use them (sama6) still needs a build.*
- [~] Call screening for phone anxiety. *(D107, written 2026-12-25: unknown callers don't ring, and you can answer with a text. The owner chose this over an AI that answers. In a full build, tested on the emulator with pretend calls 2026-12-26. Next: a real phone.)*
- [~] Calls on both phones: one number for two phones. *(D108, written 2026-12-25. Everything passes between two emulators through a relay, on a full build (2026-12-26). Next: real calls with the owner.)*

## Phase 9: Clicks Communicator

**Trigger:** someone else publishes a working ROM or device tree for it, or Clicks releases its kernel source *and* the bootloader is confirmed unlockable. Details in [`docs/devices.md`](docs/devices.md).
**Done when:** our ROM is your daily driver on the Communicator.

- [ ] Before the trigger, optional: boot our ROM as a GSI (generic system image) on the Communicator.
- [ ] Device bring-up, starting from the community device tree.
- [ ] Keyboard features: type-to-act from the home screen (search, launch, actions) and system-wide shortcuts.
- [ ] Support the Signal Light, Prompt Key and privacy switch. These may need reverse-engineering.
- [ ] Re-check the hardware security table: BTI/PAC (likely yes), MTE (unknown), re-locking with our keys (unknown).
- [ ] Tune camera defaults for the Dimensity 8300.

## Companion: flip phone (TCL Flip 2 / Dumbphone 2)

Our apps on the phone's own Android 11, installed over USB without wiping it (D85). There's no ROM for it: its bootloader can't be unlocked. Details in [`docs/flip2.md`](docs/flip2.md).

- [x] SAM Home for flip phones: D-pad-only home screen and app list, number keys dial, soft-key shortcuts, key test.
- [x] `build/flip-setup`: installs, sets the home screen and texting app, `--restore` undoes it.
- [x] `build/flip-emulator`: a no-touchscreen Android 11 test phone at 240x320.
- [x] SAM Messages on the flip: a focus ring you can see, soft keys, and no "fake version" pop-up.
- [ ] Try it on the real Dumbphone 2 (needs USB debugging) and record its key codes.
- [x] Weather Mini and Music Mini bundled from their own signed F-Droid repos (`build/flip-fetch` checks repo signature, fingerprint and SHA-256).
- [x] SAM Store for flip phones: install and update from trusted repos with keys only.
- [x] TCL soft-key bar in Weather Mini 2.9.1 and Music Mini 1.36.16 (their repos). Still to check on the real phone.
- [x] Mail key opens SAM Messages, and other spare keys can be taught (key helper). Tested on the emulator with hardware-level key presses; still to check on the real phone.
- [x] Reminders and app limits inside SAM Home (0.4.0), and a clear highlight in SAM Messages' menus (sama4).
- [~] SAM Wi-Fi: free Wi-Fi spots on the flip (D79), as its own app. *Emulator only so far; try it at a real shop.*
- [ ] A VPN on the flip for open Wi-Fi, like the Pixel's Wi-Fi VPN rule.
- [ ] Cross-device sync with the main phone: Matrix SMS sync (D83) first.

---

## Parallel track: apps

These can start any time, because they don't need a custom ROM to develop or test:

- **SuperAwesomeMagical Camera:** an Open Camera fork with a cleaner UI and better defaults. Location and metadata are stripped by default.
- **SuperAwesomeMagical Messages:** Phase 7.
- **AI assistant app:** Phase 8's user-facing side.
- **Android Auto support in our apps** (see [`docs/android-auto.md`](docs/android-auto.md)):
  - SAM Music: media (the easiest; start here)
  - SAM Maps: navigation
  - SAM Weather: weather
  - homelab controls (garage, lights, scenes), using the car app "IoT" template
- **Homelab profile generator:** a small web page on your server that makes the QR code. *Done 2026-12-25: `tools/homelab-profile.html`, next to the script `tools/homelab-profile.py` (D93).*

## Backlog / later

- [x] **AARE: touch is off vertically in the car** (owner, 2026-12-08): AARE works in the owner's car, but touches land too high. With 3 options, tapping the bottom one selects the top one. Horizontal is fine. The bottom edge of the screen can't be tapped at all. Likely a touch-coordinate scaling mismatch (screen height vs. the video/touch config sent to the car). *Done 2026-12-12 (D81): AARE moved to upstream's touchscreen calibration; owner runs it once in the car.*

- [x] **SAM Store prefers F-Droid** (owner, 2026-12-06): with Google Play switched on, apps in both (e.g. OpenCloud, Thunderbird) show and install from Play. They should default to the F-Droid source. *Done 2026-12-12: Play results that are also in a repository show as the repository app.*
- [x] **SAM Store updates Play apps** (owner, 2026-12-06): apps installed from Play show "repo isn't available" instead of updating. *Done 2026-12-12: they get Google Play updates (and automatic updates) instead of that warning.*
- [x] **Ship Firefox as the browser for now** (owner, 2026-12-06): SuperAwesomeMagicalBrowser isn't good enough yet. Swap it for Firefox until the browser's problems are worked out. *Done 2026-12-12 (D80): Fennec, F-Droid's Firefox build.*

- **A phone-only "Drive mode"** for cars without Android Auto: a big-button dashboard launcher.
- Revisit Vanadium (GrapheneOS's hardened browser and WebView) after Phase 5. The WebView is the biggest attack surface, but building Chromium is a big job of its own.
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
| Sandboxed Play rebase effort | Deep framework changes re-applied every Android version, and Android Auto and RCS depend on it | Do it right after the core ROM (Phase 4); keep it opt-in |
| Android Auto hides non-Play apps | F-Droid apps, especially navigation, may not show up in the car | Test the "unknown sources" route early; see [`docs/android-auto.md`](docs/android-auto.md#the-play-store-catch) |
| RCS checks | Google can change what it allows at any time | Opt-in only, no promises; track GrapheneOS's carrier-only work |
| Communicator unknowns | MediaTek chip, bootloader, kernel source, hardware security | Wait for a community device tree; GSI as a stopgap |
| Bricking the Pixel | Re-locking with a bad image is the one real brick | Emulator first, [safety rules](docs/testing-and-safety.md#pixel-7-safety-rules) |
