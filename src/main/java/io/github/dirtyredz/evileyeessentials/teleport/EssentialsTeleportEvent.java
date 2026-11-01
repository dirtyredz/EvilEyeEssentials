package io.github.dirtyredz.evileyeessentials.teleport;

import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;

/**
 * Posted before every Evil Eye Essentials teleport. It extends the command-teleport event, so mods that police
 * /tp (claims, combat tags) can cancel ours too; the /back history ignores it because the teleporter records
 * history itself.
 */
public final class EssentialsTeleportEvent extends EntityTeleportEvent.TeleportCommand {
    public EssentialsTeleportEvent(Entity entity, double targetX, double targetY, double targetZ) {
        super(entity, targetX, targetY, targetZ);
    }
}
