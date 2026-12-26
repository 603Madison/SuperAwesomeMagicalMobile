# Which pull request goes into which release

**Written 2026-12-26. This is a suggestion. Nothing is merged yet, and you decide.**

## TL;DR

- All the open work fits together. I merged everything in a throwaway copy. **No code clashes, only text in the docs.**
- **Release 1:** the automatic-build fix, SAM Messages, and the big Pixel 7 pull request (#15).
- **Release 2:** finding places without Google, Google in its own space, and a nicer home screen.
- **After that:** one security feature per release, the riskiest ones last (D84).
- You don't have to click through this. **Say "go ahead with release 1"** and Claude does the merging, the build and the tests.

## Three things to know first

1. **Merging doesn't start a build.** The Sunday build only runs when Google has a new security update or new Pixel firmware. Otherwise it says "nothing new" and stops. To get a release sooner, Claude has to build one at night.
2. **The next automatic build takes everything that is in `main`,** and publishes itself if the tests pass (D60). So don't merge a security feature until the release before it is out and works on your phone.
3. **The next release needs the cable once.** Updating from the phone itself is broken in every release so far. The fix (#13) is in `main`, but not in a release yet. After release 1, updates should install on the phone.

## Release 1: what's finished

Merge in this order:

- [ ] **#26** Automatic build keeps the lockable releases. Do this one first, whatever you decide about the rest.
- [ ] **#9** Flip phone 0.4.0
- [ ] **#10** Text extras and encrypted Matrix copies
- [ ] **#14** Car, browser and QR sign-in, calls on both phones
- [ ] **#17** Picture and group messages to Matrix
- [ ] **#19** Scheduled texts no longer get lost
- [ ] **#15** Everything new on the Pixel 7
- [ ] **#28** The "What's new" text, and a switch for the question mark button

Before merging:

- [ ] SAM Voice sama6 and SAM Messages sama12 are built and pass on the emulator
- [ ] SAM Messages sama13 (#19) is built, and scheduled texts pass on the emulator. If that takes too long, #19 can wait for release 2.

After merging, before the build:

- [ ] Build SAM Messages, SAM Voice and the Android Auto app again as release apps. The ROM uses finished app files from the build machine, and those are still the old versions (sama5, sama3, and Android Auto from December 12). **Without this step, calls on both phones and driving mode won't work.**
- [ ] On the emulator: open "What's new", read the text, and try the question mark switch at the bottom

On your phone afterwards:

- [ ] A normal call and a normal text
- [ ] Your main number on both phones
- [ ] Speech to text with the real microphone
- [ ] Updating from the phone itself (at the next release)

## Release 2: useful things that aren't risky

- [ ] **#16** Find towns and ZIP codes without Google
- [ ] **#25** Google in its own private space
- [ ] **#29** Home screen: a panel behind the bottom icons, and a purple search icon. Only looks, with a switch. It can also wait

Before merging:

- [ ] Move #25. It sits on top of the security features, so merging it as it is would bring them all along. I checked that its patches also apply without them.
- [ ] A full build with all three, boot test and privacy check
- [ ] Look at the new setup texts, and try the Play Store in the private space
- [ ] For #29: look at the home screen in light and dark mode, try folders and dragging icons, and add a line to What's new

## Releases 3 to 8: one security feature each

Each one needs a full build, the boot test and the privacy check, and then a few days on your phone before the next.

| Release | What | Can you turn it off? | Test this first |
|---|---|---|---|
| 3 | **#18** Apps can't see what you copied until you paste | Off until you turn it on | Paste from the keyboard and in browsers; the settings pages |
| 4 | **#20** Only run the code the app came with | Off until you turn it on | The settings pages; a few real apps with it on |
| 5 | **#21** Check updates of built-in apps at every start | No switch in Settings | Apps in several parts; what happens if the check itself crashes |
| 6 | **#22** Kernel hardening | No switch in Settings | That the Pixel starts. Its two extra boot options stay off; we try those by hand, together |
| 7 | **VPN leak blocking** (branch `claude/vpn-leaks`, no pull request yet) | Mostly: it follows "Block connections without VPN" | That the Pixel starts; VPN on, off and blocked |
| 8 | **hardened_malloc** (branch `claude/hardened-malloc-39bit`, no pull request yet) | Not yet | That the Pixel starts, with you there and the cable ready |

- #20 needs #18, so those two stay in this order.
- Releases 6, 7 and 8 change parts the phone needs to start. That's why they come last. The emulator can't fully test them, because its kernel isn't the Pixel's.

**#23 and #24 are only text** (the plan for built-in apps, and the design for root). They sit on top of #22, so merge them after it.

**#12 stays closed off:** it's for other phones, and we're only doing the Pixel 7 for now.

## How to merge (for whoever does it)

- **Use "Create a merge commit".** Not squash and not rebase: the pull requests are stacked, and those two would break the ones on top.
- **Change the base to `main` before merging the next one in a stack.** #10, #14, #17, #19, #28 and #29 each point at the branch below them. Merged as they are, they go into that branch, not into `main`.
- **Text clashes to expect,** all in docs:

| When | File | What to do |
|---|---|---|
| #15 after the Messages ones | `NOTICE`, `docs/DECISIONS.md` | Keep both sides |
| #18 after #16 | `docs/DECISIONS.md` | Keep both sides |
| #21 after #18, #20 or #22 | `ROADMAP.md`, `docs/grapheneos-features.md` | Line by line. Keep the newer text for each feature. Keeping both sides would list features twice |
| `claude/vpn-leaks` | `ROADMAP.md`, `docs/DECISIONS.md` | `ROADMAP.md`: keep the text from `main`. `docs/DECISIONS.md`: keep both sides |

## What I checked

- [x] Merged all the open branches above in this order in a throwaway copy, without #12. #28 and #29 came later and weren't in that copy
- [x] Every patch applies to a clean copy of the Android source: with everything merged, after the Messages pull requests, after #15, and with each later feature on top of #15 (#20 together with #18)
- [x] The patches for SAM Messages, SAM Voice, SAM Store, Android Auto and GmsCompat apply to their own sources
- [x] No patch number or decision number is used twice. The VPN branch had two clashes, and its patches have new numbers now
- [ ] **Not checked: that it all builds together.** That takes a full build at night. "Applies" only means the patches fit
