package net.got.worldgen.biome.placers;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.world.level.LevelSimulatedReader;
import net.minecraft.world.level.levelgen.feature.configurations.TreeConfiguration;
import net.minecraft.world.level.levelgen.feature.foliageplacers.FoliagePlacer;
import net.minecraft.world.level.levelgen.feature.foliageplacers.FoliagePlacerType;

public class AspenFoliagePlacer extends FoliagePlacer {

    public static final MapCodec<AspenFoliagePlacer> CODEC = RecordCodecBuilder.mapCodec(instance ->
            foliagePlacerParts(instance)
                    .and(ExtraCodecs.POSITIVE_INT.fieldOf("tiers").forGetter(p -> p.tiers))
                    .apply(instance, AspenFoliagePlacer::new));

    private final int tiers;

    public AspenFoliagePlacer(IntProvider radius, IntProvider offset, int tiers) {
        super(radius, offset);
        this.tiers = tiers;
    }

    @Override
    protected FoliagePlacerType<?> type() {
        return TreePlacers.GOT_ASPEN_FOLIAGE_PLACER.get();
    }

    @Override
    protected void createFoliage(
            LevelSimulatedReader level,
            FoliageSetter setter,
            RandomSource random,
            TreeConfiguration config,
            int maxFreeTreeHeight,
            FoliageAttachment attachment,
            int foliageHeight,
            int foliageRadius,
            int offset) {

        // Narrow, ragged, pointed crowns. Every tree rolls its own style, width and bulges.
        BlockPos bottom = attachment.pos().above(offset + 3 - foliageHeight);
        int style = random.nextInt(3);   // 0 slim column, 1 full oval, 2 stacked clumps
        double widest = foliageRadius + (style == 1 ? 0.4 : style == 0 ? -0.5 : 0.0);
        double phase = random.nextDouble() * Math.PI * 2.0;
        double waves = style == 2 ? 2.0 + random.nextInt(2) : 1.5;
        double depth = style == 2 ? 0.28 : 0.10;

        for (int y = 0; y < foliageHeight; y++) {
            double t = (y + 0.5) / foliageHeight;
            // rounded underneath, tapering to a point on top
            double outline = t < 0.3 ? 0.6 + 0.4 * (t / 0.3)
                    : t < 0.65 ? 1.0
                    : 1.0 - 0.9 * ((t - 0.65) / 0.35);
            double ripple = 1.0 - depth + depth * Math.sin(phase + t * waves * Math.PI * 2.0);
            placeDisc(level, setter, random, config, bottom.above(y), Math.max(0.6, widest * outline * ripple));
        }

        // A few leaf bunches sticking out, so no two outlines match
        int bunches = 3 + random.nextInt(4);
        for (int i = 0; i < bunches; i++) {
            int y = 1 + random.nextInt(Math.max(1, foliageHeight - 4));
            double angle = random.nextDouble() * Math.PI * 2.0;
            double out = widest - 0.8;
            BlockPos centre = bottom.offset(
                    (int) Math.round(Math.cos(angle) * out), y, (int) Math.round(Math.sin(angle) * out));
            placeDisc(level, setter, random, config, centre, 1.4);
            placeDisc(level, setter, random, config, centre.above(), 1.0);
        }
    }

    private void placeDisc(
            LevelSimulatedReader level,
            FoliageSetter setter,
            RandomSource random,
            TreeConfiguration config,
            BlockPos centre,
            double r) {

        int ri = (int) Math.ceil(r);
        for (int dx = -ri; dx <= ri; dx++) {
            for (int dz = -ri; dz <= ri; dz++) {
                double dist = Math.sqrt(dx * dx + dz * dz);
                if (dist > r + 0.35) continue;
                // Ragged outer edge; the core around the trunk stays solid
                if (dist > 1.5 && dist > r - 0.6 && random.nextFloat() < 0.25F) continue;

                tryPlaceLeaf(level, setter, random, config, centre.offset(dx, 0, dz));
            }
        }
    }

    /** {@code tiers} is the tallest crown allowed. The bare trunk below varies from tree to tree. */
    @Override
    public int foliageHeight(RandomSource random, int height, TreeConfiguration config) {
        return Math.max(6, Math.min(tiers, height - 1 - random.nextInt(3)));
    }

    @Override
    protected boolean shouldSkipLocation(RandomSource random, int dx, int dy, int dz,
                                         int range, boolean large) {
        return false;
    }
}
