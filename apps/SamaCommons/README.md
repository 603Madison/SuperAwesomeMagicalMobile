# SamaCommons: our fork of Fossify Commons

[Fossify Commons](https://github.com/FossifyOrg/Commons) is the shared library every Fossify app is
built on. GPL-3.0, like the apps (a separate component, fine beside our Apache-2.0 ROM).
`build/build-messages` clones the pinned commit in `UPSTREAM`, applies `patches/`, and publishes it
to a local Maven repo as `7.1.3-sama1`, which SAM Messages uses (its patch 0004).

Patches:
1. **No "fake version" warning.** Fossify shows it in any app not named `org.fossify.*`, and its
   only button opens Google Play. Our forks are renamed and credited, so it's wrong for them.
2. **Keypad support (D85).** A clear focus ring while using keys (never in touch mode), left soft
   key / Menu opens the screen's menu, right soft key goes back. For the flip companion phone,
   and it helps keyboard users on any phone.
