package io.github.dirtyredz.evileyeessentials.menus;

import io.github.dirtyredz.evileyeessentials.text.Msg;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.inventory.StonecutterMenu;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Workstation screens without the block (/open anvil|crafting|smithing|stonecutter), the trash can, ender
 * chests and another player's inventory. All are vanilla menus, so the server validates every click; the
 * workstation menus only skip the "is the block still there" check, and drop their inputs on close as usual.
 */
public final class VirtualMenus {
    private VirtualMenus() {
    }

    /** A workstation the /open command can show. */
    public enum Station {
        ANVIL("anvil", "block.minecraft.anvil"),
        CRAFTING("crafting", "block.minecraft.crafting_table"),
        SMITHING("smithing", "block.minecraft.smithing_table"),
        STONECUTTER("stonecutter", "block.minecraft.stonecutter");

        private final String command;
        private final String title;

        Station(String command, String title) {
            this.command = command;
            this.title = title;
        }

        public String command() {
            return command;
        }
    }

    public static void open(ServerPlayer player, Station station) {
        player.openMenu(new SimpleMenuProvider((id, inventory, p) -> create(station, id, inventory, (ServerPlayer) p),
                Component.translatable(station.title)));
    }

    private static AbstractContainerMenu create(Station station, int id, Inventory inventory, ServerPlayer player) {
        ContainerLevelAccess access = ContainerLevelAccess.create(player.level(), player.blockPosition());
        return switch (station) {
            case ANVIL -> new AnvilMenu(id, inventory, access) {
                @Override
                protected boolean isValidBlock(BlockState state) {
                    return true;
                }
            };
            case CRAFTING -> new CraftingMenu(id, inventory, access) {
                @Override
                public boolean stillValid(Player p) {
                    return true;
                }
            };
            case SMITHING -> new SmithingMenu(id, inventory, access) {
                @Override
                protected boolean isValidBlock(BlockState state) {
                    return true;
                }
            };
            case STONECUTTER -> new StonecutterMenu(id, inventory, access) {
                @Override
                public boolean stillValid(Player p) {
                    return true;
                }
            };
        };
    }

    /** A four-row container whose contents are destroyed when it closes. */
    public static void openTrashCan(ServerPlayer player) {
        player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new ChestMenu(MenuType.GENERIC_9x4, id, inventory,
                new SimpleContainer(36), 4), Msg.TRASH_CAN.get()));
    }

    /** {@code owner}'s ender chest, shown to {@code viewer}; the title names the owner when it is someone else. */
    public static void openEnderChest(ServerPlayer viewer, ServerPlayer owner) {
        MutableComponent title = Component.translatable("container.enderchest");
        if (!viewer.getUUID().equals(owner.getUUID())) {
            title.append(" - ").append(owner.getDisplayName());
        }
        viewer.openMenu(new SimpleMenuProvider((id, inventory, p) -> ChestMenu.threeRows(id, inventory,
                owner.getEnderChestInventory()), title));
    }

    /** {@code target}'s armour, offhand, main inventory and hotbar in a five-row chest screen (/invsee). */
    public static void openInventory(ServerPlayer viewer, ServerPlayer target) {
        viewer.openMenu(new SimpleMenuProvider((id, inventory, p) -> new ChestMenu(MenuType.GENERIC_9x5, id, inventory,
                new PlayerInventoryView(target), 5), target.getDisplayName()));
    }
}
