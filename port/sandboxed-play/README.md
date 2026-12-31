# Sandboxed Google Play and Android Auto: the port (Phase 4)

> **▶️ Restarted 2026-12-03** for RCS through Google Messages (owner: "I gotta have it"). It was paused on 2026-11-19 (D55) while AARE became the car plan.
>
> **TL;DR**
> - We're porting GrapheneOS's sandboxed Google Play layer ("GmsCompat"). It lets Play services, the Play Store and apps like Google Messages run as **ordinary, unprivileged apps**. It's opt-in: nothing from Google is on the phone until you install it.
> - **Done:** stage 1 (the framework commits, rebased onto our patches 0001-0020 on 2026-12-03, plus our renaming commit) and stage 3 (the app, with our names: `apps/GmsCompat`, staged by `build/build-gmscompat`). Stage 4 is done too: the config ships in the image.
> - **Next:** move `frameworks/base/` and `packages/modules/AppSearch/` from this folder into `patches/`, wire `build-gmscompat` into `sama-build apply`, then build and test in the emulator (stages 2, 5 and 6). That happens after the colour-scheme and VPN release is out, so a port problem can't hold it up.
> - **Nothing here talks to GrapheneOS's servers,** and nothing user-visible carries their name (CLAUDE.md). Internal class names (e.g. `GosPackageState`) stay as upstream wrote them, which keeps rebases simple and credits the source.

## In the build since 2026-12-04 (stage 2: first compile)

The port moved from this folder into `patches/` on 2026-12-04, after the colour-scheme and VPN release (panther-20261204-0706). This folder keeps the stage 1 record; `patches/` is the source of truth now.

The first compile needed more than stage 1 had found:

| Where | What | Why |
|---|---|---|
| `packages/modules/AppSearch` | upstream's SafeParcel visibility change, granting `//vendor:__subpackages__` | the compat app uses SafeParcel; Soong only lets packages outside vendor grant all of vendor |
| `rom/vendor/sama/appcompat` | `app_compat_config.proto` from upstream's AppCompatConfig (MIT) | `framework-protos` builds it; no config holder ships, so apps keep their defaults |
| `frameworks/base` | no `AppCompatConfig` in services' `required` | we don't ship the holder |
| `apps/GmsCompat` | everything in `system_ext` | our product keeps `/system` GSI-only |
| `libcore` (4 upstream commits) | File, IoBridge, DelegateLastClassLoader and Arrays.asList hooks | Dynamite modules and Play services' file server |
| `art` (3 upstream commits + ours, added 2026-12-05) | the compat library gets platform API access; DEX loading from a file descriptor | **Fixes a crash in release panther-20261205-0046:** Messages, the eSIM manager and Pixel Camera Services stopped with `NoSuchMethodError`, because the library ran in their processes without access to hidden framework methods. Ours matches our path, `/system_ext/app/GmsCompatLib/GmsCompatLib.apk`, and drops upstream's `/data/app` update path. The emulator missed it: it has no Google client apps |
| `packages/modules/StatsD` (1 upstream commit, added 2026-12-06) | `StatsManager` does nothing for Play services instead of calling the stats service it can't reach | Play services crashed at every start (`IStatsManagerService` null in `AnomalyConfigIntentOperation` and westworld `InitOperation`), before GmsCompat's flags could switch those parts off. Also a GmsCompat config stub for `TelephonyManager.getGroupIdLevel2` (`DynamicCarrierIdOtaIntentOperation`, new in GmsCore 26.46) |
| `packages/modules/Connectivity` (ours, added 2026-12-06) | `TetheringManager.isTetheringSupported` answers `false` to Play services | Play services' Instant Tethering asks when its service stops; the sandbox lacks `TETHER_PRIVILEGED`, and the `SecurityException` comes from a result callback, not a Parcel, so config stubs can't catch it. Seen on the owner's phone right after re-locking |
| `frameworks/base` | upstream's `updatePermissionStateAndInvalidateCache`, `READ_DEVICE_SERIAL_NUMBER`, four fixups, and the ContentProvider redirector | called by the ported code |
| `system/tools/aidl` (2 upstream commits) | public `Stub.Proxy` classes and transaction codes | the compat library extends them |
| `build/sama-build` | `DISABLE_STUB_VALIDATION=true` | the port's system APIs fail Android's API lint; upstream builds only target-files, which skips it, and we don't publish an SDK |

Not ported (yet): GmsCompat's Gservices redirect (it needs Contact Scopes) and the LogViewer app. If Play services needs the redirect, it comes next.

**Known issue (found 2026-12-05): Network and Sensors permissions.** The framework commits make `INTERNET` ("Network") and `OTHER_SENSORS` ("Sensors") per-app runtime permissions, granted automatically only when an app is *installed*. Two gaps:
- Apps that were installed before the update lost both (an existing install permission turning into a runtime one isn't carried over). They fail with "Permission denied (missing INTERNET permission?)".
- Our permission screens don't show either permission yet, so they can't be switched in Settings. GrapheneOS changes its PermissionController for that; we haven't ported it.

## RCS on the owner's phone (2026-12-05): what it took

Checklist that got Google Messages through number verification (all needed):
- Play services **and the Play Store** installed. Without the Play Store, Messages logs "requires the Google Play Store, but it is missing" and its Play services calls fail (`SERVICE_INVALID`), so RCS stays on "Connecting…".
- Messages as default SMS app, with **Phone** including *phone numbers* (`READ_PHONE_NUMBERS`; the SMS role grants only phone state). Play services with **Phone**.
- *Sandboxed Google Play → Play services special permissions → RCS activation → Allow ICC authentication*: carriers that verify through GSMA TS.43 need Play services to answer the SIM's EAP-AKA challenge. Without it: "EAP-AKA response is null".

Result: verification and the config request succeeded, but Google's server returned a **disabled config (version 0, validity 86400 s)**, so Messages shows "Disconnected" for a day. Most likely cause: Google's device check sees the unlocked bootloader (`orange`) and the `userdebug` build. The long-term route is Phase 5 (rehearsed re-lock with our keys) and a `user` build. First-run note: Play services crashes a few times right after install (westworld / AnomalyConfig stats code, magictether) before GmsCompat's flag overrides take effect; it settles by itself.

## Installing Google's apps (once the build has it)

The compat layer allows Google's apps from the shell (adb), from a reserved "first-party source" name nothing uses yet, or from the Play Store itself (D54).

1. Download **Google Play services** and **Google Play Store** for arm64 (the Pixel 7). They must be Google's own signed APKs; the phone refuses anything else.
2. Install them over adb: Play services first, then the Play Store. Use `adb install-multiple` if an app comes as several split APKs.
   On a test build where adb runs as root, run `adb unroot` first: the compat layer only accepts the normal shell user. To get root back afterwards, use Settings → System → Developer options → Rooted debugging.
3. Open the Play Store and sign in. From then on the Play Store keeps both updated.
4. Install **Google Messages** from the Play Store and make it the default SMS app. Turn on RCS in its settings.

**Only in a private space?** Add `--user <number>` to every install; without it the app lands on both sides of the phone. Steps: [Keep Google in its own space](../../docs/sandboxed-google-play.md#keep-google-in-its-own-space-d116).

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
