package net.got.worldgen;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;

/** Lays the beach and bares rock outcrops on the cliff slopes, above and below water, leaving grass and dirt between them. */
final class CoastalSurface {

    private static final int BAND_HEIGHT = 3;

    private CoastalSurface() {}

    static void apply(ChunkAccess chunk, int minY) {
        if (!BiomemapLoader.isLoaded()) return;
        int sea = GotChunkGenerator.SEA_LEVEL;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        for (int lx = 0; lx < 16; lx++) {
            for (int lz = 0; lz < 16; lz++) {
                int x = chunk.getPos().getBlockX(lx);
                int z = chunk.getPos().getBlockZ(lz);

                CoastalCliffs.Column column = GotChunkGenerator.coastalColumn(x, z);
                if (column.strength() < 0.5f) continue;
                BiomeTerrainParams.Cliffs cliffs = BiomeTerrainParams.cliffs(column.biome());
                if (cliffs == null) continue;

                int surface = GotChunkGenerator.computeSurfaceY(x, z);
                int lowest = Math.min(
                        Math.min(GotChunkGenerator.computeSurfaceY(x + 1, z), GotChunkGenerator.computeSurfaceY(x - 1, z)),
                        Math.min(GotChunkGenerator.computeSurfaceY(x, z + 1), GotChunkGenerator.computeSurfaceY(x, z - 1)));

                if (column.onBeach() && surface <= sea + 3) {
                    BlockState beach = state(cliffs.beach());
                    for (int y = surface; y > Math.max(minY, surface - 3); y--) {
                        paint(chunk, pos.set(lx, y, lz), beach);
                    }
                } else if (column.onSlope()) {
                    double patch = GotChunkGenerator.computeTerrainNoiseAtWorldPos(x * 11.0, z * 11.0);
                    if (patch > 0.2 || surface - lowest >= 3) {
                        // outcrop: the top blocks and any exposed side turn to rock
                        for (int y = surface; y >= Math.max(minY, Math.min(lowest, surface - 2)); y--) {
                            paint(chunk, pos.set(lx, y, lz), band(cliffs, x, y, z));
                        }
                    }
                }
            }
        }
    }

    private static BlockState band(BiomeTerrainParams.Cliffs cliffs, int x, int y, int z) {
        // tilt the strata a little so they aren't ruler-straight
        int wobble = (int) Math.round(GotChunkGenerator.computeTerrainNoiseAtWorldPos(x * 6.0, z * 6.0) * 3.0);
        int index = Math.floorMod(Math.floorDiv(y + wobble, BAND_HEIGHT), cliffs.rock().size());
        return state(cliffs.rock().get(index));
    }

    private static BlockState state(String id) {
        return BuiltInRegistries.BLOCK.getOptional(Identifier.parse(id))
                .map(Block::defaultBlockState)
                .orElse(Blocks.STONE.defaultBlockState());
    }

    private static void paint(ChunkAccess chunk, BlockPos pos, BlockState state) {
        BlockState current = chunk.getBlockState(pos);
        if (current.isAir() || current.liquid()) return;
        chunk.setBlockState(pos, state, 3);
    }
}
