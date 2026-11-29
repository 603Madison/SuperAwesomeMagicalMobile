// SuperAwesomeMagicalMobile update downloads (D60): ota.603norton.org/<tag>/<file>.
//
// GitHub Releases holds our updates, but refuses files of 2 GiB or more, and a full Pixel update
// is bigger. So build/publish-ota uploads a big update in parts (<file>.part0, .part1, ...) plus
// <file>.parts.json, and this Worker serves the parts back to back as the one file, with range
// requests (so a download can resume). It stores nothing and keeps no logs; small updates are
// served by GitHub directly and never come here.

const REPO = "603Madison/SuperAwesomeMagicalMobile";
const RELEASES = `https://github.com/${REPO}/releases/download`;
const PATH = /^\/([a-z0-9]+-\d{8}-\d{4})\/(SuperAwesomeMagicalMobile-[A-Za-z0-9._-]+-ota\.zip)$/;

export default {
  async fetch(request, env, ctx) {
    if (request.method !== "GET" && request.method !== "HEAD") {
      return new Response("Only GET and HEAD.\n", { status: 405, headers: { Allow: "GET, HEAD" } });
    }
    const match = new URL(request.url).pathname.match(PATH);
    if (!match) return new Response("Not found.\n", { status: 404 });
    const [, tag, file] = match;

    const manifest = await fetch(`${RELEASES}/${tag}/${file}.parts.json`, {
      cf: { cacheTtl: 3600, cacheEverything: true },
    });
    if (!manifest.ok) return new Response("Not found.\n", { status: 404 });
    let parts;
    try {
      parts = (await manifest.json()).parts;
      if (!Array.isArray(parts) || parts.length === 0) throw new Error("no parts");
      for (const p of parts) {
        if (typeof p.name !== "string" || !p.name.startsWith(file + ".part") || !(p.size > 0)) {
          throw new Error("bad part");
        }
      }
    } catch (e) {
      return new Response("Bad parts list.\n", { status: 502 });
    }
    const total = parts.reduce((sum, p) => sum + p.size, 0);

    // One range at most: "bytes=a-b", "bytes=a-" or "bytes=-n".
    let start = 0;
    let end = total - 1;
    let partial = false;
    const range = request.headers.get("Range");
    if (range) {
      const r = range.match(/^bytes=(\d*)-(\d*)$/);
      if (!r || (r[1] === "" && r[2] === "")) {
        return new Response("Bad range.\n", { status: 416, headers: { "Content-Range": `bytes */${total}` } });
      }
      if (r[1] === "") {
        start = Math.max(0, total - Number(r[2]));
      } else {
        start = Number(r[1]);
        if (r[2] !== "") end = Math.min(Number(r[2]), total - 1);
      }
      if (start > end || start >= total) {
        return new Response("Bad range.\n", { status: 416, headers: { "Content-Range": `bytes */${total}` } });
      }
      partial = true;
    }

    const headers = {
      "Content-Type": "application/zip",
      "Content-Length": String(end - start + 1),
      "Accept-Ranges": "bytes",
      "Content-Disposition": `attachment; filename="${file}"`,
      "Cache-Control": "no-store",
    };
    if (partial) headers["Content-Range"] = `bytes ${start}-${end}/${total}`;
    const status = partial ? 206 : 200;
    if (request.method === "HEAD") return new Response(null, { status, headers });

    // The pieces of each part that the range covers, in order.
    const pieces = [];
    let offset = 0;
    for (const p of parts) {
      const from = Math.max(start, offset);
      const to = Math.min(end, offset + p.size - 1);
      if (from <= to) pieces.push({ url: `${RELEASES}/${tag}/${p.name}`, from: from - offset, to: to - offset });
      offset += p.size;
    }

    // Streamed straight through. FixedLengthStream is Cloudflare's native pass-through: the runtime
    // copies the bytes, not JavaScript (a plain TransformStream ran out of the Worker's CPU time
    // after a few MB), and it insists on exactly this many bytes.
    const { readable, writable } = new FixedLengthStream(end - start + 1);
    ctx.waitUntil((async () => {
      try {
        for (const piece of pieces) {
          const response = await fetch(piece.url, {
            headers: { Range: `bytes=${piece.from}-${piece.to}` },
            redirect: "follow",
          });
          if (response.status !== 206) throw new Error(`GitHub answered ${response.status}`);
          await response.body.pipeTo(writable, { preventClose: true });
        }
        await writable.close();
      } catch (e) {
        await writable.abort(e);
      }
    })());
    return new Response(readable, { status, headers });
  },
};
