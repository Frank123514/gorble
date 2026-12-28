package net.got.worldgen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.got.GotMod;
import net.got.faction.WaypointData;
import net.got.faction.WaypointRegistry;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadType;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacementType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Places a structure exactly once, at a named map waypoint (plus a block offset).
 * It extends random spread so that /locate can find it.
 */
public class WaypointPlacement extends RandomSpreadStructurePlacement {

    public static final DeferredRegister<StructurePlacementType<?>> TYPES =
            DeferredRegister.create(Registries.STRUCTURE_PLACEMENT, GotMod.MODID);

    public static final MapCodec<WaypointPlacement> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.STRING.fieldOf("waypoint").forGetter(p -> p.waypoint),
            Codec.INT.optionalFieldOf("offset_x", 0).forGetter(p -> p.offsetX),
            Codec.INT.optionalFieldOf("offset_z", 0).forGetter(p -> p.offsetZ)
    ).apply(i, WaypointPlacement::new));

    public static final DeferredHolder<StructurePlacementType<?>, StructurePlacementType<WaypointPlacement>>
            WAYPOINT = TYPES.register("waypoint", () -> () -> CODEC);

    private final String waypoint;
    private final int offsetX;
    private final int offsetZ;
    private final ChunkPos chunk;

    public WaypointPlacement(String waypoint, int offsetX, int offsetZ) {
        super(4096, 0, RandomSpreadType.LINEAR, 0);
        this.waypoint = waypoint;
        this.offsetX = offsetX;
        this.offsetZ = offsetZ;

        WaypointData data = WaypointRegistry.ALL.stream()
                .filter(w -> w.name().equals(waypoint))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown waypoint: " + waypoint));
        this.chunk = new ChunkPos(
                Math.floorDiv(ModDimensions.mapPixelToWorldX(data.pixelX()) + offsetX, 16),
                Math.floorDiv(ModDimensions.mapPixelToWorldZ(data.pixelY()) + offsetZ, 16));
    }

    @Override
    public ChunkPos getPotentialStructureChunk(long seed, int x, int z) {
        return chunk;
    }

    @Override
    public StructurePlacementType<?> type() {
        return WAYPOINT.get();
    }

    public static void register(IEventBus bus) {
        TYPES.register(bus);
    }
}
