package io.github.dirtyredz.evileyeessentials.commands.teleport;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import io.github.dirtyredz.evileyeessentials.config.CommandTimer;
import io.github.dirtyredz.evileyeessentials.config.EssentialsSettings;
import io.github.dirtyredz.evileyeessentials.config.Feature;
import io.github.dirtyredz.evileyeessentials.permissions.PermissionLevels;
import io.github.dirtyredz.evileyeessentials.storage.Destination;
import io.github.dirtyredz.evileyeessentials.storage.EssentialsStorage;
import io.github.dirtyredz.evileyeessentials.storage.NamedDestinations;
import io.github.dirtyredz.evileyeessentials.teleport.TeleportOutcome;
import io.github.dirtyredz.evileyeessentials.teleport.Teleporter;
import io.github.dirtyredz.evileyeessentials.text.Msg;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.server.level.ServerPlayer;

/**
 * /warp &lt;name&gt; and /listwarps for everyone; /setwarp and /delwarp need level 2. Warps are server-wide
 * named destinations.
 */
public final class WarpCommands {
    private WarpCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher, EssentialsSettings settings) {
        if (!settings.isEnabled(Feature.WARP)) {
            return;
        }
        dispatcher.register(Commands.literal("warp")
                .then(Commands.argument("name", StringArgumentType.greedyString())
                        .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(warps().names(), builder))
                        .executes(ctx -> warp(ctx.getSource().getPlayerOrException(), StringArgumentType.getString(ctx, "name")))));
        dispatcher.register(Commands.literal("setwarp")
                .requires(PermissionLevels.atLeast(PermissionLevels.GAMEMASTER))
                .then(Commands.argument("name", StringArgumentType.greedyString())
                        .executes(ctx -> setWarp(ctx.getSource().getPlayerOrException(), StringArgumentType.getString(ctx, "name")))));
        dispatcher.register(Commands.literal("delwarp")
                .requires(PermissionLevels.atLeast(PermissionLevels.GAMEMASTER))
                .then(Commands.argument("name", StringArgumentType.greedyString())
                        .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(warps().names(), builder))
                        .executes(ctx -> deleteWarp(ctx.getSource(), StringArgumentType.getString(ctx, "name")))));
        dispatcher.register(Commands.literal("listwarps")
                .executes(ctx -> {
                    DestinationLines.send(ctx.getSource(), warps());
                    return 1;
                }));
    }

    private static NamedDestinations warps() {
        return EssentialsStorage.get().state().warps();
    }

    static int warp(ServerPlayer player, String name) {
        Destination warp = warps().get(name);
        if (warp == null) {
            return TeleportOutcome.failed(Msg.WARP_MISSING.get(name)).report(player);
        }
        return Teleporter.teleport(player, CommandTimer.WARP, p -> warp).report(player);
    }

    static int setWarp(ServerPlayer player, String name) {
        warps().put(name, Destination.of(player));
        EssentialsStorage.get().markDirty();
        player.displayClientMessage(Msg.WARP_SET.get(NamedDestinations.key(name)), false);
        return 1;
    }

    static int deleteWarp(CommandSourceStack source, String name) {
        if (warps().remove(name)) {
            EssentialsStorage.get().markDirty();
            source.sendSuccess(() -> Msg.WARP_DELETED.get(NamedDestinations.key(name)), false);
            return 1;
        }
        source.sendFailure(Msg.WARP_MISSING.get(name));
        return 0;
    }
}
