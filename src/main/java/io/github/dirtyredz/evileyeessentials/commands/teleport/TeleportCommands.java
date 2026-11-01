package io.github.dirtyredz.evileyeessentials.commands.teleport;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import io.github.dirtyredz.evileyeessentials.config.CommandTimer;
import io.github.dirtyredz.evileyeessentials.config.EssentialsConfig;
import io.github.dirtyredz.evileyeessentials.config.EssentialsSettings;
import io.github.dirtyredz.evileyeessentials.config.Feature;
import io.github.dirtyredz.evileyeessentials.permissions.EssentialsPermissions;
import io.github.dirtyredz.evileyeessentials.permissions.PermissionLevels;
import io.github.dirtyredz.evileyeessentials.storage.Destination;
import io.github.dirtyredz.evileyeessentials.storage.EssentialsStorage;
import io.github.dirtyredz.evileyeessentials.storage.PlayerRecord;
import io.github.dirtyredz.evileyeessentials.teleport.DimensionRules;
import io.github.dirtyredz.evileyeessentials.teleport.RandomSpot;
import io.github.dirtyredz.evileyeessentials.teleport.SafeSpot;
import io.github.dirtyredz.evileyeessentials.teleport.Teleporter;
import io.github.dirtyredz.evileyeessentials.text.Msg;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

import java.util.Objects;

/**
 * /back, /spawn, /playerspawn and /rtp: the player teleports that need no saved name. /back goes to the
 * newest history entry (adjusted to a spot that does not suffocate) and removes it once there.
 */
public final class TeleportCommands {
    private TeleportCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher, EssentialsSettings settings) {
        if (settings.isEnabled(Feature.BACK)) {
            dispatcher.register(Commands.literal("back").executes(ctx -> back(ctx.getSource().getPlayerOrException())));
        }
        if (settings.isEnabled(Feature.SPAWN)) {
            dispatcher.register(Commands.literal("spawn").executes(ctx -> spawn(ctx.getSource().getPlayerOrException())));
        }
        if (settings.isEnabled(Feature.PLAYER_SPAWN)) {
            dispatcher.register(Commands.literal("playerspawn").executes(ctx -> playerSpawn(ctx.getSource().getPlayerOrException())));
        }
        if (settings.isEnabled(Feature.RTP)) {
            EssentialsSettings.Rtp rtp = settings.rtp();
            dispatcher.register(Commands.literal("rtp")
                    .executes(ctx -> rtp(ctx.getSource().getPlayerOrException(), rtp.minDistance(), rtp.maxDistance()))
                    .then(Commands.argument("maxDistance", IntegerArgumentType.integer(rtp.minDistance(), rtp.maxDistance()))
                            .requires(source -> source.getPlayer() != null
                                    && EssentialsPermissions.get(source.getPlayer(), EssentialsPermissions.RTP_CUSTOM_MAX))
                            .executes(ctx -> rtp(ctx.getSource().getPlayerOrException(), rtp.minDistance(),
                                    IntegerArgumentType.getInteger(ctx, "maxDistance"))))
                    .then(Commands.argument("minDistance", IntegerArgumentType.integer(0, rtp.maxDistance()))
                            .requires(source -> source.getPlayer() != null
                                    && EssentialsPermissions.get(source.getPlayer(), EssentialsPermissions.RTP_CUSTOM_MIN_MAX))
                            .then(Commands.argument("maxDistance", IntegerArgumentType.integer(0, rtp.maxDistance()))
                                    .executes(ctx -> rtp(ctx.getSource().getPlayerOrException(),
                                            IntegerArgumentType.getInteger(ctx, "minDistance"),
                                            IntegerArgumentType.getInteger(ctx, "maxDistance"))))));
        }
    }

    static int back(ServerPlayer player) {
        PlayerRecord record = EssentialsStorage.get().player(player);
        Destination latest = record.latestHistory();
        if (latest == null) {
            player.displayClientMessage(Msg.HISTORY_EMPTY.get().withStyle(ChatFormatting.RED), false);
            return 0;
        }
        return Teleporter.teleport(player, CommandTimer.BACK, p -> {
            ServerLevel level = Teleporter.level(p, latest.dimension());
            return level == null ? latest : SafeSpot.near(level, latest);
        }).report(player);
    }

    static int spawn(ServerPlayer player) {
        ServerLevel level = player.server.getLevel(Level.OVERWORLD);
        if (level == null) {
            return 0;
        }
        Destination spawn = new Destination(Level.OVERWORLD.location(), level.getSharedSpawnPos().getX(),
                level.getSharedSpawnPos().getY(), level.getSharedSpawnPos().getZ(), level.getSharedSpawnAngle(), 0.0F);
        return Teleporter.teleport(player, CommandTimer.SPAWN, p -> spawn).report(player);
    }

    /** The player's bed or anchor, or the world spawn of their respawn dimension; on /spawn's clock. */
    static int playerSpawn(ServerPlayer player) {
        ServerLevel level = player.server.getLevel(player.getRespawnDimension());
        if (level == null) {
            return 0;
        }
        BlockPos pos = Objects.requireNonNullElse(player.getRespawnPosition(), level.getSharedSpawnPos());
        Destination target = new Destination(level.dimension().location(), pos.getX(), pos.getY(), pos.getZ(),
                player.getRespawnAngle(), 0.0F);
        return Teleporter.teleport(player, CommandTimer.SPAWN, p -> target).report(player);
    }

    static int rtp(ServerPlayer player, int minDistance, int maxDistance) {
        if (maxDistance < minDistance) {
            player.displayClientMessage(Msg.RTP_BAD_RANGE.get(), false);
            return 0;
        }
        EssentialsSettings settings = EssentialsConfig.settings();
        boolean exempt = settings.adminsExemptDimensionBlacklists() && player.hasPermissions(PermissionLevels.GAMEMASTER);
        if (!exempt && !rtpAllowedIn(settings.rtp(), player.level().dimension().location())) {
            player.displayClientMessage(Msg.RTP_NOT_HERE.get().withStyle(ChatFormatting.RED), false);
            return 0;
        }
        return Teleporter.teleport(player, CommandTimer.RTP, p -> {
            p.displayClientMessage(Msg.RTP_SEARCHING.get(), false);
            return RandomSpot.find(p.serverLevel(), p, minDistance, maxDistance, settings.rtp().maxTries());
        }).report(player);
    }

    static boolean rtpAllowedIn(EssentialsSettings.Rtp rtp, net.minecraft.resources.ResourceLocation dimension) {
        DimensionRules whitelist = new DimensionRules(rtp.dimensionWhitelist());
        return !new DimensionRules(rtp.dimensionBlacklist()).matches(dimension) && (whitelist.isEmpty() || whitelist.matches(dimension));
    }
}
