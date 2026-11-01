package io.github.dirtyredz.evileyeessentials.text;

import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Component;

/**
 * Every player-facing message, once. Each is a translatable component with its English text as fallback, so a
 * client without the mod's language file still reads it; {@code assets/evileye_essentials/lang/en_us.json}
 * carries the same text (a unit test keeps them equal).
 */
public enum Msg {
    NONE("none", "None."),
    CLICK_TO_TELEPORT("click_to_teleport", "Click to teleport there"),
    LIST_ENTRY("list_entry", "%s - %s away"),
    UNKNOWN_PLAYER("unknown_player", "No player is known as %s."),
    UNKNOWN_PLAYER_ID("unknown_player_id", "No player has the id %s."),
    NOT_LOOKING_AT_BLOCK("not_looking_at_block", "You are not looking at a block."),

    TELEPORT_COOLDOWN("teleport.cooldown", "You can teleport again in %s."),
    TELEPORT_PREVENTED("teleport.prevented", "Something stopped that teleport."),
    TELEPORT_NOT_FROM_HERE("teleport.not_from_here", "Teleport commands are not allowed in this dimension."),
    TELEPORT_NOT_TO_THERE("teleport.not_to_there", "Teleporting into that dimension is not allowed."),
    DIMENSION_MISSING("teleport.dimension_missing", "That dimension does not exist on this server."),
    WARMUP_COUNTDOWN("teleport.warmup", "Teleporting in %s s - hold still."),
    WARMUP_CANCELLED("teleport.cancelled", "Teleport cancelled."),
    HISTORY_EMPTY("back.empty", "There is nowhere to go back to."),

    HOME_SET("home.set", "Home '%s' set."),
    HOME_LIMIT("home.limit", "You already have %s home(s), the most allowed."),
    HOME_TOO_LOW("home.too_low", "Homes can't be set below Y=%s."),
    HOME_DELETED("home.deleted", "Home '%s' deleted."),
    HOME_MISSING("home.missing", "You have no home called '%s'."),
    HOMES_OF("home.list_title", "Homes of %s"),
    WARP_SET("warp.set", "Warp '%s' set."),
    WARP_DELETED("warp.deleted", "Warp '%s' deleted."),
    WARP_MISSING("warp.missing", "There is no warp called '%s'."),

    TPA_ALREADY_SENT("tpa.already_sent", "You already sent %s a request."),
    TPA_SENT("tpa.sent", "Request sent to %s."),
    TPA_ASKS_TO_COME("tpa.asks_to_come", "%s would like to teleport to you."),
    TPA_ASKS_YOU_OVER("tpa.asks_you_over", "%s would like you to teleport to them."),
    TPA_ACCEPT("tpa.accept", "[Accept]"),
    TPA_DENY("tpa.deny", "[Deny]"),
    TPA_ACCEPT_HOVER("tpa.accept_hover", "Accept this teleport request"),
    TPA_DENY_HOVER("tpa.deny_hover", "Turn this teleport request down"),
    TPA_INVALID("tpa.invalid", "That request no longer exists."),
    TPA_OFFLINE("tpa.offline", "The other player is no longer online."),
    TPA_DENIED("tpa.denied", "Teleport request turned down."),
    TPA_EXPIRED("tpa.expired", "A teleport request ran out of time."),

    RTP_NOT_HERE("rtp.not_here", "/rtp does not work in this dimension."),
    RTP_SEARCHING("rtp.searching", "Looking for a random spot..."),
    RTP_FOUND("rtp.found", "Found a spot after %s tries at %s."),
    RTP_FAILED("rtp.failed", "No safe spot was found; try again."),
    RTP_BAD_RANGE("rtp.bad_range", "The maximum distance can't be below the minimum."),

    TPO_ONLINE("tp_offline.online", "That player is online; use /tp instead."),
    TPO_MOVED("tp_offline.moved", "Moved offline player %s to %s in %s."),
    TPO_FAILED("tp_offline.failed", "Couldn't update that player's save file: %s"),

    FLY_ON("fly.on", "Flight enabled"),
    FLY_OFF("fly.off", "Flight disabled"),
    GOD_ON("god.on", "Invulnerability enabled"),
    GOD_OFF("god.off", "Invulnerability disabled"),
    SPEED_IS("speed.is", "%s: %s boost %s%%"),
    SPEED_NONE("speed.none", "%s has no speed boost."),

    MUTED_NOTICE("mute.notice", "You are muted and can't chat."),
    MUTE_ENDS_IN("mute.ends_in", "Your mute ends in %s."),
    MUTED("mute.muted", "%s was muted by %s (%s)."),
    UNMUTED("mute.unmuted", "%s was unmuted by %s."),
    MUTE_EXPIRED("mute.expired", "%s is no longer muted."),
    UNTIL_UNMUTED("mute.forever", "until unmuted"),
    BAD_DURATION("duration.invalid", "Durations look like 30s, 5m, 2h, 1d or 1w (or * for no limit)."),
    NICK_TOO_LONG("nick.too_long", "Nicknames can be at most 30 characters."),
    NICK_RESET("nick.reset", "Nickname removed."),
    NICK_SET("nick.set", "Nickname set to '%s'."),
    RECORDING_START("rec.recording_start", "%s started recording."),
    RECORDING_STOP("rec.recording_stop", "%s stopped recording."),
    STREAMING_START("rec.streaming_start", "%s started streaming."),
    STREAMING_STOP("rec.streaming_stop", "%s stopped streaming."),

    KICKED_SELF("kickme.kicked", "You disconnected yourself."),
    NEAR_LIMITED("near.limited", "Radius limited to %s."),
    NEAR_COUNT("near.count", "%s player(s) within %s blocks:"),
    LEADERBOARD_TITLE("leaderboard.title", "Leaderboard: %s"),
    LEADERBOARD_EMPTY("leaderboard.empty", "No data yet."),
    ENDER_CHEST_FAILED("enderchest.failed", "Couldn't open that ender chest."),
    TRASH_CAN("trashcan.title", "Trash Can"),

    KIT_CREATED("kit.created", "Kit '%s' created."),
    KIT_DELETED("kit.deleted", "Kit '%s' deleted."),
    KIT_EXISTS("kit.exists", "A kit called '%s' already exists."),
    KIT_MISSING("kit.missing", "There is no kit called '%s'."),
    KIT_EMPTY("kit.empty", "There are no items to put in the kit."),
    KIT_NO_PERMISSION("kit.no_permission", "You may not take the kit '%s'."),
    KIT_GIVEN("kit.given", "Kit '%s' given to %s player(s)."),
    KIT_ONE_TIME_USED("kit.one_time_used", "%2$s already received the one-time kit '%1$s'."),
    KIT_ON_COOLDOWN("kit.on_cooldown", "Kit '%s' is ready again in %s."),
    KIT_COUNT("kit.count", "%s kit(s):"),
    KIT_NAME("kit.name", "Kit: %s"),
    KIT_COOLDOWN_LINE("kit.cooldown_line", "Cooldown: %s"),
    KIT_NO_COOLDOWN("kit.no_cooldown", "No cooldown"),
    KIT_ONE_TIME("kit.one_time", "One use per player"),
    KIT_AUTO_GRANTED("kit.auto_granted", "Given on every login"),
    KIT_ITEMS("kit.items", "Items:"),
    KIT_AUTO_GRANT_SET("kit.auto_grant_set", "Kit '%s' given on login: %s"),
    KIT_COOLDOWN_SET("kit.cooldown_set", "Kit '%s' cooldown: %s"),
    KIT_RESET_ONE("kit.reset_one", "Kit '%s' cooldown cleared for %s."),
    KIT_RESET_ALL("kit.reset_all", "Kit '%s' cooldown cleared for everyone."),
    KIT_NO_SPACE("kit.no_space", "That container has no room for the whole kit."),
    KIT_PUT("kit.put", "Kit '%s' put into the container."),
    NO_CONTAINER("kit.no_container", "That block has no inventory.");

    public static final String PREFIX = "evileye_essentials.";

    private final String key;
    private final String english;

    Msg(String key, String english) {
        this.key = PREFIX + key;
        this.english = english;
    }

    public String key() {
        return key;
    }

    public String english() {
        return english;
    }

    public MutableComponent get(Object... args) {
        return Component.translatableWithFallback(key, english, args);
    }
}
