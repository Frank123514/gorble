package net.got.worldgen;

import com.mojang.serialization.MapCodec;
import net.got.GotMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * Drops template blocks outside the chunk being generated, BEFORE later processors
 * (rules, terrain matching) try to read the world there. Needed for very wide pieces.
 * Must be first in the processor list.
 */
@EventBusSubscriber(modid = GotMod.MODID)
public class ChunkClipProcessor extends StructureProcessor {

    private static final ChunkClipProcessor INSTANCE = new ChunkClipProcessor();
    public static final MapCodec<ChunkClipProcessor> CODEC = MapCodec.unit(INSTANCE);
    private static final StructureProcessorType<ChunkClipProcessor> TYPE = () -> CODEC;

    @SubscribeEvent
    public static void register(RegisterEvent event) {
        event.register(Registries.STRUCTURE_PROCESSOR,
                Identifier.fromNamespaceAndPath(GotMod.MODID, "chunk_clip"), () -> TYPE);
    }

    @Override
    public StructureTemplate.StructureBlockInfo processBlock(
            LevelReader level, BlockPos offset, BlockPos pos,
            StructureTemplate.StructureBlockInfo original,
            StructureTemplate.StructureBlockInfo current,
            StructurePlaceSettings settings) {
        BoundingBox box = settings.getBoundingBox();
        BlockPos p = current.pos();
        if (box != null && (p.getX() < box.minX() || p.getX() > box.maxX()
                || p.getZ() < box.minZ() || p.getZ() > box.maxZ())) {
            return null;
        }
        return current;
    }

    @Override
    protected StructureProcessorType<?> getType() {
        return TYPE;
    }
}
