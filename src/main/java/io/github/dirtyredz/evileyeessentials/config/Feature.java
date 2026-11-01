package io.github.dirtyredz.evileyeessentials.config;

/**
 * Every command group that can be switched off. A disabled feature registers no commands at all (FTB
 * Essentials' behaviour), so a server restart applies a change. The section and key name the switch in
 * {@code evileye_essentials-common.toml}; every default is on, as in the Evil Eye pack, except random teleport.
 */
public enum Feature {
    // [teleportation]: the timed ones carry their cooldown and warm-up in CommandTimer.
    BACK("teleportation", "back", "/back returns to the previous location after a teleport or death."),
    HOME("teleportation", "home", "/home, /sethome, /delhome and /listhomes."),
    SPAWN("teleportation", "spawn", "/spawn teleports to the world spawn."),
    PLAYER_SPAWN("teleportation", "playerspawn", "/playerspawn teleports to your bed or respawn anchor (uses /spawn's cooldown)."),
    WARP("teleportation", "warp", "/warp and /listwarps for everyone; /setwarp and /delwarp for operators."),
    TPA("teleportation", "tpa", "/tpa, /tpahere, /tpaccept and /tpdeny teleport requests."),
    RTP("teleportation", "rtp", "/rtp teleports to a random spot in the wilderness."),
    TELEPORT_LAST("teleportation", "tpl", "/teleport_last: operators teleport to where a player was last seen."),
    TPX("teleportation", "tpx", "/tpx: operators teleport to the same position in another dimension."),
    JUMP("teleportation", "jump", "/jump: operators teleport onto the block they look at."),
    // [admin]
    HEAL("admin", "heal", "/heal: operators restore health, hunger, fire and curable effects."),
    FEED("admin", "feed", "/feed: operators fill hunger and saturation."),
    EXTINGUISH("admin", "extinguish", "/extinguish: operators put out fire."),
    FLY("admin", "fly", "/fly: operators toggle survival flight (kept across logins)."),
    GOD("admin", "god", "/god: operators toggle invulnerability (kept across logins)."),
    SPEED("admin", "speed", "/speed: anyone sees their walk speed boost; operators change it."),
    INVSEE("admin", "invsee", "/invsee: operators open another player's inventory."),
    MUTE("admin", "mute", "/mute and /unmute: operators stop a player chatting, optionally for a time."),
    KIT("admin", "kit", "/kit for operators and /give_me_kit."),
    TP_OFFLINE("admin", "tp_offline", "/tp_offline (alias /tpo): operators move an offline player."),
    // [misc]
    KICKME("misc", "kickme", "/kickme disconnects yourself."),
    TRASHCAN("misc", "trashcan", "/trashcan opens a container that destroys what is left in it."),
    REC("misc", "rec", "/recording and /streaming announce and mark your status."),
    HAT("misc", "hat", "/hat: operators swap the held item onto their head."),
    NICK("misc", "nick", "/nickname for yourself; /nicknamefor for operators."),
    ENDER_CHEST("misc", "enderchest", "/enderchest opens your ender chest; operators can open anyone's."),
    CRAFTING("misc", "crafting", "/open crafting: operators open a crafting table anywhere."),
    STONECUTTER("misc", "stonecutter", "/open stonecutter: operators open a stonecutter anywhere."),
    ANVIL("misc", "anvil", "/open anvil: operators open an anvil anywhere."),
    SMITHING("misc", "smithing", "/open smithing: operators open a smithing table anywhere."),
    LEADERBOARD("misc", "leaderboard", "/leaderboard shows statistics for every known player."),
    NEAR("misc", "near", "/near: operators list nearby players.");

    private final String section;
    private final String key;
    private final String description;

    Feature(String section, String key, String description) {
        this.section = section;
        this.key = key;
        this.description = description;
    }

    public String section() {
        return section;
    }

    public String key() {
        return key;
    }

    public String description() {
        return description;
    }

    /** The Evil Eye pack value; random teleport is the only group the pack turns off. */
    public boolean enabledByDefault() {
        return this != RTP;
    }
}
