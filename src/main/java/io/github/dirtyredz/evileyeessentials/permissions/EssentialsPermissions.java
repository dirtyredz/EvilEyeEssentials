package io.github.dirtyredz.evileyeessentials.permissions;

import io.github.dirtyredz.evileyeessentials.EvilEyeEssentials;
import io.github.dirtyredz.evileyeessentials.config.CommandTimer;
import io.github.dirtyredz.evileyeessentials.config.EssentialsConfig;
import io.github.dirtyredz.evileyeessentials.config.EssentialsSettings;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.server.permission.PermissionAPI;
import net.neoforged.neoforge.server.permission.events.PermissionGatherEvent;
import net.neoforged.neoforge.server.permission.nodes.PermissionNode;
import net.neoforged.neoforge.server.permission.nodes.PermissionTypes;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.ToIntFunction;

/**
 * Per-player limits that a permissions mod (LuckPerms, FTB Ranks' NeoForge bridge) may override through
 * NeoForge's permission API, replacing FTB Essentials' {@code ftbessentials.*} nodes. Without a permissions
 * mod every node resolves to the config value, which is the Evil Eye pack's behaviour.
 */
public final class EssentialsPermissions {
    public static final PermissionNode<Integer> HOME_MAX = intNode("home.max", EssentialsSettings::maxHomes);
    public static final PermissionNode<Integer> BACK_MAX = intNode("back.max", EssentialsSettings::maxBack);
    public static final PermissionNode<Integer> NEAR_MAX_RADIUS = intNode("near.max_radius", settings -> 16);
    public static final PermissionNode<Boolean> RTP_CUSTOM_MAX = boolNode("rtp.custom_max", s -> s.rtp().allowCustomMax());
    public static final PermissionNode<Boolean> RTP_CUSTOM_MIN_MAX = boolNode("rtp.custom_min_max", s -> s.rtp().allowCustomMinMax());
    /** Lets a non-operator use /give_me_kit for any kit (FTB used one node per kit name). */
    public static final PermissionNode<Boolean> GIVE_ME_KIT = boolNode("give_me_kit", s -> false);
    private static final Map<CommandTimer, PermissionNode<Integer>> COOLDOWNS = new EnumMap<>(CommandTimer.class);
    private static final Map<CommandTimer, PermissionNode<Integer>> WARMUPS = new EnumMap<>(CommandTimer.class);

    static {
        for (CommandTimer timer : CommandTimer.values()) {
            COOLDOWNS.put(timer, intNode(timer.id() + ".cooldown", s -> s.timer(timer).cooldownSeconds()));
            WARMUPS.put(timer, intNode(timer.id() + ".warmup", s -> s.timer(timer).warmupSeconds()));
        }
    }

    private EssentialsPermissions() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(PermissionGatherEvent.Nodes.class, event -> event.addNodes(all()));
    }

    public static int cooldownSeconds(ServerPlayer player, CommandTimer timer) {
        return get(player, COOLDOWNS.get(timer));
    }

    public static int warmupSeconds(ServerPlayer player, CommandTimer timer) {
        return get(player, WARMUPS.get(timer));
    }

    public static <T> T get(ServerPlayer player, PermissionNode<T> node) {
        return PermissionAPI.getPermission(player, node);
    }

    private static List<PermissionNode<?>> all() {
        List<PermissionNode<?>> nodes = new ArrayList<>(List.of(HOME_MAX, BACK_MAX, NEAR_MAX_RADIUS, RTP_CUSTOM_MAX,
                RTP_CUSTOM_MIN_MAX, GIVE_ME_KIT));
        nodes.addAll(COOLDOWNS.values());
        nodes.addAll(WARMUPS.values());
        return nodes;
    }

    private static PermissionNode<Integer> intNode(String name, ToIntFunction<EssentialsSettings> value) {
        return new PermissionNode<>(EvilEyeEssentials.MOD_ID, name, PermissionTypes.INTEGER,
                (player, id, context) -> value.applyAsInt(EssentialsConfig.settings()));
    }

    private static PermissionNode<Boolean> boolNode(String name, java.util.function.Predicate<EssentialsSettings> value) {
        return new PermissionNode<>(EvilEyeEssentials.MOD_ID, name, PermissionTypes.BOOLEAN,
                (player, id, context) -> value.test(EssentialsConfig.settings()));
    }
}
