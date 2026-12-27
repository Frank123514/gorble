package net.got.worldgen;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;

/** Stops worldgen rock veins and boulders from overwriting blocks inside GoT structures. */
public final class StructureProtection {

    private StructureProtection() {}

    /** True if {@code pos} lies inside the bounding box of any piece of a {@code got:} structure. */
    public static boolean isInGotStructure(WorldGenLevel level, BlockPos pos) {
        StructureManager manager = level.getLevel().structureManager();
        if (level instanceof WorldGenRegion region) {
            manager = manager.forWorldGenRegion(region);
        }
        Registry<Structure> registry = level.registryAccess().lookupOrThrow(Registries.STRUCTURE);

        for (StructureStart start : manager.startsForStructure(new ChunkPos(pos), structure -> {
            Identifier id = registry.getKey(structure);
            return id != null && id.getNamespace().equals("got");
        })) {
            for (StructurePiece piece : start.getPieces()) {
                if (piece.getBoundingBox().isInside(pos)) return true;
            }
        }
        return false;
    }
}
