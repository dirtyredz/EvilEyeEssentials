package io.github.dirtyredz.evileyeessentials.commands;

import io.github.dirtyredz.evileyeessentials.storage.PlayerRecord;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.ServerStatsCounter;
import net.minecraft.stats.Stats;
import net.minecraft.world.level.storage.LevelResource;

import java.io.File;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.NumberFormat;
import java.util.Locale;
import java.util.function.DoubleFunction;
import java.util.function.ToDoubleFunction;

/**
 * The /leaderboard statistics: each reads a player's vanilla statistics (online players' live counters,
 * offline players' {@code stats/<uuid>.json}) and formats the value. Players at zero are left out.
 */
public enum Leaderboards {
    DEATHS(stats -> stats.getValue(Stats.CUSTOM.get(Stats.DEATHS)), Leaderboards::integer),
    TIME_PLAYED(stats -> stats.getValue(Stats.CUSTOM.get(Stats.PLAY_TIME)), Leaderboards::ticks),
    DEATHS_PER_HOUR(Leaderboards::deathsPerHour, value -> decimal().format(value)),
    PLAYER_KILLS(stats -> stats.getValue(Stats.CUSTOM.get(Stats.PLAYER_KILLS)), Leaderboards::integer),
    MOB_KILLS(stats -> stats.getValue(Stats.CUSTOM.get(Stats.MOB_KILLS)), Leaderboards::integer),
    DAMAGE_DEALT(stats -> stats.getValue(Stats.CUSTOM.get(Stats.DAMAGE_DEALT)), value -> decimal().format(value / 10.0)),
    JUMPS(stats -> stats.getValue(Stats.CUSTOM.get(Stats.JUMP)), Leaderboards::integer),
    DISTANCE_WALKED(stats -> stats.getValue(Stats.CUSTOM.get(Stats.WALK_ONE_CM)), Leaderboards::centimetres),
    TIME_SINCE_DEATH(stats -> stats.getValue(Stats.CUSTOM.get(Stats.TIME_SINCE_DEATH)), Leaderboards::ticks);

    private static final int ONE_HOUR_TICKS = 72_000;

    private final ToDoubleFunction<ServerStatsCounter> value;
    private final DoubleFunction<String> format;

    Leaderboards(ToDoubleFunction<ServerStatsCounter> value, DoubleFunction<String> format) {
        this.value = value;
        this.format = format;
    }

    /** The sub-command name, e.g. {@code time_played}. */
    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** "Time Played". */
    public String title() {
        StringBuilder out = new StringBuilder();
        for (String word : id().split("_")) {
            if (!out.isEmpty()) {
                out.append(' ');
            }
            out.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return out.toString();
    }

    public double value(ServerStatsCounter stats) {
        return value.applyAsDouble(stats);
    }

    public String format(double number) {
        return format.apply(number);
    }

    /** Live counters for online players, the saved file for everyone else (read fresh each time). */
    static ServerStatsCounter stats(MinecraftServer server, PlayerRecord record) {
        ServerPlayer online = server.getPlayerList().getPlayer(record.id());
        if (online != null) {
            return server.getPlayerList().getPlayerStats(online);
        }
        File file = server.getWorldPath(LevelResource.PLAYER_STATS_DIR).resolve(record.id() + ".json").toFile();
        return new ServerStatsCounter(server, file);
    }

    private static double deathsPerHour(ServerStatsCounter stats) {
        int deaths = stats.getValue(Stats.CUSTOM.get(Stats.DEATHS));
        int ticks = stats.getValue(Stats.CUSTOM.get(Stats.PLAY_TIME));
        return deaths > 0 && ticks >= ONE_HOUR_TICKS ? deaths * (double) ONE_HOUR_TICKS / ticks : 0.0;
    }

    private static DecimalFormat decimal() {
        return new DecimalFormat("0.00", DecimalFormatSymbols.getInstance(Locale.ROOT));
    }

    private static String integer(double value) {
        return NumberFormat.getIntegerInstance(Locale.US).format((long) value);
    }

    /** Ticks as the largest sensible unit: s, m, h, d or y with two decimals. */
    static String ticks(double value) {
        double seconds = value / 20.0;
        double[] amounts = {seconds / 31_536_000.0, seconds / 86_400.0, seconds / 3_600.0, seconds / 60.0};
        String[] units = {" y", " d", " h", " m"};
        for (int i = 0; i < amounts.length; i++) {
            if (amounts[i] > 0.5) {
                return decimal().format(amounts[i]) + units[i];
            }
        }
        return decimal().format(seconds) + " s";
    }

    /** Centimetres as km, m or cm. */
    static String centimetres(double value) {
        double metres = value / 100.0;
        if (metres / 1000.0 > 0.5) {
            return decimal().format(metres / 1000.0) + " km";
        }
        return metres > 0.5 ? decimal().format(metres) + " m" : (long) value + " cm";
    }
}
