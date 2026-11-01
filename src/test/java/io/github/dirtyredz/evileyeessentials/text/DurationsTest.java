package io.github.dirtyredz.evileyeessentials.text;

import org.junit.jupiter.api.Test;

import java.util.OptionalLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DurationsTest {
    @Test
    void parsesEveryUnitAndFractions() {
        assertEquals(OptionalLong.of(30_000L), Durations.parseMillis("30s"));
        assertEquals(OptionalLong.of(300_000L), Durations.parseMillis("5M"));
        assertEquals(OptionalLong.of(5_400_000L), Durations.parseMillis("1.5h"));
        assertEquals(OptionalLong.of(172_800_000L), Durations.parseMillis("2d"));
        assertEquals(OptionalLong.of(604_800_000L), Durations.parseMillis(" 1w "));
        assertEquals(OptionalLong.empty(), Durations.parseMillis("*"));
        assertEquals(OptionalLong.empty(), Durations.parseMillis(""));
    }

    @Test
    void rejectsNonsense() {
        assertThrows(IllegalArgumentException.class, () -> Durations.parseMillis("5"));
        assertThrows(IllegalArgumentException.class, () -> Durations.parseMillis("5y"));
        assertThrows(IllegalArgumentException.class, () -> Durations.parseMillis("abcs"));
        assertThrows(IllegalArgumentException.class, () -> Durations.parseMillis("NaNs"));
    }

    @Test
    void kitCooldownsUseZeroForNoneAndMinusOneForOnce() {
        assertEquals(0L, Durations.parseKitCooldownSeconds(" "));
        assertEquals(-1L, Durations.parseKitCooldownSeconds("*"));
        assertEquals(3_600L, Durations.parseKitCooldownSeconds("1h"));
    }

    @Test
    void prettyShowsTheTwoLargestUnits() {
        assertEquals("0s", Durations.pretty(0));
        assertEquals("45s", Durations.pretty(45));
        assertEquals("2m 5s", Durations.pretty(125));
        assertEquals("1h", Durations.pretty(3_600));
        assertEquals("1d 3h", Durations.pretty(97_200 + 59));
        assertEquals("1s", Durations.prettyMillis(1));
    }
}
