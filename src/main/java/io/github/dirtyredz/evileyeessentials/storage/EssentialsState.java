package io.github.dirtyredz.evileyeessentials.storage;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

/**
 * The whole saved state, versioned: per-player records, warps, timed mutes, kits and the imports already
 * applied. It is one file so an import lands atomically together with its import marker.
 */
public final class EssentialsState {
    /** Schema written by this build. A newer schema on disk is refused rather than overwritten. */
    public static final int SCHEMA_VERSION = 1;

    private final TreeMap<UUID, PlayerRecord> players = new TreeMap<>();
    private final NamedDestinations warps = new NamedDestinations();
    private final TreeMap<UUID, Long> muteUntil = new TreeMap<>();
    private final TreeMap<String, KitDefinition> kits = new TreeMap<>();
    private final List<AppliedImport> imports = new ArrayList<>();

    @Nullable
    public PlayerRecord player(UUID id) {
        return players.get(id);
    }

    public PlayerRecord playerOrCreate(UUID id) {
        return players.computeIfAbsent(id, PlayerRecord::new);
    }

    public Map<UUID, PlayerRecord> players() {
        return Collections.unmodifiableMap(players);
    }

    public NamedDestinations warps() {
        return warps;
    }

    /** Timed mutes: player id to the epoch millisecond the mute ends. */
    public Map<UUID, Long> muteUntil() {
        return Collections.unmodifiableMap(muteUntil);
    }

    public void setMuteUntil(UUID player, long epochMillis) {
        if (epochMillis > 0) {
            muteUntil.put(player, epochMillis);
        } else {
            muteUntil.remove(player);
        }
    }

    public Map<String, KitDefinition> kits() {
        return Collections.unmodifiableMap(kits);
    }

    @Nullable
    public KitDefinition kit(String name) {
        return kits.get(name);
    }

    public void putKit(KitDefinition kit) {
        kits.put(kit.name(), kit);
    }

    public boolean removeKit(String name) {
        return kits.remove(name) != null;
    }

    public List<AppliedImport> imports() {
        return Collections.unmodifiableList(imports);
    }

    public boolean hasImport(String source, String checksum) {
        return imports.stream().anyMatch(i -> i.source().equals(source) && i.checksum().equals(checksum));
    }

    public void recordImport(AppliedImport applied) {
        imports.add(applied);
    }

    public CompoundTag write() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("schema", SCHEMA_VERSION);
        CompoundTag playerTags = new CompoundTag();
        players.forEach((id, record) -> playerTags.put(id.toString(), record.write()));
        tag.put("players", playerTags);
        tag.put("warps", warps.write());
        CompoundTag mutes = new CompoundTag();
        muteUntil.forEach((id, until) -> mutes.putLong(id.toString(), until));
        tag.put("mute_until", mutes);
        CompoundTag kitTags = new CompoundTag();
        kits.forEach((name, kit) -> kitTags.put(name, kit.write()));
        tag.put("kits", kitTags);
        ListTag importTags = new ListTag();
        imports.forEach(applied -> importTags.add(applied.write()));
        tag.put("imports", importTags);
        return tag;
    }

    public static EssentialsState read(CompoundTag tag) {
        int schema = tag.getInt("schema");
        if (schema > SCHEMA_VERSION) {
            throw new UnsupportedSchemaException(schema);
        }
        EssentialsState state = new EssentialsState();
        CompoundTag playerTags = tag.getCompound("players");
        for (String key : playerTags.getAllKeys()) {
            UUID id = parseUuid(key);
            if (id != null) {
                state.players.put(id, PlayerRecord.read(id, playerTags.getCompound(key)));
            }
        }
        NamedDestinations.read(tag.getCompound("warps")).entries().forEach(state.warps::put);
        CompoundTag mutes = tag.getCompound("mute_until");
        for (String key : mutes.getAllKeys()) {
            UUID id = parseUuid(key);
            if (id != null) {
                state.muteUntil.put(id, mutes.getLong(key));
            }
        }
        CompoundTag kitTags = tag.getCompound("kits");
        for (String name : kitTags.getAllKeys()) {
            state.kits.put(name, KitDefinition.read(name, kitTags.getCompound(name)));
        }
        ListTag importTags = tag.getList("imports", Tag.TAG_COMPOUND);
        for (int i = 0; i < importTags.size(); i++) {
            state.imports.add(AppliedImport.read(importTags.getCompound(i)));
        }
        return state;
    }

    /** A deep copy, used to stage an import before it replaces the live state. */
    public EssentialsState copy() {
        return read(write());
    }

    @Nullable
    public static UUID parseUuid(String text) {
        try {
            return UUID.fromString(text);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /** An import already merged into this state; the checksum identifies the exact source files. */
    public record AppliedImport(String source, String checksum, long epochMillis, String backup) {
        CompoundTag write() {
            CompoundTag tag = new CompoundTag();
            tag.putString("source", source);
            tag.putString("checksum", checksum);
            tag.putLong("at", epochMillis);
            tag.putString("backup", backup);
            return tag;
        }

        static AppliedImport read(CompoundTag tag) {
            return new AppliedImport(tag.getString("source"), tag.getString("checksum"), tag.getLong("at"), tag.getString("backup"));
        }
    }

    /** The file was written by a newer Evil Eye Essentials. */
    public static final class UnsupportedSchemaException extends RuntimeException {
        public UnsupportedSchemaException(int schema) {
            super("Evil Eye Essentials state uses schema " + schema + "; this build reads up to " + SCHEMA_VERSION);
        }
    }
}
