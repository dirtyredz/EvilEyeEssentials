package io.github.dirtyredz.evileyeessentials.config;

import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;

/**
 * Registers {@code evileye_essentials-common.toml} and publishes {@link EssentialsSettings} snapshots. The file
 * mirrors FTB Essentials' layout: one table per command group with {@code enabled}, plus {@code cooldown} and
 * {@code warmup} for timed teleports. Command groups are read when commands register (server start).
 */
public final class EssentialsConfig {
    public static final ModConfigSpec SPEC;

    private static final Map<Feature, ModConfigSpec.BooleanValue> ENABLED = new EnumMap<>(Feature.class);
    private static final Map<CommandTimer, ModConfigSpec.IntValue> COOLDOWN = new EnumMap<>(CommandTimer.class);
    private static final Map<CommandTimer, ModConfigSpec.IntValue> WARMUP = new EnumMap<>(CommandTimer.class);
    // Assigned while their feature table is open (see defineExtras).
    private static ModConfigSpec.IntValue maxHomes;
    private static ModConfigSpec.IntValue homeMinY;
    private static ModConfigSpec.IntValue maxBack;
    private static ModConfigSpec.BooleanValue backOnlyOnDeath;
    private static ModConfigSpec.IntValue rtpMaxTries;
    private static ModConfigSpec.IntValue rtpMinDistance;
    private static ModConfigSpec.IntValue rtpMaxDistance;
    private static ModConfigSpec.ConfigValue<List<? extends String>> rtpWhitelist;
    private static ModConfigSpec.ConfigValue<List<? extends String>> rtpBlacklist;
    private static ModConfigSpec.BooleanValue rtpCustomMax;
    private static ModConfigSpec.BooleanValue rtpCustomMinMax;
    private static final ModConfigSpec.BooleanValue ADMINS_EXEMPT;
    private static final ModConfigSpec.ConfigValue<List<? extends String>> BLACKLIST_FROM;
    private static final ModConfigSpec.ConfigValue<List<? extends String>> BLACKLIST_TO;
    private static final ModConfigSpec.BooleanValue IMPORT_FTB;

    private static volatile EssentialsSettings settings = EssentialsSettings.DEFAULT;

    static {
        EssentialsSettings d = EssentialsSettings.DEFAULT;
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();

        builder.comment("Teleport commands. Cooldowns and warm-ups are in seconds; a permissions mod can override them",
                "per player through the evileye_essentials.<command>.cooldown / .warmup nodes.").push("teleportation");
        ADMINS_EXEMPT = builder
                .comment("Operators (permission level 2) ignore the dimension lists below and /rtp's.")
                .define("adminsExemptDimensionBlacklists", d.adminsExemptDimensionBlacklists());
        builder.comment("Dimensions for every teleport command; 'somemod:*' matches a whole namespace.").push("blacklists");
        BLACKLIST_FROM = dimensionList(builder, "from", "Dimensions players may not run teleport commands in.", d.blacklistFrom());
        BLACKLIST_TO = dimensionList(builder, "to", "Dimensions players may not teleport into.", d.blacklistTo());
        builder.pop();
        defineSection(builder, "teleportation", d);
        builder.pop();

        builder.comment("Operator commands (permission level 2).").push("admin");
        defineSection(builder, "admin", d);
        builder.pop();

        builder.comment("Utility commands.").push("misc");
        defineSection(builder, "misc", d);
        builder.pop();

        builder.comment("FTB Essentials data import.").push("import");
        IMPORT_FTB = builder
                .comment("On server start, import <world>/ftbessentials (homes, warps, /back history, kits, mutes, nicknames)",
                        "once. A repeated start with the same files changes nothing; missing dimensions or unreadable",
                        "records block the whole import and are reported in the log and <world>/evileye_essentials/imports.")
                .define("ftbOnServerStart", d.importFtbOnStart());
        builder.pop();

        SPEC = builder.build();
    }

    private EssentialsConfig() {
    }

    public static EssentialsSettings settings() {
        return settings;
    }

    /** Replaces the snapshot; GameTests use it to exercise other values. Returns the previous snapshot. */
    public static EssentialsSettings override(EssentialsSettings replacement) {
        EssentialsSettings previous = settings;
        settings = replacement;
        return previous;
    }

    public static void onConfigEvent(ModConfigEvent event) {
        if (event.getConfig().getSpec() == SPEC) {
            settings = read();
        }
    }
    /** Recovery after a failed save reconciles disk values without triggering startup work. */
    public static void reload() {
        if (SPEC.isLoaded()) settings = read();
    }

    private static void defineSection(ModConfigSpec.Builder builder, String section, EssentialsSettings d) {
        for (Feature feature : Feature.values()) {
            if (!feature.section().equals(section)) {
                continue;
            }
            builder.comment(feature.description()).push(feature.key());
            ENABLED.put(feature, builder.define("enabled", feature.enabledByDefault()));
            for (CommandTimer timer : CommandTimer.values()) {
                if (timer.feature() == feature) {
                    COOLDOWN.put(timer, builder.comment("Seconds between uses.")
                            .defineInRange("cooldown", timer.defaultCooldown(), 0, CommandTimer.MAX_SECONDS));
                    WARMUP.put(timer, builder.comment("Seconds to stand still before the teleport happens.")
                            .defineInRange("warmup", 0, 0, CommandTimer.MAX_SECONDS));
                }
            }
            defineExtras(builder, feature, d);
            builder.pop();
        }
    }

    private static void defineExtras(ModConfigSpec.Builder builder, Feature feature, EssentialsSettings d) {
        switch (feature) {
            case BACK -> {
                maxBack = builder.comment("Earlier locations /back remembers per player (evileye_essentials.back.max).")
                        .defineInRange("max", d.maxBack(), 0, Integer.MAX_VALUE);
                backOnlyOnDeath = builder.comment("Only deaths go into the /back history, not teleports.")
                        .define("onlyOnDeath", d.backOnlyOnDeath());
            }
            case HOME -> {
                maxHomes = builder.comment("Homes per player (evileye_essentials.home.max).")
                        .defineInRange("max", d.maxHomes(), 0, Integer.MAX_VALUE);
                homeMinY = builder.comment("Lowest block Y where /sethome works.")
                        .defineInRange("minY", d.homeMinY(), Integer.MIN_VALUE, Integer.MAX_VALUE);
            }
            case RTP -> {
                EssentialsSettings.Rtp r = d.rtp();
                rtpMaxTries = builder.comment("Random columns tried before /rtp gives up.")
                        .defineInRange("maxTries", r.maxTries(), 1, 1000);
                rtpMinDistance = builder.comment("Minimum distance from 0,0.")
                        .defineInRange("minDistance", r.minDistance(), 0, 30_000_000);
                rtpMaxDistance = builder.comment("Maximum distance from 0,0.")
                        .defineInRange("maxDistance", r.maxDistance(), 0, 30_000_000);
                rtpWhitelist = dimensionList(builder, "dimensionWhitelist",
                        "When not empty, /rtp works only in these dimensions.", r.dimensionWhitelist());
                rtpBlacklist = dimensionList(builder, "dimensionBlacklist", "/rtp never works in these dimensions.",
                        r.dimensionBlacklist());
                rtpCustomMax = builder.comment("Players may give their own maximum distance (evileye_essentials.rtp.custom_max).")
                        .define("allowCustomMaxDistance", r.allowCustomMax());
                rtpCustomMinMax = builder
                        .comment("Players may give their own minimum and maximum distance (evileye_essentials.rtp.custom_min_max).")
                        .define("allowCustomMinMaxDistance", r.allowCustomMinMax());
            }
            default -> {
            }
        }
    }

    private static ModConfigSpec.ConfigValue<List<? extends String>> dimensionList(ModConfigSpec.Builder builder, String key,
                                                                                   String comment, List<String> value) {
        return builder.comment(comment).defineListAllowEmpty(key, value, () -> "minecraft:overworld",
                entry -> entry instanceof String s && s.contains(":"));
    }

    private static EssentialsSettings read() {
        EnumSet<Feature> features = EnumSet.noneOf(Feature.class);
        ENABLED.forEach((feature, value) -> {
            if (value.get()) {
                features.add(feature);
            }
        });
        Map<CommandTimer, EssentialsSettings.Timer> timers = new EnumMap<>(CommandTimer.class);
        for (CommandTimer timer : CommandTimer.values()) {
            timers.put(timer, new EssentialsSettings.Timer(COOLDOWN.get(timer).get(), WARMUP.get(timer).get()));
        }
        EssentialsSettings.Rtp rtp = new EssentialsSettings.Rtp(rtpMaxTries.get(), rtpMinDistance.get(),
                rtpMaxDistance.get(), strings(rtpWhitelist.get()), strings(rtpBlacklist.get()), rtpCustomMax.get(),
                rtpCustomMinMax.get());
        return new EssentialsSettings(features, timers, maxHomes.get(), homeMinY.get(), maxBack.get(),
                backOnlyOnDeath.get(), ADMINS_EXEMPT.get(), strings(BLACKLIST_FROM.get()), strings(BLACKLIST_TO.get()),
                rtp, IMPORT_FTB.get());
    }

    private static List<String> strings(List<? extends String> values) {
        List<String> out = new ArrayList<>();
        for (String value : values) {
            out.add(value.strip());
        }
        return out;
    }
}
