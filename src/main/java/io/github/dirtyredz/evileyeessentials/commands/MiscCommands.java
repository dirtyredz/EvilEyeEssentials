package io.github.dirtyredz.evileyeessentials.commands;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import io.github.dirtyredz.evileyeessentials.config.EssentialsSettings;
import io.github.dirtyredz.evileyeessentials.config.Feature;
import io.github.dirtyredz.evileyeessentials.permissions.EssentialsPermissions;
import io.github.dirtyredz.evileyeessentials.permissions.PermissionLevels;
import io.github.dirtyredz.evileyeessentials.storage.EssentialsStorage;
import io.github.dirtyredz.evileyeessentials.storage.PlayerRecord;
import io.github.dirtyredz.evileyeessentials.text.Msg;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.TextColor;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * /kickme (everyone), /hat (level 2: swap the held item with the helmet slot), /near [radius] [player]
 * (level 2; a non-operator would be capped at {@code evileye_essentials.near.max_radius}) and
 * /leaderboard &lt;statistic&gt; (everyone; the top 20 known players).
 */
public final class MiscCommands {
    static final int NEAR_DEFAULT_RADIUS = 200;
    private static final int LEADERBOARD_ROWS = 20;
    private static final TextColor[] PODIUM = {TextColor.fromLegacyFormat(ChatFormatting.GOLD), TextColor.fromRgb(0xB0D8FF),
            TextColor.fromRgb(0xCD7F32)};

    private MiscCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher, EssentialsSettings settings) {
        if (settings.isEnabled(Feature.KICKME)) {
            dispatcher.register(Commands.literal("kickme").executes(ctx -> {
                ctx.getSource().getPlayerOrException().connection.disconnect(Msg.KICKED_SELF.get());
                return 1;
            }));
        }
        if (settings.isEnabled(Feature.HAT)) {
            dispatcher.register(Commands.literal("hat")
                    .requires(PermissionLevels.atLeast(PermissionLevels.GAMEMASTER))
                    .executes(ctx -> hat(ctx.getSource().getPlayerOrException())));
        }
        if (settings.isEnabled(Feature.NEAR)) {
            dispatcher.register(Commands.literal("near")
                    .requires(PermissionLevels.atLeast(PermissionLevels.GAMEMASTER))
                    .executes(ctx -> near(ctx.getSource(), ctx.getSource().getPlayerOrException(), NEAR_DEFAULT_RADIUS))
                    .then(Commands.argument("radius", IntegerArgumentType.integer(1))
                            .executes(ctx -> near(ctx.getSource(), ctx.getSource().getPlayerOrException(),
                                    IntegerArgumentType.getInteger(ctx, "radius"))))
                    .then(Commands.argument("player", EntityArgument.player())
                            .executes(ctx -> near(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"), NEAR_DEFAULT_RADIUS))
                            .then(Commands.argument("radius", IntegerArgumentType.integer(1))
                                    .executes(ctx -> near(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"),
                                            IntegerArgumentType.getInteger(ctx, "radius"))))));
        }
        if (settings.isEnabled(Feature.LEADERBOARD)) {
            LiteralArgumentBuilder<CommandSourceStack> leaderboard = Commands.literal("leaderboard");
            for (Leaderboards board : Leaderboards.values()) {
                leaderboard.then(Commands.literal(board.id()).executes(ctx -> leaderboard(ctx.getSource(), board)));
            }
            dispatcher.register(leaderboard);
        }
    }

    static int hat(ServerPlayer player) {
        ItemStack head = player.getItemBySlot(EquipmentSlot.HEAD);
        ItemStack hand = player.getItemBySlot(EquipmentSlot.MAINHAND);
        player.setItemSlot(EquipmentSlot.HEAD, hand);
        player.setItemSlot(EquipmentSlot.MAINHAND, head);
        player.inventoryMenu.broadcastChanges();
        return 1;
    }

    static int near(CommandSourceStack source, ServerPlayer target, int requested) {
        int radius = requested;
        ServerPlayer asker = source.getPlayer();
        if (asker != null && !PermissionLevels.isGamemaster(source)) {
            int max = EssentialsPermissions.get(asker, EssentialsPermissions.NEAR_MAX_RADIUS);
            if (radius > max) {
                int limited = max;
                source.sendSuccess(() -> Msg.NEAR_LIMITED.get(limited).withStyle(ChatFormatting.GOLD), false);
                radius = max;
            }
        }
        double limit = (double) radius * radius;
        List<ServerPlayer> nearby = target.server.getPlayerList().getPlayers().stream()
                .filter(other -> other != target && other.level() == target.level() && other.distanceToSqr(target) < limit)
                .sorted(Comparator.comparingDouble(other -> other.distanceToSqr(target)))
                .toList();
        int shown = radius;
        source.sendSuccess(() -> Msg.NEAR_COUNT.get(nearby.size(), shown).withStyle(ChatFormatting.YELLOW), false);
        for (ServerPlayer other : nearby) {
            String distance = String.format(Locale.ROOT, " - %.2fm", other.distanceTo(target));
            source.sendSuccess(() -> Component.literal("- ").append(other.getDisplayName()).withStyle(ChatFormatting.AQUA)
                    .append(Component.literal(distance)), false);
        }
        return 1;
    }

    static int leaderboard(CommandSourceStack source, Leaderboards board) {
        List<Row> rows = new ArrayList<>();
        for (PlayerRecord record : EssentialsStorage.get().state().players().values()) {
            double value = board.value(Leaderboards.stats(source.getServer(), record));
            if (value != 0.0) {
                rows.add(new Row(record, value));
            }
        }
        rows.sort(Comparator.comparingDouble(Row::value).reversed());
        source.sendSuccess(() -> Component.literal("== ").append(Msg.LEADERBOARD_TITLE.get(board.title()))
                .append(" ==").withStyle(ChatFormatting.DARK_GREEN), false);
        if (rows.isEmpty()) {
            source.sendSuccess(() -> Msg.LEADERBOARD_EMPTY.get().withStyle(ChatFormatting.GRAY), false);
            return 1;
        }
        ServerPlayer self = source.getPlayer();
        for (int i = 0; i < Math.min(LEADERBOARD_ROWS, rows.size()); i++) {
            Row row = rows.get(i);
            TextColor colour = i < PODIUM.length ? PODIUM[i] : TextColor.fromRgb(0xB4B4B4);
            boolean mine = self != null && self.getUUID().equals(row.record().id());
            String name = row.record().name().isEmpty() ? row.record().id().toString() : row.record().name();
            MutableComponent line = Component.literal(String.format(Locale.ROOT, "#%02d ", i + 1)).withStyle(s -> s.withColor(colour))
                    .append(Component.literal(name).withStyle(mine ? ChatFormatting.GREEN : ChatFormatting.YELLOW))
                    .append(Component.literal(": ").withStyle(ChatFormatting.GRAY))
                    .append(Component.literal(board.format(row.value())).withStyle(ChatFormatting.WHITE));
            source.sendSuccess(() -> line, false);
        }
        return 1;
    }

    private record Row(PlayerRecord record, double value) {
    }
}
