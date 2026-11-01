package io.github.dirtyredz.evileyeessentials.teleport;

import io.github.dirtyredz.evileyeessentials.config.EssentialsConfig;
import io.github.dirtyredz.evileyeessentials.permissions.EssentialsPermissions;
import io.github.dirtyredz.evileyeessentials.storage.Destination;
import io.github.dirtyredz.evileyeessentials.storage.EssentialsStorage;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Teleport listeners: the once-a-second clock for warm-ups and request expiry, warm-up cancellation, and the
 * /back history entries that do not come from Essentials' own teleports (vanilla /tp and deaths).
 */
public final class TeleportEvents {
    private TeleportEvents() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, event -> {
            if (event.getServer().getTickCount() % 20 == 0) {
                Warmups.tick(event.getServer());
                TpaRequests.tick(event.getServer());
            }
        });
        NeoForge.EVENT_BUS.addListener(LivingDamageEvent.Post.class, event -> {
            if (event.getEntity() instanceof ServerPlayer player && event.getNewDamage() > 0) {
                Warmups.cancel(player);
            }
        });
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerChangedDimensionEvent.class, event -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                Warmups.cancel(player);
            }
        });
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, EntityTeleportEvent.TeleportCommand.class, TeleportEvents::onTeleportCommand);
        NeoForge.EVENT_BUS.addListener(PlayerEvent.Clone.class, TeleportEvents::onClone);
        NeoForge.EVENT_BUS.addListener(ServerStoppedEvent.class, event -> {
            Teleporter.reset();
            Warmups.clear();
            TpaRequests.clear();
        });
    }

    /** Vanilla /tp and /teleport: remember where the player was (FTB recorded the block, not the facing). */
    private static void onTeleportCommand(EntityTeleportEvent.TeleportCommand event) {
        if (event instanceof EssentialsTeleportEvent || event.isCanceled()
                || !(event.getEntity() instanceof ServerPlayer player) || EssentialsConfig.settings().backOnlyOnDeath()) {
            return;
        }
        remember(player);
    }

    /** After a death, the respawned player's history gains the place they died. */
    private static void onClone(PlayerEvent.Clone event) {
        if (event.isWasDeath() && event.getOriginal() instanceof ServerPlayer dead && event.getEntity() instanceof ServerPlayer) {
            remember(dead);
        }
    }

    private static void remember(ServerPlayer player) {
        if (!EssentialsStorage.isLoaded()) {
            return;
        }
        EssentialsStorage storage = EssentialsStorage.get();
        Destination here = Destination.at(player.level().dimension().location(), player.blockPosition());
        storage.player(player).pushHistory(here, EssentialsPermissions.get(player, EssentialsPermissions.BACK_MAX));
        storage.markDirty();
    }
}
