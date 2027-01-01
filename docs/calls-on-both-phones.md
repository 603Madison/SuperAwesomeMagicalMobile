# Calls on both phones

> **TL;DR:** your main phone's calls also ring on your other phone, and your other phone can call from the main number. **Works between two emulators through a relay. Not tried on real phones yet (D108).**
>
> Same Wi-Fi: no server setup. Away from home: you need a [relay](#away-from-home-a-relay-server).

## What you need

- [ ] **Main phone:** our ROM. It has to be on, charged and online. Normal Android can't do it: it doesn't let an app pass on the sound of a call.
- [ ] **Other phone:** SAM Messages 1.10.3-sama10 or newer. A flip phone with keys works too.
- [ ] **Both phones signed in** to the same Matrix account in SAM Messages, and both verified.

## Turn it on

1. **Main phone:** Settings > Connected devices > **Calls on both phones**. Turn on *Share this phone's calls*.
2. **Main phone:** SAM Messages > Settings > Mirror texts to Matrix. Turn on **Calls on both phones**.
3. **Other phone:** the same switch in SAM Messages. Allow the microphone when it asks.
4. Wait until the other phone says **Connected to your main phone**.

## Changing which phone is your main one

For texts, any phone with SAM Messages can be the main one. In Settings > Mirror texts to Matrix:

1. **Old main phone:** turn **off** *Send my Matrix replies as texts*. Do this first. If both phones send, people can get a text twice.
2. **New main phone:** turn it **on**.
3. **Your other phone:** leave *Texts from my main phone* on. It follows by itself.

For calls, the new main phone needs our ROM too.

## Use it

| You want to | Do this |
|---|---|
| **Answer** | Pick up on either phone. The first one gets the call. |
| **Call from the main number** | On the other phone, open **Main number** in your apps. |
| **Move a call back** | On the main phone, open the notification and press **Take it here**. |

**Emergency calls never use this.** They go straight out from the phone in your hand.

## Away from home: a relay server

On the same Wi-Fi, your phones talk directly. On mobile data they often can't reach each other. Then the sound needs a relay, called a **TURN server**. It only passes on encrypted sound. It can't listen.

[coturn](https://github.com/coturn/coturn) is a common one. These steps are from Tuwunel's and coturn's guides. We tested with coturn on a test network, not on a real server yet.

1. **Make a secret:**
   ```bash
   openssl rand -hex 32
   ```
2. **coturn's config** (`turnserver.conf`):
   ```conf
   use-auth-secret
   static-auth-secret=THE_SECRET
   realm=turn.example.org
   # Your public address, a slash, then the server's address at home
   external-ip=203.0.113.5/192.168.1.10
   # Fewer ports to open in your router
   min-port=49160
   max-port=49200
   # Don't let the relay reach into your home network
   no-multicast-peers
   denied-peer-ip=0.0.0.0-0.255.255.255
   denied-peer-ip=10.0.0.0-10.255.255.255
   denied-peer-ip=100.64.0.0-100.127.255.255
   denied-peer-ip=127.0.0.0-127.255.255.255
   denied-peer-ip=169.254.0.0-169.254.255.255
   denied-peer-ip=172.16.0.0-172.31.255.255
   denied-peer-ip=192.168.0.0-192.168.255.255
   ```
3. **Open these in your router,** to the coturn server: `3478` (UDP and TCP), and `49160-49200` (UDP).
4. **Tuwunel's config:**
   ```toml
   [global.turn]
   uris = ["turn:turn.example.org?transport=udp", "turn:turn.example.org?transport=tcp"]
   secret = "THE_SECRET"
   ```
5. **Restart Tuwunel.** The phones ask it for the relay by themselves.

**Good to know**

- `turn.example.org` must point straight at your public address. A web proxy or a Cloudflare Tunnel hostname doesn't carry this traffic.
- If your internet provider doesn't give you a public address of your own, run coturn on a rented server instead. Then leave `external-ip` out if that server has the public address itself.
- Tuwunel can also use a hosted relay. See "Hosted TURN providers" in [its guide](https://tuwunel.chat/calls/turn.html).

## If it doesn't work

| What you see | Try |
|---|---|
| "This phone can't share its own calls" | Your main phone doesn't run our ROM. Texts still work on both phones, calls don't. |
| "Looking for your main phone" | Check both switches on the main phone, and that both phones are verified. |
| It rings, but there's no sound away from home | The relay. Check the ports and the secret. |
| "Your main phone is in another call" | Only one shared call at a time. |
| Nobody hears you | On the other phone: Settings > Apps > SAM Messages > Microphone. |
| It rings late or not at all | Allow SAM Messages to run in the background (the battery button on the same page). |
