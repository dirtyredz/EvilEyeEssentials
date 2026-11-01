package io.github.dirtyredz.evileyeessentials.teleport;

import io.github.dirtyredz.evileyeessentials.text.Msg;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Open /tpa and /tpahere requests, each with a random id that the clickable [Accept]/[Deny] links carry.
 * Requests last 60 seconds and are never saved.
 */
public final class TpaRequests {
    public static final long LIFETIME_MILLIS = 60_000L;
    private static final Map<UUID, Request> REQUESTS = new LinkedHashMap<>();

    private TpaRequests() {
    }

    /**
     * @param source the player who asked
     * @param target the player who answers
     * @param here   true for /tpahere (target travels to source), false for /tpa (source travels to target)
     */
    public record Request(UUID id, UUID source, UUID target, boolean here, long createdMillis) {
        /** The player who moves when the request is accepted. */
        public UUID traveller() {
            return here ? target : source;
        }

        /** The player whose position is the destination. */
        public UUID anchor() {
            return here ? source : target;
        }
    }

    public static boolean exists(UUID source, UUID target) {
        return REQUESTS.values().stream().anyMatch(r -> r.source().equals(source) && r.target().equals(target));
    }

    public static Request create(UUID source, UUID target, boolean here) {
        Request request = new Request(UUID.randomUUID(), source, target, here, System.currentTimeMillis());
        REQUESTS.put(request.id(), request);
        return request;
    }

    @Nullable
    public static Request get(UUID id) {
        return REQUESTS.get(id);
    }

    public static void remove(UUID id) {
        REQUESTS.remove(id);
    }

    /** Once a second: expires old requests and tells both players. */
    public static void tick(MinecraftServer server) {
        long now = System.currentTimeMillis();
        Iterator<Request> it = REQUESTS.values().iterator();
        while (it.hasNext()) {
            Request request = it.next();
            if (now - request.createdMillis() > LIFETIME_MILLIS) {
                it.remove();
                notify(server, request.source());
                notify(server, request.target());
            }
        }
    }

    private static void notify(MinecraftServer server, UUID player) {
        ServerPlayer online = server.getPlayerList().getPlayer(player);
        if (online != null) {
            online.sendSystemMessage(Msg.TPA_EXPIRED.get());
        }
    }

    public static void clear() {
        REQUESTS.clear();
    }
}
