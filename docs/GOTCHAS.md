# Gotchas

- **Fixtures keep CRLF.** `src/fixtures/.gitattributes` marks `*.snbt -text`; the import checksum covers file
  bytes, so normalising line endings changes every checksum. Never reformat or re-save them.
- **The fixtures source dir is shared.** `build.gradle` adds `src/fixtures` as a resource dir of both the
  `test` and `gameTest` source sets; fixtures are not in the main jar (`verifyReleaseJar` forbids `ftb/**`).
- **`FtbImportReportTool` lives in test sources.** The `ftbImportReport` task runs it on the test runtime
  classpath; `-Papply` writes into the given world, so use it only on a copy.
- **FTB's SNBT is not vanilla SNBT.** Newline-separated entries, `key = value`, `#`/`//` comments and
  `true`/`false` are all accepted by `FtbSnbt`; do not swap in vanilla `TagParser`.
- **1.20 kit items fail silently in the vanilla reader.** `Count`/`tag` items load as one plain item, so the
  importer rejects them up front (and the structural check also runs offline).
- **Missing dimensions block everything.** A trial world that lost a mod dimension imports nothing until the
  dimension is back; run `import ftb dry_run` to see the full list.
- **State opens read-only on a bad or newer file.** The server keeps running but nothing is saved or
  imported; check the log for "running read-only".
- **Command groups are read at registration.** Config changes to `enabled` need a restart; cooldown and
  warm-up changes apply to the next use.
- **Cooldowns are not saved.** A restart clears every cooldown, as in FTB Essentials.
- **`/playerspawn` uses `/spawn`'s timer.** Its own FTB cooldown/warm-up keys were never read upstream and are
  listed as not ported.
- **The speed modifier id is `ftbessentials:speed_boost`.** Kept on purpose so boosts saved on players are shown
  and replaced rather than stacked; do not rename it.
- **The `ignore_rtp` tags include `#ftbessentials:ignore_rtp` as optional.** Pack data using FTB's tag keeps
  working after FTB Essentials is removed.
- **Display names change through NeoForge name events.** Another mod rewriting chat or tab names can override
  nicknames; call `DisplayNames.refresh` after changing a name or status.

- **The trial's FTB settings were FTB defaults, not the pack's.** The import trial (2026-11-01) compared
  `<world>/serverconfig/ftbessentials.snbt` and found six differences (home max 1 vs 3, cooldowns 10/30 vs 60,
  `/rtp` on vs off): the pack's `defaultconfigs/ftbessentials-server.snbt` never reached the converted world.
  Evil Eye Essentials ships the pack's intended values; the report lists the differences, it does not copy them.


## Stored versus active settings

RTP minimum/maximum are captured by command registration, just like command enabled switches; broad live-reload claims exclude both. A dedicated-server restart cannot be replaced by reconnecting. The import flag is only consulted by the startup hook; saving it must not invoke that hook. Live warmup changes affect future decisions, not existing scheduled work. The optional Tweaks provider preserves COMMON instance-wide scope.
