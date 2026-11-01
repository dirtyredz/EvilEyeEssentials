package io.github.dirtyredz.evileyeessentials.teleport;

import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DimensionRulesTest {
    @Test
    void matchesExactIdsAndWholeNamespaces() {
        DimensionRules rules = new DimensionRules(List.of("minecraft:the_end", " twilightforest:* ", "not a valid id!"));
        assertFalse(rules.isEmpty());
        assertTrue(rules.matches(ResourceLocation.withDefaultNamespace("the_end")));
        assertTrue(rules.matches(ResourceLocation.fromNamespaceAndPath("twilightforest", "twilight_forest")));
        assertFalse(rules.matches(ResourceLocation.withDefaultNamespace("overworld")));
    }

    @Test
    void anEmptyListMatchesNothing() {
        DimensionRules rules = new DimensionRules(List.of());
        assertTrue(rules.isEmpty());
        assertFalse(rules.matches(ResourceLocation.withDefaultNamespace("overworld")));
    }
}
