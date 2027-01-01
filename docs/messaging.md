# SuperAwesomeMagical Messages

> **TL;DR:** a great SMS/MMS app with **Matrix built in (required)**. We'd like to base it on GrapheneOS's new Messaging app, but that has **no license yet**, so Fossify Messages is the fallback. RCS without Google isn't possible today. It arrives first through opt-in sandboxed Google Play, and later natively.
> Research date: 2026-11-08.

## RCS: the situation

**Short version:** today, RCS on Android effectively means Google Messages.

- **Carriers handed RCS to Google.** In the US and most other countries, RCS runs on Google's Jibe servers, which in practice only accept Google Messages. There's no public API; Beeper reportedly asked and was told there are no plans for one.
- **Google Messages' RCS needs Google Play services.** It works on GrapheneOS through sandboxed Play, sometimes after granting Play the Phone permission and enabling "Allow ICC authentication with device identifiers".
- **Impersonating Google Messages is a dead end.** It breaks Google's terms and can be blocked at any time. Apple shut down Beeper Mini's iMessage access within days.
- **Android has an official hook:** since Android 12, the default SMS app can do RCS over the carrier's own IMS registration ("IMS single registration", `SipDelegateManager`, permission `PERFORM_IMS_SINGLE_REGISTRATION`). It requires the default SMS role, and possibly a preinstalled privileged app, which **a ROM can provide and a Play Store app can't**. The catch: the carrier must run its own RCS service, and the vendor IMS stack must support it. Rare today, especially in the US.
- **Open-source RCS code:** `Hirohumi/rust-rcs-client` (Apache-2.0) is incomplete and built mainly for Chinese carrier networks. `zwyuan/rcs-fi-client` is archived.
- **GrapheneOS is building RCS into its Messaging app.** Step one copies the RCS part of Google Messages and *still needs sandboxed Google Play for activation*. The long-term goal is carrier-only RCS where supported, plus MLS end-to-end encryption. No timeline yet.
- **iPhone group chats** fall back to group MMS. That works, but photos are compressed and tapback reactions arrive as text.

**Our RCS path:** see [sandboxed-google-play.md](sandboxed-google-play.md#rcs-path).

## Choosing a base

### Preferred: GrapheneOS Messaging

What we found by inspecting `GrapheneOS/Messaging` on 2026-11-08:

- ✅ **A standalone Gradle app.** GrapheneOS ships it as a prebuilt APK (`platform_external_Messaging`) whose only special treatment is a power-save allowlist entry. It needs no platform signing and no special system permissions, so it's **easy to port**.
- ✅ Modern: rewritten in Jetpack Compose, very active (commits within days).
- ✅ Its build rejects GPL, AGPL and EUPL dependencies, which is compatible with an Apache-2.0 ROM.
- ⚠️ **No license.** There's no LICENSE file. About 1,280 of ~1,540 Java/Kotlin files have no license header; only the original AOSP files carry Apache-2.0. Without a license, the default is "all rights reserved", so **we can't fork it until they add one.** Their other apps (Camera, PdfViewer, AppStore) are MIT, so this is probably an oversight. **Action (Phase 0):** ask them.
- ⚠️ `minSdk 36` and `targetSdk 37` mean Android 16 or newer is required. GrapheneOS moves to new Android versions quickly; if they require 17 before LineageOS ships it, we'd be stuck on an older version of their app.
- ⚠️ Fast-moving upstream means conflicts with our changes. Keep our features in separate modules and keep diffs to their code small.
- ⚠️ First-stage RCS needs sandboxed Play (our Phase 4).
- ⚠️ Rebrand fully: name, icon, and package name (it currently uses `com.android.messaging`).

### Fallback: Fossify Messages

- A maintained open-source SMS app, licensed GPL-3.0, which matches the SuperAwesomeMagical apps.
- It's a separate app, so GPL-3.0 sits fine alongside an Apache-2.0 ROM.
- We'd have to build RCS ourselves later, or bring it in from elsewhere.

## Matrix (required)

### Engine

- **matrix-rust-sdk** (Apache-2.0), using its official Kotlin bindings. It's the same engine Element X uses, with end-to-end encryption and sliding sync.
- **Not** Element X's app code. Element moved its apps to AGPL, which clashes with our license plan, and GrapheneOS's build would reject it.

### Stage 1: SMS sync through your homeserver (build first)

- The phone mirrors each SMS/MMS conversation into an **encrypted Matrix room** on your homeserver.
- You read and reply from Element (or any Matrix client) on your desktop or tablet. The phone sends your replies as SMS.
- It's like Google Messages for Web, except self-hosted and end-to-end encrypted. The phone has to stay online.
- **Why first:** it's the biggest daily quality-of-life gain, and it needs the least new UI.
- **Simple version:** the phone signs in as a dedicated bridge account and needs no server setup. **Later:** an optional appservice on your server, so each contact appears as their own Matrix user.
- Prior art: an older open-source app, SmsMatrix, did a basic version of this.

#### Where stage 1 is (2026-12-22)

> **TL;DR:** works in 1.10.3-sama7, **end-to-end encrypted**. The homeserver stores the texts but can't read them. Tested on an emulator with a test homeserver and Element, not on a real phone yet.

**Setting it up**

1. Set up Element on another device with your Matrix account. Element creates your Matrix identity.
2. In SAM Messages, open Settings → Mirror texts to Matrix, and sign in (see below).
3. Press **Verify this phone**, accept in Element, and compare the seven pictures. Nothing is copied before this.

**Signing in** (sama9: the browser, the QR code and verifying with Element passed on the emulators, also with only keys on a 240x320 screen. Not tried on a real phone yet.)

Type your server's address, like `example.org`, and press **Continue**. The app shows only the ways your server offers:

| Way | What you do | Best for |
|---|---|---|
| **Browser (SSO)** | Sign in on your server's own page. It brings you back to the app. | A phone with a touchscreen |
| **QR code** | Scan the code with another phone, sign in there, and press Allow. | The flip phone |
| **Username and password** | Type them in the app. | Servers without SSO |

On a phone without a touchscreen, the QR code comes first.

**What a Tuwunel server needs**

- **Browser:** an identity provider (`[[global.identity_provider]]`). Nothing extra for this app.
- **QR code:** the same provider, plus the server's public address. Restart Tuwunel after adding it:

  ```toml
  [global.well_known]
  client = "https://matrix.example.org"
  ```

- Without that address, the app says that the server doesn't offer QR codes.
- `registration_access_token` must not be set, because Matrix apps can't send one.
- **Optional:** Tuwunel shows an extra "Continue" page after a browser sign-in. To skip it, add this:

  ```toml
  [global.authentication.oidc]
  approved_redirect_hosts = ["org.superawesomemagical.messages:"]
  ```

**How it works**

- **One account, both sides.** You sign in with your own Matrix account. Each text conversation gets its own encrypted room.
- **Only devices you verified can read the texts.** A new sign-in to your account gets nothing until you verify it.
- **Sending replies as texts** is a separate switch, **off** until you turn it on, because anyone who can use one of your verified devices could then text from your number. It goes back to off every time you sign in.
- **What gets sent as a text:** only a plain message you typed, encrypted, from a verified device, in a room this app made. Never edits, files, notices or unencrypted messages. A refused message gets a note in the room.
- **Late replies:** if the phone was offline for more than an hour, it doesn't send the old reply. It says so in the room.
- **Never sent twice:** a reply is marked as handled before it's sent. If the phone dies at that exact moment, the reply is lost instead of doubled.
- **No connection:** copies wait on the phone (up to 500) and go out by themselves later, also after a restart. One that is over two minutes late shows when the text really came.
- **If a text fails,** a note appears in the room.
- **Long texts** (sama17): a long text often goes out as MMS. It is copied like any other. A very long one can arrive as two or three messages.
- **Picture messages** (sama12): pictures, videos and other files from MMS are copied too. **Before sama17 this only worked for ones you received.** Ones you sent, and long or group texts you sent as MMS, were skipped. The phone encrypts each file before it uploads it.
- **Group messages** (sama12): each group gets one room, and each message starts with the sender's name. **A reply typed there goes to the whole group.** If group messages are switched off in the app, everyone gets it separately.
- **Group texts on your other phone** (sama17): they show up there with who wrote each one. What you type there goes to the whole group from your main number. Both phones need sama17. Pictures still stay in Element; the other phone shows 📎 and a name.
- **A file that can't be copied** (too big for your server, or already deleted) becomes a short note, so the texts after it still arrive. The limit is what your server allows, and never more than 25 MB.
- **If you leave a room** in Element, the next text makes a new one.
- **If you reset your Matrix identity,** copying pauses and a notification asks you to verify again. Texts from the pause are copied after that.
- **Key backup:** if your account has one, the phone adds its keys, so a new Element can read older texts.
- **Battery:** replies need a constant connection, so Android shows a quiet notification while that switch is on.
- **If the server signs you out,** the phone shows a notification and stops copying.
- **Needs https** with a certificate the phone already trusts.

**What the homeserver can still see:** the phone numbers in each room's name, when messages were sent, and how big a file is. Not what they say or show.

**Not yet:** a picture or file you send in Element doesn't go out as a picture message, only text does. Signing out and in again makes new rooms. Push through ntfy can't replace the open connection yet (D110).

#### Calls on both phones (D108)

> **TL;DR:** a call to your main phone also rings on your other phone, and your other phone can call from the main one's number. Written in 1.10.3-sama10; sama11 (not built yet) fixes *Main number* when Android had just stopped the app. Tested between two emulators through a relay: ringing, answering, sound both ways, taking the call back on the main phone, hanging up from either end, declining, answering on the main phone, missed calls, calling out, keypad tones, and 911 staying on the phone you dial it on. **Not tried on real phones or with a real call yet.** Off until you turn it on.

It uses the same Matrix sign-in as the text sync, on the same account, and only between devices you verified. The main phone has to run our ROM. The other phone only needs SAM Messages.

Setting it up, the relay server, and what can go wrong: `docs/calls-on-both-phones.md` (it comes with the ROM side of D108).

### Stage 2: full Matrix chats in the same inbox

- Matrix rooms show up next to SMS threads, with a clear icon on each conversation and filters.
- **Bonus:** your homeserver's bridges (WhatsApp, Signal, Telegram, Discord) bring those chats into the same inbox, like a self-hosted Beeper. ⚠️ Some services, notably WhatsApp, ban unofficial clients, so bridging can risk your account.

### Design rules

- **The send channel is always visible:** the send button says SMS or MMS, and later Matrix (D127). **The app never switches channels silently.**
- **The Matrix part stays completely off until you sign in,** so network-connected code only runs if you choose it.
- **Push** (with stage 2) goes through UnifiedPush and your own ntfy server, tying into the homelab profile. It works for messages from other people, not for your own account's (D110).
- Keep the sync backend pluggable, so XMPP can be added later (backlog).

## Extras for autistic and ADHD users

In 1.10.3-sama6, tested on an emulator with keys only:

- Reply templates for common responses ("Quick replies").
- Scheduled send, so you can write now and send at a sensible hour. If the phone was off at that time, the text goes out late, once the phone is on again. (Before sama13 it could be dropped without a word.)
- A short undo-send window (a few seconds) to catch impulsive sends. **Off** until you turn it on. Texts to emergency numbers (911, 112, 999, 000, 988 and your phone's own list) always go out at once.
- "Read later", which marks a thread to come back to without leaving it unread forever.

## Sources

- [Privacy Guides: Is Google Messages still the only RCS client on Android?](https://discuss.privacyguides.net/t/is-googles-messages-app-still-the-only-rcs-client-on-android/34689)
- [Hacker News thread on Google RCS APIs](https://news.ycombinator.com/item?id=38293935)
- [GSConnect discussion on RCS APIs](https://github.com/GSConnect/gnome-shell-extension-gsconnect/discussions/2113)
- [rust-rcs-client](https://github.com/Hirohumi/rust-rcs-client) · [rcs-fi-client (archived)](https://github.com/zwyuan/rcs-fi-client)
- [AOSP: IMS single registration](https://source.android.com/docs/core/connect/ims-single-registration)
- [Heise: GrapheneOS plans its own messenger with RCS and E2EE](https://www.heise.de/en/news/GrapheneOS-plans-its-own-messenger-solution-with-RCS-and-E2EE-11445618.html)
- [Android Authority: GrapheneOS building its own RCS support](https://www.androidauthority.com/grapheneos-messaging-rcs-support-secure-paste-3708317/)
- [Privacy Guides: GrapheneOS default apps overhaul](https://www.privacyguides.org/news/2026/09/06/grapheneos-overhauled-default-apps-and-secure-clipboard/)
- [Privacy Guides forum: Google Messages on GrapheneOS](https://discuss.privacyguides.net/t/google-messages/37378)
- [GrapheneOS/Messaging](https://github.com/GrapheneOS/Messaging) · [GrapheneOS/platform_external_Messaging](https://github.com/GrapheneOS/platform_external_Messaging)
