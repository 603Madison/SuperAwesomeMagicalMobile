# Sandboxed Google Play and Android Auto: the port (Phase 4)

> **⏸️ Paused 2026-11-19 (D55):** the owner doesn't want Google software on the phone, so the car plan is now AARE. This port stays here, at stage 1, as an opt-in fallback for cars that need Google's Android Auto.
>
> **TL;DR**
> - We're porting GrapheneOS's sandboxed Google Play layer ("GmsCompat") and its Android Auto support. It lets Play and Android Auto run as **ordinary, unprivileged apps**. That's what makes Android Auto possible here (D22, D23).
> - **Stage 1 of 6 is done:** the framework changes apply cleanly on our tree (64 commits, saved in `frameworks/base/`). They **aren't built into the ROM yet**: `build/sama-build` doesn't read this folder.
> - **Nothing here talks to GrapheneOS's servers,** and nothing user-visible will carry their name (CLAUDE.md). Internal class names (e.g. `GosPackageState`) stay as upstream wrote them, which keeps rebases simple and credits the source.
> - Started 2026-11-19, at the owner's request ("Start the port now").

## Where it comes from

| Piece | Upstream | License |
|---|---|---|
| Framework changes | `GrapheneOS/platform_frameworks_base`, branch `17` (Android 17, same as our base) | Apache-2.0 (AOSP's) |
| The GmsCompat app and its config | `GrapheneOS/platform_packages_apps_GmsCompat`, branch `17` | MIT |

Credit stays in each commit's author line and in our NOTICE. The upstream code is **not** copied into `rom/`: it stays as patches with its authors intact.

## Stage 1: framework commits (done)

Applied with `git am -3`, in upstream order, on top of our own frameworks/base patches. Saved as `frameworks/base/0001…0064`.

| Group | What | Count |
|---|---|---|
| Groundwork | Small helpers (Bundle, LongArray, UserHandle…), `android.ext` settings and package IDs, package hooks, per-app state ("gosps"), AppBindArgs, special runtime permissions, self-permission spoofing, Settings-intent helper, BOOT_COMPLETED for one package, BinderWrapper | 37 |
| Permissions on our roadmap anyway | "Sensors" and "Network" permissions (GrapheneOS wave 2), Storage Scopes infrastructure | (included above) |
| Android Auto | Restricted versions of USB, Bluetooth, Wi-Fi and phone-state permissions; the car's USB accessory screen; pairing with the car as an "automotive projection" device | 7 |
| The compat layer | `gmscompat: add compatibility layer for unprivileged GMS`, then 19 later fixes (service bindings instead of RpcProvider, freezer, FIDO, foreground services, Play source stamp…) | 20 |

**Checked:** every compat-layer source file is byte-for-byte identical to upstream after the port.

**Left out on purpose:** their branding and boot logo, Vanadium, their app store, Pixel eSIM and camera hooks, the Gservices flags redirect (it needs Contact Scopes and the dynamic-code-loading controls), and their other features. Some are on our roadmap and come later as their own ports.

**Conflicts resolved by hand:**
- `AppsFilterImpl`: kept LineageOS's microG line next to the new one. It's harmless; we don't ship microG (D3).
- `PackageHooksRegistry`: kept only the hooks this port needs. No Google eSIM or Pixel camera hooks.
- `ContentResolver`: dropped the redirector from the skipped Gservices commit.

## The stages

- [x] **1. Framework commits** apply on our tree.
- [ ] **2. Compile** `framework`, `services` and the API files (`m update-api` will be needed for the new `@SystemApi`s), then fix what breaks against our own patches.
- [ ] **3. The app:** add GmsCompat (MIT) as `vendor/sama/packages/GmsCompat`. Rename every **user-visible** identifier: `app.grapheneos.gmscompat` → `org.superawesomemagical.gmscompat` (app, config holder, permissions, and the framework's `PackageId`). Remove the "report to GrapheneOS's issue tracker" link and point the usage guide at our docs. Remove the config update call to their app store.
- [ ] **4. Config:** build `GmsCompatConfig` into the system image. It updates with our OTAs, never from their servers.
- [ ] **5. Other repos:** the SELinux policy for the compat process, Settings (Apps → "Sandboxed Google Play" and the Android Auto switches), default permissions, and the build flags (`is_dev_build`).
- [ ] **6. Test:** install Play in the emulator, sign in, then Android Auto with Google's Desktop Head Unit (DHU) over adb. Then the owner's car, wired and wireless. Run the privacy check with Play **not** installed: it must still pass.

## The owner's Android Auto tastes (2026-11-19)

These are built on top of the port, once stage 6 works:

1. **Our apps in the car:** a per-app **"Show in Android Auto"** switch. Android Auto hides apps that weren't installed from Play. Because Android Auto now runs inside the compat layer, we can answer *its* "who installed this app?" question with "Play Store" for the apps you choose, without changing anything for other apps. (The layer already does this kind of answer for Play itself, in `GmcPackageManager`.)
2. **Driving mode on the phone:** when Android Auto connects (Android's projection state), the phone shows a calm driving lock screen and holds back non-urgent notifications until you arrive. The ROADMAP's Phase 6 item, pulled forward.
3. **Starts by itself:** wireless Android Auto starts when the phone joins the car, with no tapping. Android Auto's toggles (car pairing, Bluetooth, Wi-Fi, network), battery-optimization exemption and background start are pre-approved once you install it.
4. **The Lexend look in the car:** only possible through **AARE** (our own car screen, D25). Google's car screen can't be reskinned. Tracked separately as a parallel-track item; never with Google's certificates.

Plus, already done: **SAM Network's VPN leaves wireless Android Auto out** (D51), so it doesn't error out when the VPN is on.

## Open questions for the owner

- **Where do Google's apps come from?** The layer only lets Play be installed or updated from one "first-party app source", from the shell, or by Play itself. Upstream that's their app store (which mirrors Google's APKs). Options: (a) our own mirror in our F-Droid-style repo, (b) "bring your own" APKs, installed once through a small installer screen that checks Google's signature, after which Play updates itself. This is the ROADMAP's "our mirror, or bring your own" item.

## Rebuilding this folder

The port worktree is `~/projects/android/work/port_frameworks_base` (detached, based on our frameworks/base patches). After committing there:

```bash
cd ~/projects/android/work/port_frameworks_base
git format-patch -q --zero-commit --no-signature -o <repo>/port/sandboxed-play/frameworks/base <our-last-commit>..HEAD
```

The upstream reference copy is a shallow fetch in `~/projects/android/ref/fwb.git` (branch `17`, history since 2026-05-01). Our own source tree is shallow too, so never fetch upstream *into* it.
