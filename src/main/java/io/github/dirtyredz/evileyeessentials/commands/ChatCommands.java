package io.github.dirtyredz.evileyeessentials.commands;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import io.github.dirtyredz.evileyeessentials.config.EssentialsSettings;
import io.github.dirtyredz.evileyeessentials.config.Feature;
import io.github.dirtyredz.evileyeessentials.permissions.PermissionLevels;
import io.github.dirtyredz.evileyeessentials.players.ChatMutes;
import io.github.dirtyredz.evileyeessentials.players.DisplayNames;
import io.github.dirtyredz.evileyeessentials.storage.EssentialsStorage;
import io.github.dirtyredz.evileyeessentials.storage.PlayerRecord;
import io.github.dirtyredz.evileyeessentials.text.Durations;
import io.github.dirtyredz.evileyeessentials.text.Msg;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.OptionalLong;
import java.util.stream.Stream;

/**
 * Chat and names: /mute &lt;player&gt; [duration] and /unmute (level 2), /nickname [name] for yourself,
 * /nicknamefor &lt;player&gt; [name] (level 2), and /recording or /streaming [player] to toggle and announce a
 * status mark (another player's at level 2).
 */
public final class ChatCommands {
    private ChatCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher, EssentialsSettings settings) {
        if (settings.isEnabled(Feature.MUTE)) {
            dispatcher.register(Commands.literal("mute")
                    .requires(PermissionLevels.atLeast(PermissionLevels.GAMEMASTER))
                    .then(Commands.argument("player", EntityArgument.player())
                            .executes(ctx -> mute(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"), ""))
                            .then(Commands.argument("until", StringArgumentType.greedyString())
                                    .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(
                                            Stream.of("5m", "10m", "1h", "1d", "1w", "*"), builder))
                                    .executes(ctx -> mute(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"),
                                            StringArgumentType.getString(ctx, "until"))))));
            dispatcher.register(Commands.literal("unmute")
                    .requires(PermissionLevels.atLeast(PermissionLevels.GAMEMASTER))
                    .then(Commands.argument("player", EntityArgument.player())
                            .executes(ctx -> unmute(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))));
        }
        if (settings.isEnabled(Feature.NICK)) {
            dispatcher.register(Commands.literal("nickname")
                    .executes(ctx -> nickname(ctx.getSource(), ctx.getSource().getPlayerOrException(), ""))
                    .then(Commands.argument("nickname", StringArgumentType.greedyString())
                            .executes(ctx -> nickname(ctx.getSource(), ctx.getSource().getPlayerOrException(),
                                    StringArgumentType.getString(ctx, "nickname")))));
            dispatcher.register(Commands.literal("nicknamefor")
                    .requires(PermissionLevels.atLeast(PermissionLevels.GAMEMASTER))
                    .then(Commands.argument("player", EntityArgument.player())
                            .executes(ctx -> nickname(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"), ""))
                            .then(Commands.argument("nickname", StringArgumentType.greedyString())
                                    .executes(ctx -> nickname(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"),
                                            StringArgumentType.getString(ctx, "nickname"))))));
        }
        if (settings.isEnabled(Feature.REC)) {
            dispatcher.register(status("recording", PlayerRecord.Recording.RECORDING));
            dispatcher.register(status("streaming", PlayerRecord.Recording.STREAMING));
        }
    }

    private static LiteralArgumentBuilder<CommandSourceStack> status(String name, PlayerRecord.Recording status) {
        return Commands.literal(name)
                .executes(ctx -> toggleStatus(ctx.getSource().getPlayerOrException(), status))
                .then(Commands.argument("player", EntityArgument.player())
                        .requires(PermissionLevels.atLeast(PermissionLevels.GAMEMASTER))
                        .executes(ctx -> toggleStatus(EntityArgument.getPlayer(ctx, "player"), status)));
    }

    static int mute(CommandSourceStack source, ServerPlayer player, String duration) {
        OptionalLong millis;
        try {
            millis = Durations.parseMillis(duration);
        } catch (IllegalArgumentException e) {
            source.sendFailure(Msg.BAD_DURATION.get());
            return 0;
        }
        long until = millis.isPresent() ? System.currentTimeMillis() + millis.getAsLong() : 0L;
        ChatMutes.mute(player, until);
        Component length = millis.isPresent() ? Component.literal(Durations.prettyMillis(millis.getAsLong()))
                : Msg.UNTIL_UNMUTED.get();
        announce(source, player, Msg.MUTED.get(player.getDisplayName(), source.getDisplayName(), length));
        return 1;
    }

    static int unmute(CommandSourceStack source, ServerPlayer player) {
        ChatMutes.unmute(player);
        announce(source, player, Msg.UNMUTED.get(player.getDisplayName(), source.getDisplayName()));
        return 1;
    }

    /** Operators and the player concerned see mute changes; a console source also gets the line. */
    private static void announce(CommandSourceStack source, ServerPlayer target, Component message) {
        for (ServerPlayer online : source.getServer().getPlayerList().getPlayers()) {
            if (online == target || online.hasPermissions(PermissionLevels.GAMEMASTER)) {
                online.displayClientMessage(message, false);
            }
        }
        if (!source.isPlayer()) {
            source.sendSuccess(() -> message, true);
        }
    }

    static int nickname(CommandSourceStack source, ServerPlayer player, String nick) {
        if (nick.length() > DisplayNames.MAX_NICK_LENGTH) {
            source.sendFailure(Msg.NICK_TOO_LONG.get());
            return 0;
        }
        EssentialsStorage storage = EssentialsStorage.get();
        PlayerRecord record = storage.player(player);
        record.setNick(nick.strip());
        storage.markDirty();
        DisplayNames.refresh(player);
        Component message = record.nick().isEmpty() ? Msg.NICK_RESET.get() : Msg.NICK_SET.get(record.nick());
        source.sendSuccess(() -> message, false);
        return 1;
    }

    static int toggleStatus(ServerPlayer player, PlayerRecord.Recording status) {
        EssentialsStorage storage = EssentialsStorage.get();
        PlayerRecord record = storage.player(player);
        boolean starting = record.recording() != status;
        record.setRecording(starting ? status : PlayerRecord.Recording.NONE);
        storage.markDirty();
        DisplayNames.refresh(player);
        Msg line = status == PlayerRecord.Recording.RECORDING
                ? (starting ? Msg.RECORDING_START : Msg.RECORDING_STOP)
                : (starting ? Msg.STREAMING_START : Msg.STREAMING_STOP);
        player.server.getPlayerList().broadcastSystemMessage(line.get(player.getDisplayName()).withStyle(ChatFormatting.YELLOW), false);
        return 1;
    }
}
