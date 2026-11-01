package io.github.dirtyredz.evileyeessentials.menus;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Another player's inventory laid out as 45 chest slots for /invsee: row one holds the four armour slots
 * (helmet first), three unused slots and the offhand; rows two to four the main inventory; row five the
 * hotbar. Every change goes straight to the target's real inventory.
 */
public final class PlayerInventoryView implements Container {
    public static final int SIZE = 45;
    private final ServerPlayer target;

    public PlayerInventoryView(ServerPlayer target) {
        this.target = target;
    }

    /** The target inventory slot shown at {@code index}, or -1 for the unused slots. */
    public static int inventorySlot(int index) {
        if (index >= 0 && index <= 3) {
            return Inventory.INVENTORY_SIZE + 3 - index; // 39 helmet ... 36 boots
        }
        if (index == 8) {
            return Inventory.SLOT_OFFHAND;
        }
        if (index >= 9 && index <= 35) {
            return index;
        }
        if (index >= 36 && index < SIZE) {
            return index - 36;
        }
        return -1;
    }

    private Inventory inventory() {
        return target.getInventory();
    }

    @Override
    public int getContainerSize() {
        return SIZE;
    }

    @Override
    public boolean isEmpty() {
        return inventory().isEmpty();
    }

    @Override
    public ItemStack getItem(int index) {
        int slot = inventorySlot(index);
        return slot < 0 ? ItemStack.EMPTY : inventory().getItem(slot);
    }

    @Override
    public ItemStack removeItem(int index, int count) {
        int slot = inventorySlot(index);
        return slot < 0 ? ItemStack.EMPTY : inventory().removeItem(slot, count);
    }

    @Override
    public ItemStack removeItemNoUpdate(int index) {
        int slot = inventorySlot(index);
        return slot < 0 ? ItemStack.EMPTY : inventory().removeItemNoUpdate(slot);
    }

    @Override
    public void setItem(int index, ItemStack stack) {
        int slot = inventorySlot(index);
        if (slot >= 0) {
            inventory().setItem(slot, stack);
            setChanged();
        }
    }

    @Override
    public boolean canPlaceItem(int index, ItemStack stack) {
        int slot = inventorySlot(index);
        return slot >= 0 && inventory().canPlaceItem(slot, stack);
    }

    @Override
    public int getMaxStackSize() {
        return inventory().getMaxStackSize();
    }

    @Override
    public void setChanged() {
        inventory().setChanged();
        target.containerMenu.broadcastChanges();
    }

    @Override
    public boolean stillValid(Player player) {
        return !target.isRemoved();
    }

    @Override
    public void clearContent() {
        inventory().clearContent();
    }
}
