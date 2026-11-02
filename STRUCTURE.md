# STRUCTURE - Evil Eye Essentials

<!-- Last full review: never -->

Code map. Behaviour: [FEATURES.md](FEATURES.md). Design: [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).

## Layout

- `src/main/java/io/github/dirtyredz/evileyeessentials/` — mod bootstrap (`EvilEyeEssentials.java`): registration only
- `src/main/java/io/github/dirtyredz/evileyeessentials/commands/` — Brigadier registration per command group, plus `Leaderboards`
- `src/main/java/io/github/dirtyredz/evileyeessentials/commands/teleport/` — home, warp, back/spawn/rtp, tpa and operator teleport commands
- `src/main/java/io/github/dirtyredz/evileyeessentials/config/` — common config spec, immutable settings snapshot, `Feature` switches, `CommandTimer`
- `src/main/java/io/github/dirtyredz/evileyeessentials/kits/` — kit creation, giving, cooldown rule
- `src/main/java/io/github/dirtyredz/evileyeessentials/menus/` — virtual workstation, ender chest, trash can and inventory-view menus
- `src/main/java/io/github/dirtyredz/evileyeessentials/migration/ftb/` — the FTB Essentials import: reader, converter, validation, merge, report, server hook
- `src/main/java/io/github/dirtyredz/evileyeessentials/permissions/` — operator levels and NeoForge permission nodes
- `src/main/java/io/github/dirtyredz/evileyeessentials/players/` — login/logout, ability flags, chat mutes, display names
- `src/main/java/io/github/dirtyredz/evileyeessentials/storage/` — saved state records, atomic file writes, state owner
- `src/main/java/io/github/dirtyredz/evileyeessentials/teleport/` — teleport pipeline, cooldowns, warm-ups, requests, safe and random spots, dimension rules
- `src/main/java/io/github/dirtyredz/evileyeessentials/text/` — durations and translatable messages
- `src/main/resources/` — `META-INF/neoforge.mods.toml`, lang, the `ignore_rtp` block and biome tags
- `src/test/java/io/github/dirtyredz/evileyeessentials/` — JUnit tests (`migration/ftb/`, `storage/`, `text/`, `kits/`, `teleport/`) and `FtbImportReportTool` (the `ftbImportReport` entry point; never in the release jar)
- `src/fixtures/ftb/` — real FTB Essentials files (trial world, plus a 1.20.1 snapshot) shared by the test and gameTest source sets; CRLF kept byte-exact
- `src/gameTest/java/io/github/dirtyredz/evileyeessentials/` — dedicated-server GameTests (`GameTestFixtures` at the root, one class per feature, mirroring the main packages); never in the release jar
- `src/gameTest/resources/` — GameTest structure (`empty`); never in the release jar
- `docs/` — architecture, decisions, gotchas, upstream contracts, release notes
- `.github/`, `.ci/`, `gradle/`, `gradlew*`, `.gitattributes`, `.gitignore`, `tools/test-world/datapack/` — synced workspace tooling; edit `tools/mod-template/` in the workspace and sync

## Components

| Component | Files | Responsibility |
|---|---|---|
| Bootstrap | `EvilEyeEssentials` | Register config and each package's listeners; no logic |
| Config | `config/EssentialsConfig`, `EssentialsSettings`, `Feature`, `CommandTimer` | Spec, reload, immutable snapshot; one switch per command group; timed-command defaults |
| Commands | `commands/*Commands`, `EssentialsCommands` (entry) | Register only enabled groups; arguments and permission levels; thin over the packages below |
| Teleport commands | `commands/teleport/*` | Home, warp, back/spawn/rtp, tpa, operator teleports, destination listing |
| Teleport pipeline | `teleport/Teleporter`, `Cooldowns`, `Warmups`, `TpaRequests`, `TeleportEvents`, `EssentialsTeleportEvent`, `TeleportOutcome` | One path for every teleport; in-memory clocks; /back history from vanilla `/tp` and deaths |
| Spots | `teleport/SafeSpot`, `RandomSpot`, `DimensionRules` | Safe landing, random search, dimension list matching (pure) |
| State | `storage/EssentialsState` (pure schema), `PlayerRecord`, `Destination`, `NamedDestinations`, `KitDefinition`, `EssentialsStorage`, `AtomicFiles` | Versioned saved data; load/save/commit on the server; atomic writes |
| Kits | `kits/KitCooldown` (pure), `KitService` | Cooldown decision; build, give, auto-grant, fill container |
| Players | `players/PlayerSessions`, `AbilityFlags`, `ChatMutes`, `DisplayNames` | Login bookkeeping, saved fly/god, chat mute, nickname and status marks |
| Menus | `menus/VirtualMenus`, `PlayerInventoryView` | Vanilla menus opened without their block |
| Permissions | `permissions/PermissionLevels`, `EssentialsPermissions` | Level predicates; permission nodes defaulting to config |
| Text | `text/Durations` (pure), `Msg` | Duration parse/format; translation keys |
| FTB import | `migration/ftb/FtbSnbt`, `FtbSource`, `FtbConversion`, `FtbValidation`, `ImportMerge`, `FtbSettings`, `ImportReport`, `FtbImporter`, `ServerImport` | Parse, read, convert, validate, merge, compare config, report; orchestrate; server start and command hook |

## Tests (the fast gate with `./gradlew test build verifyReleaseJar`)

`migration/ftb/FtbSnbtTest`, `FtbImporterTest`, `ImportMergeTest`, `FtbSettingsTest` (the last three run on
`src/fixtures/ftb`), `storage/EssentialsStateTest`, `text/DurationsTest`, `kits/KitCooldownTest`,
`teleport/DimensionRulesTest`. `FtbFixtures` is their shared helper.

## Dependency direction

`commands` -> feature packages (`teleport`, `kits`, `menus`, `players`) -> `storage` and `config`.
`migration/ftb` depends on `storage` and `config` only; nothing depends on it except `commands/ImportCommands`
and the bootstrap. `EssentialsState`, `KitCooldown`, `DimensionRules`, `Durations`, `FtbSnbt`, `FtbConversion`,
`FtbValidation` and `ImportMerge` import no live server state and are unit-tested directly.


## Settings provider (0.2.0)

`integration/settings/EssentialsSettingsProvider` contributes the registered spec, activation contracts, validation and captured effective values to optional Tweaks through IMC. It captures command/RTP state at command registration and import state at server start. `config/EssentialsSettingsValidation` validates the complete proposed RTP min/max relationship. There is no second network service or sibling compile dependency.
