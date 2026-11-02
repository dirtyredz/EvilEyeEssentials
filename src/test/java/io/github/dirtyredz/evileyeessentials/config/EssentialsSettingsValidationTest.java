package io.github.dirtyredz.evileyeessentials.config;
import org.junit.jupiter.api.Test;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;
class EssentialsSettingsValidationTest {
    @Test void validatesFullProposedRtpRelationship() {
        assertEquals("", EssentialsSettingsValidation.validate(Map.of("teleportation.rtp.minDistance", 10, "teleportation.rtp.maxDistance", 10)));
        assertFalse(EssentialsSettingsValidation.validate(Map.of("teleportation.rtp.minDistance", 11, "teleportation.rtp.maxDistance", 10)).isEmpty());
        assertFalse(EssentialsSettingsValidation.validate(Map.of("teleportation.rtp.minDistance", 1d, "teleportation.rtp.maxDistance", 10)).isEmpty());
    }
}
