# Architecture

## Shape

One mod, independent packages: commands over a few feature packages over one saved-state owner. No mixins,
no registry entries, no payloads; clients without the mod connect and see only results. The bootstrap only
registers config and each package's listeners.

## Side and data boundaries

- Everything runs on the logical server.
- Settings are an immutable `EssentialsSettings` snapshot rebuilt on config load/reload. Command groups are
  read when commands register, so enabling or disabling a group needs a restart. A disabled group registers
  nothing (FTB's behaviour), keeping its names free for other mods.
- Per-player limits (homes, `/back` length, cooldowns, warm-ups, `/rtp` custom distances) resolve through
  NeoForge permission nodes whose default is the config value.
- Saved data lives in one file, `<world>/evileye_essentials/state.dat` (compressed NBT, `schema` 1):
  players (homes, history, last seen, flags, nickname, status, kit uses), warps, timed mutes, kits and the
  applied-import markers. One file so an import lands atomically with its marker.
- Cooldowns, warm-ups and tpa requests are memory only, as upstream.

## Storage

`EssentialsStorage` loads at `ServerStartingEvent` (HIGHEST), saves on the overworld `LevelEvent.Save` and at
`ServerStoppedEvent`, only when dirty. Writes go through `AtomicFiles` (temp file beside the target, fsync,
atomic move). An unreadable or newer-schema file opens an empty read-only state: the server runs, nothing
is written, `commit` refuses. `commit(staged)` writes first and swaps the live state only afterwards.

## Teleport pipeline

```
command -> Teleporter.teleport(player, CommandTimer, target)
             Cooldowns check -> target (may search the world) -> DimensionRules (from/to, admins exempt)
             -> EssentialsTeleportEvent (cancellable) -> Warmups (1 s clock, cancel on move)
             -> move; start cooldown; push origin to /back history (or pop it for /back)
```

`TeleportEvents` adds the history entries Essentials does not cause itself (vanilla `/tp`, deaths) and runs
the once-a-second clock for warm-ups and request expiry. `/playerspawn` shares `/spawn`'s timer.

## FTB import

```
<world>/ftbessentials/{data.snbt, playerdata/*.snbt}
  FtbSource.read      files + SHA-256 each; checksum over sorted path+hash; parse errors -> unreadable
  FtbConversion       records -> ImportBatch; unknown keys -> UnknownField; bad records -> malformed
  ImportMerge (dry)   preview on a state copy -> conflicts for the report
  already imported?   state.imports has (source, checksum) -> ALREADY_IMPORTED (manifest recovered if missing)
  blocking?           unreadable | malformed | FtbValidation (missing dimension, bad kit item) -> BLOCKED
  apply               backup source (read-only) + state-before.dat -> merge into staged copy -> record marker
                      -> storage.commit -> report.json, manifest.json, last-report.json -> IMPORTED
```

`ServerImport` supplies the live dimensions, item registry check, profile names and FTB config path
(`config/ftbessentials.snbt`, else the world's `serverconfig` copy), and runs the import at `ServerStartingEvent`
(LOW, after storage, before players join) and for `/evileye_essentials import ftb [dry_run]`. A blocked,
failed or dry run writes nothing but `last-report.json` for blocked/failed real runs. `FtbImportReportTool`
(test sources) drives the same `FtbImporter` offline, reading dimensions from `level.dat` and `dimensions/`.

## Players and menus

`PlayerSessions` keeps name and last seen on login/logout and auto-grants kits. `AbilityFlags` re-applies
saved fly/god each tick. `DisplayNames` sets chat and tab names through NeoForge name events. `ChatMutes`
drops chat from muted players. `VirtualMenus` opens vanilla menus bound to the player (workstations skip the
block-still-there check; inputs drop on close), so the server validates all clicks.


## Optional settings provider

With updated Tweaks, the registered COMMON spec is offered to its allowlisted settings service via IMC using JDK and NeoForge types. Tweaks owns transport, permissions, revisions and saves. The provider validates full proposed RTP distances before mutation. Commands remain unchanged: enabled groups and RTP minimum/maximum are captured at registration, and effective values remain distinct from new stored values until the lifecycle boundary. Saving the import switch never runs the importer. Without Tweaks, Essentials operates normally but remote settings editing is unavailable.
