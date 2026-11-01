package io.github.dirtyredz.evileyeessentials.migration.ftb;

import io.github.dirtyredz.evileyeessentials.storage.Destination;
import io.github.dirtyredz.evileyeessentials.storage.EssentialsState;
import io.github.dirtyredz.evileyeessentials.storage.KitDefinition;
import io.github.dirtyredz.evileyeessentials.storage.NamedDestinations;
import io.github.dirtyredz.evileyeessentials.storage.PlayerRecord;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;

/**
 * Merges imported records into Evil Eye Essentials' state without ever overwriting what is already there.
 * A player, home, warp, kit or mute that does not exist yet is added; an identical one is left alone; a
 * different one keeps the owned value and is reported as a conflict (the imported value stays in the backup).
 * Merging the same batch twice therefore changes nothing the second time.
 */
public final class ImportMerge {
    /** What a merge added and what it refused. */
    public record Result(int playersAdded, int playersMerged, int homesAdded, int warpsAdded, int historyAdded,
                         int kitsAdded, int mutesAdded, List<String> conflicts) {
        public boolean changedAnything() {
            return playersAdded + homesAdded + warpsAdded + historyAdded + kitsAdded + mutesAdded > 0;
        }
    }

    private int playersAdded;
    private int playersMerged;
    private int homesAdded;
    private int warpsAdded;
    private int historyAdded;
    private int kitsAdded;
    private int mutesAdded;
    private final List<String> conflicts = new ArrayList<>();

    private ImportMerge() {
    }

    /**
     * @param target the state to change (a staged copy during a real import)
     * @param names  known profile names for imported players (FTB files do not store them)
     */
    public static Result merge(EssentialsState target, FtbConversion.ImportBatch batch, Function<UUID, Optional<String>> names) {
        ImportMerge merge = new ImportMerge();
        batch.players().forEach((id, imported) -> merge.player(target, id, imported, names));
        merge.warpsAdded = merge.destinations(target.warps(), batch.warps(), "warp");
        for (Map.Entry<UUID, Long> mute : batch.muteUntil().entrySet()) {
            Long owned = target.muteUntil().get(mute.getKey());
            if (owned == null) {
                target.setMuteUntil(mute.getKey(), mute.getValue());
                merge.mutesAdded++;
            } else if (!owned.equals(mute.getValue())) {
                merge.conflicts.add("mute " + mute.getKey() + ": kept the current end time");
            }
        }
        for (KitDefinition kit : batch.kits().values()) {
            KitDefinition owned = target.kit(kit.name());
            if (owned == null) {
                target.putKit(kit);
                merge.kitsAdded++;
            } else if (!owned.sameContent(kit)) {
                merge.conflicts.add("kit " + kit.name() + ": a different kit with this name already exists; kept it");
            }
        }
        return new Result(merge.playersAdded, merge.playersMerged, merge.homesAdded, merge.warpsAdded, merge.historyAdded,
                merge.kitsAdded, merge.mutesAdded, List.copyOf(merge.conflicts));
    }

    private void player(EssentialsState target, UUID id, PlayerRecord imported, Function<UUID, Optional<String>> names) {
        PlayerRecord owned = target.player(id);
        if (owned == null) {
            PlayerRecord created = target.playerOrCreate(id);
            created.setName(names.apply(id).orElse(""));
            created.setMuted(imported.muted());
            created.setFly(imported.fly());
            created.setGod(imported.god());
            created.setNick(imported.nick());
            created.setRecording(imported.recording());
            created.setLastSeen(imported.lastSeen());
            imported.history().forEach(created::appendHistory);
            imported.homes().entries().forEach(created.homes()::put);
            imported.kitUses().forEach(created::setLastKitUse);
            playersAdded++;
            homesAdded += imported.homes().size();
            historyAdded += imported.history().size();
            return;
        }
        playersMerged++;
        String who = "player " + id;
        homesAdded += destinations(owned.homes(), imported.homes(), who + " home");
        List<Destination> history = owned.history();
        if (history.isEmpty()) {
            imported.history().forEach(owned::appendHistory);
            historyAdded += imported.history().size();
        } else if (!history.equals(imported.history()) && !imported.history().isEmpty()) {
            conflicts.add(who + ": already has a /back history; kept it (" + imported.history().size() + " imported entries in the backup)");
        }
        if (!owned.nick().equals(imported.nick()) && !imported.nick().isEmpty()) {
            conflicts.add(who + ": kept nickname '" + owned.nick() + "' over imported '" + imported.nick() + "'");
        }
        if (owned.muted() != imported.muted() || owned.fly() != imported.fly() || owned.god() != imported.god()) {
            conflicts.add(who + ": kept the current mute/fly/god flags");
        }
        imported.kitUses().forEach((kit, time) -> {
            if (time > owned.lastKitUse(kit)) {
                owned.setLastKitUse(kit, time);
            }
        });
    }

    private int destinations(NamedDestinations owned, NamedDestinations imported, String what) {
        int added = 0;
        for (Map.Entry<String, Destination> entry : imported.entries().entrySet()) {
            Destination current = owned.get(entry.getKey());
            if (current == null) {
                owned.put(entry.getKey(), entry.getValue());
                added++;
            } else if (!current.equals(entry.getValue())) {
                conflicts.add(what + " '" + entry.getKey() + "': kept the current location");
            }
        }
        return added;
    }
}
