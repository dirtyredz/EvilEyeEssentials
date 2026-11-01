package io.github.dirtyredz.evileyeessentials.commands.teleport;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.dirtyredz.evileyeessentials.config.CommandTimer;
import io.github.dirtyredz.evileyeessentials.config.EssentialsConfig;
import io.github.dirtyredz.evileyeessentials.config.EssentialsSettings;
import io.github.dirtyredz.evileyeessentials.config.Feature;
import io.github.dirtyredz.evileyeessentials.permissions.EssentialsPermissions;
import io.github.dirtyredz.evileyeessentials.permissions.PermissionLevels;
import io.github.dirtyredz.evileyeessentials.storage.Destination;
import io.github.dirtyredz.evileyeessentials.storage.EssentialsStorage;
import io.github.dirtyredz.evileyeessentials.storage.NamedDestinations;
import io.github.dirtyredz.evileyeessentials.storage.PlayerRecord;
import io.github.dirtyredz.evileyeessentials.teleport.TeleportOutcome;
import io.github.dirtyredz.evileyeessentials.teleport.Teleporter;
import io.github.dirtyredz.evileyeessentials.text.Msg;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.GameProfileArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;

/**
 * /home [name], /sethome [name], /delhome [name] and /listhomes [player]. The default name is "home"; names
 * are case-insensitive and may contain spaces. Everyone may use them; listing another player's homes needs
 * level 2 (or a single-player world).
 */
public final class HomeCommands {
    static final String DEFAULT_NAME = "home";

    private HomeCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher, EssentialsSettings settings) {
        if (!settings.isEnabled(Feature.HOME)) {
            return;
        }
        dispatcher.register(Commands.literal("home")
                .executes(ctx -> home(ctx.getSource().getPlayerOrException(), DEFAULT_NAME))
                .then(Commands.argument("name", StringArgumentType.greedyString())
                        .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(names(ctx.getSource()), builder))
                        .executes(ctx -> home(ctx.getSource().getPlayerOrException(), StringArgumentType.getString(ctx, "name")))));
        dispatcher.register(Commands.literal("sethome")
                .executes(ctx -> setHome(ctx.getSource().getPlayerOrException(), DEFAULT_NAME))
                .then(Commands.argument("name", StringArgumentType.greedyString())
                        .executes(ctx -> setHome(ctx.getSource().getPlayerOrException(), StringArgumentType.getString(ctx, "name")))));
        dispatcher.register(Commands.literal("delhome")
                .executes(ctx -> deleteHome(ctx.getSource().getPlayerOrException(), DEFAULT_NAME))
                .then(Commands.argument("name", StringArgumentType.greedyString())
                        .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(names(ctx.getSource()), builder))
                        .executes(ctx -> deleteHome(ctx.getSource().getPlayerOrException(), StringArgumentType.getString(ctx, "name")))));
        dispatcher.register(Commands.literal("listhomes")
                .executes(ctx -> listHomes(ctx.getSource(), ctx.getSource().getPlayerOrException().getGameProfile()))
                .then(Commands.argument("player", GameProfileArgument.gameProfile())
                        .requires(source -> source.getServer().isSingleplayer() || PermissionLevels.isGamemaster(source))
                        .executes(ctx -> listHomes(ctx.getSource(),
                                GameProfileArgument.getGameProfiles(ctx, "player").iterator().next()))));
    }

    private static List<String> names(CommandSourceStack source) throws CommandSyntaxException {
        PlayerRecord record = EssentialsStorage.get().state().player(source.getPlayerOrException().getUUID());
        return record == null ? List.of() : List.copyOf(record.homes().names());
    }

    static int home(ServerPlayer player, String name) {
        PlayerRecord record = EssentialsStorage.get().player(player);
        Destination home = record.homes().get(name);
        if (home == null) {
            return TeleportOutcome.failed(Msg.HOME_MISSING.get(name)).report(player);
        }
        return Teleporter.teleport(player, CommandTimer.HOME, p -> home).report(player);
    }

    static int setHome(ServerPlayer player, String name) {
        EssentialsStorage storage = EssentialsStorage.get();
        PlayerRecord record = storage.player(player);
        int minY = EssentialsConfig.settings().homeMinY();
        if (player.blockPosition().getY() < minY) {
            player.displayClientMessage(Msg.HOME_TOO_LOW.get(minY), false);
            return 0;
        }
        int max = EssentialsPermissions.get(player, EssentialsPermissions.HOME_MAX);
        if (!record.homes().contains(name) && record.homes().size() >= max) {
            player.displayClientMessage(Msg.HOME_LIMIT.get(record.homes().size()), false);
            return 0;
        }
        record.homes().put(name, Destination.of(player));
        storage.markDirty();
        player.displayClientMessage(Msg.HOME_SET.get(NamedDestinations.key(name)), false);
        return 1;
    }

    static int deleteHome(ServerPlayer player, String name) {
        EssentialsStorage storage = EssentialsStorage.get();
        if (storage.player(player).homes().remove(name)) {
            storage.markDirty();
            player.displayClientMessage(Msg.HOME_DELETED.get(NamedDestinations.key(name)), false);
            return 1;
        }
        player.displayClientMessage(Msg.HOME_MISSING.get(name), false);
        return 0;
    }

    static int listHomes(CommandSourceStack source, GameProfile owner) {
        PlayerRecord record = EssentialsStorage.get().state().player(owner.getId());
        if (record == null || record.homes().isEmpty()) {
            source.sendSuccess(Msg.NONE::get, false);
            return 1;
        }
        source.sendSuccess(() -> Msg.HOMES_OF.get(owner.getName()).withStyle(ChatFormatting.GOLD), false);
        source.sendSuccess(() -> Component.literal("---").withStyle(ChatFormatting.GOLD), false);
        DestinationLines.send(source, record.homes());
        return 1;
    }
}
