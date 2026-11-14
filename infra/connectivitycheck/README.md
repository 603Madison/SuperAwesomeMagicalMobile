# Network check server (`connectivitycheck.603norton.org`)

**TL;DR:** a tiny Cloudflare Worker that tells phones "yes, this Wi-Fi reaches the internet", so SuperAwesomeMagicalAndroid never asks Google. Deploy it once and it runs for free.

## What it does

| Path | Answer | Used by |
|---|---|---|
| `/generate_204`, `/gen_204` | An empty `204` reply | The Wi-Fi check. If a café or hotel network answers instead, the phone knows it needs a login page. |
| `/android/certificate_transparency/…` | The same file from `www.gstatic.com`, cached for an hour | Android 17's Certificate Transparency log list. The files are signed and the phone only accepts keys built into it, so this mirror can't change what the phone trusts. |
| Anything else | `404` | |

It keeps no logs and stores nothing.

## Deploy it (once)

You need Node.js on any computer. The build VM doesn't have it, so a laptop is easiest.

- [ ] `cd infra/connectivitycheck`
- [ ] `npx wrangler login` (opens a browser to sign in to Cloudflare)
- [ ] `npx wrangler deploy`. This also creates the `connectivitycheck` DNS record in the `603norton.org` zone.

## Check two zone settings

The phone checks over **plain HTTP** as well as HTTPS. That's how login pages are spotted, because they can only intercept unencrypted traffic. Cloudflare must not redirect or challenge those requests, or every Wi-Fi network would look like it needs a login.

- [ ] **Always Use HTTPS** (SSL/TLS → Edge Certificates). If it's **off**, you're done. If it's **on**, it redirects this hostname too, and a rule can't make an exception. Turn it off, then add a redirect rule that does the same job for everything else:
  - Rules → Redirect Rules → Create → Custom filter expression:
    `(http.request.scheme eq "http") and (http.host ne "connectivitycheck.603norton.org")`
  - Then: Dynamic, expression `concat("https://", http.host, http.request.uri)`, status **301**, preserve query string.
- [ ] **Bot Fight Mode** (Security → Bots) should be **off**. On the free plan it can't be skipped for one hostname, and it may challenge phones.

## Test it

```sh
curl -si http://connectivitycheck.603norton.org/generate_204 | head -1    # HTTP/1.1 204 No Content
curl -si https://connectivitycheck.603norton.org/generate_204 | head -1   # HTTP/2 204
curl -s https://connectivitycheck.603norton.org/android/certificate_transparency/log_list.pub | head -c 40; echo
```

A `301` on the first line means Always Use HTTPS is still redirecting it.

## On the phone

The ROM uses this server by default (patches to `packages/modules/NetworkStack` and `packages/modules/Connectivity`, D45). Each part can be pointed elsewhere or switched off without a rebuild:

```sh
adb shell settings put global captive_portal_http_url  http://your.server/generate_204
adb shell settings put global captive_portal_https_url https://your.server/generate_204
adb shell settings put global captive_portal_mode 0     # 0 = no check at all
```
