package io.github.dirtyredz.evileyeessentials.commands;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import io.github.dirtyredz.evileyeessentials.config.EssentialsSettings;
import io.github.dirtyredz.evileyeessentials.config.Feature;
import io.github.dirtyredz.evileyeessentials.menus.VirtualMenus;
import io.github.dirtyredz.evileyeessentials.permissions.PermissionLevels;
import io.github.dirtyredz.evileyeessentials.text.Msg;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.server.level.ServerPlayer;

import java.util.Map;

/**
 * Screens without blocks: /open anvil|crafting|smithing|stonecutter (level 2), /enderchest [player] (your own
 * for everyone, another player's at level 2), /trashcan (everyone) and /invsee &lt;player&gt; (level 2).
 */
public final class MenuCommands {
    private static final Map<VirtualMenus.Station, Feature> STATIONS = Map.of(
            VirtualMenus.Station.ANVIL, Feature.ANVIL,
            VirtualMenus.Station.CRAFTING, Feature.CRAFTING,
            VirtualMenus.Station.SMITHING, Feature.SMITHING,
            VirtualMenus.Station.STONECUTTER, Feature.STONECUTTER);

    private MenuCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher, EssentialsSettings settings) {
        LiteralArgumentBuilder<CommandSourceStack> open = Commands.literal("open")
                .requires(PermissionLevels.atLeast(PermissionLevels.GAMEMASTER));
        boolean anyStation = false;
        for (VirtualMenus.Station station : VirtualMenus.Station.values()) {
            if (settings.isEnabled(STATIONS.get(station))) {
                anyStation = true;
                open.then(Commands.literal(station.command()).executes(ctx -> {
                    VirtualMenus.open(ctx.getSource().getPlayerOrException(), station);
                    return 1;
                }));
            }
        }
        if (anyStation) {
            dispatcher.register(open);
        }
        if (settings.isEnabled(Feature.ENDER_CHEST)) {
            dispatcher.register(Commands.literal("enderchest")
                    .executes(ctx -> enderChest(ctx.getSource(), ctx.getSource().getPlayerOrException()))
                    .then(Commands.argument("target", EntityArgument.player())
                            .requires(PermissionLevels.atLeast(PermissionLevels.GAMEMASTER))
                            .executes(ctx -> enderChest(ctx.getSource(), EntityArgument.getPlayer(ctx, "target")))));
        }
        if (settings.isEnabled(Feature.TRASHCAN)) {
            dispatcher.register(Commands.literal("trashcan").executes(ctx -> {
                VirtualMenus.openTrashCan(ctx.getSource().getPlayerOrException());
                return 1;
            }));
        }
        if (settings.isEnabled(Feature.INVSEE)) {
            dispatcher.register(Commands.literal("invsee")
                    .requires(PermissionLevels.atLeast(PermissionLevels.GAMEMASTER))
                    .then(Commands.argument("player", EntityArgument.player())
                            .executes(ctx -> {
                                VirtualMenus.openInventory(ctx.getSource().getPlayerOrException(), EntityArgument.getPlayer(ctx, "player"));
                                return 1;
                            })));
        }
    }

    private static int enderChest(CommandSourceStack source, ServerPlayer owner) {
        ServerPlayer viewer = source.getPlayer();
        if (viewer == null) {
            source.sendFailure(Msg.ENDER_CHEST_FAILED.get());
            return 0;
        }
        VirtualMenus.openEnderChest(viewer, owner);
        return 1;
    }
}
