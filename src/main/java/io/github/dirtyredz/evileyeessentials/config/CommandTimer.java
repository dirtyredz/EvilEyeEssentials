package io.github.dirtyredz.evileyeessentials.config;

/**
 * The teleport commands that have a cooldown and a warm-up. Each player has its own clock per timer, kept in
 * memory only (FTB Essentials never saved them either), so a restart clears every cooldown.
 * {@code /playerspawn} runs on the {@link #SPAWN} clock, as upstream does.
 */
public enum CommandTimer {
    BACK(Feature.BACK, 60),
    SPAWN(Feature.SPAWN, 60),
    WARP(Feature.WARP, 10),
    HOME(Feature.HOME, 60),
    TPA(Feature.TPA, 60),
    RTP(Feature.RTP, 600);

    /** Upper bound for cooldowns and warm-ups, in seconds (one week). */
    public static final int MAX_SECONDS = 604_800;

    private final Feature feature;
    private final int defaultCooldown;

    CommandTimer(Feature feature, int defaultCooldown) {
        this.feature = feature;
        this.defaultCooldown = defaultCooldown;
    }

    public Feature feature() {
        return feature;
    }

    /** Default cooldown in seconds: the Evil Eye pack values (home, back, spawn and tpa 60; warp 10; rtp 600). */
    public int defaultCooldown() {
        return defaultCooldown;
    }

    /** Lower-case name used in config keys and permission nodes. */
    public String id() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }
}
