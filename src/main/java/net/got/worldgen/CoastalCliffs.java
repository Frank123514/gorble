package net.got.worldgen;

/**
 * Rugged, stepped sea cliffs that run straight down to the sea floor, where the ocean meets a biome that has
 * "sea_cliffs" set in biome_colors.json.
 *
 * <p>The biome map is smoothed into a "how much land is here" value whose 0.5 line is the coast.
 * From that comes the distance in blocks to the coast, and the height profile is built on it.
 * No Minecraft dependencies, so the shape can be tested on its own.</p>
 */
public final class CoastalCliffs {

    /** One biome map pixel. {@code cliffBiome} is null unless the biome has sea cliffs. */
    public record Cell(boolean ocean, String cliffBiome, float height, float variation) {}

    public interface Cells {
        Cell at(int px, int pz);
    }

    /** Smooth noise, roughly -1..1, on the terrain noise's own scale. */
    public interface Noise {
        double at(double worldX, double worldZ);
    }

    /**
     * @param strength  0 = ordinary coast, 1 = full cliffs
     * @param distance  blocks to the coastline, positive inland
     * @param biome     the cliff biome with the most say here (null if none)
     * @param onSlope   true from the sea floor up to the top of the cliff
     * @param onBeach   true on the flat strip at the waterline
     */
    public record Column(float height, float strength, float distance, String biome, boolean onSlope, boolean onBeach) {}

    private record Coast(float strength, float distance, float plateau, float floor,
                         String biome, boolean nearOcean) {}

    /** Typical beach depth in blocks; it ranges from 8 to 28 along the coast. */
    private static final float BEACH_WIDTH = 17f;
    /** Average distance from the waterline to the top of the cliff. Bigger is gentler. */
    private static final float FACE_WIDTH = 34f;
    private static final float MIN_CLIFF_HEIGHT = 12f;
    private final Cells map;
    private final Noise noise;
    private final int scale;
    private final float offsetX;
    private final float offsetZ;
    private final int sea;

    public CoastalCliffs(Cells map, Noise noise, int scale, int mapWidth, int mapHeight, int seaLevel) {
        this.map = map;
        this.noise = noise;
        this.scale = scale;
        this.offsetX = mapWidth * 0.5f;
        this.offsetZ = mapHeight * 0.5f;
        this.sea = seaLevel;
    }

    /** @param natural the height the terrain would have without cliffs */
    public Column column(int x, int z, float natural) {
        Coast c = coast(x, z);
        if (!c.nearOcean || c.strength <= 0f) {
            return new Column(natural, 0f, c.distance, null, false, false);
        }

        float d = c.distance;
        float foot = sea - 0.5f;
        // the face is broad in some places (grassy slopes) and tight in others (bluffs)
        float width = Math.max(18f, FACE_WIDTH + (float) noise.at(x * 3.0, z * 3.0) * 20f);
        // carry the same slope on under the water until it meets the sea floor
        float under = 2f * width * (foot - c.floor) / (c.plateau - foot);
        under = Math.max(8f, Math.min(64f, under));

        float beach = BEACH_WIDTH + (float) noise.at(x * 2.0 + 9000, z * 2.0 - 7000) * 18f;
        beach = Math.max(8f, Math.min(28f, beach));
        float beachTop = foot + Math.min(2f, beach * 0.2f);
        float face = d - beach; // distance in from the back of the beach

        float shape;
        float roughness = 0f; // humps and gullies; none on the beach
        if (face >= width) {
            shape = c.plateau;
        } else if (face >= 0f) {
            float t = face / width;
            float rise = 0.5f * t + 0.5f * t * t * (3f - 2f * t);
            shape = lerp(rise, beachTop, c.plateau);
            roughness = 4f * t * (1f - t);
        } else if (d >= 0f) {
            shape = lerp(d / beach, foot, beachTop);
        } else {
            float t = Math.max(0f, 1f + d / under);
            shape = lerp(t * t * (2f - t), c.floor, foot); // eases out onto the floor
            roughness = 4f * t * (1f - t);
        }
        float rough = (float) (noise.at(x * 8.0, z * 8.0) * 2.5 + noise.at(x * 19.0, z * 19.0) * 0.4);
        shape += rough * roughness;

        float height = lerp(c.strength, natural, shape);

        return new Column(height, c.strength, d, c.biome, d > -under && face < width,
                d > -8f && face < 1f);
    }

    private Coast coast(int x, int z) {
        float cx = x / (float) scale + offsetX;
        float cz = z / (float) scale + offsetZ;
        int ipx = (int) Math.floor(cx);
        int ipz = (int) Math.floor(cz);
        float fx = cx - ipx;
        float fz = cz - ipz;

        float ocean = 0f, oceanDx = 0f, oceanDz = 0f, cliff = 0f, land = 0f, fresh = 0f;
        float height = 0f, variation = 0f, best = 0f;
        float floor = 0f, floorVariation = 0f;
        String biome = null;

        for (int i = 0; i < 4; i++) {
            for (int j = 0; j < 4; j++) {
                Cell cell = map.at(ipx + i - 1, ipz + j - 1);
                float w = weight(i, fx) * weight(j, fz);
                if (cell.ocean()) {
                    ocean += w;
                    floor += w * cell.height();
                    floorVariation += w * cell.variation();
                    oceanDx += slope(i, fx) * weight(j, fz);
                    oceanDz += weight(i, fx) * slope(j, fz);
                    continue;
                }
                if (cell.height() < sea) { // river or lake
                    fresh += w;
                    continue;
                }
                land += w;
                height += w * cell.height();
                variation += w * cell.variation();
                if (cell.cliffBiome() != null) {
                    cliff += w;
                    if (w >= best) {
                        best = w;
                        biome = cell.cliffBiome();
                    }
                }
            }
        }

        boolean nearOcean = ocean > 1e-4f;
        if (biome == null || land <= 1e-4f) {
            return new Coast(0f, 0f, sea, sea, null, nearOcean);
        }

        float gradient = (float) Math.sqrt(oceanDx * oceanDx + oceanDz * oceanDz);
        float distance = (0.5f - ocean) / Math.max(gradient, 0.3f) * scale;
        // ragged headlands and coves
        distance += (float) (noise.at(x * 7.0, z * 7.0) * 15.0 + noise.at(x * 19.0, z * 19.0) * 0.8);

        float plateau = height / land + (float) noise.at(x, z) * (variation / land);
        plateau = Math.max(plateau, sea + MIN_CLIFF_HEIGHT);

        float seaFloor = nearOcean
                ? (floor + (float) noise.at(x, z) * floorVariation) / ocean
                : sea;
        seaFloor = Math.min(seaFloor, sea - 3f);

        // fade smoothly into coasts that belong to biomes without cliffs
        float share = Math.max(0f, Math.min(1f, (cliff / land - 0.2f) / 0.6f));
        float strength = share * share * (3f - 2f * share);
        // no cliffs across river mouths
        strength *= Math.max(0f, 1f - fresh / (land + fresh) * 5f);
        return new Coast(strength, distance, plateau, seaFloor, biome, nearOcean);
    }

    private static float lerp(float t, float a, float b) {
        return a + t * (b - a);
    }

    /** Cubic B-spline basis, i = 0..3. */
    private static float weight(int i, float t) {
        float t2 = t * t, t3 = t2 * t;
        return switch (i) {
            case 0 -> (1f - 3f * t + 3f * t2 - t3) / 6f;
            case 1 -> (4f - 6f * t2 + 3f * t3) / 6f;
            case 2 -> (1f + 3f * t + 3f * t2 - 3f * t3) / 6f;
            default -> t3 / 6f;
        };
    }

    /** Derivative of {@link #weight}. */
    private static float slope(int i, float t) {
        float t2 = t * t;
        return switch (i) {
            case 0 -> (-3f + 6f * t - 3f * t2) / 6f;
            case 1 -> (-12f * t + 9f * t2) / 6f;
            case 2 -> (3f + 6f * t - 9f * t2) / 6f;
            default -> 3f * t2 / 6f;
        };
    }
}
