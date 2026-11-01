package io.github.dirtyredz.evileyeessentials.players;

import io.github.dirtyredz.evileyeessentials.storage.EssentialsState;
import io.github.dirtyredz.evileyeessentials.storage.EssentialsStorage;
import io.github.dirtyredz.evileyeessentials.storage.PlayerRecord;
import io.github.dirtyredz.evileyeessentials.text.Durations;
import io.github.dirtyredz.evileyeessentials.text.Msg;
import net.minecraft.ChatFormatting;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.ServerChatEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * /mute: a muted player's chat messages are dropped with a notice (commands still work, as upstream). Timed
 * mutes end on their own; the end time is wall-clock, so it also passes while the server is down.
 */
public final class ChatMutes {
    private ChatMutes() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(ServerChatEvent.class, ChatMutes::onChat);
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, event -> {
            if (event.getServer().getTickCount() % 20 == 0) {
                expire(event.getServer(), System.currentTimeMillis());
            }
        });
    }

    /** Mutes {@code player} until {@code untilMillis} (0 or less: until unmuted). */
    public static void mute(ServerPlayer player, long untilMillis) {
        EssentialsStorage storage = EssentialsStorage.get();
        storage.player(player).setMuted(true);
        storage.state().setMuteUntil(player.getUUID(), untilMillis);
        storage.markDirty();
    }

    public static void unmute(ServerPlayer player) {
        EssentialsStorage storage = EssentialsStorage.get();
        storage.player(player).setMuted(false);
        storage.state().setMuteUntil(player.getUUID(), 0);
        storage.markDirty();
    }

    private static void onChat(ServerChatEvent event) {
        ServerPlayer player = event.getPlayer();
        if (!EssentialsStorage.isLoaded()) {
            return;
        }
        EssentialsState state = EssentialsStorage.get().state();
        PlayerRecord record = state.player(player.getUUID());
        if (record == null || !record.muted()) {
            return;
        }
        event.setCanceled(true);
        player.displayClientMessage(Msg.MUTED_NOTICE.get().withStyle(ChatFormatting.RED), false);
        Long until = state.muteUntil().get(player.getUUID());
        if (until != null) {
            player.displayClientMessage(Msg.MUTE_ENDS_IN.get(Durations.prettyMillis(until - System.currentTimeMillis()))
                    .withStyle(ChatFormatting.RED), false);
        }
    }

    /** Ends every timed mute that is due. */
    public static void expire(MinecraftServer server, long nowMillis) {
        if (!EssentialsStorage.isLoaded()) {
            return;
        }
        EssentialsStorage storage = EssentialsStorage.get();
        EssentialsState state = storage.state();
        List<UUID> due = new ArrayList<>();
        for (Map.Entry<UUID, Long> entry : state.muteUntil().entrySet()) {
            if (nowMillis >= entry.getValue()) {
                due.add(entry.getKey());
            }
        }
        for (UUID id : due) {
            state.setMuteUntil(id, 0);
            PlayerRecord record = state.player(id);
            if (record != null) {
                record.setMuted(false);
            }
            ServerPlayer online = server.getPlayerList().getPlayer(id);
            if (online != null) {
                online.displayClientMessage(Msg.MUTE_EXPIRED.get(online.getDisplayName()), false);
            }
            storage.markDirty();
        }
    }
}
