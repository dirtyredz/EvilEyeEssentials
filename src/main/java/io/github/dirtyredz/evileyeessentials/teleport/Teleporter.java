package io.github.dirtyredz.evileyeessentials.teleport;

import io.github.dirtyredz.evileyeessentials.config.CommandTimer;
import io.github.dirtyredz.evileyeessentials.config.EssentialsConfig;
import io.github.dirtyredz.evileyeessentials.config.EssentialsSettings;
import io.github.dirtyredz.evileyeessentials.permissions.EssentialsPermissions;
import io.github.dirtyredz.evileyeessentials.permissions.PermissionLevels;
import io.github.dirtyredz.evileyeessentials.storage.Destination;
import io.github.dirtyredz.evileyeessentials.storage.EssentialsStorage;
import io.github.dirtyredz.evileyeessentials.storage.PlayerRecord;
import io.github.dirtyredz.evileyeessentials.text.Msg;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.Nullable;

import java.util.function.Function;

/**
 * The one path every Essentials teleport takes: cooldown, dimension lists, a cancellable event, optional
 * warm-up, then the move. A completed teleport starts the cooldown and records where the player came from in
 * the /back history (or, for /back itself, removes the entry it used).
 */
public final class Teleporter {
    private static final Cooldowns COOLDOWNS = new Cooldowns();
    private static EssentialsSettings rulesFor;
    private static DimensionRules from;
    private static DimensionRules to;

    private Teleporter() {
    }

    /**
     * Requests a teleport. {@code target} is evaluated after the cooldown check (it may search the world), and
     * may return null when none was found (random teleport), which fails with /rtp's message.
     */
    public static TeleportOutcome teleport(ServerPlayer player, CommandTimer timer, Function<ServerPlayer, Destination> target) {
        TeleportOutcome ready = checkCooldown(player, timer);
        if (!ready.success()) {
            return ready;
        }
        Destination destination = target.apply(player);
        if (destination == null) {
            return TeleportOutcome.failed(Msg.RTP_FAILED.get());
        }
        TeleportOutcome allowed = checkDimensions(player, destination);
        if (!allowed.success()) {
            return allowed;
        }
        EssentialsTeleportEvent event = new EssentialsTeleportEvent(player, destination.x() + 0.5, destination.y(), destination.z() + 0.5);
        if (NeoForge.EVENT_BUS.post(event).isCanceled()) {
            return TeleportOutcome.PREVENTED;
        }
        int warmup = EssentialsPermissions.warmupSeconds(player, timer);
        if (warmup > 0) {
            Warmups.schedule(player, timer, destination, warmup);
            return TeleportOutcome.DONE;
        }
        return teleportNow(player, timer, destination);
    }

    public static TeleportOutcome checkCooldown(ServerPlayer player, CommandTimer timer) {
        long remaining = COOLDOWNS.remainingMillis(player.getUUID(), timer,
                EssentialsPermissions.cooldownSeconds(player, timer), System.currentTimeMillis());
        return remaining > 0 ? TeleportOutcome.cooldown(remaining) : TeleportOutcome.DONE;
    }

    /** Completes a teleport (directly or when a warm-up ends). */
    static TeleportOutcome teleportNow(ServerPlayer player, CommandTimer timer, Destination destination) {
        COOLDOWNS.markUsed(player.getUUID(), timer, System.currentTimeMillis());
        Destination departure = Destination.of(player);
        TeleportOutcome moved = move(player, destination);
        if (moved.success() && EssentialsStorage.isLoaded()) {
            EssentialsStorage storage = EssentialsStorage.get();
            PlayerRecord record = storage.player(player);
            if (timer == CommandTimer.BACK) {
                record.popHistory();
            } else if (!EssentialsConfig.settings().backOnlyOnDeath()) {
                record.pushHistory(departure, EssentialsPermissions.get(player, EssentialsPermissions.BACK_MAX));
            }
            storage.markDirty();
        }
        return moved;
    }

    /**
     * Moves the player to the middle of the destination block, keeping their experience level and facing when
     * the destination has none, and stopping their motion. No cooldown or history.
     */
    public static TeleportOutcome move(ServerPlayer player, Destination destination) {
        ServerLevel level = level(player, destination.dimension());
        if (level == null) {
            return TeleportOutcome.DIMENSION_MISSING;
        }
        int experienceLevel = player.experienceLevel;
        float yRot = destination.yRot() == null ? player.getYRot() : destination.yRot();
        float xRot = destination.xRot() == null ? player.getXRot() : destination.xRot();
        player.teleportTo(level, destination.x() + 0.5, destination.y() + 0.1, destination.z() + 0.5, yRot, xRot);
        player.setExperienceLevels(experienceLevel);
        player.setDeltaMovement(Vec3.ZERO);
        player.connection.send(new ClientboundSetEntityMotionPacket(player));
        return TeleportOutcome.DONE;
    }

    @Nullable
    public static ServerLevel level(ServerPlayer player, ResourceLocation dimension) {
        return player.server.getLevel(ResourceKey.create(Registries.DIMENSION, dimension));
    }

    private static TeleportOutcome checkDimensions(ServerPlayer player, Destination destination) {
        EssentialsSettings settings = EssentialsConfig.settings();
        if (settings.adminsExemptDimensionBlacklists() && player.hasPermissions(PermissionLevels.GAMEMASTER)) {
            return TeleportOutcome.DONE;
        }
        refreshRules(settings);
        if (to.matches(destination.dimension())) {
            return TeleportOutcome.NOT_TO_THERE;
        }
        ResourceLocation here = player.level().dimension().location();
        return from.matches(here) ? TeleportOutcome.NOT_FROM_HERE : TeleportOutcome.DONE;
    }

    private static synchronized void refreshRules(EssentialsSettings settings) {
        if (rulesFor != settings) {
            from = new DimensionRules(settings.blacklistFrom());
            to = new DimensionRules(settings.blacklistTo());
            rulesFor = settings;
        }
    }


    /** Forgets every cooldown (server stop). */
    public static void reset() {
        COOLDOWNS.clear();
    }
}
