# Our apps on the TCL Flip 2 / Dumbphone 2

> **TL;DR**
> - The flip phone keeps its own system. We **add** our apps over USB and make **SAM Home** its home screen. Nothing is wiped, removed or disabled.
> - Everything works with the **D-pad, OK, the two soft keys and the number keys**. No touchscreen needed.
> - About 5 minutes: turn on USB debugging, plug in, run `./flip-setup`.
> - Changed your mind? `./flip-setup --restore` puts the phone's own home screen and texting app back.
> - Why not our full ROM: this phone's bootloader **can't be unlocked**, so nothing can be flashed (D85).

## What you get

| App | What it does on the flip | State |
|---|---|---|
| **SAM Home** | Home screen: greeting, big clock, date, and only what needs you (next alarm, unread texts, missed calls, low battery). App list in your order, [reminders](#reminders) and [app limits](#app-limits). | ✅ Ready (0.6.0) |
| **SAM Messages** | Texts, with a focus ring, soft keys, and the message box ready to type in. | ✅ Ready (1.10.3-sama7). Matrix sync is encrypted, and tested on the emulator only so far ([how to set it up](messaging.md#where-stage-1-is-2026-12-22)). |
| **SAM Store** | Installs and updates apps from our trusted repos (Weather, Music), with keys only. Checks each repo's signature and each app's checksum and developer signature before Android asks you to confirm. Apps made for touchscreens are hidden unless you turn them on. | ✅ Ready |
| **SAM Wi-Fi** | Joins free Wi-Fi at shops you allow (McDonald's, Hannaford and more) and accepts their terms page for you. Off until you turn it on. | 🧪 Tested on the emulator only |
| **SAM House** | Your Home Assistant favorites on keys 1 to 9 ([how to](#sam-house-home-assistant)). | 🧪 Tested on the emulator only |
| **SAM Health** | Log water, mood, medicine and habits to your health server ([how to](#sam-health)). | 🧪 Tested on the emulator only |
| **SAM Photos** | Your Immich photos, and sends the flip's own ([how to](#sam-photos-immich)). | 🧪 Tested on the emulator only |
| **SuperAwesomeMagicalWeather Mini** | Weather made for the keypad: 1 Hourly, 2 7-day, 3 Alerts, 4 Radar, 5 Places, 7 Read aloud, morning briefing. | ✅ Ready (updates via SAM Store) |
| **SuperAwesomeMagicalMusic Mini** | Your music server, made for the keypad. Sign in with the short code from your server's `/link` page. | ✅ Ready (updates via SAM Store) |

The phone's own **Phone, Contacts and Camera** stay. They were made for the keypad already. SAM Home just opens them.

## What can't come over

These need our own system, which this phone can't run: SAM Wellbeing's app pausing, per-app location spoofing, the satellite and hotspot changes, and system-wide theming. The phone's own status bar and settings screens also stay as they are.

## Before you start

- [ ] A computer with **adb** (Android platform-tools). Check it works: `adb version`.
- [ ] A USB **data** cable (some cables only charge).
- [ ] **USB debugging on the phone.** On a TCL flip: Settings → About phone → press **Build number** 7 times, then Settings → System → Developer options → **USB debugging**.
  - Some Dumbphone 2 software hides Developer options. If yours does, this can't be done yet; tell me what you see.
- [ ] Copy the files from the build VM. Do the same to update: it replaces the old ones.
  ```bash
  mkdir -p ~/sama-flip
  scp 'madison@10.151.4.123:projects/android/prebuilt-flip/*' ~/sama-flip/
  ```

## Install

1. Plug the phone in. If it asks **"Allow USB debugging?"**, choose **Allow**.
2. On the computer:
   ```bash
   cd ~/sama-flip
   ./flip-setup
   ```
3. It shows the phone it found, installs the apps, makes SAM Home the home screen, and asks whether SAM Messages should be the texting app.
4. It asks whether to turn on the **key helper**, so the mail key opens SAM Messages (see [The mail key](#the-mail-key)).
5. Read the **Summary** at the end. `[x]` worked; `[ ]` didn't, with what to do instead.

Your existing texts stay either way. They're stored by the phone, not by the texting app.

## Using SAM Home

| On the home screen | Does |
|---|---|
| **OK** (middle of the D-pad) | Opens the app list |
| **Number keys**, `*`, `#` | Starts dialing. Opens **Main number** if calls are shared between your phones, else the phone's own dialer. Change it in SAM Home settings → **Typing a number**. Emergency numbers always go to the phone's own dialer |
| **Call** (green key) | Opens the dialer |
| **Left soft key** | Messages (change it in settings) |
| **Right soft key** | Contacts (change it in settings) |
| **D-pad up / down** | Camera / notifications (change them in settings) |
| **D-pad left / right** | Nothing yet (set them in settings) |

| In the app list | Does |
|---|---|
| **Up / Down** | Moves the highlight |
| **OK** | Opens the app |
| **1 to 9** | Opens the app with that number straight away |
| **Left soft key**, or hold **OK** | The app's options: move up, move down, move to the top, hide, limits, app info, uninstall |
| **Right soft key** or **Back** | Back to the home screen |

**Background:** an aurora picture. Pick another one, or none, in SAM Home settings → **Home screen background**: hot spring, trees, lake, mountains or plain. Lists stay plain, so they're easy to read.

At the bottom of the app list: **Hidden apps** and **SAM Home settings** (your name for the greeting, 12/24-hour clock, dark or light, text size, what each shortcut key opens, and a **Key test**).

## Reminders

**App list → Reminders.** Type what, pick when, pick how often (once, every day, Monday to Friday).

- A reminder **comes back every 10 minutes until you press Done**. You can change that to 5, 15 or 30.
- **OK** = Done. **Left soft key** = Snooze 10 minutes. **Right soft key** = Close (it comes back).
- With the phone closed or on the home screen, it opens by itself.
- In another app you get a banner and a buzz instead, so it can't eat what you're typing. Go to the home screen to finish it.
- They're kept on the phone and still ring after a restart.

## App limits

**App list → highlight an app → Options (left soft key) → Limits.**

- **Rest hours:** SAM Home won't open the app between two times.
- **Wait before opening:** 10, 30 or 60 seconds to change your mind.
- A **stricter** limit starts now. An **easier** one starts a day later.
- Calls, texts, contacts and phone settings are never held.

**What it can't do:** only SAM Home holds apps back. An app opened from a notification or from the phone's own menus still opens. The Pixel can pause apps properly; this phone's system won't let us.

## Free Wi-Fi spots

**App list → SAM Wi-Fi → Join free Wi-Fi by itself.** It's **off** until you turn it on.

- The phone joins the Wi-Fi of places on the list when you're near, and accepts their terms page for you. That saves mobile data.
- **Press OK on a place** to skip it. **Left soft key** adds one from the open Wi-Fi nearby.
- It **never types anything**. If a page asks for your email or a code, it stops and tells you.
- **The first time**, Android asks whether SAM Wi-Fi may suggest networks. Choose **Allow**.
- It needs the location permission and **Location** switched on, because Android 11 treats Wi-Fi names as location. The app doesn't look up where you are.

**Free Wi-Fi isn't private.** Anyone can name their Wi-Fi after a shop. The Pixel puts a VPN on top; this phone doesn't have that yet. Secure websites and apps (https) stay locked either way.

**Not on the flip:** C&J buses (their Wi-Fi name has the bus number in it, and Android 11 needs exact names), and "also try other open Wi-Fi".

## SAM House (Home Assistant)

**Sign in once:**

1. Open SAM House and press **OK** on *Sign in*. It shows a QR code.
2. Scan it with another phone **on the same Wi-Fi**, at home.
3. Type your Home Assistant address, then sign in on Home Assistant's own page.

No other phone? Press the left soft key (**Type it**).

**Then:** *Add or remove* picks your favorites. **1 to 9** switches one straight away. **Left soft key** has more, like brightness. Unlocking and opening doors asks first: the **left soft key** says yes.

## SAM Health

**Sign in once:** type your server's address. A code shows up. Open the address on the screen on a phone or computer that's signed in, and press **Allow**.

- "This server can't do codes yet"? Update the Health server, or choose *Sign in with a password*.

| Key | Logs |
|---|---|
| **1** | Water |
| **2** | Mood |
| **3** | Medicine |
| **4** | Habits |
| **5** | Anything else |

Only what's turned on in your health profile shows. Without a connection, entries wait on the phone and go later by themselves.

## SAM Photos (Immich)

**Sign in once:** scan the QR code with another phone on the same Wi-Fi, and follow the steps there. You make a key in Immich and paste it in.

- **1 to 9** opens the photo in that spot. **Left / Right** goes to the next one. **OK** zooms, or plays a video.
- **Left soft key** saves a copy on the phone.
- **4** on the first screen sends the flip's camera photos to Immich. **5** makes that happen by itself, on Wi-Fi only.
- It never deletes photos.

## The mail key

The phone's mail key opens the phone's own messaging app. SAM Home can point it at **SAM Messages**, or anything else.

1. Say **yes** when `flip-setup` asks about the key helper.
2. Press the mail key. If SAM Messages opens, you're done.
3. If something else opens: **SAM Home settings → Teach a key**, press the mail key, then choose **Messages**.

### If it still opens the wrong app

**TL;DR:** on a phone with Magisk (root), run `./flip-mailkey` from the same folder as `flip-setup`.

On this phone, TCL's own system most likely takes the mail key before any app hears about it. Then the key helper can't catch it, and "Teach a key" doesn't react to it either. `flip-mailkey` gives the key a standard name (`MESSENGER` becomes `ENVELOPE`), so TCL's system should leave it alone and the key helper gets it.

- `./flip-mailkey --check` only looks and changes nothing.
- `./flip-mailkey` adds a small Magisk module, `sama_mailkey`, and restarts the phone.
- If another module already replaces the key list (such as `disable_favorite_contacts_key`), it changes only the mail key's line in that module's copy and keeps a backup. If that module gets updated, run it again.
- `./flip-mailkey --undo` takes it away.

It copies the phone's own key list and changes that one line. It stops if the key has a different name, or if more than one other module changes the keys. Confirmed on the owner's phone (2026-12-31). Without Magisk there's no fix for now. The idea comes from the [Flip 2 community wiki](https://github.com/neutronscott/flip2/wiki).

Any other spare key works the same way. To undo one, pick it in SAM Home settings and choose **Leave it to the phone**.

**What the key helper can see:** Android shows it every key you press, because that's the only way to catch the mail key before the phone does. It acts only on keys you taught it and passes the rest on. It stores nothing, can't read the screen, and SAM Home has no internet permission. Without it, taught keys still work on the home screen.

**Keys it never touches:** call and end call, the numbers, power, volume, the D-pad, OK, the soft keys, Back and Home. It also does nothing while the phone is locked.

## Undo

- `./flip-setup --restore`: the phone's own home screen and texting app come back, and the key helper is turned off. Our apps stay installed but unused.
- `./flip-setup --remove`: the same, then our apps are uninstalled too.

## Known problems

- **Fixed in SAM Messages 1.10.3-sama2:** the "fake version" pop-up is gone, and every item gets a clear focus ring. Left soft key opens the menu, right soft key goes back, and a conversation opens with the message box ready. If you installed an older copy, run `./flip-setup` again.
- **The black strip under Weather Mini and Music Mini** is fixed in Weather Mini 2.9.1 and Music Mini 1.36.16 (they use TCL's own bar now). Not confirmed on the real phone yet.
- **Fixed in SAM Messages 1.10.3-sama4:** the selected item in a menu now has a clear outline. It used to be a faint grey bar.
- **Fixed in SAM Messages 1.10.3-sama5:** opening it with the left soft key no longer opens its menu at the same time.
- **Matrix sync never worked in SAM Messages up to 1.10.3-sama5.** This page used to say it was ready. That was wrong: the app had no internet permission, so signing in couldn't succeed. sama7 is the first version for the phone where it works, and it's end-to-end encrypted (tested on the emulator, not on a real phone yet). Texts were never affected.
- **Android's own "Allow this app to…?" questions can't be answered with keys.** The highlight never reaches the buttons. `flip-setup` allows what our apps need up front. For any other app: phone Settings → Apps → the app → **Permissions**, which does work with keys.
- **Soft keys on the real phone.** The emulator sends the standard soft-key codes. If your phone's soft keys don't do anything in SAM Home, open **Key test**, press them, and tell me the names it shows.

## Mini versions of our other apps

What could come to the flip, and what it would take:

| App | On the flip | Notes |
|---|---|---|
| SAM Home Reminders | ✅ In SAM Home 0.4.0 | See [Reminders](#reminders). |
| Wellbeing (limits) | ✅ In SAM Home 0.4.0 | See [App limits](#app-limits). |
| SAM Network (free Wi-Fi spots) | ✅ Done: **SAM Wi-Fi** | Its own small app, so SAM Home can keep having no internet permission. The VPN rules can't come over yet. |
| SAM Voice | Not now | Its voice model is too big for 1 GB of RAM. |

## For developers

- Source: `apps/SamaFlip` (Gradle, minSdk 30, framework views only to stay light on 1 GB).
- Build: `build/build-flip` → `$SAMA_ROOT/prebuilt-flip/` (APKs signed with the flip key, `apps.txt`, `flip-setup`). **Back up `$SAMA_ROOT/flip-keys`**: updates must be signed with the same key.
- Test: `build/flip-emulator start`, then `setup`, `keys DPAD_DOWN DPAD_CENTER …`, `shot out.png`, `stop`. It's a stock Android 11 phone at 240x320 with **no touchscreen**, so anything that needs a tap shows up as broken.
- The D-pad rule (D85): every screen works with keys alone, with a highlight you can clearly see.

## Sources

- Screen size (240x320, 2.8"), 1 GB RAM: [GSMArena](https://www.gsmarena.com/tcl_flip_2-13428.php), [TCL](https://tcl.com/us/en/products/mobile/flip-series/flip-2)
- Others replacing the stock launcher: [DEV Community](https://dev.to/tylerboni/escaping-the-digital-treadmill-how-to-daily-drive-a-flip-phone-in-2025-tcl-flip-2-17el)
- Dumbphone 2 is a TCL Flip 2 with dumb.co's software: [Notebookcheck](https://www.notebookcheck.net/New-20-dumb-phone-syncs-with-your-smartphone-but-there-s-a-catch.1315098.0.html)
