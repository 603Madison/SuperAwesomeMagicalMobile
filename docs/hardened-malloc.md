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

## Findings (2026-12-18)

The bionic integration is **not** a simple Scudo→hardened_malloc swap. GrapheneOS's bionic
(`platform_bionic`) does:

- **64-bit only.** hardened_malloc runs on `__LP64__`; 32-bit stays on Scudo (hardened_malloc's
  address-space costs don't fit 32-bit). So the patch is arch-gated.
- **Both allocators compiled in** on 64-bit (`BOTH_H_MALLOC_AND_SCUDO`): hardened_malloc is the
  default, Scudo stays available so a specific app can be dropped back to it (the "compatibility
  mode" the UI offers after a caught-bug crash). That means a dispatch-table switch, not a compile
  swap.
- **Custom init.** hardened_malloc is built with `CONFIG_SELF_INIT=false`, so bionic calls its init
  explicitly in the malloc init path (Scudo self-initialises). Getting this wrong bootloops.

**Decision:** port GrapheneOS's bionic hardened_malloc commits (the same cherry-pick approach we
used for the sandboxed-Play port), rather than hand-write a patch. Their series touches
`libc/Android.bp`, `libc/bionic/malloc_common.{h,cpp}`, the dispatch init and the memtag path.
Keep the diff in `patches/bionic/`. This is its own build-and-boot block, never rushed in with
other work.

**Source pinned & synced:** `external/hardened_malloc` at GrapheneOS `d84693b1` (main, 2026-12-03),
via `build/local_manifests/hardened_malloc.xml`. `sama-build sync` now installs every local
manifest, so the pinned revision is what the tree gets.

**Next:** port the bionic series into `patches/bionic/`, set `vm.max_map_count=1048576` in
`init.sama.rc`, build the emulator, and **boot-test before anything else**.

## What was actually built (2026-12-18)

GrapheneOS's bionic integration turned out to be **entangled with their whole platform** — it keys
the allocator choice off `get_prog_id()` (a GrapheneOS program-identification system), a
`/proc/self/attr/grapheneos_flags` SELinux process attribute, and extra `libc_globals` fields, none
of which exist in LineageOS. Porting it faithfully would mean pulling in that OS-wide machinery, not
a contained patch. So we did **not** port their series. Instead, a simpler, self-contained swap:

- **64-bit uses hardened_malloc; 32-bit stays on Scudo.** `libc/Android.bp` arch-gates it with
  `multilib.lib64` (define `USE_HARDENED_MALLOC`, undefine `USE_SCUDO`, link `libhardened_malloc`,
  exclude `libscudo`). 32-bit apps keep Scudo (hardened_malloc's address-space costs don't fit 32-bit).
- **No init wiring.** hardened_malloc initialises itself lazily — every `alloc()` calls `init()`
  under a mutex on first use — so bionic needs no explicit init call. We keep upstream's
  `CONFIG_SELF_INIT=false` (its early constructor would run at the wrong time inside libc). This is
  the key simplification that makes a correct integration feasible without GrapheneOS's init path.
- **`malloc_common.h`** gets a `USE_HARDENED_MALLOC` branch: define `H_MALLOC_PREFIX`, include
  `h_malloc.h`, map `Malloc(x)` to `h_x`. hardened_malloc exports every symbol bionic's dispatch
  table needs (checked against scudo.h).
- **`vm.max_map_count = 1048576`** in `init.sama.rc` at early-init.

**What we give up vs GrapheneOS:** no per-app "run this app on Scudo instead" compatibility switch
yet (an app that trips a hardened_malloc check is killed, with no one-tap fallback). That per-app
compat mode is a later addition, once the crash-reporter hook exists. For now hardened_malloc is on
for the whole OS on 64-bit, or off (revert the patch) — it is not yet wired to the Balanced preset.

**Testing:** emulator (x86_64, so it exercises the 64-bit path) build + boot test is the gate. If
the phone doesn't boot or apps crash, hardened_malloc does not ship. Status recorded with the build.

## The 39-bit problem and the fix

> **TL;DR:** picked up again 2026-12-22. The defaults don't fit the Pixel's kernel, so we shrink them. The emulator now has the phone's limit too, so it can catch this.

**What happened:** build `panther-20261219-0530` bootlooped the Pixel 7. Never published.

**Why:** the stock Pixel 7 kernel (`device/google/pantah-kernels/6.1/Image`, read from its embedded config) is `CONFIG_ARM64_VA_BITS=39`: 512 GiB of address space per process. hardened_malloc reserves `2 x CONFIG_CLASS_REGION_SIZE x 49` size classes up front. With the default 32 GiB that's ~3 TiB, so the reservation fails in every 64-bit process, including init. The x86_64 emulator gives 128 TiB, so the boot test passed.

**The fix, in order (each step must pass before the next):**
- [x] **Show the cause outside the phone** (2026-12-22). hardened_malloc built for Linux, under a 512 GiB limit: the default config dies at start ("failed to allocate slab region"); without the limit it runs.
- [x] **Shrink the regions** (`patches/external/hardened_malloc/0002`): `CONFIG_CLASS_REGION_SIZE` 1 GiB → 98 GiB reserved, 19% of 512 GiB. That alone also shrank the table of large (>128 KiB) allocations, which ran out at 6,144. So the table's size is now set separately (`CONFIG_MAX_REGION_TABLE_SIZE`, 262,144 slots); 50,000 live large allocations work. Trade-off: a little less randomization.
- [x] **A build check:** `build/check-kernel-va`, run by `sama-build pixel` before building. It reads the address-space limit from the phone's own kernel and stops if the allocator would take more than a quarter. The old config fails it; the new one passes.
- [ ] **Make the emulator as strict as the phone:** `init.sama-emu.rc` (emulator builds only) limits every process to 512 GiB. The **old** config must now FAIL the boot test; if it doesn't, the cause isn't understood.
- [ ] **Boot test and privacy check** of the new config under that limit.
- [ ] A Pixel build, in a release of its own, flashed with the owner watching.
