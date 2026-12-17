# hardened_malloc integration plan

**Status:** groundwork (2026-12-17). Not built or boot-tested yet. This is the first GraphenesOS
wave-4 hardening feature (D84). It is written down here so the build-and-boot work is careful and
reversible, because a broken allocator bootloops the phone.

## TL;DR

Android uses Scudo as its hardening allocator. GrapheneOS replaces it with **hardened_malloc**, a
stronger allocator (randomized, guard pages, slab isolation, zero-on-free). We bring it in as
`external/hardened_malloc`, point bionic's libc at it, raise `vm.max_map_count`, and boot-test it
on the emulator **before** any phone sees it.

## Why it's risky

- The allocator is the most load-bearing piece of userspace. A bad build means **every** process
  crashes, i.e. a bootloop. So: emulator boot test first, every time; keep it behind the Balanced
  preset so it can be turned off; never ship a hardened_malloc change in the same release as other
  risky work.
- hardened_malloc needs `vm.max_map_count` far above the stock value (it maps many guard regions).
  GrapheneOS sets `1048576`. Without it, apps that make many mappings get OOM-killed.

## Approach (the plan to build next)

1. **Source.** Add `external/hardened_malloc` from `GrapheneOS/hardened_malloc`, pinned to the tag
   that matches this Android version's bionic. *Must be validated against Android 17 / lineage-24
   bionic — do not assume "latest" fits; GrapheneOS tags track their own OS.* Staged as a local
   manifest (`.repo/local_manifests/hardened_malloc.xml`), not wired into the live sync until the
   version is confirmed, so a wrong pin can't break the weekly auto-update.
2. **bionic.** Patch `bionic/libc` so libc loads libhardened_malloc instead of Scudo for the OS and
   apps (GrapheneOS's `libc_globals` / allocator-selection change, adapted). Keep the diff small and
   in `patches/bionic/`.
3. **sysctl.** Set `vm.max_map_count=1048576` in `init.sama.rc` (we already own an init rc).
4. **Preset.** On in Balanced and Hardened; in Relaxed, OS-only (D17, matches grapheneos-features.md).
5. **Compatibility mode.** When an app is killed by a hardened_malloc check, offer a one-tap
   "compatibility mode for this app" that runs it on the standard allocator (later; the crash
   reporter work in the same wave provides the hook).

## Testing gate (never skipped)

- `sama-build emu` → `sama-build boot` must pass (the phone boots and settles).
- A spot check that apps launch (Settings, SAM Store, Messages, a browser).
- Only then a Pixel build, and only then an OTA.

## Links

- grapheneos-features.md, wave 4.
- GrapheneOS hardened_malloc: https://github.com/GrapheneOS/hardened_malloc (README documents the
  Android integration and the max_map_count requirement).
