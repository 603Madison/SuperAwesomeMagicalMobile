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

`./deploy` runs Cloudflare's `wrangler` in a throwaway container, so any Linux machine with `podman` and `curl` works, including the build VM. No Node.js needed.

1. **Make an API token.** In the Cloudflare dashboard: profile icon → **My Profile** → **API Tokens** → **Create Token** → **Edit Cloudflare Workers** → **Use template**.
   - **Account Resources:** your account.
   - **Zone Resources:** **Specific zone** → `603norton.org`.
   - Optional: under **TTL**, set an end date of tomorrow, since it's only needed once.
   - **Continue to summary** → **Create Token** → copy it.
2. **Run** `infra/connectivitycheck/deploy` and paste the token when asked (it won't show, and isn't saved). It deploys the Worker, creates the `connectivitycheck` DNS record, then tests the live server.
3. **Read the result.** Three ✅ means you're done. A ❌ says what to change (next section); fix it, then run `infra/connectivitycheck/deploy check`.
4. **Delete the token** (My Profile → API Tokens), unless you want to keep it for future updates.

## If a check fails

The phone checks over **plain HTTP** as well as HTTPS. That's how login pages are spotted, because they can only intercept unencrypted traffic. Cloudflare must not redirect or challenge those requests, or every Wi-Fi network would look like it needs a login.

- **"redirected (301)":** **Always Use HTTPS** is on (SSL/TLS → Edge Certificates), and a rule can't make an exception to it. Turn it off, then add a redirect rule that does the same job for everything else:
  - Rules → Redirect Rules → Create → Custom filter expression:
    `(http.request.scheme eq "http") and (http.host ne "connectivitycheck.603norton.org")`
  - Then: Dynamic, expression `concat("https://", http.host, http.request.uri)`, status **301**, preserve query string.
- **"Cloudflare challenged it":** turn off **Bot Fight Mode** (Security → Settings, filter by **Bot traffic**). On the free plan it can't be skipped for one hostname.
- **"no answer":** right after the first deploy, this is usually DNS. If anything looked the name up before it existed, your network can keep answering "not found" for up to 30 minutes. Wait, then run `infra/connectivitycheck/deploy check` again.

## On the phone

The ROM uses this server by default (patches to `packages/modules/NetworkStack` and `packages/modules/Connectivity`, D45). Each part can be pointed elsewhere or switched off without a rebuild:

```sh
adb shell settings put global captive_portal_http_url  http://your.server/generate_204
adb shell settings put global captive_portal_https_url https://your.server/generate_204
adb shell settings put global captive_portal_mode 0     # 0 = no check at all
```
