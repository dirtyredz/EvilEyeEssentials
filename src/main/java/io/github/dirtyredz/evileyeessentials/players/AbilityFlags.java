package io.github.dirtyredz.evileyeessentials.players;

import io.github.dirtyredz.evileyeessentials.storage.EssentialsStorage;
import io.github.dirtyredz.evileyeessentials.storage.PlayerRecord;
import io.github.dirtyredz.evileyeessentials.text.Msg;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Abilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * /fly and /god. The saved flag is the truth: every tick a flagged player gets the ability back if something
 * (a game-mode change, a respawn, a login) took it away. Turning flight off grounds survival and adventure
 * players only, so creative flight is untouched.
 */
public final class AbilityFlags {
    private AbilityFlags() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(PlayerTickEvent.Post.class, AbilityFlags::onTick);
    }

    /** Toggles flight for {@code player}; returns the new state. */
    public static boolean toggleFly(ServerPlayer player) {
        EssentialsStorage storage = EssentialsStorage.get();
        PlayerRecord record = storage.player(player);
        Abilities abilities = player.getAbilities();
        boolean enable = !record.fly();
        record.setFly(enable);
        if (enable) {
            abilities.mayfly = true;
        } else if (player.gameMode.isSurvival()) {
            abilities.mayfly = false;
            abilities.flying = false;
        }
        player.onUpdateAbilities();
        storage.markDirty();
        player.displayClientMessage(enable ? Msg.FLY_ON.get() : Msg.FLY_OFF.get(), true);
        return enable;
    }

    /** Toggles invulnerability for {@code player}; returns the new state. */
    public static boolean toggleGod(ServerPlayer player) {
        EssentialsStorage storage = EssentialsStorage.get();
        PlayerRecord record = storage.player(player);
        boolean enable = !record.god();
        record.setGod(enable);
        player.getAbilities().invulnerable = enable;
        player.onUpdateAbilities();
        storage.markDirty();
        player.displayClientMessage(enable ? Msg.GOD_ON.get() : Msg.GOD_OFF.get(), true);
        return enable;
    }

    private static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !EssentialsStorage.isLoaded()) {
            return;
        }
        PlayerRecord record = EssentialsStorage.get().state().player(player.getUUID());
        if (record == null) {
            return;
        }
        Abilities abilities = player.getAbilities();
        if (record.god() && !abilities.invulnerable) {
            abilities.invulnerable = true;
            player.onUpdateAbilities();
        }
        if (record.fly() && !abilities.mayfly) {
            abilities.mayfly = true;
            player.onUpdateAbilities();
        }
    }
}
