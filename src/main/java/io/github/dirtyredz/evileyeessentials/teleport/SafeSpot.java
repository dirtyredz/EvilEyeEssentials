package io.github.dirtyredz.evileyeessentials.teleport;

import io.github.dirtyredz.evileyeessentials.storage.Destination;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;

/**
 * /back's landing check: from the saved block, spiral out up to 16 blocks and up/down 3 for two stacked blocks
 * that do not suffocate. A changed world (a wall built where you died) then puts you beside it, not inside.
 */
public final class SafeSpot {
    private static final int RADIUS = 16;

    private SafeSpot() {
    }

    public static Destination near(ServerLevel level, Destination destination) {
        Destination found = search(level, destination, Direction.NORTH, Direction.WEST);
        if (found == null) {
            found = search(level, destination, Direction.SOUTH, Direction.EAST);
        }
        return found == null ? destination : found;
    }

    private static Destination search(ServerLevel level, Destination destination, Direction first, Direction second) {
        for (BlockPos column : BlockPos.spiralAround(destination.pos(), RADIUS, first, second)) {
            for (int dy = 0; dy <= 3; dy++) {
                if (clear(level, column.above(dy))) {
                    return destination.withPos(column.above(dy).immutable());
                }
            }
            for (int dy = 1; dy <= 3; dy++) {
                if (clear(level, column.below(dy))) {
                    return destination.withPos(column.below(dy).immutable());
                }
            }
        }
        return null;
    }

    private static boolean clear(ServerLevel level, BlockPos feet) {
        BlockPos head = feet.above();
        return !level.getBlockState(feet).isSuffocating(level, feet) && !level.getBlockState(head).isSuffocating(level, head);
    }
}
