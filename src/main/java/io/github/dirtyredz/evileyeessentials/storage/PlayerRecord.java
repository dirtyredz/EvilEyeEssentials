package io.github.dirtyredz.evileyeessentials.storage;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

/**
 * Everything kept for one player, online or not: status flags, nickname, last seen position, homes, the
 * ordered /back history (oldest first; /back takes the newest) and kit use times.
 */
public final class PlayerRecord {
    private final UUID id;
    private String name = "";
    private boolean muted;
    private boolean fly;
    private boolean god;
    private String nick = "";
    @Nullable
    private Destination lastSeen;
    private Recording recording = Recording.NONE;
    private final Deque<Destination> history = new ArrayDeque<>();
    private final NamedDestinations homes = new NamedDestinations();
    private final Map<String, Long> kitUses = new TreeMap<>();

    public PlayerRecord(UUID id) {
        this.id = id;
    }

    public UUID id() {
        return id;
    }

    /** Last known profile name; empty until the player logs in or the profile cache knows it. */
    public String name() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public boolean muted() {
        return muted;
    }

    public void setMuted(boolean muted) {
        this.muted = muted;
    }

    public boolean fly() {
        return fly;
    }

    public void setFly(boolean fly) {
        this.fly = fly;
    }

    public boolean god() {
        return god;
    }

    public void setGod(boolean god) {
        this.god = god;
    }

    public String nick() {
        return nick;
    }

    public void setNick(String nick) {
        this.nick = nick;
    }

    @Nullable
    public Destination lastSeen() {
        return lastSeen;
    }

    public void setLastSeen(@Nullable Destination lastSeen) {
        this.lastSeen = lastSeen;
    }

    public Recording recording() {
        return recording;
    }

    public void setRecording(Recording recording) {
        this.recording = recording;
    }

    public NamedDestinations homes() {
        return homes;
    }

    /** The /back history, oldest first. */
    public List<Destination> history() {
        return Collections.unmodifiableList(new ArrayList<>(history));
    }

    /** Appends a location, dropping the oldest entries beyond {@code max}. */
    public void pushHistory(Destination destination, int max) {
        history.addLast(destination);
        while (history.size() > Math.max(0, max)) {
            history.removeFirst();
        }
    }

    /** Appends without trimming (imports keep every entry; the next push trims). */
    public void appendHistory(Destination destination) {
        history.addLast(destination);
    }

    @Nullable
    public Destination latestHistory() {
        return history.peekLast();
    }

    @Nullable
    public Destination popHistory() {
        return history.pollLast();
    }

    public Map<String, Long> kitUses() {
        return Collections.unmodifiableMap(kitUses);
    }

    public long lastKitUse(String kit) {
        return kitUses.getOrDefault(kit, 0L);
    }

    /** 0 forgets the use (cooldown reset). */
    public void setLastKitUse(String kit, long epochMillis) {
        if (epochMillis == 0L) {
            kitUses.remove(kit);
        } else {
            kitUses.put(kit, epochMillis);
        }
    }

    public CompoundTag write() {
        CompoundTag tag = new CompoundTag();
        tag.putString("name", name);
        tag.putBoolean("muted", muted);
        tag.putBoolean("fly", fly);
        tag.putBoolean("god", god);
        tag.putString("nick", nick);
        if (lastSeen != null) {
            tag.put("last_seen", lastSeen.write());
        }
        tag.putString("recording", recording.id());
        ListTag list = new ListTag();
        history.forEach(destination -> list.add(destination.write()));
        tag.put("history", list);
        tag.put("homes", homes.write());
        CompoundTag kits = new CompoundTag();
        kitUses.forEach(kits::putLong);
        tag.put("kit_uses", kits);
        return tag;
    }

    public static PlayerRecord read(UUID id, CompoundTag tag) {
        PlayerRecord record = new PlayerRecord(id);
        record.name = tag.getString("name");
        record.muted = tag.getBoolean("muted");
        record.fly = tag.getBoolean("fly");
        record.god = tag.getBoolean("god");
        record.nick = tag.getString("nick");
        record.lastSeen = tag.contains("last_seen", Tag.TAG_COMPOUND) ? Destination.read(tag.getCompound("last_seen")) : null;
        record.recording = Recording.byId(tag.getString("recording"));
        ListTag list = tag.getList("history", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            Destination destination = Destination.read(list.getCompound(i));
            if (destination != null) {
                record.history.addLast(destination);
            }
        }
        NamedDestinations stored = NamedDestinations.read(tag.getCompound("homes"));
        stored.entries().forEach(record.homes::put);
        CompoundTag kits = tag.getCompound("kit_uses");
        for (String kit : kits.getAllKeys()) {
            record.kitUses.put(kit, kits.getLong(kit));
        }
        return record;
    }

    /** /recording and /streaming status. */
    public enum Recording {
        NONE("none"),
        RECORDING("recording"),
        STREAMING("streaming");

        private final String id;

        Recording(String id) {
            this.id = id;
        }

        public String id() {
            return id;
        }

        public static Recording byId(String id) {
            for (Recording value : values()) {
                if (value.id.equals(id)) {
                    return value;
                }
            }
            return NONE;
        }
    }
}
