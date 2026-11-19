#!/usr/bin/env python3
"""Privacy check: which servers did the phone contact, and were any of them Google's?

    privacy-report.py <capture.pcap> <report.md>

Reads a packet capture (tcpdump on the phone, or `emulator -tcpdump`) and lists:
- every name the phone looked up (DNS),
- every server name it opened a TLS connection to (SNI),
- every outside address it sent packets to.
Then it checks them against Google's domains and Google's public DNS addresses.

Exit code: 0 if nothing Google-owned was contacted, 1 if something was, 2 if the
capture couldn't be read. Standard library only, so it runs anywhere.
"""
import ipaddress
import struct
import sys
from collections import Counter, defaultdict

# Domains Google owns or runs, matched as the name itself or any subdomain.
GOOGLE_DOMAINS = [
    "google.com", "googleapis.com", "gstatic.com", "googleusercontent.com", "ggpht.com",
    "gvt1.com", "gvt2.com", "gvt3.com", "1e100.net", "android.com", "android.clients.google.com",
    "googlevideo.com", "youtube.com", "ytimg.com", "doubleclick.net", "googlesyndication.com",
    "googleadservices.com", "google-analytics.com", "googletagmanager.com", "app-measurement.com",
    "firebaseio.com", "firebase.google.com", "crashlytics.com", "withgoogle.com", "gmail.com",
    "googlemail.com", "chromium.org", "chrome.com", "googlezip.net", "googleblog.com",
    "goo.gl", "g.co", "recaptcha.net", "xn--ngstr-lra8j.com", "dns.google",
]
# Google Public DNS (used as a fallback resolver by some Android builds).
GOOGLE_IPS = {
    ipaddress.ip_address(a) for a in
    ("8.8.8.8", "8.8.4.4", "2001:4860:4860::8888", "2001:4860:4860::8844")
}
# Addresses inside the emulator's own virtual network don't count as servers.
LOCAL_NETS = [ipaddress.ip_network(n) for n in (
    "10.0.0.0/8", "172.16.0.0/12", "192.168.0.0/16", "127.0.0.0/8", "169.254.0.0/16",
    "224.0.0.0/4", "255.255.255.255/32", "0.0.0.0/32", "fe80::/10", "ff00::/8", "::1/128",
    "fc00::/7")]


def is_google(name: str) -> bool:
    name = name.lower().rstrip(".")
    return any(name == d or name.endswith("." + d) for d in GOOGLE_DOMAINS)


def is_local(ip) -> bool:
    return any(ip in net for net in LOCAL_NETS)


def packets(path):
    """Yields (link type, frame bytes) from a classic pcap file."""
    with open(path, "rb") as f:
        header = f.read(24)
        if len(header) < 24:
            return
        magic = header[:4]
        if magic in (b"\xd4\xc3\xb2\xa1", b"\x4d\x3c\xb2\xa1"):
            endian = "<"
        elif magic in (b"\xa1\xb2\xc3\xd4", b"\xa1\xb2\x3c\x4d"):
            endian = ">"
        else:
            raise ValueError("not a pcap file")
        linktype = struct.unpack(endian + "I", header[20:24])[0]
        while True:
            rec = f.read(16)
            if len(rec) < 16:
                return
            incl = struct.unpack(endian + "I", rec[8:12])[0]
            data = f.read(incl)
            if len(data) < incl:
                return
            yield linktype, data


def ip_payload(linktype, frame):
    """Returns (version, src, dst, protocol, payload) or None."""
    if linktype == 1:  # Ethernet
        if len(frame) < 14:
            return None
        ethertype = struct.unpack("!H", frame[12:14])[0]
        off = 14
        while ethertype == 0x8100 and len(frame) >= off + 4:  # VLAN
            ethertype = struct.unpack("!H", frame[off + 2:off + 4])[0]
            off += 4
        frame = frame[off:]
    elif linktype == 101:  # raw IP
        ethertype = 0x0800 if frame and frame[0] >> 4 == 4 else 0x86DD
    elif linktype == 113:  # Linux "cooked" capture (tcpdump -i any)
        if len(frame) < 16:
            return None
        ethertype = struct.unpack("!H", frame[14:16])[0]
        frame = frame[16:]
    elif linktype == 276:  # Linux "cooked" capture v2 (newer tcpdump -i any)
        if len(frame) < 20:
            return None
        ethertype = struct.unpack("!H", frame[0:2])[0]
        frame = frame[20:]
    else:
        return None
    if ethertype == 0x0800 and len(frame) >= 20:
        ihl = (frame[0] & 0x0F) * 4
        proto = frame[9]
        return 4, ipaddress.ip_address(frame[12:16]), ipaddress.ip_address(frame[16:20]), proto, frame[ihl:]
    if ethertype == 0x86DD and len(frame) >= 40:
        return 6, ipaddress.ip_address(frame[8:24]), ipaddress.ip_address(frame[24:40]), frame[6], frame[40:]
    return None


def dns_names(payload):
    """Question names in a DNS query."""
    if len(payload) < 12:
        return []
    flags, qdcount = struct.unpack("!HH", payload[2:6])
    if flags & 0x8000:  # a response; queries are enough
        return []
    names, off = [], 12
    for _ in range(qdcount):
        labels = []
        while off < len(payload):
            n = payload[off]
            off += 1
            if n == 0 or n & 0xC0:
                break
            labels.append(payload[off:off + n].decode("ascii", "replace"))
            off += n
        off += 4
        if labels:
            names.append(".".join(labels))
    return names


def _read_name(payload, off, depth=0):
    """A possibly compressed DNS name at off. Returns (name, offset after it)."""
    labels, end = [], None
    while off < len(payload) and depth < 16:
        n = payload[off]
        if n == 0:
            off += 1
            break
        if n & 0xC0 == 0xC0:  # pointer
            if off + 1 >= len(payload):
                break
            ptr = ((n & 0x3F) << 8) | payload[off + 1]
            if end is None:
                end = off + 2
            off, depth = ptr, depth + 1
            continue
        labels.append(payload[off + 1:off + 1 + n].decode("ascii", "replace"))
        off += 1 + n
    return ".".join(labels), (end if end is not None else off)


def dns_answers(payload):
    """(names, addresses) from a DNS response: every owner and CNAME target name, and the
    A/AAAA addresses each name resolved to, as {address: name}."""
    names, addrs = set(), {}
    if len(payload) < 12:
        return names, addrs
    flags, qd, an = struct.unpack("!HHH", payload[2:8])
    if not flags & 0x8000:
        return names, addrs
    off = 12
    try:
        for _ in range(qd):
            _, off = _read_name(payload, off)
            off += 4
        for _ in range(an):
            owner, off = _read_name(payload, off)
            rtype, _, _, rdlen = struct.unpack("!HHIH", payload[off:off + 10])
            off += 10
            rdata = payload[off:off + rdlen]
            names.add(owner.lower())
            if rtype == 1 and rdlen == 4:
                addrs[str(ipaddress.IPv4Address(rdata))] = owner.lower()
            elif rtype == 28 and rdlen == 16:
                addrs[str(ipaddress.IPv6Address(rdata))] = owner.lower()
            elif rtype == 5:  # CNAME: its target can be Google even when the asked name isn't
                target, _ = _read_name(payload, off)
                names.add(target.lower())
            off += rdlen
    except (IndexError, struct.error, ValueError):
        pass
    return names, addrs


def tls_sni(payload):
    """The server name from a TLS ClientHello, or None."""
    try:
        if len(payload) < 6 or payload[0] != 0x16 or payload[5] != 0x01:
            return None
        off = 5 + 4 + 2 + 32  # record header, handshake header, version, random
        off += 1 + payload[off]  # session id
        off += 2 + struct.unpack("!H", payload[off:off + 2])[0]  # cipher suites
        off += 1 + payload[off]  # compression methods
        end = off + 2 + struct.unpack("!H", payload[off:off + 2])[0]
        off += 2
        while off + 4 <= end:
            etype, elen = struct.unpack("!HH", payload[off:off + 4])
            off += 4
            if etype == 0:  # server_name
                nlen = struct.unpack("!H", payload[off + 3:off + 5])[0]
                return payload[off + 5:off + 5 + nlen].decode("ascii", "replace")
            off += elen
    except (IndexError, struct.error):
        return None
    return None


def main():
    pcap, out = sys.argv[1], sys.argv[2]
    lookups, tls, addresses = Counter(), Counter(), Counter()
    ports = defaultdict(set)
    answered, resolved = set(), {}  # names seen in DNS answers, address -> name
    try:
        for linktype, frame in packets(pcap):
            parsed = ip_payload(linktype, frame)
            if not parsed:
                continue
            _, src, dst, proto, payload = parsed
            if proto not in (6, 17) or len(payload) < 8:
                continue
            sport, dport = struct.unpack("!HH", payload[:4])
            if proto == 17:
                body = payload[8:]
                if dport == 53:
                    for name in dns_names(body):
                        lookups[name.lower()] += 1
                elif sport == 53:
                    names, addrs = dns_answers(body)
                    answered |= names
                    resolved.update(addrs)
            else:
                if len(payload) < 20:
                    continue  # truncated TCP header: nothing to read
                body = payload[(payload[12] >> 4) * 4:]
                if dport in (443, 853, 8443):
                    name = tls_sni(body)
                    if name:
                        tls[name.lower()] += 1
            if not is_local(dst):
                addresses[str(dst)] += 1
                ports[str(dst)].add(f"{'tcp' if proto == 6 else 'udp'}/{dport}")
    except (OSError, ValueError) as e:
        print(f"Couldn't read the capture: {e}", file=sys.stderr)
        return 2

    google = sorted({n for n in list(lookups) + list(tls) + list(answered) if is_google(n)})
    google_ips = sorted(a for a in addresses if ipaddress.ip_address(a) in GOOGLE_IPS)
    # An address the phone never looked up was hard-coded (or came from a lookup we couldn't
    # see, such as encrypted DNS). Either way it can't be shown not to be Google: fail on it.
    unexplained = sorted(a for a in addresses if a not in resolved and a not in google_ips)
    quic = sorted(a for a in addresses if "udp/443" in ports[a])
    passed = not google and not google_ips and not unexplained

    lines = ["# Privacy check", ""]
    lines.append("**Result: PASSED.** Nothing Google-owned was contacted." if passed else
                 "**Result: FAILED.** The phone contacted Google. Each item below is a to-do "
                 "for de-Googling (Phase 2).")
    lines.append("")
    if google or google_ips:
        lines += ["## Google contacts", ""]
        lines += [f"- `{n}` ({lookups.get(n, 0)} lookups, {tls.get(n, 0)} TLS connections)" for n in google]
        lines += [f"- `{a}` (Google Public DNS, {addresses[a]} packets)" for a in google_ips]
        lines.append("")
    if unexplained:
        lines += ["## Addresses with no DNS lookup", "",
                  "The phone contacted these without looking them up first (a hard-coded address, "
                  "or encrypted DNS), so the check can't tell who they belong to.", ""]
        lines += [f"- `{a}` ({', '.join(sorted(ports[a]))}): {addresses[a]} packets"
                  for a in unexplained]
        lines.append("")
    if quic:
        lines += ["## QUIC (UDP 443) connections", "",
                  "Encrypted HTTP/3, whose server name can't be read. Names come from DNS.", ""]
        lines += [f"- `{a}` ({resolved.get(a, 'no lookup')})" for a in quic]
        lines.append("")
    lines += ["## Every name looked up (DNS)", ""]
    lines += [f"- {'⚠️ ' if is_google(n) else ''}`{n}`: {c}" for n, c in sorted(lookups.items())] or ["- none"]
    lines += ["", "## Every TLS server name (SNI)", ""]
    lines += [f"- {'⚠️ ' if is_google(n) else ''}`{n}`: {c}" for n, c in sorted(tls.items())] or ["- none"]
    lines += ["", "## Every outside address", ""]
    lines += [f"- `{a}` {('= ' + resolved[a]) if a in resolved else '(no lookup)'} "
              f"({', '.join(sorted(ports[a]))}): {c} packets"
              for a, c in addresses.most_common()] or ["- none"]
    with open(out, "w") as f:
        f.write("\n".join(lines) + "\n")
    print("\n".join(lines[:4 + len(google) + len(google_ips) + len(unexplained) + 6]))
    return 0 if passed else 1


if __name__ == "__main__":
    sys.exit(main())
