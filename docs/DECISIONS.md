# Decisions

Newest first.

## 2026-11-01 - One-time, checksum-keyed import with backups

The FTB import records an `(source, checksum)` marker in the state, where the checksum covers every source
file's path and bytes. The same files are never imported twice (a start with unchanged files is a no-op),
while edited or added files are a new source. Before writing, the importer copies the source (read-only)
and the previous state to `evileye_essentials/imports/ftb/<stamp>-<checksum12>/`, merges into a staged
copy, and swaps it in only after it is on disk; the marker rides in the same file, so state and marker can
never disagree. A crash between the state write and `manifest.json` is repaired on the next start.
**Rejected:** a marker file beside the state (can desync); importing on every start and relying on merge
idempotence alone (rewrites owned data a second time, hides real conflicts).

## 2026-11-01 - Merge never overwrites owned data

An imported home, warp, kit, mute, nickname or flag that differs from what Essentials already holds loses:
the owned value stays and the difference is listed as a conflict in the report (the imported value remains
in the backup). Identical data is left alone; missing data is added; kit use times keep the later one. This
makes a re-run or a late import after players have used the new mod safe. **Rejected:** newest-wins (would
undo in-game changes made after the switch); interactive resolution (a server start has nobody to ask).

## 2026-11-01 - The import blocks on any problem instead of importing part

A destination in a dimension the server does not have, a kit item in the 1.20 layout (`Count`/`tag`, which
the 1.21.1 reader would load as one plain item) or one the server cannot load, and any unreadable or
malformed record block the whole import: nothing is imported until the cause is fixed (dimension mod
restored, data corrected), and the report names every problem at once. A partial import would record the
marker and make the missing remainder unrecoverable without the backup. Unknown keys do not block; they are
archived in the report. `/evileye_essentials import ftb dry_run` shows the verdict without writing.
**Rejected:** skip-and-continue; importing missing-dimension homes anyway (they would fail at teleport time).

## 2026-11-01 - Inventory sidebar buttons are rebuilt in Evil Eye Client

FTB Library supplied the inventory sidebar buttons, the only reason left to keep it once FTB Essentials goes.
They are client UI, so they are rebuilt in Evil Eye Client and this mod keeps no client code and no payloads
(messages are translatable with English fallbacks; the pack installs it on both sides for its language file).
Dropping FTB Library is therefore a pack change that lands with both mods.

## 2026-11-01 - Replace FTB Essentials and FTB Library with an owned mod

Owner ruling 2026-11-01: absorb small single-purpose mods into owned mods. Essentials is the pack's
command layer and its saved data (homes, warps, kits) matters to players, so it is reimplemented rather
than dropped, keeping command names, permission levels, config defaults and the FTB speed modifier id so
existing habits and saved boosts carry over. Unsupported on purpose: FTB Team Bases integration, command
namespaces, FTB Ranks as a source (NeoForge's permission API replaces it). One owned state file with a
schema version replaces FTB's per-player SNBT files.


## 2026-11-02 - Contribute settings without duplicating transport

Essentials contributes its registered COMMON spec, validation and lifecycle metadata to optional Tweaks. It remains independently playable without that service. This avoids a sibling compile dependency and a second editing engine. Whole proposed-state validation enforces RTP minimum <= maximum. Command registration captures remain distinct from stored values; no command-tree rebuilding or automatic import is triggered by Apply. The client screen uses original vanilla rendering and needs no Modern UI dependency.
