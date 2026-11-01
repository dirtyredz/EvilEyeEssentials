package io.github.dirtyredz.evileyeessentials.teleport;

import io.github.dirtyredz.evileyeessentials.EvilEyeEssentials;
import io.github.dirtyredz.evileyeessentials.storage.Destination;
import io.github.dirtyredz.evileyeessentials.text.Msg;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jetbrains.annotations.Nullable;

/**
 * /rtp's search: random columns at a distance between the bounds from 0,0, inside the world border, outside
 * {@code #evileye_essentials:ignore_rtp} biomes, standing on the surface. Under a ceiling (the Nether) it
 * spirals out from sea level for solid ground with three free blocks above, skipping
 * {@code #evileye_essentials:ignore_rtp} blocks. Both tags include FTB Essentials' {@code ignore_rtp} tags.
 */
public final class RandomSpot {
    public static final TagKey<Block> IGNORE_BLOCKS = TagKey.create(Registries.BLOCK, EvilEyeEssentials.id("ignore_rtp"));
    public static final TagKey<Biome> IGNORE_BIOMES = TagKey.create(Registries.BIOME, EvilEyeEssentials.id("ignore_rtp"));

    private RandomSpot() {
    }

    @Nullable
    public static Destination find(ServerLevel level, ServerPlayer player, int minDistance, int maxDistance, int tries) {
        for (int attempt = 0; attempt < tries; attempt++) {
            double distance = minDistance + level.random.nextDouble() * (maxDistance - minDistance);
            double angle = level.random.nextDouble() * Math.PI * 2.0;
            BlockPos column = new BlockPos(Mth.floor(Math.cos(angle) * distance), 256, Mth.floor(Math.sin(angle) * distance));
            if (!level.getWorldBorder().isWithinBounds(column) || level.getBiome(column).is(IGNORE_BIOMES)) {
                continue;
            }
            level.getChunkAt(column);
            BlockPos surface = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
            if (surface.getY() <= 0) {
                continue;
            }
            BlockPos ground = surface.getY() < level.getLogicalHeight() ? surface : underCeiling(level, surface);
            if (ground != null) {
                player.displayClientMessage(Msg.RTP_FOUND.get(attempt + 1, ground.toShortString()), false);
                return Destination.at(level.dimension().location(), ground.above());
            }
        }
        return null;
    }

    @Nullable
    private static BlockPos underCeiling(ServerLevel level, BlockPos surface) {
        BlockPos start = new BlockPos(surface.getX(), level.getSeaLevel(), surface.getZ());
        for (BlockPos pos : BlockPos.spiralAround(start, 16, Direction.EAST, Direction.SOUTH)) {
            BlockState state = level.getBlockState(pos);
            if (state.blocksMotion() && !state.is(IGNORE_BLOCKS) && level.isEmptyBlock(pos.above())
                    && level.isEmptyBlock(pos.above(2)) && level.isEmptyBlock(pos.above(3))) {
                return pos.immutable();
            }
        }
        return null;
    }
}
