#!/usr/bin/env python3
# Copyright (C) 2026 SuperAwesomeMagicalMobile
# SPDX-License-Identifier: Apache-2.0
"""Make a homelab profile: one file or QR code that sets a phone up for your own servers.

The profile's format, and what each part does, is in docs/homelab.md.

    tools/homelab-profile.py --name Home \\
        --wireguard phone.conf --vpn-for mobile --vpn-for wifi \\
        --ssid MyWifi --password --home-check nas.lan:8443 \\
        --private-dns dns.example.com --updates https://ota.example.com \\
        --out phone.json --qr phone.svg

It needs only Python and openssl. For the QR code it also needs either the "qrencode" program
or Python's "qrcode" or "segno" package.

A profile with a VPN or a Wi-Fi password in it is as secret as those are. Don't put it online,
and delete it once the phone is set up.
"""

import argparse
import base64
import getpass
import hashlib
import json
import os
import shutil
import ssl
import subprocess
import sys

QR_LIMIT = 2953  # the most bytes one QR code can hold
ADDRESSES = {
    "calendar": "calendar and contacts server (CalDAV/CardDAV)",
    "push": "ntfy server",
    "tailscale": "Headscale server",
    "ai": "AI server",
    "backup": "WebDAV folder for backups",
    "matrix": "Matrix server",
}


def die(message):
    sys.exit(f"homelab-profile: {message}")


def split_server(text):
    """"nas.lan:8443" or "[fd00::1]:8443" as a name and a port (443 if there's none)."""
    text = text.removeprefix("https://").split("/")[0]
    if text.startswith("["):
        host, _, port = text[1:].partition("]")
        port = port.removeprefix(":")
    elif text.count(":") > 1:
        host, port = text, ""
    else:
        host, _, port = text.partition(":")
    if not host or (port and not port.isdigit()):
        die(f"can't read the server address {text!r}")
    return host, int(port or 443)


def fetch_pin(server):
    """The SHA-256 of the public key in the certificate the server shows right now."""
    host, port = split_server(server)
    try:
        cert = ssl.get_server_certificate((host, port), timeout=10)
    except OSError as e:
        die(f"couldn't get the certificate of {server}: {e}\n"
            "Run this at home, on your own network, or give the key with --home-check-pin.")
    pem = subprocess.run(["openssl", "x509", "-pubkey", "-noout"], input=cert.encode(),
                         capture_output=True, check=True).stdout
    key = subprocess.run(["openssl", "pkey", "-pubin", "-outform", "DER"], input=pem,
                         capture_output=True, check=True).stdout
    return base64.b64encode(hashlib.sha256(key).digest()).decode()


def write_private(path, data):
    """Write a file only its owner can read, also when it was there already."""
    fd = os.open(path, os.O_WRONLY | os.O_CREAT | os.O_TRUNC, 0o600)
    with os.fdopen(fd, "wb") as f:
        os.fchmod(f.fileno(), 0o600)
        f.write(data)


def make_qr(text):
    """The QR code as an SVG picture."""
    if shutil.which("qrencode"):
        return subprocess.run(["qrencode", "-8", "-l", "L", "-t", "SVG", "-o", "-"],
                              input=text.encode(), capture_output=True, check=True).stdout
    import io
    out = io.BytesIO()
    try:
        import segno
        segno.make(text, error="l", micro=False, boost_error=False).save(out, kind="svg", scale=4, border=4,
                                                                         light="white")
        return out.getvalue()
    except ImportError:
        pass
    try:
        import qrcode
    except ImportError:
        die("making a QR code needs qrencode, or Python's qrcode or segno package. "
            "Install one, or leave out --qr and copy the file to the phone.")
    code = qrcode.QRCode(error_correction=qrcode.constants.ERROR_CORRECT_L, border=4)
    code.add_data(text)
    code.make(fit=True)
    rows = code.get_matrix()
    path = "".join(f"M{x} {y}h1v1h-1z" for y, row in enumerate(rows) for x, dark in enumerate(row) if dark)
    n = len(rows)
    return (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {n} {n}" width="{n * 4}" height="{n * 4}" '
            f'shape-rendering="crispEdges"><path fill="#fff" d="M0 0h{n}v{n}H0z"/><path d="{path}"/></svg>\n').encode()


def main():
    p = argparse.ArgumentParser(description="Make a homelab profile for the phone (docs/homelab.md).")
    p.add_argument("--name", default="", help="what the phone calls this profile")
    p.add_argument("--wireguard", metavar="FILE", help="a WireGuard config made for this one phone")
    p.add_argument("--vpn-name", default="home", help="the VPN's name on the phone (default: home)")
    p.add_argument("--vpn-for", action="append", choices=["wifi", "mobile"], default=[],
                   help="use the VPN by itself on Wi-Fi or on mobile data (can be given twice)")
    p.add_argument("--ssid", help="the name of your home Wi-Fi, to trust it")
    p.add_argument("--password", action="store_true",
                   help="also put the Wi-Fi password in (asks for it), so the phone can join")
    p.add_argument("--home-check", metavar="SERVER",
                   help="an https server at home that proves it's your network, like nas.lan:8443")
    p.add_argument("--home-check-pin", metavar="KEY",
                   help="its key, if this computer can't reach it (otherwise it's looked up)")
    p.add_argument("--home-dns", metavar="NAME", help='Private DNS on your home Wi-Fi: a server name, or "off"')
    p.add_argument("--private-dns", metavar="NAME", help="Private DNS server everywhere else")
    p.add_argument("--network-check", metavar="SERVER", help="network check server")
    p.add_argument("--time", metavar="SERVER", help="time server")
    p.add_argument("--location", metavar="SERVER", help="location server")
    p.add_argument("--updates", metavar="ADDRESS", help="your copy of our phone updates")
    for key, what in ADDRESSES.items():
        p.add_argument(f"--{key}", metavar="ADDRESS", help=f"{what}; the phone shows it for you to fill in")
    p.add_argument("--out", metavar="FILE", help="where to save the profile (default: print it)")
    p.add_argument("--qr", metavar="FILE.svg", help="also save it as a QR code")
    a = p.parse_args()

    if a.vpn_for and not a.wireguard:
        die("--vpn-for needs --wireguard")
    if not a.ssid and (a.password or a.home_check or a.home_dns):
        die("--password, --home-check and --home-dns need --ssid")
    if a.home_check_pin and not a.home_check:
        die("--home-check-pin needs --home-check")

    profile = {"sama_homelab": 1}
    if a.name:
        profile["name"] = a.name
    if a.wireguard:
        with open(a.wireguard, encoding="utf-8") as f:
            # Comments and empty lines only make the QR code bigger.
            lines = [line.split("#")[0].strip() for line in f]
        vpn = {"name": a.vpn_name, "wireguard": "\n".join(line for line in lines if line)}
        if a.vpn_for:
            vpn["use_for"] = sorted(set(a.vpn_for))
        profile["vpn"] = vpn
    if a.ssid:
        wifi = {"ssid": a.ssid}
        if a.password:
            wifi["password"] = getpass.getpass(f"Password of {a.ssid}: ")
            if not 8 <= len(wifi["password"]) <= 63:
                die("a Wi-Fi password has 8 to 63 characters")
        if a.home_check:
            pin = a.home_check_pin or fetch_pin(a.home_check)
            print(f"Home check: {a.home_check} has the key {pin}", file=sys.stderr)
            wifi["home_check"] = {"server": a.home_check, "pin": pin}
        if a.home_dns:
            wifi["private_dns"] = a.home_dns
        profile["wifi"] = wifi
    for key in ["private_dns", "network_check", "time", "location", "updates", *ADDRESSES]:
        if value := getattr(a, key):
            if key in ADDRESSES and not value.startswith(("https://", "http://")):
                die(f"--{key} needs a full address, starting with https://")
            profile[key] = value
    if not profile.keys() - {"sama_homelab", "name"}:
        die("nothing to put in the profile; see --help")

    if a.out:
        write_private(a.out, (json.dumps(profile, indent=2, ensure_ascii=False) + "\n").encode())
        print(f"Saved {a.out}", file=sys.stderr)
    elif not a.qr:
        print(json.dumps(profile, indent=2, ensure_ascii=False))
    if a.qr:
        text = json.dumps(profile, separators=(",", ":"), ensure_ascii=False)
        size = len(text.encode())
        if size > QR_LIMIT:
            die(f"the profile is {size} bytes, and a QR code holds {QR_LIMIT}. Use the file instead (--out).")
        write_private(a.qr, make_qr(text))
        print(f"Saved {a.qr}", file=sys.stderr)
    if a.wireguard or a.password:
        print("It holds your VPN key or Wi-Fi password. Delete it once the phone is set up.", file=sys.stderr)


if __name__ == "__main__":
    main()
