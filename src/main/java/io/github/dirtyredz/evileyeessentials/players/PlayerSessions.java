package io.github.dirtyredz.evileyeessentials.players;

import io.github.dirtyredz.evileyeessentials.kits.KitService;
import io.github.dirtyredz.evileyeessentials.storage.Destination;
import io.github.dirtyredz.evileyeessentials.storage.EssentialsStorage;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * Login and logout: keep the stored name and last seen position (for /teleport_last and offline lists),
 * apply saved nicknames and status marks, and hand out auto-granted kits.
 */
public final class PlayerSessions {
    private PlayerSessions() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedInEvent.class, event -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                loggedIn(player);
            }
        });
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedOutEvent.class, event -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                loggedOut(player);
            }
        });
    }

    static void loggedIn(ServerPlayer player) {
        if (!EssentialsStorage.isLoaded()) {
            return;
        }
        EssentialsStorage storage = EssentialsStorage.get();
        storage.player(player).setLastSeen(Destination.of(player));
        storage.markDirty();
        DisplayNames.refresh(player);
        KitService.grantAutomatic(player);
    }

    static void loggedOut(ServerPlayer player) {
        if (!EssentialsStorage.isLoaded()) {
            return;
        }
        EssentialsStorage storage = EssentialsStorage.get();
        storage.player(player).setLastSeen(Destination.of(player));
        storage.markDirty();
        storage.save();
    }
}
