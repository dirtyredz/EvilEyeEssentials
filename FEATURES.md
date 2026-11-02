# Features

All behaviour runs on the logical server; clients without the mod see the results. Settings:
`config/evileye_essentials-common.toml`. Every command group has `enabled` (default true, except `/rtp`);
a disabled group registers no commands. Levels: "all" needs no operator, "L2" is game master, "L3" is admin.
Defaults are the Evil Eye pack's FTB Essentials values.

## Teleporting (`commands/teleport/`, `teleport/`)

| Command | Who | Notes |
|---|---|---|
| `/home [name]`, `/sethome [name]`, `/delhome [name]`, `/listhomes [player]` | all (`/listhomes <player>`: L2 or singleplayer) | default home name is `home`; `[teleportation.home] max = 3`, `minY` |
| `/warp <name>`, `/listwarps` | all | server-wide warps |
| `/setwarp`, `/delwarp` | L2 | |
| `/back` | all | history of earlier locations (teleports and deaths); `[teleportation.back] max = 10`, `onlyOnDeath` |
| `/spawn`, `/playerspawn` | all | `/playerspawn` (bed or respawn anchor) runs on `/spawn`'s timer |
| `/tpa`, `/tpahere`, `/tpaccept`, `/tpdeny` | all | clickable Accept/Deny; requests last 60 s, never saved |
| `/rtp [max] [min max]` | all | off by default; distance 500-25000 from 0,0, 100 tries; custom distances need permission nodes |
| `/teleport_last`, `/tpx`, `/jump`, `/tp_offline` (`/tpo`) | L2 | last seen position, same position in another dimension, looked-at block, offline player |

- Timed commands (back, spawn, warp, home, tpa, rtp) have a per-player cooldown and warm-up in seconds,
  kept in memory only (a restart clears them). Defaults: home, back, spawn, tpa 60; warp 10; rtp 600; warm-up 0.
- Every teleport goes through one path: cooldown, dimension lists, a cancellable event, warm-up, then the
  move. `[teleportation.blacklists] from/to` list dimensions (`mod:*` matches a namespace); operators ignore
  them while `adminsExemptDimensionBlacklists` is on.
- `/rtp` avoids `#evileye_essentials:ignore_rtp` blocks and biomes (these include FTB's `ignore_rtp` tags),
  stays inside the world border, and in a ceilinged dimension searches up from sea level. It never works in
  `minecraft:the_end` by default (`dimensionBlacklist`).

## Kits (`kits/`, `commands/KitCommands.java`)

`/kit` (L2): `create_from_player_inv|create_from_player_hotbar|create_from_block_inv <name> [cooldown]`,
`delete`, `list`, `show`, `give <players> <name>`, `put_in_block_inv`, `cooldown`, `reset_cooldown`,
`set_autogrant`. `/give_me_kit <name>` (all; non-operators need the `give_me_kit` node). Cooldown 0 is
none, `*` (stored negative) is once per player, otherwise seconds (`30s 5m 1.5h 2d 1w`). Auto-grant kits
are given on login. Items are stored in the 1.21.1 item format.

## Chat and names (`players/`)

`/mute <player> [duration]`, `/unmute` (L2; muted chat is dropped with a notice, commands still work;
timed mutes end by wall clock). `/nickname [name]` (all), `/nicknamefor <player> [name]` (L2), at most 30
characters. `/recording` and `/streaming` mark a status in chat and the player list (another player's: L2).

## Operator utilities (L2)

`/heal`, `/feed`, `/extinguish`, `/fly`, `/god` (each on yourself or a named player; fly and god are saved
and re-applied every tick), `/speed [percent [player]]` (bare `/speed` is open to all; the boost keeps FTB's
`ftbessentials:speed_boost` modifier id), `/hat`, `/near [radius] [player]`, `/invsee <player>`,
`/enderchest [player]` (own: all), `/open crafting|stonecutter|anvil|smithing` (workstation menus without
the block; vanilla menus, so the server validates clicks).

## Misc (all)

`/kickme`, `/trashcan` (destroys what is left on close), `/leaderboard <statistic>` (deaths, time_played,
deaths_per_hour, player_kills, mob_kills, damage_dealt, jumps, distance_walked, time_since_death; top 20
known players, zeros left out, offline players read from `stats/<uuid>.json`).

## Permission nodes (`permissions/`)

NeoForge permission API nodes under `evileye_essentials.`: `home.max`, `back.max`, `near.max_radius`,
`rtp.custom_max`, `rtp.custom_min_max`, `give_me_kit`, and `<timer>.cooldown` / `<timer>.warmup` per timed
command. Without a permissions mod each resolves to the config value.

## FTB Essentials import (`migration/ftb/`)

Runs on server start (`[import] ftbOnServerStart = true`) and by hand: `/evileye_essentials import ftb
[dry_run]` (L3). Imports homes, warps, `/back` history, last seen, kits and kit use times, timed mutes,
mute/fly/god flags, nicknames and recording status from `<world>/ftbessentials`.

- Blocks as a whole, importing nothing, when a record names a dimension the server lacks, a kit item is in
  the 1.20 layout (`Count`/`tag`) or cannot be loaded, or a file is unreadable or malformed.
- Backs up before writing: a read-only copy of the source and `state-before.dat` under
  `evileye_essentials/imports/ftb/<stamp>-<checksum12>/`, then `report.json`, `manifest.json` and
  `last-report.json`.
- Merges without overwriting: new data is added, identical data is left, differing data keeps the owned
  value and is reported as a conflict (the imported value stays in the backup).
- One time only: recorded by source checksum in the state, so the same files are never imported twice.
- Unknown keys are archived in the report, never dropped. FTB's config is compared and differences listed;
  nothing is edited.
- Offline dry run: `./gradlew ftbImportReport -Pworld=<world> -Pout=<report.json> [-PftbConfig=..] [-Papply]`.

## Saved state

`<world>/evileye_essentials/state.dat` (compressed NBT, schema 1): players, warps, timed mutes, kits and
applied imports. Written atomically with the world save and on shutdown. An unreadable or newer file opens
read-only and is never overwritten.

Not carried over: FTB Team Bases integration, `register_to_namespace` command namespaces, FTB Ranks as a
permission source (NeoForge's permission API replaces it), and FTB Library's inventory sidebar buttons
(rebuilt in Evil Eye Client).


## Settings editing (0.2.0)

With updated Tweaks and Evil Eye Client, every registered setting is searchable in the Evil Eye screen. COMMON changes affect this installation's worlds or the dedicated server instance. The host or level-2 operator may edit; other players inspect read-only server values. Defaults, timers and limits apply to the next decision, subject to external permission overrides and already-scheduled warmups. Command enabled switches and captured RTP minimum/maximum need the next server/world start. The import switch applies only at server start; Apply never imports data. Homes, kits and other saved state are outside this editor.
