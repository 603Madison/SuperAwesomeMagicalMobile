# Android Auto and the car screen

> **TL;DR:**
> - **Since 2026-11-19 the plan is AARE (D55):** an open-source replacement for the phone side of Android Auto, built into the ROM. No Google software on the phone.
> - **The catch is the car's certificate check.** Many factory cars only accept Google's certificate. Our AARE lets you import a certificate of your own choosing, at your own risk; we never ship one or say where to get one (D25).
> - **Sandboxed Google Play with Google's Android Auto is paused** as an opt-in fallback (stage 1 done, in `port/sandboxed-play/`).
> - **AARE also allows a full redesign of the car screen** (Lexend, our layouts), which Google's Android Auto never can.
>
> Research date: 2026-11-08, updated 2026-11-19.

## Making Android Auto work

- **Android Auto is a proprietary Google app** that depends on Google Play services. On a de-Googled phone it only works for users who **opt in to sandboxed Google Play** ([sandboxed-google-play.md](sandboxed-google-play.md)).
- **GrapheneOS has supported it since January 2024.** Android Auto runs as an ordinary sandboxed app, inside the same compatibility layer as Play. Instead of the broad special privileges it normally gets, the user grants a few **opt-in toggles**:
  - **USB access**, for wired Android Auto
  - **network, Bluetooth and Wi-Fi access**, for wireless Android Auto (GrapheneOS added network access to its baseline permissions for this)
- **We port that support alongside sandboxed Play** (🔒, MIT/Apache-2.0, like the rest of GmsCompat).
- **Setup flow:** if the user says yes to Google apps, offer "Android Auto" as a one-tap add, then explain the toggles in plain language.
- **Caveats:**
  - Android Auto and Play services have to be kept up to date, or Android Auto stops working.
  - The voice button in the car is Google Assistant/Gemini, which may need the Google app installed. Our own AI can't take over that button (Google doesn't allow third-party assistants there).
  - Blocking USB data while locked (Phase 5) must not break wired Android Auto. Test this.

## How much can we redesign Android Auto?

There are three levels. Here's what's possible at each.

### Level 1: Google's own Android Auto screen ❌

- Google's app draws the car screen, and the car just displays it. It's proprietary and signed by Google.
- Modifying it would break its license and every update. **No reskinning here.**
- What users *can* change: Google's own options, like wallpaper, day/night, and app order.

### Level 2: make Android Auto more useful with our apps ✅

Apps can show up in Android Auto through Google's official, open **Android for Cars App Library** (Jetpack `androidx.car.app`), plus standard Android media and messaging APIs. Google draws the templates, so the look is Google's, but **the content is ours**:

| Our app | Android Auto category | What it adds |
|---|---|---|
| SAM Music | Media | Your music library and controls in the car. Uses the standard media browser API. **Easiest; start here.** |
| SAM Messages (SMS + Matrix) | Messaging | Messages read aloud, plus quick replies, through notifications (`MessagingStyle` with reply actions). In sama8, not tried in a car yet. |
| SAM Maps | Navigation | Turn-by-turn navigation on the car screen, without Google Maps. |
| SAM Weather | Weather | Weather along your route or at your destination. |
| Homelab controls | IoT | Garage door, lights, scenes. Pairs with Home Assistant or similar. |

Styling is limited to our colors (accent and brand colors) and icons. The car's own fonts are used, not Lexend.

#### The Play Store catch

- **Android Auto hides apps that weren't installed from the Play Store.**
- Its hidden developer settings (tap the version number 10 times) have an **"Unknown sources"** switch. Users report it makes F-Droid *media and messaging* apps appear.
- **Navigation apps built with the Car App Library reportedly still won't show up** unless Android thinks they came from Google Play. One report says the IoT category ignores the switch too.
- **Options to evaluate:**
  1. Guide users through the "Unknown sources" switch during setup. It's enough for Music and Messages.
  2. Publish the SAM apps on Google Play as well as F-Droid. This needs a Play developer account, and users who want car support would install that version.
  3. An opt-in, per-app "Show in Android Auto" toggle that records the app's installer as the Play Store *(verify that this works; Google could change its check at any time)*.
- **Test early.** This decides how useful Level 2 is.

### Level 3: our own car screen, via AARE 🧪

- **AARE** (`prototux/AARE`, GPL-3.0) is an **open-source replacement for the phone side of Android Auto**, announced in October 2026.
  - The phone speaks the Android Auto protocol to the car's head unit, draws the car screen itself, and needs **no Google Play services**.
  - This is the **only route to a true redesign**: our design system, Lexend and our layouts, on the car screen.
- **The catch is certificates.**
  - The car checks the phone's certificate, and Google-certified head units accept only certificates issued by Google.
  - With its own self-generated certificate, AARE works with open-source head units and *some* factory units. Many factory units need a Google certificate extracted from the Android Auto app.
  - **We will never ship, download, or help extract Google's certificate or keys.** That's a legal line. Users who do it themselves are on their own.
- **Being the ROM helps here.**
  - On other phones, AARE's best car-audio mode needs root, Shizuku or `adb root`, because it needs the privileged `MODIFY_AUDIO_ROUTING` permission. Otherwise it falls back to screen capture, which can't send navigation voice to the car.
  - We preinstall it as a **privileged system app** with exactly that permission, so it gets full audio routing **without root** (D55).
- **Status:** early proof of concept, and not safe to rely on while driving yet. **Plan:**
  1. Test it in the owner's car (parallel track).
  2. Contribute fixes upstream.
  3. If it matures, build our own car UI on top of it (backlog).

## AARE certificate import

Our AARE's settings have a generic **Phone certificate** screen: use the phone's own certificate (default), or import a certificate and key file. Nothing in the app or these docs says where to get one (D25).

Before importing, the app shows this warning, and nothing is imported until the person agrees:

> **Use your own certificate?**
>
> Your car checks this phone's certificate before it connects. By default the phone uses its own, which some cars don't accept.
>
> You can import a different certificate and key. Only use one you have the right to use. Using a certificate taken from another company's app, such as Google's Android Auto, may break that company's terms and can stop working at any time. **That's at your own risk:** SuperAwesomeMagicalMobile doesn't provide, support or update such certificates.
>
> [Cancel] [I understand, import]

- The imported key stays in the app's private storage (Android Keystore where the format allows) and is never backed up or shared.
- "Remove certificate" goes back to the phone's own.
- An expired certificate shows a plain notice; the app never fetches a new one.

## Testing AARE in the owner's car (2017 Chevy Volt, MyLink)

1. Install the upstream AARE release on any phone (the Pixel 9 is fine) as a normal app.
2. Connect to the Volt **with a USB cable** (simplest first test; wireless can come after).
3. When Android asks which app should handle the car, pick **AARE**.
4. Result: the car screen shows AARE → the Volt accepts AARE's own certificate, and no import is ever needed. An error or nothing on screen → the Volt wants Google's certificate (as the GM units reported so far do).

## The phone side of driving

These work whatever the car does:

- **Driving mode (Phase 6, D96):** when AARE connects to the car, the lock screen goes dim and says "Quiet while you drive", and non-urgent notifications wait until you arrive. Calls and alarms still come through, and your texts still show on the car screen. *Written, not tested yet.*
- **A phone-only "Drive mode" (backlog):** for cars without Android Auto, a big-button dashboard launcher on the phone, built from our design system.

## Testing

![AARE's car screen on our ROM, through AARE's desktop head unit (2026-11-19)](images/aare-car-screen.png)

**In the VM (works, 2026-11-19):** AARE's own desktop head unit plays the car. It runs headless and saves a screenshot of the car screen every few seconds:

1. Start the viewer: `build/sama-build start view`.
2. On the phone, AARE → Advanced → turn on **Head unit server**.
3. Forward the port: `adb forward tcp:5277 localabstract:aare_hu` (adb inside the `sama-view` container).
4. Build the head unit once: `./gradlew :headunit:installDist` in `~/projects/android/aare-src` (in the `localhost/sama-aare:jdk21` container, like `build/build-aare`).
5. Run it in a container that shares the emulator's network, with ffmpeg installed and a folder kept for its certificate:
   `podman run --network container:sama-view -v ~/projects/android/aare-src:/src:ro -v <out>:/out -v <config>:/root/.config/aare localhost/sama-aare:jdk21 bash -c "apt-get update && apt-get install -y ffmpeg && /src/headunit/build/install/aare-headunit/bin/aare-headunit --headless /out --route none"`
6. The first time, AARE asks whether to trust this head unit: tap **Trust this head unit** on AARE's home screen. It then connects, and `<out>/latest.png` shows the car screen.

**Elsewhere:**
- **Open-source head units** (openauto, Headunit Revived) on a spare tablet accept AARE's own certificate.
- **The real test is the owner's car**, wired and wireless.

## Sources

- [GrapheneOS v2023123000: Android Auto support](https://nobsbitcoin.com/grapheneos-v2023123000)
- [Privacy Guides: Android Auto support coming to GrapheneOS](https://discuss.privacyguides.net/t/android-auto-support-is-coming-to-grapheneos/15325)
- [GrapheneOS forum: Android Auto options](https://discuss.grapheneos.org/d/11260-no-android-auto-options)
- [GrapheneOS features](https://grapheneos.org/features)
- [UnknownAuto wiki (Play Store check for car apps)](https://github.com/GitMag/UnknownAuto/wiki)
- [/e/OS forum: missing apps in Android Auto](https://community.e.foundation/t/fp3-and-android-auto-missing-apps-in-car/62313)
- [AntennaPod forum: Android Auto compatibility](https://forum.antennapod.org/t/android-auto-compatibility/175)
- [openHAB forum: Android Auto app and the IoT category](https://community.openhab.org/t/android-auto-app/164873?page=2)
- [AARE wiki](https://github.com/prototux/AARE/wiki)
- [autoevolution: open-source Android Auto alternative without Google Play services](https://www.autoevolution.com/news/someone-created-an-open-source-android-auto-alternative-without-google-play-services-277469.html)
