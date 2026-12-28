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

        // Tall, rounded column. The crown ends two blocks above the top log.
        BlockPos bottom = attachment.pos().above(offset + 3 - foliageHeight);
        // Where the pinched layers fall, so the lumps differ between trees.
        int phase = random.nextInt(5);

        for (int y = 0; y < foliageHeight; y++) {
            // -1 at the bottom of the crown, +1 at the top
            double u = 2.0 * (y + 0.5) / foliageHeight - 1.0;
            double r = foliageRadius * Math.sqrt(1.0 - Math.abs(u * u * u));

            // Pinch every fifth layer to break the crown into leaf clumps
            if ((y + phase) % 5 == 0) r -= 0.8;

            placeDisc(level, setter, random, config, bottom.above(y), Math.max(1.0, r));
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

    /** {@code tiers} is the tallest crown allowed; shorter trunks get shorter crowns. */
    @Override
    public int foliageHeight(RandomSource random, int height, TreeConfiguration config) {
        return Math.min(tiers, height - 2 - random.nextInt(2));
    }

    @Override
    protected boolean shouldSkipLocation(RandomSource random, int dx, int dy, int dz,
                                         int range, boolean large) {
        return false;
    }
}
