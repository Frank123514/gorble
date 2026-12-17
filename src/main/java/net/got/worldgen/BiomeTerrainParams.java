package net.got.worldgen;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import org.slf4j.Logger;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;

public final class BiomeTerrainParams {

    private static final Logger LOGGER = LogUtils.getLogger();

    private static final Identifier COLORS_LOC =
            Identifier.fromNamespaceAndPath("got", "worldgen/biomecolors/biome_colors.json");

    private static final int SEA_LEVEL = GotChunkGenerator.SEA_LEVEL;

    public static final Params FALLBACK = new Params(71f, 4f, false, "got:north", 0f);

    private static volatile Map<Integer, Params> colorToParams = Map.of();

    private static volatile Map<String, Cliffs> cliffBiomes = Map.of();

    private BiomeTerrainParams() {}

    /** Sea cliff settings: "sea_cliffs": { "rock": [bands], "beach": block } in biome_colors.json. */
    public record Cliffs(List<String> rock, String beach) {}

    /** @return the biome's sea cliff settings, or null if it has none. */
    public static Cliffs cliffs(String biomeId) {
        return biomeId == null ? null : cliffBiomes.get(biomeId);
    }

    /**
     * @param dunes how much of this biome's terrain noise is the desert-tuned simplex noise instead of the
     *              normal one (0 = normal, 1 = full desert). Set with "dunes" in biome_colors.json.
     */
    public record Params(float baseHeight, float heightVariation,
                         boolean isWater, String biomeId, float dunes) {}

    public static Params forColor(int rgb) {
        Map<Integer, Params> map = colorToParams;
        if (map.isEmpty()) return FALLBACK;

        Params hit = map.get(rgb & 0xFFFFFF);
        if (hit != null) return hit;

        int r = (rgb >> 16) & 0xFF;
        int g = (rgb >>  8) & 0xFF;
        int b =  rgb        & 0xFF;
        int   bestDist = Integer.MAX_VALUE;
        Params best    = FALLBACK;
        for (var entry : map.entrySet()) {
            int k  = entry.getKey();
            int dr = r - ((k >> 16) & 0xFF);
            int dg = g - ((k >>  8) & 0xFF);
            int db = b - ( k        & 0xFF);
            int d  = dr*dr + dg*dg + db*db;
            if (d < bestDist) { bestDist = d; best = entry.getValue(); }
        }
        return best;
    }

    public static Map<Integer, Params> load(ResourceManager manager) {
        Map<Integer, Params> map = new LinkedHashMap<>();
        Map<String, Cliffs> cliffs = new HashMap<>();
        try {
            Optional<Resource> res = manager.getResource(COLORS_LOC);
            if (res.isEmpty()) {
                LOGGER.warn("[GoT] biome_colors.json not found at {}", COLORS_LOC);
                return map;
            }

            try (var reader = new InputStreamReader(res.get().open(), StandardCharsets.UTF_8)) {
                JsonObject root = new Gson().fromJson(reader, JsonObject.class);
                for (Map.Entry<String, JsonElement> kv : root.entrySet()) {
                    int rgb = Integer.parseInt(kv.getKey().replace("#", ""), 16);
                    JsonObject obj = kv.getValue().getAsJsonObject();

                    float  baseHeight      = obj.get("base_height").getAsFloat();
                    float  heightVariation = obj.has("height_variation")
                            ? obj.get("height_variation").getAsFloat() : 4f;
                    String biomeId         = obj.has("biome")
                            ? obj.get("biome").getAsString() : "got:north";
                    boolean isWater        = baseHeight < SEA_LEVEL;
                    float  dunes           = obj.has("dunes") ? obj.get("dunes").getAsFloat() : 0f;

                    if (obj.has("sea_cliffs")) {
                        JsonObject sc = obj.getAsJsonObject("sea_cliffs");
                        List<String> rock = new ArrayList<>();
                        sc.getAsJsonArray("rock").forEach(e -> rock.add(e.getAsString()));
                        if (!rock.isEmpty()) {
                            cliffs.put(biomeId, new Cliffs(List.copyOf(rock), sc.get("beach").getAsString()));
                        }
                    }

                    map.put(rgb, new Params(baseHeight, heightVariation, isWater, biomeId, dunes));
                }
            }
            cliffBiomes = Map.copyOf(cliffs);
            LOGGER.info("[GoT] Loaded {} biome color entries", map.size());

        } catch (Exception e) {
            LOGGER.error("[GoT] Failed to parse biome_colors.json", e);
        }
        return map;
    }

    public static void apply(Map<Integer, Params> params) {
        colorToParams = params;
    }
}
