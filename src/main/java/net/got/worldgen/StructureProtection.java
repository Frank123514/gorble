package net.got.worldgen;

import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;

/** Stops worldgen rock veins and boulders from overwriting blocks inside GoT structures. */
public final class StructureProtection {

    private StructureProtection() {}

    /** True if {@code pos} lies inside the bounding box of any piece of a {@code got:} structure. */
    public static boolean isInGotStructure(WorldGenLevel level, BlockPos pos) {
        Registry<Structure> registry = level.registryAccess().lookupOrThrow(Registries.STRUCTURE);

        if (level instanceof WorldGenRegion region) {
            return isInGotStructure(region, registry, pos);
        }
        StructureManager manager = level.getLevel().structureManager();
        for (StructureStart start : manager.startsForStructure(new ChunkPos(pos),
                structure -> isGot(registry, structure))) {
            if (isInPiece(start, pos)) return true;
        }
        return false;
    }

    /**
     * Same check during worldgen. StructureManager would load every referenced start chunk, which crashes
     * for one just outside the region (9 chunks away), so this walks the references and skips those.
     * No piece of a structure reaches that far; only its terrain-adaptation margin does.
     */
    private static boolean isInGotStructure(WorldGenRegion region, Registry<Structure> registry, BlockPos pos) {
        ChunkPos here = new ChunkPos(pos);
        if (!region.hasChunk(here.x, here.z)) return false;
        var references = region.getChunk(here.x, here.z, ChunkStatus.STRUCTURE_REFERENCES).getAllReferences();
        for (var entry : references.entrySet()) {
            Structure structure = entry.getKey();
            if (!isGot(registry, structure)) continue;
            LongSet starts = entry.getValue();
            for (long packed : starts) {
                int x = ChunkPos.getX(packed);
                int z = ChunkPos.getZ(packed);
                if (!region.hasChunk(x, z)) continue;
                StructureStart start = region.getChunk(x, z, ChunkStatus.STRUCTURE_STARTS).getStartForStructure(structure);
                if (start != null && start.isValid() && isInPiece(start, pos)) return true;
            }
        }
        return false;
    }

    private static boolean isGot(Registry<Structure> registry, Structure structure) {
        Identifier id = registry.getKey(structure);
        return id != null && id.getNamespace().equals("got");
    }

    private static boolean isInPiece(StructureStart start, BlockPos pos) {
        for (StructurePiece piece : start.getPieces()) {
            if (piece.getBoundingBox().isInside(pos)) return true;
        }
        return false;
    }
}
