package io.github.dirtyredz.evileyeessentials.teleport;

import io.github.dirtyredz.evileyeessentials.config.CommandTimer;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * When each player last used each timed teleport. In memory only, like FTB Essentials: a restart clears every
 * cooldown, and nothing is saved or imported for it.
 */
public final class Cooldowns {
    private final Map<UUID, EnumMap<CommandTimer, Long>> lastUse = new HashMap<>();

    /** Milliseconds left before {@code player} may use {@code timer} again; 0 when ready. */
    public long remainingMillis(UUID player, CommandTimer timer, int cooldownSeconds, long nowMillis) {
        EnumMap<CommandTimer, Long> uses = lastUse.get(player);
        Long last = uses == null ? null : uses.get(timer);
        if (last == null) {
            return 0L;
        }
        long next = last + Math.max(0L, cooldownSeconds) * 1000L;
        return Math.max(0L, next - nowMillis);
    }

    public void markUsed(UUID player, CommandTimer timer, long nowMillis) {
        lastUse.computeIfAbsent(player, id -> new EnumMap<>(CommandTimer.class)).put(timer, nowMillis);
    }

    public void clear() {
        lastUse.clear();
    }
}
