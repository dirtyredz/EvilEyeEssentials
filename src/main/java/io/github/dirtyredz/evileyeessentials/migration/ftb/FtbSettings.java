package io.github.dirtyredz.evileyeessentials.migration.ftb;

import io.github.dirtyredz.evileyeessentials.config.CommandTimer;
import io.github.dirtyredz.evileyeessentials.config.EssentialsSettings;
import io.github.dirtyredz.evileyeessentials.config.Feature;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Compares FTB Essentials' effective settings ({@code config/ftbessentials.snbt}; absent keys take the
 * 2101.1.10 defaults) with Evil Eye Essentials' config, so the import report shows every value that would
 * change behaviour. It never edits either config: the pack ships Essentials' values.
 */
public final class FtbSettings {
    /** FTB Essentials 2101.1.10 default cooldowns, in seconds. */
    private static final Map<CommandTimer, Integer> FTB_COOLDOWNS = Map.of(CommandTimer.BACK, 30, CommandTimer.SPAWN, 10,
            CommandTimer.WARP, 10, CommandTimer.HOME, 10, CommandTimer.TPA, 10, CommandTimer.RTP, 600);

    private FtbSettings() {
    }

    /**
     * @param differences "path: FTB value -> Essentials value" for every compared setting that differs
     * @param notPorted   FTB settings Evil Eye Essentials has no equivalent for, with their value
     */
    public record Comparison(Path file, List<String> differences, List<String> notPorted) {
    }

    public static Comparison compare(Path file, EssentialsSettings ours) throws IOException {
        CompoundTag root = FtbSnbt.parse(Files.readString(file, StandardCharsets.UTF_8));
        List<String> differences = new ArrayList<>();
        CompoundTag teleportation = root.getCompound("teleportation");
        for (Feature feature : Feature.values()) {
            CompoundTag group = root.getCompound(feature.section()).getCompound(feature.key());
            diff(differences, feature.section() + "." + feature.key() + ".enabled", bool(group, "enabled", true),
                    ours.isEnabled(feature));
        }
        for (CommandTimer timer : CommandTimer.values()) {
            CompoundTag group = teleportation.getCompound(timer.feature().key());
            String path = "teleportation." + timer.feature().key();
            diff(differences, path + ".cooldown", integer(group, "cooldown", FTB_COOLDOWNS.get(timer)),
                    ours.timer(timer).cooldownSeconds());
            diff(differences, path + ".warmup", integer(group, "warmup", 0), ours.timer(timer).warmupSeconds());
        }
        CompoundTag back = teleportation.getCompound("back");
        diff(differences, "teleportation.back.max", integer(back, "max", 10), ours.maxBack());
        diff(differences, "teleportation.back.only_on_death", bool(back, "only_on_death", false), ours.backOnlyOnDeath());
        CompoundTag home = teleportation.getCompound("home");
        diff(differences, "teleportation.home.max", integer(home, "max", 1), ours.maxHomes());
        diff(differences, "teleportation.home.home_min_y", integer(home, "home_min_y", Integer.MIN_VALUE), ours.homeMinY());
        diff(differences, "teleportation.admins_exempt_dimension_blacklists",
                bool(teleportation, "admins_exempt_dimension_blacklists", true), ours.adminsExemptDimensionBlacklists());
        CompoundTag blacklists = teleportation.getCompound("blacklists");
        diff(differences, "teleportation.blacklists.from", strings(blacklists, "from", List.of()), ours.blacklistFrom());
        diff(differences, "teleportation.blacklists.to", strings(blacklists, "to", List.of()), ours.blacklistTo());
        CompoundTag rtp = teleportation.getCompound("rtp");
        EssentialsSettings.Rtp r = ours.rtp();
        diff(differences, "teleportation.rtp.max_tries", integer(rtp, "max_tries", 100), r.maxTries());
        diff(differences, "teleportation.rtp.min_distance", integer(rtp, "min_distance", 500), r.minDistance());
        diff(differences, "teleportation.rtp.max_distance", integer(rtp, "max_distance", 25_000), r.maxDistance());
        diff(differences, "teleportation.rtp.dimension_whitelist", strings(rtp, "dimension_whitelist", List.of()), r.dimensionWhitelist());
        diff(differences, "teleportation.rtp.dimension_blacklist", strings(rtp, "dimension_blacklist",
                List.of("minecraft:the_end")), r.dimensionBlacklist());
        diff(differences, "teleportation.rtp.allow_custom_max_distance", bool(rtp, "allow_custom_max_distance", false), r.allowCustomMax());
        diff(differences, "teleportation.rtp.allow_custom_min_max_distance", bool(rtp, "allow_custom_min_max_distance", false),
                r.allowCustomMinMax());

        List<String> notPorted = new ArrayList<>();
        notPorted.add("register_to_namespace = " + bool(root, "register_to_namespace", false)
                + " (commands always register at the root)");
        notPorted.add("register_alias_as_well_as_namespace = " + bool(root, "register_alias_as_well_as_namespace", false));
        notPorted.add("integration.team_bases_spawn_override = " + bool(root.getCompound("integration"),
                "team_bases_spawn_override", true) + " (FTB Team Bases is not supported)");
        notPorted.add("teleportation.playerspawn.cooldown/warmup = " + integer(teleportation.getCompound("playerspawn"), "cooldown", 10)
                + "/" + integer(teleportation.getCompound("playerspawn"), "warmup", 0)
                + " (never read upstream: /playerspawn runs on /spawn's timer)");
        return new Comparison(file, List.copyOf(differences), List.copyOf(notPorted));
    }

    private static void diff(List<String> out, String path, Object ftb, Object ours) {
        if (!Objects.equals(ftb, ours)) {
            out.add(path + ": FTB " + ftb + " -> Essentials " + ours);
        }
    }

    private static boolean bool(CompoundTag tag, String key, boolean fallback) {
        return tag.contains(key, Tag.TAG_ANY_NUMERIC) ? tag.getBoolean(key) : fallback;
    }

    private static int integer(CompoundTag tag, String key, int fallback) {
        return tag.contains(key, Tag.TAG_ANY_NUMERIC) ? tag.getInt(key) : fallback;
    }

    private static List<String> strings(CompoundTag tag, String key, List<String> fallback) {
        if (!(tag.get(key) instanceof ListTag list)) {
            return fallback;
        }
        List<String> out = new ArrayList<>();
        for (int i = 0; i < list.size(); i++) {
            out.add(list.getString(i));
        }
        return out;
    }
}
