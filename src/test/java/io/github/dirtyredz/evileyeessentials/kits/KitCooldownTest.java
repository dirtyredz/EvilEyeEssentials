package io.github.dirtyredz.evileyeessentials.kits;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class KitCooldownTest {
    @Test
    void noCooldownIsAlwaysReadyAndRecordsNothing() {
        assertEquals(KitCooldown.READY, KitCooldown.check(0, 5_000, 6_000));
        assertFalse(KitCooldown.recordsUse(0));
    }

    @Test
    void oneTimeKitsAreReadyUntilUsed() {
        assertEquals(KitCooldown.READY, KitCooldown.check(-1, 0, 6_000));
        assertEquals(KitCooldown.State.ONE_TIME_USED, KitCooldown.check(-1, 1, 6_000).state());
        assertTrue(KitCooldown.recordsUse(-1));
    }

    @Test
    void timedKitsCountDownFromTheLastUse() {
        KitCooldown cooling = KitCooldown.check(60, 10_000, 40_000);
        assertEquals(KitCooldown.State.COOLING, cooling.state());
        assertEquals(30, cooling.remainingSeconds());
        assertEquals(KitCooldown.READY, KitCooldown.check(60, 10_000, 70_000));
    }
}
