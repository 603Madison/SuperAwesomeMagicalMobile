# What we borrow from GrapheneOS, and when

> **TL;DR:** we borrow most of GrapheneOS's privacy and security features, in four waves tied to roadmap phases. Small, invisible patches come first and deep framework work comes later. Obstructive features exist, but they're **off in the default Balanced preset**.
> Research date: 2026-11-08. Source: [grapheneos.org/features](https://grapheneos.org/features).

## Ground rules

1. **Licenses are fine.** GrapheneOS's framework changes are Apache-2.0 (in AOSP repos), its standalone apps are MIT, and its kernel patches are GPLv2. Keep their copyright notices and credit them.
2. **Never use their name, branding or servers.** Anything that talks to a GrapheneOS server gets pointed at *ours*, *yours* (homelab), or *off*.
3. **Every ported feature has to be re-applied with each Android release.** So we port in waves, smallest patches first, and only take what earns its maintenance cost.
4. **Expect no help or goodwill from upstream.** They won't take our changes. That's fine.

## The plan

"Default" means our **Balanced** preset. "Hardened" lists only what's different in the Hardened preset.

### Wave 1: quick wins (Phase 2)

Small patches that are invisible or nearly so. Cheap to carry forward.

| Feature | Default | Hardened | Notes |
|---|---|---|---|
| Auto-reboot when locked for X hours | **On, 72h** | 18h | Google's own 72h reboot ships through Play services, so de-Googled phones don't have one. GrapheneOS allows 10 min–72h. |
| Private screenshots (strip build ID, date, time, timezone) | On | On | |
| 1-second delay before "Allow" on permission and ADB prompts | On | On | Also stops impulsive taps, which helps with ADHD. |
| Fingerprint limited to 5 attempts; passwords up to 128 characters | On | On | |
| Native debugging (ptrace) blocked for bundled apps | On | On | User apps can opt in per app. |
| Location indicator for *all* location access | On | On | Stock Android only shows it for GPS. |
| Wi-Fi MAC randomization and DHCP flush | Random per network | **Random per connection** | Per connection means hotel Wi-Fi asks you to log in again each time. |
| Full control over emergency alerts | All on | All on | Users can turn off any type. |
| LTE-only mode | Off | Off | Lives in the advanced cellular screen. |
| Remove carrier provisioning and remote-management (OMA-DM) junk | On | On | Fits the "no bloat" goal. |
| Authenticated network time with a real off switch | On (our server) | On | |
| PDF Viewer (MIT, standalone, sandboxed) | Bundled | Bundled | |

### Wave 2: privacy controls (Phase 3)

| Feature | Default | Hardened | Notes |
|---|---|---|---|
| Network permission | Apps allowed; toggle when installing | Same | Replaces LineageOS's simpler per-app restriction. Blocks localhost too. |
| Sensors permission | Allowed; toggle per app | Denied by default for user apps | Blocked apps get zeros plus a notification explaining why. |
| VPN leak blocking | On | On | Pairs with our auto-VPN on untrusted networks ([features.md](features.md#trusted-networks-and-auto-vpn)). |
| Quick tiles need unlock for airplane mode and network toggles | On | On | A thief can't cut the phone off the network from the lock screen. |
| Wi-Fi and Bluetooth auto-off timers | Off | On | |

### Wave 3: alongside sandboxed Google Play and Android Auto (Phase 4)

| Feature | Default | Notes |
|---|---|---|
| Sandboxed Google Play | **Not installed** (opt-in) | See [sandboxed-google-play.md](sandboxed-google-play.md). |
| Android Auto support (an extension of the compatibility layer) | Opt-in toggles: USB for wired, network/Bluetooth/Wi-Fi for wireless | See [android-auto.md](android-auto.md). |
| Play location requests rerouted to our network location | On, when Play is installed | |
| Storage Scopes | Available | Most valuable once proprietary apps are on the phone. Medium–high effort (touches the media provider). |
| Contact Scopes | Available | Same reasoning. |
| Secure Paste (apps can't read clipboard content copied from other apps) | Off (D111) | Our own version, called *Wait until I press Paste*. For all apps or one app. Off, because some apps' own Paste buttons stop working with it. |

### Wave 4: hardening (Phase 5)

| Feature | Default | Hardened | Notes |
|---|---|---|---|
| hardened_malloc and hardened libc | On (OS and apps) | On | Breakage is rare. When an app crashes from a caught memory bug, a notification offers "Compatibility mode for this app" in one tap. |
| User-facing crash reports and log viewer | On | On | Plain-language explanations; nothing is sent automatically. Great for tinkerers. |
| Dynamic code loading blocked across the OS; ART JIT replaced by ahead-of-time compilation | Not in the ROM yet (D114) | Not in the ROM yet | Android already blocks part of it. The rest is measured and planned, in small steps. |
| Per-app restrictions on dynamic code (memory, storage) and WebView JIT | Off (D112) | On | Our own version, one switch per app, called *Only run the code it came with*. Off by default because it breaks some apps. Not part of the Hardened preset yet, and there's no switch for WebView JIT: that needs our own WebView (D114). |
| Zero freed memory; full GC after locking to clear credential remnants | On | On | |
| Hardened kernel config and patches | On, partly (D113) | On | Google's Pixel 7 kernel already has most of it. We close one gap; two boot options wait for a try on the phone; the rest needs our own kernel. The Communicator depends on its vendor kernel. |
| Anti-downgrade protection and fs-verity for system app updates | On | On | |
| USB data blocked while locked (charging always works) | On | "Off" mode available | Needs kernel/HAL work per device. LineageOS's "Trust" has a version on some phones. Must not break wired Android Auto. |
| Duress PIN/password (entering it wipes the phone) | Off | Suggested during setup | The wipe can't be undone, so the setup screens must be very clear. |
| Two-factor fingerprint (fingerprint + PIN) | Off | Suggested during setup | |
| Scrambled PIN layout | Off | On | LineageOS already has this. |
| Profiles: end session, notification forwarding | Available | Available | Good for a "Google box" in a secondary profile. |
| Secure app spawning (exec-based) | Off | On | Off by default because it slows app launches. |
| Prompt to turn off "OEM unlocking" | Off | On | Only after the bootloader is re-locked with our keys. |
| Auditor + AttestationServer, forked with our keys | Stretch goal | Stretch goal | Needs a re-locked bootloader. |

## Deliberately not borrowing (for now)

| Feature | Why not |
|---|---|
| Vanadium (hardened Chromium browser and WebView) | Building Chromium is a big project of its own. **Revisit after Phase 5**, because the WebView is the biggest attack surface. |
| Full SELinux and seccomp policy port | Too large. Cherry-pick cheap wins instead. |
| GrapheneOS App Store | We use F-Droid. |
| GrapheneOS Camera | We use Open Camera. We *do* borrow the idea of stripping location and metadata by default. |
| NFC and Bluetooth off by default | Hurts ease of use (headphones, tap-to-pair). We keep AOSP defaults. |
| Their servers (connectivity checks, SUPL proxy, network location, attestation, app mirror) | Not ours to use. We run our own, or users point at their homelab. Note: GrapheneOS's network location currently relays Apple's service; we use BeaconDB. |

## Features that depend on the hardware

Some of GrapheneOS's protections come from the hardware, not code we can port.

| Feature | Pixel 7 (Tensor G2) | Clicks Communicator (Dimensity 8300) |
|---|---|---|
| Memory tagging (MTE) | ❌ Pixel 8 and newer only | Unknown (Armv9 cores, but needs SoC support) |
| BTI/PAC (CPU exploit protections) | ❌ Armv8.2 cores (Cortex-X1/A78/A55) | ✅ Likely (Cortex-A715/A510 are Armv9) |
| Re-locking the bootloader with our own keys | ✅ | Unknown |
| USB blocking at the hardware level | ✅ with kernel work | Needs driver work |
| Secure element that throttles PIN guessing | ✅ Titan M2 | Claims StrongBox support; quality unknown |

## Security presets: how the waves map

- **Relaxed:** compatibility first. hardened_malloc covers only the OS, and auto-reboot is off.
- **Balanced (default):** everything marked "Default" above.
- **Hardened:** everything in the "Hardened" columns. The setup wizard offers to set up a duress PIN and two-factor fingerprint.

This is the plan. What the levels change **today** is in [features.md](features.md#security-presets).

Users can change any individual setting after choosing a preset. Presets are just starting points.
