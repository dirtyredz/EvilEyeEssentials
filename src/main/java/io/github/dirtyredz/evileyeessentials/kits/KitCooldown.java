package io.github.dirtyredz.evileyeessentials.kits;

/**
 * Whether a player may receive a kit now. Cooldown 0: always. Negative: once per player. Positive: once per
 * that many seconds since the last time it was given.
 *
 * @param state            the decision
 * @param remainingSeconds seconds left when {@link State#COOLING}
 */
public record KitCooldown(State state, long remainingSeconds) {
    public enum State { READY, ONE_TIME_USED, COOLING }

    public static final KitCooldown READY = new KitCooldown(State.READY, 0);

    /**
     * @param cooldownSeconds the kit's cooldown
     * @param lastUseMillis   when this player last received it (0 never)
     * @param nowMillis       the current time
     */
    public static KitCooldown check(long cooldownSeconds, long lastUseMillis, long nowMillis) {
        if (cooldownSeconds == 0) {
            return READY;
        }
        if (cooldownSeconds < 0) {
            return lastUseMillis != 0 ? new KitCooldown(State.ONE_TIME_USED, 0) : READY;
        }
        long elapsed = (nowMillis - lastUseMillis) / 1000L;
        return elapsed < cooldownSeconds ? new KitCooldown(State.COOLING, cooldownSeconds - elapsed) : READY;
    }

    /** Whether receiving the kit records a use (any kit with a cooldown or one-time limit). */
    public static boolean recordsUse(long cooldownSeconds) {
        return cooldownSeconds != 0;
    }
}
