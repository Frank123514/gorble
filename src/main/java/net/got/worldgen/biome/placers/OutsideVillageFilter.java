package net.got.worldgen.biome.placers;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import net.got.GotMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.placement.PlacementContext;
import net.minecraft.world.level.levelgen.placement.PlacementModifier;
import net.minecraft.world.level.levelgen.placement.PlacementModifierType;

import java.util.List;
import java.util.stream.Stream;

/** Stops a feature from generating inside a Wolfswood village. */
public class OutsideVillageFilter extends PlacementModifier {

    /** whole_area keeps a feature out of the village's full area, not just the clearing. */
    public static final MapCodec<OutsideVillageFilter> CODEC = Codec.BOOL
            .optionalFieldOf("whole_area", false)
            .xmap(OutsideVillageFilter::new, f -> f.wholeArea);

    private final boolean wholeArea;

    public OutsideVillageFilter(boolean wholeArea) {
        this.wholeArea = wholeArea;
    }

    @Override
    public Stream<BlockPos> getPositions(PlacementContext ctx, RandomSource random, BlockPos pos) {
        if (!(ctx.getLevel() instanceof WorldGenRegion region)) {
            return Stream.of(pos);
        }
        var names = region.registryAccess().lookupOrThrow(Registries.STRUCTURE);
        var starts = region.getLevel().structureManager().forWorldGenRegion(region)
                .startsForStructure(new ChunkPos(pos),
                        s -> GotMod.id("wolfswood_village").equals(names.getKey(s)));
        boolean inside = starts.stream().anyMatch(start -> wholeArea
                ? start.getBoundingBox().isInside(pos.getX(), start.getBoundingBox().minY(), pos.getZ())
                : isCleared(start.getPieces(), pos));
        return inside ? Stream.empty() : Stream.of(pos);
    }

    /** A round clearing in the middle and a ragged edge around each road and house. */
    private static boolean isCleared(List<StructurePiece> pieces, BlockPos pos) {
        int x = pos.getX();
        int z = pos.getZ();
        // Same value in every chunk, so the edge wobbles without leaving seams.
        double wobble = 2.0 + 2.0 * Math.sin(x * 0.23 + z * 0.11) * Math.cos(z * 0.19 - x * 0.07);
        for (StructurePiece piece : pieces) {
            var box = piece.getBoundingBox();
            if (piece instanceof PoolElementStructurePiece pool
                    && pool.getElement().toString().contains("wolfswood_center")) {
                double cx = (box.minX() + box.maxX()) / 2.0;
                double cz = (box.minZ() + box.maxZ()) / 2.0;
                if (Math.hypot(x - cx, z - cz) <= 20.0 + wobble) return true;
            } else {
                int dx = Math.max(0, Math.max(box.minX() - x, x - box.maxX()));
                int dz = Math.max(0, Math.max(box.minZ() - z, z - box.maxZ()));
                if (Math.hypot(dx, dz) <= wobble) return true;
            }
        }
        return false;
    }

    @Override
    public PlacementModifierType<?> type() {
        return net.got.registry.WorldgenRegistries.OUTSIDE_VILLAGE.get();
    }
}
