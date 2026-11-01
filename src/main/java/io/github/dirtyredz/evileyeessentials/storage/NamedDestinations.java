package io.github.dirtyredz.evileyeessentials.storage;

import net.minecraft.nbt.CompoundTag;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Named destinations (a player's homes, the server's warps), keyed by lower-case name and listed
 * alphabetically. Names are case-insensitive, as in FTB Essentials.
 */
public final class NamedDestinations {
    private final TreeMap<String, Destination> byName = new TreeMap<>();

    public static String key(String name) {
        return name.toLowerCase(Locale.ROOT);
    }

    @Nullable
    public Destination get(String name) {
        return byName.get(key(name));
    }

    public boolean contains(String name) {
        return byName.containsKey(key(name));
    }

    /** Adds or replaces; the caller checks limits first. */
    public void put(String name, Destination destination) {
        byName.put(key(name), destination);
    }

    public boolean remove(String name) {
        return byName.remove(key(name)) != null;
    }

    public int size() {
        return byName.size();
    }

    public boolean isEmpty() {
        return byName.isEmpty();
    }

    public Set<String> names() {
        return Collections.unmodifiableSet(byName.keySet());
    }

    public Map<String, Destination> entries() {
        return Collections.unmodifiableMap(byName);
    }

    public CompoundTag write() {
        CompoundTag tag = new CompoundTag();
        byName.forEach((name, destination) -> tag.put(name, destination.write()));
        return tag;
    }

    public static NamedDestinations read(CompoundTag tag) {
        NamedDestinations out = new NamedDestinations();
        for (String name : tag.getAllKeys()) {
            Destination destination = Destination.read(tag.getCompound(name));
            if (destination != null) {
                out.put(name, destination);
            }
        }
        return out;
    }
}
