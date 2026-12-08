# Riftbound SMP — Paper 1.21.11, Java 21, Gradle

**STATUS: source complete for the written scope, but NEVER COMPILED and NEVER RUN.**
The authoring environment had no Gradle, no javac and no network, so there is no `RiftboundSMP.jar` here and nothing has been tested.
Expect some compile errors on the first build (Paper API names were written from memory) and expect gameplay bugs.

## Build
    gradle build          # -> build/libs/RiftboundSMP.jar  (copy into plugins/)

## Controls
- Melee weapons (Voidreaper, Stormbreaker, Bloodmoon, Frostbite, Soulcleaver, Riftwalker, Eclipse, Cataclysm):
  right-click = ability, sneak + right-click = ultimate.
- Ranged weapons (Solstice spear, Plaguebringer trident, Widowmaker crossbow): swap-hand key (F) = ability,
  sneak + F = ultimate, so normal throwing/shooting still works.
- Relics: right-click (shared cooldown config `relics.cooldown-seconds`).
- Revival: `/revive <player>` or `/revive mass` (permission `riftbound.revive`, default true).
- Admin: `/rb ...` (permission `riftbound.admin`). Tab completion lists every id.

## Implemented in source (untested)
- 11 weapons (no Dragonheart), centralized persistent cooldowns, persistent stacks/charges/souls (flush every 30s + on disable).
- Doomsday + 3 lives: stages, name colors, Fractured particles, location reveals, Forsaken combat buffs, duplicate-death guard,
  Riftbanished -> spectator, revived players restored to survival on next refresh.
- 3 altars (place/init/inspect), refuse to overwrite non-natural blocks, state persists in data.yml.
- Puzzles 1-6, lore books (7 + 3 Core books), 4 runes, 8 relics, 11 progression items, 3 Cores (genuine = issued uid).
- Standard revival (exactly 1 life; validate -> re-validate each pulse -> consume only at completion) and the secret mass revival
  (limited uses, consumes 3 Cores + vessel + sacrifice, persists story flag).
- Admin: give, test (no cooldown / no progression), cooldown, stacks, doomsday (incl. dry-run), lives, altar, core, ritual, puzzle,
  book progress, hint, reload — all permission-checked, argument-validated, audit-logged to plugins/RiftboundSMP/audit.log.

## Known gaps / decisions for the owner (do not treat as done)
- Killer bounty for Forsaken players: NOT implemented.
- Plague stacks and Frostbite chill are per-target and in-memory only (not wielder progression).
- Frostbite/Widowmaker "prison/root" use potion effects, not placed ice blocks (so builds are never touched).
- Shadow Clone is an armor stand decoy, not an AI clone. First Key only has lore/no sealed-chamber behavior. "Sealed chamber" not built.
- Relics, Heart of the Rift and First Core are admin-given only; no world loot/drop tables. Altar barrels are seeded with books,
  progression items and runes (see AltarManager seeds) — placeholder distribution, owner must approve.
- Mass revival vessel = Heart of the Rift, sacrifice = First Core (configurable). Story consequence = prison-weakened flag + broadcast.
- Every value tagged `[OWNER APPROVAL]` in config.yml is a placeholder.
- Cores are not consumed by standard revival; a per-Core cooldown limits reuse. Core duplication by external exploits is not detectable beyond uid registry.
