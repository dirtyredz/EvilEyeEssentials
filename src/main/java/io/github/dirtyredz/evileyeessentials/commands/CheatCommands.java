package io.github.dirtyredz.evileyeessentials.commands;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import io.github.dirtyredz.evileyeessentials.config.EssentialsSettings;
import io.github.dirtyredz.evileyeessentials.config.Feature;
import io.github.dirtyredz.evileyeessentials.permissions.PermissionLevels;
import io.github.dirtyredz.evileyeessentials.players.AbilityFlags;
import io.github.dirtyredz.evileyeessentials.text.Msg;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.neoforge.common.EffectCures;

import java.util.function.ToIntFunction;

/**
 * Operator conveniences (level 2), each on yourself or a named player: /heal, /feed, /extinguish, /fly, /god,
 * and /speed [percent [player]] (anyone may run bare /speed to see their own boost).
 */
public final class CheatCommands {
    /**
     * The walk-speed modifier id. It keeps FTB Essentials' id so a boost saved on a player before the switch
     * is still shown and replaced by /speed instead of stacking with a new one.
     */
    public static final ResourceLocation SPEED_BOOST = ResourceLocation.fromNamespaceAndPath("ftbessentials", "speed_boost");

    private CheatCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher, EssentialsSettings settings) {
        selfOrTarget(dispatcher, settings, Feature.HEAL, "heal", CheatCommands::heal);
        selfOrTarget(dispatcher, settings, Feature.FEED, "feed", player -> {
            player.getFoodData().eat(40, 40.0F);
            return 1;
        });
        selfOrTarget(dispatcher, settings, Feature.EXTINGUISH, "extinguish", player -> {
            player.clearFire();
            return 1;
        });
        selfOrTarget(dispatcher, settings, Feature.FLY, "fly", player -> {
            AbilityFlags.toggleFly(player);
            return 1;
        });
        selfOrTarget(dispatcher, settings, Feature.GOD, "god", player -> {
            AbilityFlags.toggleGod(player);
            return 1;
        });
        if (settings.isEnabled(Feature.SPEED)) {
            dispatcher.register(Commands.literal("speed")
                    .executes(ctx -> showSpeed(ctx.getSource(), ctx.getSource().getPlayerOrException()))
                    .then(Commands.argument("boost_percent", IntegerArgumentType.integer(-100, 2000))
                            .requires(PermissionLevels.atLeast(PermissionLevels.GAMEMASTER))
                            .executes(ctx -> setSpeed(ctx.getSource(), ctx.getSource().getPlayerOrException(),
                                    IntegerArgumentType.getInteger(ctx, "boost_percent")))
                            .then(Commands.argument("player", EntityArgument.player())
                                    .executes(ctx -> setSpeed(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"),
                                            IntegerArgumentType.getInteger(ctx, "boost_percent"))))));
        }
    }

    private static void selfOrTarget(CommandDispatcher<CommandSourceStack> dispatcher, EssentialsSettings settings, Feature feature,
                                     String name, ToIntFunction<ServerPlayer> action) {
        if (!settings.isEnabled(feature)) {
            return;
        }
        LiteralArgumentBuilder<CommandSourceStack> command = Commands.literal(name)
                .requires(PermissionLevels.atLeast(PermissionLevels.GAMEMASTER))
                .executes(ctx -> action.applyAsInt(ctx.getSource().getPlayerOrException()))
                .then(Commands.argument("target", EntityArgument.player())
                        .executes(ctx -> action.applyAsInt(EntityArgument.getPlayer(ctx, "target"))));
        dispatcher.register(command);
    }

    static int heal(ServerPlayer player) {
        player.setHealth(player.getMaxHealth());
        player.getFoodData().eat(40, 40.0F);
        player.clearFire();
        player.removeEffectsCuredBy(EffectCures.MILK);
        return 1;
    }

    static int setSpeed(CommandSourceStack source, ServerPlayer target, int percent) {
        AttributeInstance speed = target.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) {
            speed.removeModifier(SPEED_BOOST);
            if (percent != 0) {
                speed.addPermanentModifier(new AttributeModifier(SPEED_BOOST, percent / 100.0,
                        AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
            }
        }
        return showSpeed(source, target);
    }

    static int showSpeed(CommandSourceStack source, ServerPlayer target) {
        AttributeInstance speed = target.getAttribute(Attributes.MOVEMENT_SPEED);
        AttributeModifier boost = speed == null ? null : speed.getModifier(SPEED_BOOST);
        Component message = boost == null ? Msg.SPEED_NONE.get(target.getDisplayName())
                : Msg.SPEED_IS.get(target.getDisplayName(), Component.translatable(Attributes.MOVEMENT_SPEED.value().getDescriptionId()),
                (int) Math.round(boost.amount() * 100.0));
        source.sendSuccess(() -> message, false);
        if (source.getPlayer() != target) {
            target.displayClientMessage(message, false);
        }
        return 1;
    }
}
