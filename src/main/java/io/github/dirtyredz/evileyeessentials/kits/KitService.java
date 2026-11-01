package io.github.dirtyredz.evileyeessentials.kits;

import com.mojang.logging.LogUtils;
import io.github.dirtyredz.evileyeessentials.storage.EssentialsStorage;
import io.github.dirtyredz.evileyeessentials.storage.KitDefinition;
import io.github.dirtyredz.evileyeessentials.storage.PlayerRecord;
import io.github.dirtyredz.evileyeessentials.text.Durations;
import io.github.dirtyredz.evileyeessentials.text.Msg;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.List;

/**
 * Kits: building them from an inventory, giving them under their cooldown rules, auto-granting on login and
 * filling a container. Items are stored in the 1.21.1 item format and rebuilt for every gift.
 */
public final class KitService {
    private static final Logger LOGGER = LogUtils.getLogger();

    private KitService() {
    }

    /** Thrown with the message the command source sees. */
    public static final class KitException extends Exception {
        private final transient Component message;

        public KitException(Component message) {
            super(message.getString());
            this.message = message;
        }

        public Component message() {
            return message;
        }
    }

    /** Saves {@code stacks} (empty ones skipped) as a new kit; fails if the name is taken or nothing is left. */
    public static KitDefinition create(String name, List<ItemStack> stacks, long cooldownSeconds, HolderLookup.Provider registries)
            throws KitException {
        EssentialsStorage storage = EssentialsStorage.get();
        if (storage.state().kit(name) != null) {
            throw new KitException(Msg.KIT_EXISTS.get(name));
        }
        List<CompoundTag> items = new ArrayList<>();
        for (ItemStack stack : stacks) {
            if (!stack.isEmpty()) {
                items.add((CompoundTag) stack.save(registries));
            }
        }
        if (items.isEmpty()) {
            throw new KitException(Msg.KIT_EMPTY.get());
        }
        KitDefinition kit = new KitDefinition(name, items, cooldownSeconds, false);
        storage.state().putKit(kit);
        storage.markDirty();
        return kit;
    }

    public static KitDefinition require(String name) throws KitException {
        KitDefinition kit = EssentialsStorage.get().state().kit(name);
        if (kit == null) {
            throw new KitException(Msg.KIT_MISSING.get(name));
        }
        return kit;
    }

    /** Gives the kit, enforcing its cooldown. */
    public static void give(ServerPlayer player, KitDefinition kit) throws KitException {
        EssentialsStorage storage = EssentialsStorage.get();
        PlayerRecord record = storage.player(player);
        long now = System.currentTimeMillis();
        KitCooldown cooldown = KitCooldown.check(kit.cooldownSeconds(), record.lastKitUse(kit.name()), now);
        switch (cooldown.state()) {
            case ONE_TIME_USED -> throw new KitException(Msg.KIT_ONE_TIME_USED.get(kit.name(), player.getGameProfile().getName()));
            case COOLING -> throw new KitException(Msg.KIT_ON_COOLDOWN.get(kit.name(), Durations.pretty(cooldown.remainingSeconds())));
            case READY -> {
            }
        }
        hand(player, kit);
        if (KitCooldown.recordsUse(kit.cooldownSeconds())) {
            record.setLastKitUse(kit.name(), now);
            storage.markDirty();
        }
    }

    /** On login: every auto-granted kit whose cooldown allows it, silently skipping the rest. */
    public static void grantAutomatic(ServerPlayer player) {
        for (KitDefinition kit : List.copyOf(EssentialsStorage.get().state().kits().values())) {
            if (kit.autoGrant()) {
                try {
                    give(player, kit);
                } catch (KitException ignored) {
                    // Cooling down or already received: nothing to give this login.
                }
            }
        }
    }

    /** Clears one player's (or, with null, everyone's) recorded use of {@code kit}. */
    public static void resetCooldown(String kit, java.util.UUID player) {
        EssentialsStorage storage = EssentialsStorage.get();
        if (player == null) {
            storage.state().players().values().forEach(record -> record.setLastKitUse(kit, 0));
        } else {
            storage.state().playerOrCreate(player).setLastKitUse(kit, 0);
        }
        storage.markDirty();
    }

    public static void delete(String name) throws KitException {
        require(name);
        EssentialsStorage storage = EssentialsStorage.get();
        storage.state().removeKit(name);
        resetCooldown(name, null);
    }

    /** Non-empty stacks in the container at {@code pos} seen from {@code side}. */
    public static List<ItemStack> containerItems(Level level, BlockPos pos, Direction side) throws KitException {
        IItemHandler handler = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, side);
        if (handler == null) {
            throw new KitException(Msg.NO_CONTAINER.get());
        }
        List<ItemStack> items = new ArrayList<>();
        for (int slot = 0; slot < handler.getSlots(); slot++) {
            ItemStack stack = handler.getStackInSlot(slot);
            if (!stack.isEmpty()) {
                items.add(stack.copy());
            }
        }
        return items;
    }

    /**
     * Inserts the kit into the container; stops at the first stack that does not fit (what fitted stays, as
     * upstream) and reports false.
     */
    public static boolean putInContainer(KitDefinition kit, Level level, BlockPos pos, Direction side) throws KitException {
        IItemHandler handler = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, side);
        if (handler == null) {
            throw new KitException(Msg.NO_CONTAINER.get());
        }
        for (ItemStack stack : stacks(kit, level.registryAccess())) {
            if (!ItemHandlerHelper.insertItem(handler, stack, false).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    /** The kit's stacks rebuilt from storage; unreadable entries are logged and skipped. */
    public static List<ItemStack> stacks(KitDefinition kit, HolderLookup.Provider registries) {
        List<ItemStack> out = new ArrayList<>();
        for (CompoundTag tag : kit.items()) {
            ItemStack stack = ItemStack.parse(registries, (Tag) tag).orElse(ItemStack.EMPTY);
            if (stack.isEmpty()) {
                LOGGER.warn("Kit '{}' holds an item this server cannot read: {}", kit.name(), tag);
            } else {
                out.add(stack);
            }
        }
        return out;
    }

    private static void hand(ServerPlayer player, KitDefinition kit) {
        for (ItemStack stack : stacks(kit, player.registryAccess())) {
            if (!player.getInventory().add(stack)) {
                ItemEntity dropped = player.drop(stack, false);
                if (dropped != null) {
                    dropped.setNoPickUpDelay();
                    dropped.setTarget(player.getUUID());
                }
            }
        }
    }
}
