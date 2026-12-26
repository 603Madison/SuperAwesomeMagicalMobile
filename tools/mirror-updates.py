#!/usr/bin/env python3
# Copyright (C) 2026 SuperAwesomeMagicalMobile
# SPDX-License-Identifier: Apache-2.0
"""Keep a copy of our phone updates in a folder that your own web server shares (docs/homelab.md).

    tools/mirror-updates.py https://ota.example.com /srv/www/ota

The first word is the address the folder has on your server. Run it every day from cron or a
systemd timer: it downloads what's new, checks it, and only then changes the list phones read.
It needs only Python. Each update is about 2 GB, and the list names the newest few.
"""

import argparse
import hashlib
import json
import os
import re
import sys
import urllib.request

LIST = "https://raw.githubusercontent.com/603Madison/SuperAwesomeMagicalMobile/ota/{device}.json"


def sha256(path):
    with open(path, "rb") as f:
        return hashlib.file_digest(f, "sha256").hexdigest()


def fetch(url):
    if not url.startswith("https://"):
        sys.exit(f"mirror-updates: not an https address: {url}")
    request = urllib.request.Request(url, headers={"User-Agent": "mirror-updates"})
    return urllib.request.urlopen(request, timeout=60)


def main():
    p = argparse.ArgumentParser(description="Keep a copy of our phone updates (docs/homelab.md).")
    p.add_argument("address", help="the folder's address on your server, like https://ota.example.com")
    p.add_argument("folder", help="the folder your web server shares")
    p.add_argument("--device", default="panther", help="the phone's model name (default: panther, the Pixel 7)")
    p.add_argument("--keep", type=int, default=1, help="how many of the newest updates to have (default: 1)")
    a = p.parse_args()
    if not a.address.startswith("https://"):
        sys.exit("mirror-updates: the phone only accepts https addresses")
    if not re.fullmatch(r"[a-z0-9_]+", a.device) or a.keep < 1:
        sys.exit("mirror-updates: --device or --keep isn't right")

    with fetch(LIST.format(device=a.device)) as r:
        builds = json.load(r)
    builds = sorted(builds, key=lambda b: b["datetime"], reverse=True)[:a.keep]
    if not builds:
        sys.exit("mirror-updates: the list is empty; nothing changed")
    os.makedirs(a.folder, exist_ok=True)
    wanted = set()
    for build in builds:
        for file in build["files"]:
            name = file["filename"]
            if not re.fullmatch(r"[A-Za-z0-9][A-Za-z0-9._-]*\.zip", name):
                sys.exit(f"mirror-updates: odd file name {name!r}; nothing changed")
            wanted.add(name)
            path = os.path.join(a.folder, name)
            if not (os.path.exists(path) and os.path.getsize(path) == file["size"]):
                print(f"Downloading {name} ({file['size'] // 1_000_000} MB)")
                part = path + ".part"
                with fetch(file["url"]) as r, open(part, "wb") as out:
                    while chunk := r.read(1 << 20):
                        out.write(chunk)
                if sha256(part) != file["sha256"]:
                    os.remove(part)
                    sys.exit(f"mirror-updates: {name} arrived damaged; nothing changed")
                os.replace(part, path)
            file["url"] = f"{a.address.rstrip('/')}/{name}"

    # The list goes last, so a phone never hears about a file that isn't there yet.
    path = os.path.join(a.folder, f"{a.device}.json")
    with open(path + ".part", "w", encoding="utf-8") as f:
        json.dump(builds, f, indent=2)
        f.write("\n")
    os.replace(path + ".part", path)
    for name in os.listdir(a.folder):  # older updates of this phone
        if re.fullmatch(rf"SuperAwesomeMagicalMobile-{a.device}-.*-ota\.zip", name) and name not in wanted:
            os.remove(os.path.join(a.folder, name))
    print(f"Up to date: {', '.join(sorted(wanted))}")


if __name__ == "__main__":
    main()
