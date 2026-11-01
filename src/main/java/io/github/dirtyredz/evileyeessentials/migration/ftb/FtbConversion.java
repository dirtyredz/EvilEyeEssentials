package io.github.dirtyredz.evileyeessentials.migration.ftb;

import io.github.dirtyredz.evileyeessentials.storage.Destination;
import io.github.dirtyredz.evileyeessentials.storage.EssentialsState;
import io.github.dirtyredz.evileyeessentials.storage.KitDefinition;
import io.github.dirtyredz.evileyeessentials.storage.NamedDestinations;
import io.github.dirtyredz.evileyeessentials.storage.PlayerRecord;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;

/**
 * Turns FTB Essentials' saved records into Evil Eye Essentials records, field by field as the 2101.1.10 reader
 * understood them. Keys it does not know are kept as {@link UnknownField}s (archived and reported, never
 * dropped silently); records it cannot read are listed as malformed, which blocks the import.
 */
public final class FtbConversion {
    private static final Set<String> PLAYER_KEYS = Set.of("muted", "fly", "god", "nick", "last_seen", "recording",
            "teleport_history", "homes", "kit_use_times");
    private static final Set<String> DESTINATION_KEYS = Set.of("dim", "x", "y", "z", "xRot", "yRot");
    private static final Set<String> WORLD_KEYS = Set.of("warps", "mute_timeouts", "kits");
    private static final Set<String> KIT_KEYS = Set.of("items", "cooldown", "auto_grant");
    private static final Set<String> RECORDING = Set.of("none", "recording", "streaming");

    /** A source value the importer does not understand; {@code path} names where it was, {@code value} is SNBT. */
    public record UnknownField(String path, String value) {
    }

    /**
     * Everything read from the source, ready to merge.
     *
     * @param players   one record per player file, history in file order (oldest first)
     * @param warps     server warps
     * @param muteUntil timed mutes (epoch millis)
     * @param kits      kits with their stored item tags
     * @param unknown   archived unknown fields
     * @param malformed records that could not be read
     */
    public record ImportBatch(Map<UUID, PlayerRecord> players, NamedDestinations warps, Map<UUID, Long> muteUntil,
                              Map<String, KitDefinition> kits, List<UnknownField> unknown, List<String> malformed) {
    }

    private final List<UnknownField> unknown = new ArrayList<>();
    private final List<String> malformed = new ArrayList<>();

    private FtbConversion() {
    }

    public static ImportBatch convert(FtbSource source) {
        FtbConversion conversion = new FtbConversion();
        Map<UUID, PlayerRecord> players = new TreeMap<>();
        source.players().forEach((id, tag) -> players.put(id, conversion.player(id, tag, "playerdata/" + id + ".snbt")));
        NamedDestinations warps = new NamedDestinations();
        Map<UUID, Long> mutes = new TreeMap<>();
        Map<String, KitDefinition> kits = new TreeMap<>();
        CompoundTag world = source.world();
        if (world != null) {
            String file = FtbSource.WORLD_FILE;
            conversion.unknownKeys(world, WORLD_KEYS, file);
            conversion.destinations(world, "warps", file).entries().forEach(warps::put);
            CompoundTag muteTag = conversion.compound(world, "mute_timeouts", file);
            for (String key : muteTag.getAllKeys()) {
                UUID id = EssentialsState.parseUuid(key);
                if (id == null || !isNumber(muteTag, key)) {
                    conversion.malformed.add(file + " mute_timeouts." + key + ": not a player UUID with a time");
                } else {
                    mutes.put(id, muteTag.getLong(key));
                }
            }
            CompoundTag kitTags = conversion.compound(world, "kits", file);
            for (String name : kitTags.getAllKeys()) {
                KitDefinition kit = conversion.kit(name, kitTags.get(name), file + " kits." + name);
                if (kit != null) {
                    kits.put(name, kit);
                }
            }
        }
        return new ImportBatch(players, warps, mutes, kits, List.copyOf(conversion.unknown), List.copyOf(conversion.malformed));
    }

    private PlayerRecord player(UUID id, CompoundTag tag, String file) {
        unknownKeys(tag, PLAYER_KEYS, file);
        PlayerRecord record = new PlayerRecord(id);
        record.setMuted(bool(tag, "muted", file));
        record.setFly(bool(tag, "fly", file));
        record.setGod(bool(tag, "god", file));
        record.setNick(string(tag, "nick", file));
        String recording = string(tag, "recording", file);
        if (!recording.isEmpty() && !RECORDING.contains(recording)) {
            unknown.add(new UnknownField(file + " recording", '"' + recording + '"'));
        }
        record.setRecording(PlayerRecord.Recording.byId(recording));
        if (tag.contains("last_seen")) {
            record.setLastSeen(destination(tag.get("last_seen"), file + " last_seen"));
        }
        if (tag.contains("teleport_history")) {
            if (tag.get("teleport_history") instanceof ListTag history
                    && (history.isEmpty() || history.getElementType() == Tag.TAG_COMPOUND)) {
                for (int i = 0; i < history.size(); i++) {
                    Destination entry = destination(history.get(i), file + " teleport_history[" + i + "]");
                    if (entry != null) {
                        record.appendHistory(entry);
                    }
                }
            } else {
                malformed.add(file + " teleport_history: not a list of locations");
            }
        }
        destinations(tag, "homes", file).entries().forEach(record.homes()::put);
        CompoundTag kitUses = compound(tag, "kit_use_times", file);
        for (String kit : kitUses.getAllKeys()) {
            if (isNumber(kitUses, kit)) {
                record.setLastKitUse(kit, kitUses.getLong(kit));
            } else {
                malformed.add(file + " kit_use_times." + kit + ": not a time");
            }
        }
        return record;
    }

    private NamedDestinations destinations(CompoundTag parent, String key, String file) {
        NamedDestinations out = new NamedDestinations();
        CompoundTag named = compound(parent, key, file);
        for (String name : named.getAllKeys()) {
            Destination destination = destination(named.get(name), file + " " + key + "." + name);
            if (destination != null) {
                if (out.contains(name)) {
                    malformed.add(file + " " + key + "." + name + ": two entries differ only in letter case");
                }
                out.put(name, destination);
            }
        }
        return out;
    }

    @Nullable
    private Destination destination(@Nullable Tag tag, String path) {
        if (!(tag instanceof CompoundTag compound)) {
            malformed.add(path + ": not a location");
            return null;
        }
        Destination destination = Destination.read(compound);
        if (destination == null) {
            malformed.add(path + ": needs dim and whole-number x, y, z");
            return null;
        }
        unknownKeys(compound, DESTINATION_KEYS, path);
        for (String rotation : List.of("xRot", "yRot")) {
            if (compound.contains(rotation) && compound.getTagType(rotation) != Tag.TAG_FLOAT) {
                unknown.add(new UnknownField(path + "." + rotation, String.valueOf(compound.get(rotation))));
            }
        }
        return destination;
    }

    @Nullable
    private KitDefinition kit(String name, @Nullable Tag tag, String path) {
        if (!(tag instanceof CompoundTag compound)) {
            malformed.add(path + ": not a kit");
            return null;
        }
        unknownKeys(compound, KIT_KEYS, path);
        List<CompoundTag> items = new ArrayList<>();
        if (compound.get("items") instanceof ListTag list && (list.isEmpty() || list.getElementType() == Tag.TAG_COMPOUND)) {
            for (int i = 0; i < list.size(); i++) {
                items.add(list.getCompound(i));
            }
        } else {
            malformed.add(path + ".items: not a list of items");
            return null;
        }
        if (compound.contains("cooldown") && !isNumber(compound, "cooldown")) {
            malformed.add(path + ".cooldown: not a number");
            return null;
        }
        return new KitDefinition(name, items, compound.getLong("cooldown"), bool(compound, "auto_grant", path));
    }

    private void unknownKeys(CompoundTag tag, Set<String> known, String path) {
        for (String key : tag.getAllKeys()) {
            if (!known.contains(key)) {
                unknown.add(new UnknownField(path + " " + key, String.valueOf(tag.get(key))));
            }
        }
    }

    private CompoundTag compound(CompoundTag parent, String key, String file) {
        if (!parent.contains(key)) {
            return new CompoundTag();
        }
        if (parent.get(key) instanceof CompoundTag compound) {
            return compound;
        }
        malformed.add(file + " " + key + ": not a compound");
        return new CompoundTag();
    }

    private boolean bool(CompoundTag tag, String key, String file) {
        if (tag.contains(key) && !isNumber(tag, key)) {
            malformed.add(file + " " + key + ": not true/false");
        }
        return tag.getBoolean(key);
    }

    private String string(CompoundTag tag, String key, String file) {
        if (tag.contains(key) && tag.getTagType(key) != Tag.TAG_STRING) {
            malformed.add(file + " " + key + ": not text");
        }
        return tag.getString(key);
    }

    private static boolean isNumber(CompoundTag tag, String key) {
        return tag.contains(key, Tag.TAG_ANY_NUMERIC);
    }
}
