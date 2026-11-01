package io.github.dirtyredz.evileyeessentials.text;

import java.util.OptionalLong;

/**
 * Durations typed into commands ({@code 30s}, {@code 5m}, {@code 1.5h}, {@code 2d}, {@code 1w}; {@code *} or
 * nothing for "no limit") and the short form shown back to players ({@code 1h 2m 3s}).
 */
public final class Durations {
    private Durations() {
    }

    /**
     * Milliseconds for a typed duration, or empty for "no limit" ({@code *...} or blank).
     *
     * @throws IllegalArgumentException when the text is not a number followed by s, m, h, d or w
     */
    public static OptionalLong parseMillis(String text) {
        String value = text.strip();
        if (value.isEmpty() || value.startsWith("*")) {
            return OptionalLong.empty();
        }
        if (value.length() < 2) {
            throw new IllegalArgumentException(text);
        }
        long unit = switch (Character.toLowerCase(value.charAt(value.length() - 1))) {
            case 's' -> 1_000L;
            case 'm' -> 60_000L;
            case 'h' -> 3_600_000L;
            case 'd' -> 86_400_000L;
            case 'w' -> 604_800_000L;
            default -> throw new IllegalArgumentException(text);
        };
        double count;
        try {
            count = Double.parseDouble(value.substring(0, value.length() - 1));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(text, e);
        }
        if (Double.isNaN(count) || Double.isInfinite(count)) {
            throw new IllegalArgumentException(text);
        }
        return OptionalLong.of(Math.max(0L, (long) (count * unit)));
    }

    /**
     * Kit cooldown seconds for a typed duration: blank is 0 (no cooldown), {@code *} is -1 (one use per player).
     */
    public static long parseKitCooldownSeconds(String text) {
        if (text.isBlank()) {
            return 0L;
        }
        OptionalLong millis = parseMillis(text);
        return millis.isPresent() ? millis.getAsLong() / 1000L : -1L;
    }

    /** {@code 0s}, {@code 45s}, {@code 2m 5s}, {@code 1d 3h}: the largest unit and the next one, zero parts left out. */
    public static String pretty(long seconds) {
        long s = Math.max(0, seconds);
        long[] amounts = {s / 86_400, s / 3_600 % 24, s / 60 % 60, s % 60};
        String[] units = {"d", "h", "m", "s"};
        StringBuilder out = new StringBuilder();
        int shown = 0;
        for (int i = 0; i < amounts.length && shown < 2; i++) {
            if (amounts[i] > 0 || shown > 0) {
                if (amounts[i] > 0) {
                    if (!out.isEmpty()) {
                        out.append(' ');
                    }
                    out.append(amounts[i]).append(units[i]);
                }
                shown++;
            }
        }
        return out.isEmpty() ? "0s" : out.toString();
    }

    /** Pretty form of a remaining time in milliseconds, rounded up to whole seconds. */
    public static String prettyMillis(long millis) {
        return pretty((Math.max(0, millis) + 999) / 1000);
    }

}
