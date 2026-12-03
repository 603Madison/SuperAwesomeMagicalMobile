# Sandboxed Google Play and Android Auto: the port (Phase 4)

> **▶️ Restarted 2026-12-03** for RCS through Google Messages (owner: "I gotta have it"). It was paused on 2026-11-19 (D55) while AARE became the car plan.
>
> **TL;DR**
> - We're porting GrapheneOS's sandboxed Google Play layer ("GmsCompat"). It lets Play services, the Play Store and apps like Google Messages run as **ordinary, unprivileged apps**. It's opt-in: nothing from Google is on the phone until you install it.
> - **Done:** stage 1 (the framework commits, rebased onto our patches 0001-0020 on 2026-12-03, plus our renaming commit) and stage 3 (the app, with our names: `apps/GmsCompat`, staged by `build/build-gmscompat`). Stage 4 is done too: the config ships in the image.
> - **Next:** move `frameworks/base/` and `packages/modules/AppSearch/` from this folder into `patches/`, wire `build-gmscompat` into `sama-build apply`, then build and test in the emulator (stages 2, 5 and 6). That happens after the colour-scheme and VPN release is out, so a port problem can't hold it up.
> - **Nothing here talks to GrapheneOS's servers,** and nothing user-visible carries their name (CLAUDE.md). Internal class names (e.g. `GosPackageState`) stay as upstream wrote them, which keeps rebases simple and credits the source.

## Installing Google's apps (once the build has it)

The compat layer allows Google's apps from the shell (adb), from a reserved "first-party source" name nothing uses yet, or from the Play Store itself (D54).

1. Download **Google Play services** and **Google Play Store** for arm64 (the Pixel 7). They must be Google's own signed APKs; the phone refuses anything else.
2. Install them over adb: Play services first, then the Play Store. Use `adb install-multiple` if an app comes as several split APKs.
3. Open the Play Store and sign in. From then on the Play Store keeps both updated.
4. Install **Google Messages** from the Play Store and make it the default SMS app. Turn on RCS in its settings.

Not needed: Google Services Framework (the compat layer refuses it; Play services covers it).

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

- [x] **1. Framework commits** apply on our tree (rebased 2026-12-03).
- [ ] **2. Compile** `framework`, `services` and the API files (`m update-api` will be needed for the new `@SystemApi`s), then fix what breaks against our own patches.
- [x] **3. The app:** `apps/GmsCompat` (UPSTREAM pin, our patch, MIT LICENSE). Package names `org.superawesomemagical.gmscompat` (+ `.lib`, `.config`), in the framework too. No log viewer or upstream issue-tracker link (a crash notice opens the app's settings), no web usage guide (the screen explains how to add Google's apps), no app-store config update call. Settings → Apps → Sandboxed Google Play. AppSearch needs upstream's SafeParcel visibility change (here, under `packages/modules/AppSearch`).
- [x] **4. Config:** `GmsCompatConfig` is a Soong module in our patch, built into the system image and updated with our OTAs.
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
