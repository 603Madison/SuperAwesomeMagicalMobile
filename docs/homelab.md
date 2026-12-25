# Your own servers

**TL;DR:** make a homelab profile on your computer, scan its QR code with the phone, check the list, done. You can also run your own copy of our phone updates and your own app repo.

*Written 2026-12-23 (D93). Tested on the emulator 2026-12-23 and 2026-12-24: the list, choosing what to set up, all the settings, reading the profile from a file, a picture, pasted text and a QR code in front of the camera, and joining a Wi-Fi network from the profile (with the home check and Private DNS that go with it). Not tested yet: scanning with a real phone's camera.*

- [Make a homelab profile](#make-a-homelab-profile)
- [Put it on the phone](#put-it-on-the-phone)
- [What can go in](#what-can-go-in)
- [Your own copy of phone updates](#your-own-copy-of-phone-updates)
- [Your own app repo](#your-own-app-repo)

## Make a homelab profile

**The easy way:** open [`tools/homelab-profile.html`](../tools/homelab-profile.html) in a browser on your computer and fill in what you have. It shows the QR code and tells you what needs fixing.

- **It's one file, and nothing has to be installed.** Open it from your disk, or put it on your own web server.
- **It doesn't send or save anything.** The page tells the browser to block all connections from it. Closing it clears what you typed.
- **On a web server, use https.** Otherwise someone on your network could swap the page for one that does send your keys away.
- It can't ask your server for its key, so for the home check it shows you a command to run.

**From a terminal,** in this repo:

```bash
tools/homelab-profile.py --name Home \
    --wireguard phone.conf --vpn-for mobile --vpn-for wifi \
    --ssid MyWifi --password --home-check nas.lan:8443 \
    --private-dns dns.example.com \
    --out phone.json --qr phone.svg
```

Leave out what you don't have. `tools/homelab-profile.py --help` lists everything.

- [ ] Make a **new WireGuard config for each phone**. Two phones can't share one.
- [ ] Do this **at home** if you use `--home-check`, because the key comes from your server.
- [ ] **Keep the profile private.** With a VPN or a Wi-Fi password in it, it's as secret as those are.
- [ ] **Delete it** once the phone is set up.

In the terminal, a QR code needs `qrencode`, or Python's `qrcode` or `segno` package. It holds up to 2,953 bytes. A bigger profile has to go over as a file.

## Put it on the phone

1. Open **SAM Network**, then **Homelab profile**.
2. Scan the QR code, open the file, or paste the text.
3. Look at the list. It shows what each thing is **now** and what it would **become**. Switch off what you don't want.
4. Tap **Set up**. Nothing changes before that.

Some parts can't be filled in by the phone. They're listed at the end, and a tap copies the address.

## What can go in

It's a JSON file. Only `sama_homelab` is required. It's the version of the format, and always `1` for now.

```json
{
  "sama_homelab": 1,
  "name": "Home",
  "vpn": {
    "name": "home",
    "wireguard": "[Interface]\nPrivateKey = …\n[Peer]\n…",
    "use_for": ["wifi", "mobile"]
  },
  "wifi": {
    "ssid": "MyWifi",
    "password": "…",
    "home_check": { "server": "nas.lan:8443", "pin": "…" },
    "private_dns": "off"
  },
  "private_dns": "dns.example.com",
  "network_check": "check.example.com",
  "time": "time.example.com",
  "location": "https://location.example.com/v1/geolocate",
  "updates": "https://ota.example.com",
  "calendar": "https://dav.example.com",
  "push": "https://ntfy.example.com"
}
```

**The phone sets these up:**

| Part | What it does | Good to know |
|---|---|---|
| `vpn` | Adds a WireGuard profile | `name`: up to 15 letters, digits or `_=+.-`. `use_for` makes it the rule for Wi-Fi, mobile data or both. |
| `wifi` | Trusts your home network: no VPN there | With `password` (8 to 63 characters) the phone can join it too. Without, join it first. |
| `wifi.home_check` | Trust only while this server proves it's yours | See below |
| `wifi.private_dns` | Private DNS on that network | A server name, or `"off"` to use the network's own DNS |
| `private_dns` | Private DNS everywhere else | A name, not an IP address. The server has to do DNS over TLS (port 853). |
| `network_check` | The server that tells the phone if the internet works | Has to answer with an empty "204" page, over both http and https, on the normal ports |
| `time` | The server that sets the clock | NTP. No port. |
| `location` | Finds the phone from nearby Wi-Fi and cell towers | https only. Same format as BeaconDB and Mozilla's old service. |
| `updates` | Where the phone looks for updates | https only. See [below](#your-own-copy-of-phone-updates). |

**You finish these yourself:** `calendar` (CalDAV/CardDAV, for DAVx⁵), `push` (ntfy), `tailscale` (Headscale), `ai`, `backup` (WebDAV) and `matrix`. Each is a full address, without a name or password in it.

> **Private DNS warning:** if `private_dns` names a server that only works at home or over the VPN, nothing loads whenever the phone can't reach it. Use a server that's reachable from everywhere, or put it under `wifi` so it's only used at home.

**About the home check**

- The server needs https. Its certificate can be one you made yourself.
- It should **only be reachable at home**, not from the internet.
- `pin` is the SHA-256 of the certificate's public key, in base64. `tools/homelab-profile.py` looks it up.
- **If the server's key changes, the check fails** and your home counts as normal Wi-Fi. Many Let's Encrypt setups make a new key at each renewal, so tell yours to keep it (Certbot: `--reuse-key`).

**What the phone refuses:** http where https is needed, addresses with a password in them, and parts it can't read. It lists what it left out. If the home check can't be read, it leaves the whole Wi-Fi part out instead of trusting the network without it.

## Your own copy of phone updates

**What you get:** your phones ask your server for updates, so GitHub and `ota.603norton.org` never hear from them.

**What it can't do:** change an update. The phone only installs what we signed. But a server that **stops updating keeps security fixes from your phone**, so keep an eye on it.

You need a web server with https, a certificate the phone trusts (Let's Encrypt is fine), and about 5 GB of space.

> **A certificate you made yourself doesn't work here,** and neither does one from your own certificate authority. The same goes for a `location` server. Use Let's Encrypt or another public one. It can still be a server that's only reachable at home. (The home check is different: there, your own certificate is fine.)

1. Fill a folder that your web server shares:
   ```bash
   tools/mirror-updates.py https://ota.example.com /srv/www/ota
   ```
2. Run that once a day, from cron or a systemd timer. It downloads what's new, checks it, and changes the list last.
3. On the phone: **Settings > Network & internet > Servers this phone uses > System updates > Yours**, and type `https://ota.example.com`. Or put `updates` in a homelab profile.

The list has to be right at that address, because the phone doesn't follow redirects for it. To go back, pick **Ours**.

## Your own app repo

SAM Store reads any F-Droid repo, so there's nothing special about ours.

1. Install [fdroidserver](https://f-droid.org/docs/Setup_an_F-Droid_App_Repo/) on your server and run `fdroid init` in an empty folder.
2. Put your APKs in its `repo` folder and run `fdroid update -c`.
3. Share the `repo` folder over https.
4. **Back up the keystore and `config.yml`.** Without them you can't update the repo, and every phone has to add it again.
5. On the phone, add the repo's address in SAM Store's repository settings. Compare the fingerprint it shows with the one from `fdroid update`.
