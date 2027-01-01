# Sandboxed Google Play (opt-in)

> **TL;DR:** we port GrapheneOS's sandboxed Google Play so users who *choose* to can run official Google apps as ordinary, unprivileged apps. The licenses allow it and it has been ported to LineageOS before. The hard part is maintaining it. **Nothing Google is installed by default.** Planned for **Phase 4** (moved up so Android Auto works early).
> Research date: 2026-11-08.

## Why we want it

- **RCS**, soon. GrapheneOS users get RCS today through Google Messages running on sandboxed Play. Their upcoming Messaging app (which we may base ours on) will *also* need sandboxed Play to switch RCS on at first. See [messaging.md](messaging.md).
- **Android Auto.** The owner uses it all the time, and it only runs on top of sandboxed Play. GrapheneOS's Android Auto support is an extension of the same compatibility layer, so we port it alongside. See [android-auto.md](android-auto.md).
- Users stuck with one Google-dependent app (push notifications, Maps SDK, some ride-share or delivery apps) get a boxed-in option instead of switching ROMs.
- This replaces the microG option, which the owner turned down (D3).

## What we'd port

| Piece | License | What it does |
|---|---|---|
| `GrapheneOS/platform_packages_apps_GmsCompat` | MIT | The compatibility layer app. |
| `GrapheneOS/platform_external_GmsCompatConfig` | MIT | Rules that get updated whenever Google changes Play services. |
| Framework changes (`frameworks/base`, libcore, ART, and others) | Apache-2.0 | The OS-side hooks. Files such as `core/java/com/android/internal/gmscompat/*` carry AOSP Apache headers. |
| GrapheneOS `android.ext.*` APIs | Apache-2.0 | GmsCompat depends on these GrapheneOS-specific framework extensions (e.g. `android.ext.PackageId`, `AppInfoExt`), so we port those too. |

**Prior art:** an XDA developer ported it to a LineageOS 19.1 build and wrote a guide for ROM builders ("[GUIDE] GrapheneOS's Sandboxed Play services in your ROM"). The guide is old and the patch set has grown since. LineageOS has reportedly declined to adopt it officially.

## The catches

1. **Maintenance is the big cost.** The changes go deep, and LineageOS's framework differs from GrapheneOS's. Every new Android version means re-applying them by hand. Alongside security updates, this is one of our two biggest ongoing jobs.
2. **It breaks when Google changes Play services, until the config catches up.** We follow GrapheneOS's config repo and ship updates through our own channel, so we'll always lag them slightly.
3. **Where the Google apps come from.** GrapheneOS mirrors Google's APKs in its own app store. We must not rely on their servers. Options:
   - **Our own mirror.** It's a legal grey area (GrapheneOS does it), but it's one tap for users.
   - **Bring your own APKs.**
   - Either way, GmsCompat only recognizes packages signed with **Google's signing certificate**, so a tampered APK can't pass. Once the Play Store is installed, it updates itself.
4. **RCS isn't guaranteed.** Google can change its checks at any time. A Pixel re-locked with our keys looks much like GrapheneOS; the Communicator is unknown.
5. **Expect no support from GrapheneOS.** Follow the licenses and credit them; never use their name or servers.

## Opt-in design (non-negotiable)

- **Nothing Google is installed by default.**
- **Setup asks one clear question:** *"Do you need Google apps? Most people don't."* The default is **No**. It can be changed later in Settings.
- **"Google box" option:** install Play inside **Private Space** (Android 15+), so Google lives in a separate space you can lock or pause. See [Keep Google in its own space](#keep-google-in-its-own-space-d116) below.
- **No special powers.** Play runs as a normal app, and its permissions are visible and revocable like any other app's.
- **Clean exit:** uninstalling Play removes every trace.
- **Location:** when an app asks Play services where you are, the request goes to Android instead, not to Google. This is on by default.
  - Normal requests use Android's combined location: GPS plus *our* network location (BeaconDB or self-hosted).
  - Low-power requests use our network location if it's on, and GPS if it's off.
  - The app needs its own location permission. Play services doesn't need one.
  - If you give Play services "Allow all the time" location before its first request, the reroute starts off. You can change it in the compat layer's settings: "Reroute location requests to the OS".
- **Honest copy:** setup says plainly that banking apps with strong integrity checks and Wallet tap-to-pay still won't work.

## Keep Google in its own space (D116)

**TL;DR:** put Google's apps in a private space, and the rest of the phone can't see them. Lock the space and Google stops. The catch: while it's locked, apps in there get no messages.

**Set it up**
1. On the phone: **Settings > Security & privacy > Private space**. Follow the steps. You don't need a Google account.
2. Unlock the space: open the app drawer, scroll to the bottom, tap **Private**.
3. On the computer, find the space's number:
   ```
   adb shell pm list users
   ```
   Look for `Private space`. The number before it is the one you need, for example `10` in `{10:Private space:...}`.
4. Install Google Play services with that number, then the Play Store the same way:
   ```
   adb install-multiple --user 10 *.apk
   ```
   Run it in the folder with that app's APK files.
   - **Don't leave out `--user`.** Without it, the app lands on both sides of the phone.
   - If adb runs as root (test builds), run `adb unroot` first.
5. Install the apps that need Google inside the space too. For each one, turn on **App info > Allow Google Play services**.

**Pick when it locks:** Settings > Security & privacy > Private space > *Lock private space automatically*.

| Choice | What happens to Google |
|---|---|
| Every time device locks (the default) | Stops each time you lock the phone. Most private, but no messages or calls from apps in the space until you unlock it. |
| 5 minutes after screen timeout | Should stop a little later. We haven't watched it lock. |
| Only after device restarts | Keeps running while the phone is locked, until you lock the space yourself or restart. Pick this if you need messages from an app in there. |

**To get rid of it:** Private space > *Delete private space*. That removes Google's apps, the other apps in the space, and all their data.

**Good to know**
- Android Auto and Google Messages as your main texting app probably belong on the main side, not in the space. We haven't tried them in it.
- The per-app switch and the location reroute work the same in the space.

**Tested on the emulator (2026-12-26),** with real Play services and a small test app:
- [x] The main side can't see Play services, even an app whose switch is on.
- [x] Locking the space with the phone stops everything in it.
- [x] Deleting the space leaves nothing of Google behind.
- [ ] The Play Store, signing in, real apps, and a real phone.
- [ ] The new wording in the setup screens (needs a full build).

## RCS path

1. **Short term:** opted-in users install Google Messages and get RCS.
2. **Medium term:** our Messages app gets RCS once GrapheneOS's lands. It needs sandboxed Play to switch on, which this port provides.
3. **Long term:** carrier-only RCS (Android 12+ "IMS single registration") where carriers support it. No Google at all.

## Sources

- [XDA: GrapheneOS's Sandboxed Play services in your ROM](https://xdaforums.com/t/guide-grapheneoss-sandboxed-play-services-in-your-rom.4340557/)
- [XDA: Sandboxed Play services thread](https://xdaforums.com/t/sandboxed-play-services.4341085/)
- [wirelessmoves: GrapheneOS part 2, Google Play services](https://blog.wirelessmoves.com/2025/07/grapheneos-part-2-google-play-services.html)
- [GrapheneOS/platform_packages_apps_GmsCompat](https://github.com/GrapheneOS/platform_packages_apps_GmsCompat)
- [GrapheneOS/platform_external_GmsCompatConfig](https://github.com/GrapheneOS/platform_external_GmsCompatConfig)
- [GrapheneOS features: sandboxed Google Play](https://grapheneos.org/features)
