package io.github.dirtyredz.evileyeessentials.teleport;

import io.github.dirtyredz.evileyeessentials.config.CommandTimer;
import io.github.dirtyredz.evileyeessentials.storage.Destination;
import io.github.dirtyredz.evileyeessentials.text.Msg;
import net.minecraft.ChatFormatting;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Teleports waiting out a warm-up. Checked once a second: moving more than half a block, taking damage or
 * changing dimension cancels; otherwise the action bar counts down and the teleport completes on time.
 * The pack sets every warm-up to 0, so this normally stays empty.
 */
public final class Warmups {
    private static final Map<UUID, Pending> PENDING = new HashMap<>();

    private Warmups() {
    }

    static void schedule(ServerPlayer player, CommandTimer timer, Destination destination, int seconds) {
        PENDING.put(player.getUUID(), new Pending(System.currentTimeMillis() + seconds * 1000L, timer,
                player.position(), destination));
    }

    public static boolean isPending(ServerPlayer player) {
        return PENDING.containsKey(player.getUUID());
    }

    public static void cancel(ServerPlayer player) {
        if (PENDING.remove(player.getUUID()) != null) {
            player.displayClientMessage(Msg.WARMUP_CANCELLED.get().withStyle(ChatFormatting.RED), true);
        }
    }

    /** Once a second from the server tick. */
    public static void tick(MinecraftServer server) {
        if (PENDING.isEmpty()) {
            return;
        }
        long now = System.currentTimeMillis();
        Map<UUID, Pending> due = new HashMap<>();
        Iterator<Map.Entry<UUID, Pending>> it = PENDING.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Pending> entry = it.next();
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            Pending pending = entry.getValue();
            if (player == null) {
                it.remove();
            } else if (pending.dueMillis() <= now) {
                it.remove();
                due.put(entry.getKey(), pending);
            } else if (player.position().distanceToSqr(pending.start()) > 0.25) {
                it.remove();
                player.displayClientMessage(Msg.WARMUP_CANCELLED.get().withStyle(ChatFormatting.RED), true);
            } else {
                long seconds = (pending.dueMillis() - now + 999) / 1000;
                player.displayClientMessage(Msg.WARMUP_COUNTDOWN.get(seconds).withStyle(ChatFormatting.YELLOW), true);
            }
        }
        due.forEach((id, pending) -> {
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            if (player != null) {
                Teleporter.teleportNow(player, pending.timer(), pending.destination()).report(player);
            }
        });
    }

    public static void clear() {
        PENDING.clear();
    }

    private record Pending(long dueMillis, CommandTimer timer, Vec3 start, Destination destination) {
    }
}
