# Root: the design

**TL;DR**
- **Recommendation: a small root tool of our own, called SAM Root here.** Not KernelSU.
- You don't give an app "root". You give it **one job**, such as "Firewall", for a limited time, with your PIN or fingerprint.
- Even with a job, an app can't read other apps' files, change the system or switch off Android's security rules.
- **The price:** apps that expect full root won't work. That includes full-phone backup apps, Magisk-style modules and most file managers with root.
- This is a design. No code yet. **Three questions for the owner are at the end.** The first one, "what do you want root for?", decides the rest.

The goals were set in D9 and aren't up for discussion here: off by default, built into our signed build, PIN or fingerprint for each grant, time limits, indicator, log, "revoke all".

## The two options

| | KernelSU | SAM Root (our own) |
|---|---|---|
| What it is | A module that changes the running kernel | A small helper program that Android starts, only when root is on |
| What an app gets | By default everything, with SELinux rules not enforced for it. A profile can limit it. | One named job. Nothing else is possible. |
| Changes Android's security rules | Yes, while the phone runs | No. The rules are fixed when we build. |
| Locked bootloader | The project says it needs an unlocked one. Signing it into our own build should be possible, but we haven't tried it. | Yes. It's a normal part of the signed system. |
| Google's Pixel 7 kernel | Stays, but the module must fit each kernel version | Stays, nothing to match |
| PIN, time limits | We found neither in its app. We'd have to write our own app for it. | Built in from the start |
| Size | About 39,000 lines, a large part of it in the kernel | Small. LineageOS's old root tool was about 1,600 lines. |
| Works with today's root apps | Most of them | Only a few, or apps we adapt |
| License | GPL-2.0-only (kernel part), GPL-3.0-or-later (the rest) | Apache-2.0, like this repo |

## Why not KernelSU

It's a serious project, and for a phone with an unlocked bootloader it's a reasonable choice. It fits our goals badly:

- **It switches off the protection we'd rely on.** Its root area is "permissive": Android's SELinux rules are written down but not enforced. Android refuses to build a normal release with an area like that. KernelSU gets around this by changing the rules in the running kernel.
- **A mistake in it is a mistake in the kernel**, the innermost part of the phone. It has had bugs that let another app pretend to be its manager app: [CVE-2023-46139](https://nvd.nist.gov/vuln/detail/CVE-2023-46139), [CVE-2023-49794](https://nvd.nist.gov/vuln/detail/cve-2023-49794) and [one described by Zimperium](https://www.zimperium.com/blog/the-rooting-of-all-evil-security-holes-that-could-compromise-your-mobile-device). These were in old versions.
- **Kernel updates can break it.** The module has to match the kernel. A related project had [a report of exactly that](https://github.com/KernelSU-Next/KernelSU-Next/issues/1807) in December 2026.
- **It replaces the first program that runs at startup.** If that fails, the phone may not start.

## What a normal release allows

We release `user` builds (D77). We took the Pixel 7's real security rules, added a test area for a root tool, and ran the same check the build runs (2026-12-26). This only checks which rules a build accepts. Nothing ran on a phone or the emulator.

| A root tool could | The build refuses |
|---|---|
| Change firewall rules | Reading or changing other apps' files |
| Read the system log and kernel log | Ignoring file permissions (what makes root "root" for files) |
| See and stop all running apps | Reading the files that protect your PIN and keys |
| Change network settings in the kernel | Changing system files, or covering them with others |
| Read some system files | Raw access to the storage |
| | Running programs from an app's own folder |
| | Loading new SELinux rules or switching SELinux off |

So **full root doesn't fit in a normal release.** We'd have to cut holes in Android's own rules, for every phone, even with root switched off. Limited root fits without any holes.

**The check isn't enough on its own.** Three dangerous things pass it, so our tool must never have them:

- **Loading kernel modules.** Google's Pixel 7 kernel also accepts unsigned ones. That would be full control.
- **Writing to the boot partition.** A locked phone would then refuse to start.
- **Talking to Android's system server as root.** Android gives user 0 (root) nearly every permission without asking. A root command could then read your texts or grant itself permissions. So jobs can't talk to the system server.

Each of these gets its own `neverallow` rule, so that a later mistake stops the build.

## How it works

**The parts**

1. **SAM Root page** in Settings, under the advanced security settings. It has the main switch, the jobs, the running grants and the log.
2. **A gatekeeper in the system server.** It knows for certain which app is asking, shows the question, keeps the time and writes the log.
3. **The helper.** Android starts it only while the main switch is on. It listens only to the gatekeeper, never to apps.
4. **One SELinux area per job.** A firewall app can't read the log, and a log app can't touch the firewall.

**One grant, step by step**

1. An app asks for a job, for example "Firewall".
2. You see a full-screen question: which app, which job, and what that job can do in plain words. "No" is the default.
3. You pick how long: **15 minutes** (default), 1 hour, or until restart.
4. You confirm with your PIN or fingerprint.
5. The helper runs the job. An icon stays in the status bar the whole time. Tapping it shows who has what, and **"Stop all"**.
6. When the time is up, the job is stopped, including any programs it started.

**Fixed rules**

- Grants are kept in memory only. **A restart ends all of them.**
- Locked phone: nobody can ask.
- Ask and get "No" three times: the app can't ask again until you allow it on the page.
- An app update or reinstall ends its grant.
- Only the main user. Never in other profiles, Private Space or the Google box.
- Turning the main switch on needs your PIN too.
- "Stop all" needs no PIN. Stopping should always be easy.
- The log says which app, which job, when, how long, and which commands. Apps can't change or delete it.
- **No modules.** They run from storage that verified boot doesn't check.

**The first two jobs we suggest**

| Job | What it can do | What can go wrong |
|---|---|---|
| **Firewall** | Change the firewall rules | It can cut off your internet, or open what our per-app network rules and VPN block |
| **Look inside** | Read the system log, see running programs | Logs can contain private things, such as names of networks and apps |

## The risks that stay

- **You can be tricked into saying yes.** A clear question and a PIN help. They don't stop a convincing lie.
- **What a job changed can stay changed** after "Stop all". Firewall rules go back to normal after a restart.
- **Our own code can have bugs,** and it's new. That's why it's small, listens only to the system server, and doesn't run at all while the switch is off.
- **A kernel bug beats everything here.** The same is true without root.
- **Some apps look for root** and refuse to work, for example banking apps. We won't hide it from them.
- **More work for us** at every new Android version than using nothing. Less than keeping a kernel module working, we expect.

## Checklist to build it

Nothing here starts before the owner has answered the questions.

- [ ] The gatekeeper's rules (time, restart, three times "No", main user only) as plain code with tests
- [ ] The helper, off by default, with the "Look inside" job. LineageOS's old tool (Apache-2.0) is useful to read.
- [ ] SELinux areas and the `neverallow` rules
- [ ] The question, the status bar icon, "Stop all", the log and the Settings page
- [ ] The "Firewall" job. First find out how it gets along with Android's own firewall rules.
- [ ] Tests on the emulator, on a `user` build: another app pretending to be the asker, a job trying to leave its area, a program that keeps running after "Stop all", other profiles, a restart in the middle
- [ ] A security review of its own
- [ ] It ships alone in its release (D84), switched off

## Questions for the owner

1. **What do you want to use root for?** Name the apps or tasks. If it's mostly firewall and logs, this design fits. If it's something else, it may be better as a normal setting, without any root.
2. **Is limited root enough?** We recommend yes. The other choice is full root in a separate test build that never becomes a normal release. We don't recommend full root in normal releases.
3. **May we drop modules completely?** D9's design said "off by default". We recommend leaving them out, because they get around verified boot.
