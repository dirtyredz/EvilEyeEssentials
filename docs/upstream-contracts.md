# Upstream contracts

Behaviour and the saved-data format were studied from the exact jars the Evil Eye NeoForge pack pinned
(migration cache `artifacts/evil-eye-pack/migration/neoforge-1.21.1/cache/mods/`) by decompiling for
behaviour and format only (study copy under `artifacts/minecraft-mods/jobs/2026-11-01-evileye-essentials-wave5/study/`).
Both are **All Rights Reserved**: no code, translations or assets were copied; this mod is an independent
implementation under MIT.

| Jar | SHA-256 | Licence |
|---|---|---|
| `ftb-essentials-neoforge-2101.1.10.jar` (FTB, CurseForge 410811 / file 8442866) | `a61de1b883ec9d6d652276f453e8e60b18bd315fef8c62f21d6545260d526587` | All Rights Reserved |
| `ftb-library-neoforge-2101.1.39.jar` (FTB library; SNBT reader and config) | `ca64bd1b5f335406900f74eeafacea5a3580a3933d61de6b6600a64eb12a9a95` | All Rights Reserved |

## Saved data (what the importer reads)

Directory `<world>/ftbessentials/`, SNBT in FTB Library's dialect (newline-separated entries, `key = value`,
comments, `true`/`false`).

`data.snbt` (world data), keys `warps`, `mute_timeouts`, `kits`:

- `warps`: compound, warp name to location.
- `mute_timeouts`: compound, player UUID string to end time (long, epoch millis).
- `kits`: compound, kit name to `{ items: [item compounds], cooldown: long seconds, auto_grant: bool }`
  (`auto_grant` written only when true). Items are stored in the format of the Minecraft version that wrote
  them; a 1.20.1 world has `Count`/`tag` items.

`playerdata/<uuid>.snbt` (one per player, online or not), keys `muted`, `fly`, `god` (bool), `nick` and
`recording` (`none`|`recording`|`streaming`) as strings, `last_seen` (location), `teleport_history` (list of
locations, oldest first), `homes` (home name to location), `kit_use_times` (kit name to long millis).
Player names are not stored.

Location: `{ dim: "namespace:path", x, y, z (ints), xRot, yRot (floats, optional) }`.

Ours: `FtbSnbt` reads the dialect; `FtbConversion` maps exactly these keys and archives anything else
(`UnknownField`) in the import report. A value of the wrong tag type, a non-UUID player file name, a name
differing only by letter case, and a location without `dim` and whole-number `x`/`y`/`z` are malformed and
block the import. Rotations of the wrong type are archived. Differences: names come from the server's profile
cache when known; a 1.20 item layout is refused instead of being loaded as a plain item.

Fixtures: `src/fixtures/ftb/trial/` (the owner's trial world, FTB 2101.1.10 files), `snapshot-1.20.1/` (the
older world's files with the 1.20 layout) and `config/ftbessentials-trial.snbt`, all byte-exact.

## Config (what the importer compares)

`config/ftbessentials.snbt` (2101.x; the world's `serverconfig/ftbessentials.snbt` for 2001.x). Absent keys
take the 2101.1.10 defaults. `FtbSettings` lists each difference against Essentials' config and never edits
either file.

| FTB key | Default | Ours |
|---|---|---|
| `<section>.<command>.enabled` | on | `[<section>.<command>] enabled`; see `Feature` |
| `teleportation.<cmd>.cooldown` | back 30, spawn/warp/home/tpa 10, rtp 600 | pack values: 60/60/10/60/60/600 |
| `teleportation.<cmd>.warmup` | 0 | `warmup` |
| `teleportation.back.max` / `only_on_death` | 10 / false | `max` / `onlyOnDeath` |
| `teleportation.home.max` / `home_min_y` | 1 / min int | `max` (3) / `minY` |
| `teleportation.admins_exempt_dimension_blacklists` | true | `adminsExemptDimensionBlacklists` |
| `teleportation.blacklists.from` / `to` | empty | `blacklists.from` / `to` |
| `teleportation.rtp.*` | tries 100, 500-25000, end blacklisted | `[teleportation.rtp]` camelCase keys |

Permission nodes: FTB's `ftbessentials.*` (via FTB Ranks or LuckPerms) become `evileye_essentials.*` NeoForge
nodes (`home.max`, `back.max`, `near.max_radius`, `rtp.custom_max`, `rtp.custom_min_max`, `<cmd>.cooldown`,
`<cmd>.warmup`); FTB's per-kit `give_me_kit.<kit>` becomes the single `give_me_kit` node.

## Behaviour deliberately kept

Command names and operator levels (player commands open, utilities level 2); a disabled group registers no
commands; commands register at the root with no namespace; cooldowns in memory only; `/playerspawn` on
`/spawn`'s timer; muted players can still run commands; `/back` records vanilla `/tp` and deaths; the
`ftbessentials:speed_boost` modifier id; the `ignore_rtp` tags (ours include `#ftbessentials:ignore_rtp`
optionally).

## Not carried over

FTB Team Bases `/spawn` override, `register_to_namespace` options, FTB Ranks and LuckPerms integration
classes (NeoForge's permission API covers both), FTB Essentials' tab-name packet (names are set server-side
through NeoForge events), and FTB Library's inventory sidebar buttons (rebuilt in Evil Eye Client).
