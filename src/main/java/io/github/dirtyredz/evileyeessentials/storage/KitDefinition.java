package io.github.dirtyredz.evileyeessentials.storage;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

import java.util.ArrayList;
import java.util.List;

/**
 * A kit as saved: its item stacks in the 1.21.1 item format ({@code ItemStack.save}), the cooldown in seconds
 * (0 none, negative one use per player) and whether players receive it on every login.
 */
public record KitDefinition(String name, List<CompoundTag> items, long cooldownSeconds, boolean autoGrant) {

    public KitDefinition {
        List<CompoundTag> copies = new ArrayList<>();
        items.forEach(item -> copies.add(item.copy()));
        items = List.copyOf(copies);
    }

    public KitDefinition withCooldown(long seconds) {
        return new KitDefinition(name, items, seconds, autoGrant);
    }

    public KitDefinition withAutoGrant(boolean grant) {
        return new KitDefinition(name, items, cooldownSeconds, grant);
    }

    public boolean oneTimeOnly() {
        return cooldownSeconds < 0;
    }

    public CompoundTag write() {
        CompoundTag tag = new CompoundTag();
        ListTag list = new ListTag();
        items.forEach(item -> list.add(item.copy()));
        tag.put("items", list);
        tag.putLong("cooldown", cooldownSeconds);
        tag.putBoolean("auto_grant", autoGrant);
        return tag;
    }

    public static KitDefinition read(String name, CompoundTag tag) {
        List<CompoundTag> items = new ArrayList<>();
        ListTag list = tag.getList("items", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            items.add(list.getCompound(i));
        }
        return new KitDefinition(name, items, tag.getLong("cooldown"), tag.getBoolean("auto_grant"));
    }

    /** Same items, cooldown and auto-grant (the name is the map key). */
    public boolean sameContent(KitDefinition other) {
        return cooldownSeconds == other.cooldownSeconds && autoGrant == other.autoGrant && items.equals(other.items);
    }
}
