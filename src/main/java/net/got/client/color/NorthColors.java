package net.got.client.color;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;

import java.util.Set;

/** The North and beyond the Wall stay autumn coloured: the biome's own colours, with no season blend. */
public final class NorthColors {

    private static final Set<String> BIOMES = Set.of(
            "north", "north_forest", "north_hills", "north_mountains", "barrowlands", "rills", "wolfswood", "ironwood", "gift", "haunted_forest", "beyond_the_wall", "frostfangs", "always_winter", "sheepshead_hills", "flint_cliffs", "stony_shore", "creek", "subbiome/aspen_forest", "subbiome/beech_maple_forest");

    public static boolean isNorth(BlockPos pos) {
        ClientLevel level = Minecraft.getInstance().level;
        return level != null && level.getBiome(pos).unwrapKey()
                .map(key -> key.identifier().getNamespace().equals("got")
                        && BIOMES.contains(key.identifier().getPath()))
                .orElse(false);
    }

    private NorthColors() {}
}
