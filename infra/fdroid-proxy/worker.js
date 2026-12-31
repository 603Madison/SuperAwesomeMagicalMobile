// SuperAwesomeMagicalMobile: our F-Droid repos, served at fdroid.603norton.org.
//
// The repos live on GitHub Pages (603madison.github.io/<repo>/...). F-Droid 2.0.x checks each
// index with a HEAD request, and GitHub Pages answers HEAD with "content-encoding: gzip" and no
// body; F-Droid then tries to unpack that empty body and fails ("Not enough data available,
// required 10 bytes but only 0 available"). This Worker passes the repos through, asking GitHub
// for uncompressed files and marking its own replies "no-transform", so nothing is compressed.
//
// Only our repos, only GET and HEAD, only the repo folders: it's not an open proxy.

const UPSTREAM = "https://603madison.github.io";
// The repos and the folder each publishes its F-Droid repo in.
const REPOS = {
  SuperAwesomeMagicalMusic: "repo/",
  SuperAwesomeMagicalWeather: "repo/",
  SuperAwesomeMagicalHealth: "fdroid/repo/",
  // All our apps in one (build/publish-fdroid, D122).
  SuperAwesomeMagicalMobile: "repo/",
};
// Index files change when a release is published: keep them fresh. APKs never change.
const INDEX_SECONDS = 300;
const FILE_SECONDS = 86400;

export default {
  async fetch(request) {
    if (request.method !== "GET" && request.method !== "HEAD") {
      return new Response("Method not allowed\n", { status: 405, headers: { allow: "GET, HEAD" } });
    }
    const url = new URL(request.url);
    const [, repo, ...rest] = url.pathname.split("/");
    const path = rest.join("/");
    const folder = REPOS[repo];
    if (!folder || !path.startsWith(folder) || path.includes("..")) {
      return new Response("Not found\n", { status: 404 });
    }

    const isIndex = /\/(entry\.jar|index-v[12]\.(jar|json)|diff\/[^/]+\.json)$/.test(url.pathname);
    const upstream = await fetch(`${UPSTREAM}/${repo}/${path}`, {
      method: request.method,
      headers: { "accept-encoding": "identity", "user-agent": "sama-fdroid-proxy" },
      cf: { cacheEverything: true, cacheTtlByStatus: { "200-299": isIndex ? INDEX_SECONDS : FILE_SECONDS, "300-599": 0 } },
    });

    const headers = new Headers();
    for (const name of ["content-type", "content-length", "etag", "last-modified"]) {
      const value = upstream.headers.get(name);
      if (value) headers.set(name, value);
    }
    // Never compressed on the way out either (Cloudflare honours no-transform).
    headers.set("cache-control", upstream.ok
      ? `public, max-age=${isIndex ? INDEX_SECONDS : FILE_SECONDS}, no-transform`
      : "no-store, no-transform");
    return new Response(request.method === "HEAD" ? null : upstream.body, { status: upstream.status, headers });
  },
};
