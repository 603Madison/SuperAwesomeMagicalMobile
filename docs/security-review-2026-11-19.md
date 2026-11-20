# Security review, 2026-11-19

**TL;DR:** 29 problems found in our own code, build scripts and server, plus 3 notes. **24 are fixed.** 5 are left, on purpose: 3 need work only the owner can do and 2 are later roadmap items. None of the fixes changes emergency calling. Two need something from the owner: **redeploy the network-check server**, and expect a **one-time certificate warning** in the emulator viewer.

What was reviewed: every patch in `patches/`, our apps in `rom/vendor/sama/`, the build scripts in `build/`, and the Cloudflare Worker in `infra/`. Upstream LineageOS and AOSP code was not reviewed. They have their own security teams.

## Severity scale

| Level | Meaning |
|---|---|
| **High** | An attacker, or a malicious app, can get something real: traffic outside the VPN, code into the build, a phone that drops an emergency callback. |
| **Medium** | A real weakness, but it needs an unusual setup, an app already installed, or access to your home network. |
| **Low** | Defence in depth, or a feature that can be talked around. |
| **Info** | Worth knowing; nothing to fix. |

## Fixed

| # | Severity | Where | Problem | Fix |
|---|---|---|---|---|
| 1 | **High** | SAM Network | While a Wi-Fi network waited for its sign-in page, VPN rules *paused*, which also turned the kill switch off for every network. A fake hotspot could keep the VPN off indefinitely. | The VPN stays on. Only Android's sign-in page skips it (D51). |
| 2 | **High** | Auto-restart (frameworks/base) | The "restart after 72 h locked" timer could restart the phone during a call, or right after an emergency call while emergency services might call back. | It never restarts during a call, in emergency callback or emergency SMS mode, or within an hour of an emergency call or text. It waits and tries again. |
| 3 | **High** | `build/fetch-apps` | Our apps' CI downloads accepted builds from pull requests, including pull requests from forks, so a stranger's PR could put an APK into the ROM. | Only builds from successful pushes to the repo itself. |
| 4 | **High** | `build/fetch-apps` | Health, Maps and Immich weren't checked against a pinned signing certificate, so a swapped APK would have been shipped. | All three are pinned, like the rest. |
| 5 | Medium | Satellite bypass (telephony) | Hiding satellite mode from the status bar also hid it from IMS, so Wi-Fi calling didn't switch to its satellite setting. | IMS is told about the real state directly. |
| 6 | Medium | Settings storage | Any app could read our `sama_*` settings, including which apps you hide developer options from and your custom Wi-Fi MAC addresses. | Only system code can read them. |
| 7 | Medium | Auto-restart | The timer used "screen off" and only the first user, so with a second user (or Smart Lock) it could run while you were using the phone, or not at all. | It follows the lock screen, for whichever user is active. |
| 8 | Medium | Wellbeing | The "Open with PIN" and "Open after a wait" buttons on the pause dialog did nothing. | They open the PIN or countdown screen. |
| 9 | Medium | Wellbeing | Several ways to loosen a rule instantly, skipping the delay: moving an allowed window to "now", shortening the wait, shortening the delay setting itself. | Every kind of loosening waits. |
| 10 | Medium | Wellbeing | "Clear storage" in App info wiped every rule at once. | Wellbeing's storage can't be cleared. It also no longer asks for a permission it didn't use. |
| 11 | Medium | Emulator viewer | The browser viewer was plain HTTP, so the password and screen could be read on the network, and a second viewer could silently watch. | HTTPS (self-signed) and one viewer at a time. |
| 12 | Medium | `build/sama-build` | Exporting patches ran git hooks from the source tree and accepted any path (`../../etc`). A bad `SAMA_ROOT` could inject commands. | Hooks off, paths and `SAMA_ROOT` checked. |
| 13 | Medium | Privacy check | It could miss Google traffic: names behind DNS CNAMEs, and connections with no DNS lookup at all. | It follows CNAMEs, flags unexplained addresses, and lists QUIC. |
| 14 | Low | Wellbeing | Changing the phone's clock opened scheduled apps early. | Decisions use network time. |
| 15 | Low | Wellbeing | The PIN could be any length and guessed without limit, and changed without knowing the old one. | 4+ digits, slows down after 5 wrong tries, and changing it needs the current PIN. |
| 16 | Low | Wellbeing | Saving could corrupt the rules file if the phone died mid-write. | Atomic saves. |
| 17 | Low | Wellbeing | An app with `%` in its name crashed the pause dialog. | Escaped. |
| 18 | Low | Install sources | An app reusing F-Droid's package name (after F-Droid was removed) would have got install rights. | Only the preinstalled copy (or its signed updates). |
| 19 | Low | APN editor | The fully unlocked APN editor let you break the emergency APN. | Emergency (and carrier-locked IMS) APNs stay read-only. |
| 20 | Low | Satellite network selection | Picking a satellite network by hand changed carrier settings until reboot, even after going back to automatic. | Going back to automatic restores them. |
| 21 | Low | Network-check server | The Worker cached upstream errors for everyone, and marked them public. | Errors aren't cached. **Owner: redeploy** (`infra/connectivitycheck/deploy`). |
| 22 | Low | Build image | The base image and two downloads weren't pinned. | Pinned by hash. |
| 23 | Low | SAM Network | Profile screens (which show private keys) could be screenshotted and showed in Recents. | Those screens are now secure. |
| 24 | Low | SAM Network | Importing a profile file had no size limit. | Imports cap at 64 KB. |

## How the fixes were checked

In the emulator, on the 2026-11-19 build:

- [x] **#6 settings:** a test app with no special access (`rom/vendor/sama/tests/SamaSettingsProbe`, never shipped) is refused every `sama_*` key, whether it reads one directly or lists them all. Ordinary settings still read fine.
- [x] **#1 and D51 VPN:** with a WireGuard rule and the kill switch on, the always-on VPN's lockdown allowlist is Android Auto plus the sign-in page, and the tunnel covers every app except the sign-in page. The tunnel still starts with Android Auto not installed.
- [x] **#8 Wellbeing:** a blocked app's pause dialog shows "Open with PIN", and tapping it opens Wellbeing's PIN screen.
- [x] **#11 viewer:** the page is served only over HTTPS; plain HTTP is refused.
- [x] Everything builds, and the boot test passes.
- [ ] **#2 / #7 auto-restart, #5 satellite + IMS, #19 APNs, #20 satellite selection:** built, but they need a real phone (calls, a SIM, a satellite network). First check on the Pixel 7.

## Not fixed (and why)

| Severity | Problem | Why not now |
|---|---|---|
| **High** | Release builds are signed with the public test keys, and Verified Boot has no keys of our own. | Phase 0/5 roadmap item: the owner makes the keys offline. Fine for the emulator; **must be done before the Pixel 7**. |
| Medium | The Email app's CI build is debuggable, and the Browser's is signed with a test key. | The owner is handling those apps' CI signing. |
| Medium | Music's F-Droid signing key lives in GitHub Actions secrets. | A choice about the owner's own repo. Moving it to a hardware key or offline signing is safer. |
| Low | `fetch-apps` runs host tools from a folder the build container can write to, and there's a short gap between checking an APK and copying it. | Needs the container to be compromised first; tracked for the release-signing work. |
| Low | Changing the time *zone* can still shift Wellbeing schedules by a few hours. | The network clock covers the time, not the zone; fixing it needs a fixed "home" zone setting. Later slice. |
| Info | A third-party VPN *app* decides its own excluded apps, so we can't make it skip Android Auto (except in lockdown). | Android doesn't allow it. Our WireGuard profiles handle it. |
| Info | Satellite: emergency **voice** calls can't go over T-Satellite; texts to 911 can. | Network limit, not ours. Nothing we change touches it. |
| Info | The "Hide developer options" picker can't list android, SystemUI or Shell. | Checked: it only lists apps with a launcher icon, so they can't be picked. Nothing to fix. |

## Owner checklist

- [ ] Redeploy the network-check Worker: `cd infra/connectivitycheck && ./deploy`.
- [ ] First time opening the emulator viewer: accept the certificate warning (once per device). The address is now `https://…:6080`.
- [ ] Before the Pixel 7: make release and Verified Boot keys (Phase 0).
