package net.got.worldgen.biome.placers;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider;

import java.util.List;

/**
 * Random splatter: a few overlapping blobs of random size/position, and every cell inside them is a
 * dice roll (dense near a blob's middle, sparse at its edge). Nothing is hand-placed, so every splatter
 * comes out different. Each block snaps to the local surface and only replaces the configured targets.
 */
public class SplatterFeature extends Feature<SplatterFeature.Config> {

    public record Config(BlockStateProvider block,
                         List<BlockState> targets,
                         int radius,
                         float density,
                         int surfaceRange,
                         boolean placeAbove) implements FeatureConfiguration {}

    public static final Codec<Config> CONFIG_CODEC = RecordCodecBuilder.create(inst -> inst.group(
            BlockStateProvider.CODEC.fieldOf("block").forGetter(Config::block),
            BlockState.CODEC.listOf().fieldOf("targets").forGetter(Config::targets),
            Codec.intRange(2, 32).optionalFieldOf("radius", 7).forGetter(Config::radius),
            Codec.floatRange(0.05f, 1.0f).optionalFieldOf("density", 0.75f).forGetter(Config::density),
            Codec.intRange(0, 16).optionalFieldOf("surface_range", 4).forGetter(Config::surfaceRange),
            Codec.BOOL.optionalFieldOf("place_above", false).forGetter(Config::placeAbove)
    ).apply(inst, Config::new));

    public SplatterFeature(Codec<Config> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<Config> ctx) {
        WorldGenLevel level  = ctx.level();
        BlockPos      origin = ctx.origin();
        RandomSource  rand   = ctx.random();
        Config        cfg    = ctx.config();

        int r = cfg.radius();

        // 2-4 blobs wandering around the origin, each with its own random size
        int blobs = 2 + rand.nextInt(3);
        int[]   bx = new int[blobs];
        int[]   bz = new int[blobs];
        float[] br = new float[blobs];
        int wander = Math.max(1, r / 2);
        for (int i = 0; i < blobs; i++) {
            bx[i] = i == 0 ? 0 : rand.nextInt(wander * 2 + 1) - wander;
            bz[i] = i == 0 ? 0 : rand.nextInt(wander * 2 + 1) - wander;
            br[i] = Math.max(2f, r * (0.5f + rand.nextFloat() * 0.5f));
        }

        int extent = r + wander + 1;
        boolean placed = false;

        for (int dx = -extent; dx <= extent; dx++) {
            for (int dz = -extent; dz <= extent; dz++) {

                // chance for this cell = best of any blob, falling off toward the blob's edge
                float chance = 0f;
                for (int i = 0; i < blobs; i++) {
                    float ddx = dx - bx[i];
                    float ddz = dz - bz[i];
                    float t = (ddx * ddx + ddz * ddz) / (br[i] * br[i]);
                    if (t >= 1f) continue;
                    chance = Math.max(chance, (1f - t));
                }
                if (chance <= 0f) continue;
                if (rand.nextFloat() >= chance * cfg.density() * 1.25f) continue;

                BlockPos surface = findSurface(level, origin.offset(dx, 0, dz), cfg.surfaceRange());
                if (surface == null) continue;

                BlockState surfaceState = level.getBlockState(surface);
                if (!isTarget(surfaceState, cfg)) continue;

                BlockPos placePos;
                if (cfg.placeAbove()) {
                    if (!level.getBlockState(surface.above()).isAir()) continue;
                    placePos = surface.above();
                } else {
                    placePos = surface;
                }

                level.setBlock(placePos, cfg.block().getState(rand, placePos), Block.UPDATE_CLIENTS);
                placed = true;

                if (cfg.placeAbove()
                        && surfaceState.getBlock() == Blocks.GRASS_BLOCK
                        && surfaceState.hasProperty(BlockStateProperties.SNOWY)
                        && !surfaceState.getValue(BlockStateProperties.SNOWY)) {
                    level.setBlock(surface, surfaceState.setValue(BlockStateProperties.SNOWY, true),
                            Block.UPDATE_CLIENTS);
                }
            }
        }
        return placed;
    }

    private static BlockPos findSurface(WorldGenLevel level, BlockPos pos, int range) {
        for (int dy = range; dy >= -range; dy--) {
            BlockPos c = pos.above(dy);
            if (level.getBlockState(c).isAir()) continue;
            if (!level.getBlockState(c.above()).isAir()) continue;
            return c;
        }
        return null;
    }

    private static boolean isTarget(BlockState state, Config cfg) {
        for (BlockState t : cfg.targets()) {
            if (state.is(t.getBlock())) return true;
        }
        return false;
    }
}
