// SuperAwesomeMagicalMobile's own network check, on connectivitycheck.603norton.org.
//
// Two jobs, both for the phone's built-in services:
//
// 1. "Does this Wi-Fi reach the internet, or does it need a login page?"
//    Android fetches /generate_204 (HTTP and HTTPS) and expects an empty
//    204 reply. A hotel or café login page answers with a redirect or a page
//    instead, and that's how the phone knows to show the sign-in prompt.
//    Replaces connectivitycheck.gstatic.com and www.google.com.
//
// 2. Certificate Transparency log list. Android 17 downloads Google's list of
//    trusted CT logs from www.gstatic.com. We pass those few files through, so
//    the phone talks to us and Google only sees Cloudflare. The files are
//    signed, and the phone only accepts keys built into it, so this mirror
//    can't change what the phone trusts.
//
// Nothing is logged or stored. Anything else gets a 404.

const CT_UPSTREAM = "https://www.gstatic.com";
// Exactly the files Android's CertificateTransparencyDownloader asks for.
const CT_PATH = /^\/android\/certificate_transparency\/(log_list\.pub|v[0-9]+\/log_list\.(json|sig|ctfb))$/;
const CT_CACHE_SECONDS = 3600;

export default {
  async fetch(request) {
    const url = new URL(request.url);
    const method = request.method;
    if (method !== "GET" && method !== "HEAD") {
      return new Response(null, { status: 405, headers: { Allow: "GET, HEAD" } });
    }

    if (url.pathname === "/generate_204" || url.pathname === "/gen_204") {
      return new Response(null, {
        status: 204,
        headers: { "Cache-Control": "no-store" },
      });
    }

    if (CT_PATH.test(url.pathname)) {
      const upstream = await fetch(CT_UPSTREAM + url.pathname, {
        method,
        // Cache only successful answers, so a passing upstream error isn't served for an hour.
        cf: { cacheEverything: true, cacheTtlByStatus: { "200-299": CT_CACHE_SECONDS, "300-599": 0 } },
      });
      const headers = new Headers();
      for (const name of ["Content-Type", "Content-Length", "Last-Modified", "ETag"]) {
        const value = upstream.headers.get(name);
        if (value) headers.set(name, value);
      }
      headers.set("Cache-Control",
        upstream.ok ? `public, max-age=${CT_CACHE_SECONDS}` : "no-store");
      return new Response(upstream.body, { status: upstream.status, headers });
    }

    return new Response("Not found\n", {
      status: 404,
      headers: { "Content-Type": "text/plain", "Cache-Control": "no-store" },
    });
  },
};
