package io.github.dirtyredz.evileyeessentials.config;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Immutable snapshot of {@code evileye_essentials-common.toml}. Command and teleport code reads this, never the
 * config spec. Per-player limits ({@code maxHomes}, {@code maxBack}, cooldowns, warm-ups) are defaults that a
 * permissions mod may override through the nodes in {@code permissions/EssentialsPermissions}.
 *
 * @param enabled                         command groups that register
 * @param timers                          cooldown and warm-up per timed teleport command, in seconds
 * @param maxHomes                        homes per player
 * @param homeMinY                        lowest block Y where /sethome works
 * @param maxBack                         /back history length per player
 * @param backOnlyOnDeath                 record only deaths in the /back history (not teleports)
 * @param adminsExemptDimensionBlacklists operators (level 2) ignore the dimension lists
 * @param blacklistFrom                   dimensions where teleport commands are refused (namespace:* allowed)
 * @param blacklistTo                     dimensions teleport commands may not enter (namespace:* allowed)
 * @param rtp                             random teleport bounds
 * @param importFtbOnStart                import FTB Essentials data on server start when it is present
 */
public record EssentialsSettings(Set<Feature> enabled, Map<CommandTimer, Timer> timers, int maxHomes, int homeMinY,
                                 int maxBack, boolean backOnlyOnDeath, boolean adminsExemptDimensionBlacklists,
                                 List<String> blacklistFrom, List<String> blacklistTo, Rtp rtp, boolean importFtbOnStart) {

    /** The Evil Eye pack values. */
    public static final EssentialsSettings DEFAULT = defaults();

    public EssentialsSettings {
        EnumSet<Feature> features = EnumSet.noneOf(Feature.class);
        features.addAll(enabled);
        enabled = java.util.Collections.unmodifiableSet(features);
        EnumMap<CommandTimer, Timer> copy = new EnumMap<>(CommandTimer.class);
        for (CommandTimer timer : CommandTimer.values()) {
            copy.put(timer, timers.getOrDefault(timer, new Timer(timer.defaultCooldown(), 0)));
        }
        timers = java.util.Collections.unmodifiableMap(copy);
        blacklistFrom = List.copyOf(blacklistFrom);
        blacklistTo = List.copyOf(blacklistTo);
    }

    public boolean isEnabled(Feature feature) {
        return enabled.contains(feature);
    }

    public Timer timer(CommandTimer timer) {
        return timers.get(timer);
    }

    /** A copy with one feature switched, for tests and the import report. */
    public EssentialsSettings withFeature(Feature feature, boolean on) {
        EnumSet<Feature> features = EnumSet.noneOf(Feature.class);
        features.addAll(enabled);
        if (on) {
            features.add(feature);
        } else {
            features.remove(feature);
        }
        return new EssentialsSettings(features, timers, maxHomes, homeMinY, maxBack, backOnlyOnDeath,
                adminsExemptDimensionBlacklists, blacklistFrom, blacklistTo, rtp, importFtbOnStart);
    }

    private static EssentialsSettings defaults() {
        EnumSet<Feature> features = EnumSet.noneOf(Feature.class);
        for (Feature feature : Feature.values()) {
            if (feature.enabledByDefault()) {
                features.add(feature);
            }
        }
        return new EssentialsSettings(features, Map.of(), 3, Integer.MIN_VALUE, 10, false, true, List.of(), List.of(),
                Rtp.DEFAULT, true);
    }

    /** Cooldown and warm-up for one timed command, in seconds. */
    public record Timer(int cooldownSeconds, int warmupSeconds) {
    }

    /**
     * Random-teleport bounds.
     *
     * @param maxTries           candidate columns tried before giving up
     * @param minDistance        minimum distance from 0,0
     * @param maxDistance        maximum distance from 0,0
     * @param dimensionWhitelist when non-empty, /rtp works only in these dimensions
     * @param dimensionBlacklist /rtp never works in these dimensions
     * @param allowCustomMax     players may pass their own maximum distance
     * @param allowCustomMinMax  players may pass their own minimum and maximum distance
     */
    public record Rtp(int maxTries, int minDistance, int maxDistance, List<String> dimensionWhitelist,
                      List<String> dimensionBlacklist, boolean allowCustomMax, boolean allowCustomMinMax) {
        public static final Rtp DEFAULT = new Rtp(100, 500, 25_000, List.of(), List.of("minecraft:the_end"), false, false);

        public Rtp {
            dimensionWhitelist = List.copyOf(dimensionWhitelist);
            dimensionBlacklist = List.copyOf(dimensionBlacklist);
        }
    }
}
