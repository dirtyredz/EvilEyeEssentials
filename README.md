# Evil Eye Essentials

Server-side player commands for the Evil Eye pack, NeoForge 1.21.1 (21.1.265), Java 21. Mod id
`evileye_essentials`, package `io.github.dirtyredz.evileyeessentials`. MIT licensed.

It replaces FTB Essentials 2101.1.10 (and with it FTB Library) with an independent implementation of the
behaviour the pack uses, and imports FTB Essentials' saved data once. FTB Essentials was studied for
behaviour and data format only; no code, translations or assets were copied.

| Feature | Replaces | Since |
|---|---|---|
| Homes, warps, `/back`, `/spawn`, `/playerspawn`, `/tpa`, `/rtp`, operator teleports | FTB Essentials teleporting | 0.1.0 |
| Kits, nicknames, mutes, `/fly`, `/god`, heal/feed/speed, invsee, ender chest, virtual crafting menus, leaderboards, misc | FTB Essentials commands | 0.1.0 |
| One-time import of `<world>/ftbessentials` (homes, warps, history, kits, mutes, nicknames) | FTB Essentials saved data | 0.1.0 |

Inventory sidebar buttons that FTB Library provided are rebuilt in Evil Eye Client, not here.

Exact behaviour, settings and permission levels: [FEATURES.md](FEATURES.md). The FTB data format and
deliberate differences: [docs/upstream-contracts.md](docs/upstream-contracts.md).

## Build

```
./gradlew test build verifyReleaseJar      # fast gate
./gradlew runGameTestServer                # GameTests (headless)
./gradlew ftbImportReport -Pworld=<world> -Pout=<report.json>   # offline import dry run
```

The release jar is `build/libs/evileye_essentials-1.21.1-neoforge-<version>.jar`. GameTests and test-only
tools live outside the main source set and never reach the release jar (`verifyReleaseJar` enforces it).

## Configuration

`config/evileye_essentials-common.toml`: one table per command group (`enabled`, plus `cooldown` and
`warmup` for timed teleports), dimension lists, `/rtp` bounds and `[import] ftbOnServerStart`. A disabled
group registers no commands, so changes apply on restart. Per-player limits can be overridden through
NeoForge permission nodes (`evileye_essentials.*`).

## Release

Version lives only in `gradle.properties` (`mod_version`). Pushes run hosted CI. Releases go through
the canonical `release.yml` after owner authorization; see the workspace README.
