package io.github.dirtyredz.evileyeessentials.commands;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import io.github.dirtyredz.evileyeessentials.config.EssentialsSettings;
import io.github.dirtyredz.evileyeessentials.config.Feature;
import io.github.dirtyredz.evileyeessentials.kits.KitService;
import io.github.dirtyredz.evileyeessentials.permissions.EssentialsPermissions;
import io.github.dirtyredz.evileyeessentials.permissions.PermissionLevels;
import io.github.dirtyredz.evileyeessentials.storage.EssentialsStorage;
import io.github.dirtyredz.evileyeessentials.storage.KitDefinition;
import io.github.dirtyredz.evileyeessentials.text.Durations;
import io.github.dirtyredz.evileyeessentials.text.Msg;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.UuidArgument;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * /kit (level 2): create from your inventory, hotbar or the looked-at container, list, show, give, put into a
 * container, change cooldown or auto-grant, reset cooldowns, delete. /give_me_kit &lt;name&gt; gives yourself a
 * kit: operators always, others with the {@code evileye_essentials.give_me_kit} permission.
 * Cooldowns: blank for none, a duration such as {@code 1d}, or {@code *} for once per player.
 */
public final class KitCommands {
    private static final double CONTAINER_REACH = 5.5;
    private static final SuggestionProvider<CommandSourceStack> KITS = (ctx, builder) ->
            SharedSuggestionProvider.suggest(EssentialsStorage.get().state().kits().keySet(), builder);
    private static final SuggestionProvider<CommandSourceStack> COOLDOWNS = (ctx, builder) ->
            SharedSuggestionProvider.suggest(Stream.of("5m", "10m", "1h", "1d", "1w", "*"), builder);

    private KitCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher, EssentialsSettings settings) {
        if (!settings.isEnabled(Feature.KIT)) {
            return;
        }
        dispatcher.register(Commands.literal("kit")
                .requires(PermissionLevels.atLeast(PermissionLevels.GAMEMASTER))
                .then(Commands.literal("create_from_player_inv").then(create(Source.INVENTORY)))
                .then(Commands.literal("create_from_player_hotbar").then(create(Source.HOTBAR)))
                .then(Commands.literal("create_from_block_inv").then(create(Source.CONTAINER)))
                .then(Commands.literal("delete").then(kitName().executes(ctx -> run(ctx, () -> {
                    String name = StringArgumentType.getString(ctx, "name");
                    KitService.delete(name);
                    ctx.getSource().sendSuccess(() -> Msg.KIT_DELETED.get(name).withStyle(ChatFormatting.YELLOW), false);
                    return 1;
                }))))
                .then(Commands.literal("list").executes(ctx -> list(ctx.getSource())))
                .then(Commands.literal("show").then(kitName().executes(ctx -> run(ctx,
                        () -> show(ctx.getSource(), KitService.require(StringArgumentType.getString(ctx, "name")))))))
                .then(Commands.literal("give").then(Commands.argument("players", EntityArgument.players())
                        .then(kitName().executes(ctx -> run(ctx, () -> give(ctx.getSource(),
                                StringArgumentType.getString(ctx, "name"), EntityArgument.getPlayers(ctx, "players")))))))
                .then(Commands.literal("put_in_block_inv").then(kitName().executes(ctx -> run(ctx, () -> {
                    KitDefinition kit = KitService.require(StringArgumentType.getString(ctx, "name"));
                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                    BlockHitResult hit = lookedAtBlock(player);
                    if (!KitService.putInContainer(kit, player.level(), hit.getBlockPos(), hit.getDirection())) {
                        throw new KitService.KitException(Msg.KIT_NO_SPACE.get());
                    }
                    ctx.getSource().sendSuccess(() -> Msg.KIT_PUT.get(kit.name()).withStyle(ChatFormatting.YELLOW), false);
                    return 1;
                }))))
                .then(Commands.literal("cooldown").then(kitName().then(Commands.argument("cooldown", StringArgumentType.greedyString())
                        .suggests(COOLDOWNS)
                        .executes(ctx -> run(ctx, () -> setCooldown(ctx.getSource(), StringArgumentType.getString(ctx, "name"),
                                StringArgumentType.getString(ctx, "cooldown")))))))
                .then(Commands.literal("reset_cooldown").then(kitName()
                        .executes(ctx -> run(ctx, () -> resetCooldown(ctx.getSource(), StringArgumentType.getString(ctx, "name"), null)))
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(ctx -> run(ctx, () -> resetCooldown(ctx.getSource(), StringArgumentType.getString(ctx, "name"),
                                        EntityArgument.getPlayer(ctx, "player").getUUID()))))
                        .then(Commands.argument("id", UuidArgument.uuid())
                                .executes(ctx -> run(ctx, () -> resetCooldown(ctx.getSource(), StringArgumentType.getString(ctx, "name"),
                                        UuidArgument.getUuid(ctx, "id")))))))
                .then(Commands.literal("set_autogrant").then(kitName().then(Commands.argument("grant", BoolArgumentType.bool())
                        .executes(ctx -> run(ctx, () -> setAutoGrant(ctx.getSource(), StringArgumentType.getString(ctx, "name"),
                                BoolArgumentType.getBool(ctx, "grant"))))))));

        dispatcher.register(Commands.literal("give_me_kit").then(Commands.argument("name", StringArgumentType.word())
                .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(mayTake(ctx.getSource())
                        ? EssentialsStorage.get().state().kits().keySet() : List.of(), builder))
                .executes(ctx -> run(ctx, () -> give(ctx.getSource(), StringArgumentType.getString(ctx, "name"),
                        List.of(ctx.getSource().getPlayerOrException()))))));
    }

    private enum Source { INVENTORY, HOTBAR, CONTAINER }

    private static RequiredArgumentBuilder<CommandSourceStack, String> kitName() {
        return Commands.argument("name", StringArgumentType.word()).suggests(KITS);
    }

    private static RequiredArgumentBuilder<CommandSourceStack, String> create(Source from) {
        return Commands.argument("name", StringArgumentType.word())
                .executes(ctx -> run(ctx, () -> create(ctx.getSource(), StringArgumentType.getString(ctx, "name"), "", from)))
                .then(Commands.argument("cooldown", StringArgumentType.greedyString()).suggests(COOLDOWNS)
                        .executes(ctx -> run(ctx, () -> create(ctx.getSource(), StringArgumentType.getString(ctx, "name"),
                                StringArgumentType.getString(ctx, "cooldown"), from))));
    }

    /** Runs a kit action, turning its {@link KitService.KitException} or a bad duration into a failure line. */
    private static int run(CommandContext<CommandSourceStack> ctx, java.util.concurrent.Callable<Integer> action)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        try {
            return action.call();
        } catch (KitService.KitException e) {
            ctx.getSource().sendFailure(e.message());
            return 0;
        } catch (IllegalArgumentException e) {
            ctx.getSource().sendFailure(Msg.BAD_DURATION.get());
            return 0;
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static int create(CommandSourceStack source, String name, String cooldown, Source from) throws Exception {
        long seconds = Durations.parseKitCooldownSeconds(cooldown);
        ServerPlayer player = source.getPlayerOrException();
        List<ItemStack> items = switch (from) {
            case INVENTORY -> new ArrayList<>(player.getInventory().items);
            case HOTBAR -> new ArrayList<>(player.getInventory().items.subList(0, 9));
            case CONTAINER -> {
                BlockHitResult hit = lookedAtBlock(player);
                yield KitService.containerItems(player.level(), hit.getBlockPos(), hit.getDirection());
            }
        };
        KitService.create(name, items, seconds, source.registryAccess());
        source.sendSuccess(() -> Msg.KIT_CREATED.get(name).withStyle(ChatFormatting.YELLOW), false);
        return 1;
    }

    private static boolean mayTake(CommandSourceStack source) {
        ServerPlayer player = source.getPlayer();
        return PermissionLevels.isGamemaster(source)
                || (player != null && EssentialsPermissions.get(player, EssentialsPermissions.GIVE_ME_KIT));
    }

    static int give(CommandSourceStack source, String name, Collection<ServerPlayer> players) throws Exception {
        boolean selfService = players.size() == 1 && source.getPlayer() != null && players.contains(source.getPlayer());
        if (selfService && !mayTake(source)) {
            throw new KitService.KitException(Msg.KIT_NO_PERMISSION.get(name));
        }
        KitDefinition kit = KitService.require(name);
        for (ServerPlayer player : players) {
            KitService.give(player, kit);
        }
        source.sendSuccess(() -> Msg.KIT_GIVEN.get(name, players.size()).withStyle(ChatFormatting.YELLOW), false);
        return 1;
    }

    private static int list(CommandSourceStack source) {
        Collection<KitDefinition> kits = EssentialsStorage.get().state().kits().values();
        source.sendSuccess(() -> Msg.KIT_COUNT.get(kits.size()).withStyle(ChatFormatting.AQUA), false);
        for (KitDefinition kit : kits) {
            source.sendSuccess(() -> Component.literal("- " + kit.name()).withStyle(Style.EMPTY.withColor(ChatFormatting.YELLOW)
                    .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/kit show " + kit.name()))), false);
        }
        return 1;
    }

    private static int show(CommandSourceStack source, KitDefinition kit) {
        source.sendSuccess(() -> Component.literal("-".repeat(40)).withStyle(ChatFormatting.GREEN), false);
        source.sendSuccess(() -> Msg.KIT_NAME.get(Component.literal(kit.name()).withStyle(ChatFormatting.YELLOW))
                .withStyle(ChatFormatting.AQUA), false);
        Component cooldown = kit.cooldownSeconds() > 0
                ? Msg.KIT_COOLDOWN_LINE.get(Component.literal(Durations.pretty(kit.cooldownSeconds())).withStyle(ChatFormatting.YELLOW))
                : kit.cooldownSeconds() == 0 ? Msg.KIT_NO_COOLDOWN.get() : Msg.KIT_ONE_TIME.get();
        source.sendSuccess(() -> Component.literal("  ").append(cooldown).withStyle(ChatFormatting.AQUA), false);
        if (kit.autoGrant()) {
            source.sendSuccess(() -> Component.literal("  ").append(Msg.KIT_AUTO_GRANTED.get()).withStyle(ChatFormatting.AQUA), false);
        }
        source.sendSuccess(() -> Component.literal("  ").append(Msg.KIT_ITEMS.get()).withStyle(ChatFormatting.AQUA), false);
        for (ItemStack stack : KitService.stacks(kit, source.registryAccess())) {
            source.sendSuccess(() -> Component.literal("  - ").withStyle(ChatFormatting.YELLOW)
                    .append(Component.literal(stack.getCount() + " x ").withStyle(ChatFormatting.WHITE))
                    .append(stack.getDisplayName()), false);
        }
        return 1;
    }

    private static int setCooldown(CommandSourceStack source, String name, String cooldown) throws Exception {
        KitDefinition kit = KitService.require(name);
        long seconds = Durations.parseKitCooldownSeconds(cooldown);
        EssentialsStorage.get().state().putKit(kit.withCooldown(seconds));
        EssentialsStorage.get().markDirty();
        Component shown = seconds < 0 ? Msg.KIT_ONE_TIME.get() : Component.literal(Durations.pretty(seconds));
        source.sendSuccess(() -> Msg.KIT_COOLDOWN_SET.get(name, shown).withStyle(ChatFormatting.YELLOW), false);
        return 1;
    }

    private static int setAutoGrant(CommandSourceStack source, String name, boolean grant) throws Exception {
        KitDefinition kit = KitService.require(name);
        EssentialsStorage.get().state().putKit(kit.withAutoGrant(grant));
        EssentialsStorage.get().markDirty();
        source.sendSuccess(() -> Msg.KIT_AUTO_GRANT_SET.get(name, grant).withStyle(ChatFormatting.YELLOW), false);
        return 1;
    }

    private static int resetCooldown(CommandSourceStack source, String name, UUID player) throws Exception {
        KitService.require(name);
        if (player != null && EssentialsStorage.get().state().player(player) == null) {
            throw new KitService.KitException(Msg.UNKNOWN_PLAYER_ID.get(player.toString()));
        }
        KitService.resetCooldown(name, player);
        Component message = player == null ? Msg.KIT_RESET_ALL.get(name) : Msg.KIT_RESET_ONE.get(name, player.toString());
        source.sendSuccess(() -> message.copy().withStyle(ChatFormatting.YELLOW), false);
        return 1;
    }

    private static BlockHitResult lookedAtBlock(ServerPlayer player) throws KitService.KitException {
        Vec3 eye = player.getEyePosition(1.0F);
        BlockHitResult hit = player.level().clip(new ClipContext(eye, eye.add(player.getViewVector(1.0F).scale(CONTAINER_REACH)),
                ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        if (hit.getType() != HitResult.Type.BLOCK) {
            throw new KitService.KitException(Msg.NOT_LOOKING_AT_BLOCK.get());
        }
        return hit;
    }
}
