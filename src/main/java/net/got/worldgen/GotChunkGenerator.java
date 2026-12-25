package net.got.worldgen;

import com.mojang.logging.LogUtils;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.SectionPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.*;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.*;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.TerrainAdjustment;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import org.jetbrains.annotations.NotNull;
import org.slf4j.Logger;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

public final class GotChunkGenerator extends ChunkGenerator {

    public static final int SEA_LEVEL = 63;

    private static final double  BASE_NOISE_SCALE_X = 280.0;
    private static final double  BASE_NOISE_SCALE_Z = 240.0;

    // Detail layer — smaller ridges blended on top of the base shape
    private static final double  DETAIL_SCALE_X = 100.0;
    private static final double  DETAIL_SCALE_Z = 100.0;
    private static final double  DETAIL_WEIGHT   = 0.35; // how much detail contributes vs base

    // Third hill layer — smaller rolling hills than the detail layer, blended in at
    // real weight so it reads as terrain shaping, not surface texture
    private static final double  FINE_DETAIL_SCALE_X = 64.0;
    private static final double  FINE_DETAIL_SCALE_Z = 64.0;
    private static final double  FINE_DETAIL_WEIGHT   = 0.30;

    // Desert noise: the same three simplex layers as the normal terrain with nearly the same scales and
    // weights, so it stays just as smooth. Only a slight X/Z stretch and a softer fine layer (no ripples);
    // the dune height comes from the biome's larger height_variation.
    private static final double  DESERT_BASE_SCALE_X   = 240.0;
    private static final double  DESERT_BASE_SCALE_Z   = 190.0;
    private static final double  DESERT_DETAIL_SCALE_X = 100.0;
    private static final double  DESERT_DETAIL_SCALE_Z = 80.0;
    private static final double  DESERT_DETAIL_WEIGHT  = 0.35;
    private static final double  DESERT_FINE_SCALE_X   = 64.0;
    private static final double  DESERT_FINE_SCALE_Z   = 64.0;
    private static final double  DESERT_FINE_WEIGHT    = 0.15;

    // Rocky coast noise: the same three simplex layers again, at much shorter wavelengths and with heavy
    // detail layers, so the shore breaks up into headlands, gullies and ledges. Only used on coasts of
    // biomes that have "sea_cliffs" in biome_colors.json.
    private static final double  COAST_BASE_SCALE      = 140.0;
    private static final double  COAST_DETAIL_SCALE    = 55.0;
    private static final double  COAST_DETAIL_WEIGHT   = 0.60;
    private static final double  COAST_FINE_SCALE      = 24.0;
    private static final double  COAST_FINE_WEIGHT     = 0.30;
    /** Terrain height variation at the full rocky coast (never lower than the biome's own). */
    private static final float   COAST_VARIATION       = 4f;
    private static final int     COAST_BAND_HEIGHT     = 3;
    /** Width of the flat sand shelf, in water-share units (about 7 blocks). */
    private static final float   BEACH_WIDTH          = 0.10f;

    // Three independent perm tables so each layer doesn't echo the others' pattern
    private static volatile short[] noisePerm           = buildPerm(0L);
    private static volatile short[] noisePermDetail      = buildPerm(0x9E3779B97F4A7C15L);
    private static volatile short[] noisePermFineDetail  = buildPerm(0x9E3779B97F4A7C15L ^ 0x632BE59BD9B4E019L);

    private static final double HEIGHT_BLEND_CURVE = 5.0;

    private static final float RIDGE_VALLEY_FLOOR = 0.3f;

    private static final float RIDGE_SHOULDER_FRACTION = 0.75f;

    private static final float FOOT_HEIGHT_VARIATION = 8f;

    public static final MapCodec<GotChunkGenerator> CODEC =
            RecordCodecBuilder.mapCodec(i -> i.group(
                    BiomeSource.CODEC
                            .fieldOf("biome_source")
                            .forGetter(ChunkGenerator::getBiomeSource),
                    NoiseGeneratorSettings.CODEC
                            .fieldOf("settings")
                            .forGetter(g -> g.settings),
                    com.mojang.serialization.Codec.INT
                            .optionalFieldOf("spawn_pixel_x", -1)
                            .forGetter(g -> g.spawnPixelX),
                    com.mojang.serialization.Codec.INT
                            .optionalFieldOf("spawn_pixel_z", -1)
                            .forGetter(g -> g.spawnPixelZ)
            ).apply(i, GotChunkGenerator::new));

    private final Holder<NoiseGeneratorSettings> settings;
    private final NoiseBasedChunkGenerator       vanilla;
    private final int spawnPixelX;
    private final int spawnPixelZ;

    private static volatile int configuredSpawnPixelX = -1;
    private static volatile int configuredSpawnPixelZ = -1;

    private static final double F2 = 0.5 * (Math.sqrt(3.0) - 1.0);
    private static final double G2 = (3.0 - Math.sqrt(3.0)) / 6.0;
    private static final double[][] GRAD2 = {
            { 1, 1}, {-1, 1}, { 1,-1}, {-1,-1},
            { 1, 0}, {-1, 0}, { 0, 1}, { 0,-1}
    };
    private static volatile double  noiseOffX = 0, noiseOffZ = 0;

    public GotChunkGenerator(BiomeSource biomeSource,
                             Holder<NoiseGeneratorSettings> settings,
                             int spawnPixelX, int spawnPixelZ) {
        super(biomeSource);
        this.settings     = settings;
        this.spawnPixelX  = spawnPixelX;
        this.spawnPixelZ  = spawnPixelZ;
        this.vanilla      = new NoiseBasedChunkGenerator(biomeSource, settings);
        configuredSpawnPixelX = spawnPixelX;
        configuredSpawnPixelZ = spawnPixelZ;
    }

    public static int getConfiguredSpawnPixelX() { return configuredSpawnPixelX; }
    public static int getConfiguredSpawnPixelZ() { return configuredSpawnPixelZ; }

    public static void initNoise(long worldSeed) {
        noisePerm          = buildPerm(worldSeed);
        noisePermDetail    = buildPerm(worldSeed ^ 0x9E3779B97F4A7C15L);
        noisePermFineDetail = buildPerm(worldSeed ^ 0x9E3779B97F4A7C15L ^ 0x632BE59BD9B4E019L);
        noiseOffX = ((worldSeed       & 0xFFFFL) / 65536.0) * 1000.0;
        noiseOffZ = ((worldSeed >> 16 & 0xFFFFL) / 65536.0) * 1000.0;
        SubbiomeResolver.initSeed(worldSeed);
        SlopeSurfaceResolver.initSeed(worldSeed);
    }

    @Override
    protected @NotNull MapCodec<? extends ChunkGenerator> codec() { return CODEC; }

    @Override
    public @NotNull CompletableFuture<ChunkAccess> fillFromNoise(
            @NotNull Blender blender, @NotNull RandomState random,
            @NotNull StructureManager structures, @NotNull ChunkAccess chunk) {

        NoiseSettings ns = settings.value().noiseSettings();
        int minY  = ns.minY();
        int maxY  = minY + ns.height();
        int sea   = getSeaLevel();
        ChunkPos cp = chunk.getPos();

        List<StructureStart> nearbyStructures = structures.startsForStructure(
                SectionPos.bottomOf(chunk).chunk(), structure -> true);

        for (int lx = 0; lx < 16; lx++) {
            for (int lz = 0; lz < 16; lz++) {
                int wx = cp.getBlockX(lx);
                int wz = cp.getBlockZ(lz);
                int surfaceY = Mth.floor(computeBlendedSurfaceY(wx, wz, nearbyStructures));

                for (int y = minY; y < maxY; y++) {
                    BlockState state;
                    if (y > surfaceY) {
                        state = y <= sea
                                ? settings.value().defaultFluid()
                                : Blocks.AIR.defaultBlockState();
                    } else {
                        state = Blocks.STONE.defaultBlockState();
                    }
                    chunk.setBlockState(new BlockPos(lx, y, lz), state, 3);
                }
            }
        }
        return CompletableFuture.completedFuture(chunk);
    }

    private static final Logger LOGGER = LogUtils.getLogger();
    private static volatile boolean loggedBuildSurface = false;

    @Override
    public void buildSurface(WorldGenRegion region, StructureManager structures,
                             RandomState random, ChunkAccess chunk) {
        if (!loggedBuildSurface) {
            loggedBuildSurface = true;
            ChunkPos cp0 = chunk.getPos();
            LOGGER.info("[GoT][DEBUG] GotChunkGenerator.buildSurface: FIRST CALL — dimension={}, chunk=({},{})",
                    region.getLevel().dimension().identifier(), cp0.x, cp0.z);
        }

        vanilla.buildSurface(region, structures, random, chunk);
        WallWorldGen.buildWallInChunk(chunk);
        SlopeSurfaceResolver.applySlopeBlocks(chunk, region);
        paintCoast(chunk, getMinY());
    }

    private static final int STRUCTURE_WATER_AVOID_RADIUS = 12;

    private static final int STRUCTURE_WATER_SAMPLE_STEPS = 12;

    @Override
    public void createStructures(@NotNull RegistryAccess registryAccess, @NotNull ChunkGeneratorStructureState structureState,
                                 @NotNull StructureManager structures, @NotNull ChunkAccess chunk,
                                 @NotNull StructureTemplateManager templateManager, @NotNull ResourceKey<Level> dimension) {
        super.createStructures(registryAccess, structureState, structures, chunk, templateManager, dimension);

        for (Map.Entry<Structure, StructureStart> entry : chunk.getAllStarts().entrySet()) {
            StructureStart start = entry.getValue();
            if (start == null || !start.isValid()) continue;

            if (crowdedByNeighbour(entry.getKey(), structureState, chunk.getPos())) {
                chunk.setStartForStructure(entry.getKey(), StructureStart.INVALID_START);
                continue;
            }

            if (isNearWater(start.getBoundingBox())) {
                LOGGER.info("[GoT] Cancelled structure {} at {} — too close to water",
                        entry.getKey(), start.getBoundingBox());
                chunk.setStartForStructure(entry.getKey(), StructureStart.INVALID_START);
            }
        }
    }

    /** Earlier in this list wins when two structures would be close together. */
    private static final List<String> STRUCTURE_PRIORITY =
            List.of("wolfswood_village", "villages", "north_farmstead", "windmill", "watchtower");
    private static final int STRUCTURE_GAP_CHUNKS = 8;

    private boolean crowdedByNeighbour(Structure structure, ChunkGeneratorStructureState state, ChunkPos pos) {
        int rank = -1;
        for (var set : state.possibleStructureSets()) {
            if (set.value().structures().stream().anyMatch(e -> e.structure().value() == structure)) {
                rank = set.unwrapKey().map(k -> STRUCTURE_PRIORITY.indexOf(k.identifier().getPath())).orElse(-1);
            }
        }
        if (rank <= 0) return false;

        for (var set : state.possibleStructureSets()) {
            int other = set.unwrapKey().map(k -> STRUCTURE_PRIORITY.indexOf(k.identifier().getPath())).orElse(-1);
            if (other < 0 || other >= rank) continue;
            for (int dx = -STRUCTURE_GAP_CHUNKS; dx <= STRUCTURE_GAP_CHUNKS; dx++) {
                for (int dz = -STRUCTURE_GAP_CHUNKS; dz <= STRUCTURE_GAP_CHUNKS; dz++) {
                    int cx = pos.x + dx;
                    int cz = pos.z + dz;
                    if (!set.value().placement().isStructureChunk(state, cx, cz)) continue;
                    var biome = this.biomeSource.getNoiseBiome(cx * 4 + 2, 25, cz * 4 + 2,
                            state.randomState().sampler());
                    if (set.value().structures().stream()
                            .anyMatch(e -> e.structure().value().biomes().contains(biome))) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private boolean isNearWater(BoundingBox box) {
        int minX = box.minX() - STRUCTURE_WATER_AVOID_RADIUS;
        int maxX = box.maxX() + STRUCTURE_WATER_AVOID_RADIUS;
        int minZ = box.minZ() - STRUCTURE_WATER_AVOID_RADIUS;
        int maxZ = box.maxZ() + STRUCTURE_WATER_AVOID_RADIUS;
        int sea  = getSeaLevel();

        int stepX = Math.max(1, (maxX - minX) / STRUCTURE_WATER_SAMPLE_STEPS);
        int stepZ = Math.max(1, (maxZ - minZ) / STRUCTURE_WATER_SAMPLE_STEPS);

        for (int x = minX; x <= maxX; x += stepX) {
            for (int z = minZ; z <= maxZ; z += stepZ) {
                if (computeSurfaceY(x, z) <= sea) return true;
            }
        }
        return false;
    }

    private static final int RAW_SURFACE_CACHE_CAPACITY = 256;

    private static final ThreadLocal<LinkedHashMap<Long, Float>> RAW_SURFACE_CACHE =
            ThreadLocal.withInitial(() -> new LinkedHashMap<>(RAW_SURFACE_CACHE_CAPACITY * 4 / 3, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<Long, Float> eldest) {
                    return size() > RAW_SURFACE_CACHE_CAPACITY;
                }
            });

    private static long packColumnKey(int worldX, int worldZ) {
        return ((long) worldX << 32) ^ (worldZ & 0xFFFFFFFFL);
    }

    public static int computeSurfaceY(int worldX, int worldZ) {
        return Mth.floor(computeRawSurfaceY(worldX, worldZ));
    }

    public static float computeRawSurfaceY(int worldX, int worldZ) {
        if (!BiomemapLoader.isLoaded()) return SEA_LEVEL;

        Map<Long, Float> cache = RAW_SURFACE_CACHE.get();
        long key = packColumnKey(worldX, worldZ);
        Float cached = cache.get(key);
        if (cached != null) return cached;

        float result = computeRawSurfaceYUncached(worldX, worldZ);
        cache.put(key, result);
        return result;
    }

    private static float computeRawSurfaceYUncached(int worldX, int worldZ) {
        return computeNaturalSurfaceY(worldX, worldZ);
    }

    /** 0..1: low-frequency noise that opens stretches of the coast into beaches (roughly half of the shoreline). */
    static float beachMask(int worldX, int worldZ) {
        double n = computeTerrainNoiseAtWorldPos(worldX * 1.5, worldZ * 1.5);
        float t = Mth.clamp((float) (n + 0.05) / 0.08f, 0f, 1f);
        return t * t * (3f - 2f * t);
    }

    /**
     * 0..1: how much this column is within a rocky-coast zone at all (beaches included). Non-zero only where the
     * biome map's ocean blends into land of a biome that has "sea_cliffs" (strongest at the water, fading inland),
     * and not across river mouths.
     */
    static float coastZone(int worldX, int worldZ) {
        if (!BiomemapLoader.isLoaded()) return 0f;
        float cx = worldX / (float) BiomemapLoader.MAP_SCALE + BiomemapLoader.getWidth()  * 0.5f;
        float cz = worldZ / (float) BiomemapLoader.MAP_SCALE + BiomemapLoader.getHeight() * 0.5f;
        int   ipx = (int) Math.floor(cx);
        int   ipz = (int) Math.floor(cz);
        float fx  = cx - ipx;
        float fz  = cz - ipz;

        float[] ocean = new float[16];
        float[] land  = new float[16];
        float[] cliff = new float[16];
        float[] fresh = new float[16];
        boolean anyOcean = false;
        for (int row = 0; row < 4; row++) {
            for (int col = 0; col < 4; col++) {
                BiomeTerrainParams.Params p = paramsAt(ipx + col - 1, ipz + row - 1);
                int i = row * 4 + col;
                if (p.biomeId().equals("got:ocean") || p.biomeId().equals("got:deep_ocean")) {
                    ocean[i] = 1f;
                    anyOcean = true;
                } else if (p.isWater()) {
                    fresh[i] = 1f;
                } else {
                    land[i] = 1f;
                    if (BiomeTerrainParams.cliffs(p.biomeId()) != null) cliff[i] = 1f;
                }
            }
        }
        if (!anyOcean) return 0f;

        float landShare = bicubicBspline(land, fx, fz);
        if (landShare < 0.02f) return 0f;

        float share = Mth.clamp((bicubicBspline(cliff, fx, fz) / landShare - 0.2f) / 0.6f, 0f, 1f);
        float coast = share * share * (3f - 2f * share);
        coast *= Math.max(0f, 1f - bicubicBspline(fresh, fx, fz) / (landShare + 0.001f) * 5f);

        float band = Mth.clamp(bicubicBspline(ocean, fx, fz) * 4f, 0f, 1f);
        return coast * band;
    }

    /** The sea cliff settings (beach and rock blocks) of the cliff biome nearest this column, or null. */
    private static BiomeTerrainParams.Cliffs coastCliffsAt(int worldX, int worldZ) {
        int px = (int) Math.floor(worldX / (double) BiomemapLoader.MAP_SCALE + BiomemapLoader.getWidth()  * 0.5);
        int pz = (int) Math.floor(worldZ / (double) BiomemapLoader.MAP_SCALE + BiomemapLoader.getHeight() * 0.5);
        for (int r = 0; r <= 1; r++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                    BiomeTerrainParams.Cliffs c = BiomeTerrainParams.cliffs(paramsAt(px + dx, pz + dz).biomeId());
                    if (c != null) return c;
                }
            }
        }
        return null;
    }

    /** Sand on the beaches and banded rock on the cliff faces of a rocky coast. */
    private static void paintCoast(ChunkAccess chunk, int minY) {
        if (!BiomemapLoader.isLoaded()) return;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        for (int lx = 0; lx < 16; lx++) {
            for (int lz = 0; lz < 16; lz++) {
                int x = chunk.getPos().getBlockX(lx);
                int z = chunk.getPos().getBlockZ(lz);

                if (coastZone(x, z) < 0.5f) continue;
                BiomeTerrainParams.Cliffs cliffs = coastCliffsAt(x, z);
                if (cliffs == null) continue;

                int surface = computeSurfaceY(x, z);
                int lowest = Math.min(
                        Math.min(computeSurfaceY(x + 1, z), computeSurfaceY(x - 1, z)),
                        Math.min(computeSurfaceY(x, z + 1), computeSurfaceY(x, z - 1)));
                int drop = surface - lowest;

                boolean beachStretch = beachMask(x, z) > 0.5f;
                boolean sandy = beachStretch
                        ? surface >= SEA_LEVEL - 4 && surface <= SEA_LEVEL + 3 && drop < 3     // beach and its slope into the water
                        : surface >= SEA_LEVEL - 3 && surface <= SEA_LEVEL + 2 && drop < 2;    // thin strand under the cliffs

                if (sandy) {
                    BlockState beach = coastBlock(cliffs.beach());
                    for (int y = surface; y > Math.max(minY, surface - 3); y--) {
                        paintCoastBlock(chunk, pos.set(lx, y, lz), beach);
                    }
                } else if (!beachStretch) {
                    double patch = computeTerrainNoiseAtWorldPos(x * 11.0, z * 11.0);
                    if (drop >= 2 || (drop >= 1 && patch > 0.1)) {
                        for (int y = surface; y >= Math.max(minY, Math.min(lowest, surface - 2)); y--) {
                            paintCoastBlock(chunk, pos.set(lx, y, lz), coastRock(cliffs, x, y, z));
                        }
                    }
                }
            }
        }
    }

    private static BlockState coastRock(BiomeTerrainParams.Cliffs cliffs, int x, int y, int z) {
        // tilt the strata a little so they aren't ruler-straight
        int wobble = (int) Math.round(computeTerrainNoiseAtWorldPos(x * 6.0, z * 6.0) * 3.0);
        int index = Math.floorMod(Math.floorDiv(y + wobble, COAST_BAND_HEIGHT), cliffs.rock().size());
        return coastBlock(cliffs.rock().get(index));
    }

    private static BlockState coastBlock(String id) {
        return BuiltInRegistries.BLOCK.getOptional(Identifier.parse(id))
                .map(Block::defaultBlockState)
                .orElse(Blocks.STONE.defaultBlockState());
    }

    private static void paintCoastBlock(ChunkAccess chunk, BlockPos pos, BlockState state) {
        BlockState current = chunk.getBlockState(pos);
        if (current.isAir() || current.liquid()) return;
        chunk.setBlockState(pos, state, 3);
    }

    /** Share of water a column needs to be water. Below 0.5 so one-pixel rivers never pinch off. */
    private static final float WATER_THRESHOLD = 0.45f;

    /**
     * How "watery" the biome map is at this position (0..1). The terrain and the biome source both use it,
     * so the shoreline of the water blocks and of the water biomes is the same line.
     */
    static float waterness(int worldX, int worldZ) {
        float cx = worldX / (float) BiomemapLoader.MAP_SCALE + BiomemapLoader.getWidth()  * 0.5f;
        float cz = worldZ / (float) BiomemapLoader.MAP_SCALE + BiomemapLoader.getHeight() * 0.5f;
        int ipx = (int) Math.floor(cx);
        int ipz = (int) Math.floor(cz);

        float[] w = new float[16];
        for (int i = 0; i < 16; i++) {
            w[i] = paramsAt(ipx + i % 4 - 1, ipz + i / 4 - 1).isWater() ? 1f : 0f;
        }
        float water = bicubicBspline(w, cx - ipx, cz - ipz);

        // rocky coasts get headlands and coves
        float rocky = coastZone(worldX, worldZ);
        if (rocky > 0.001f) {
            water += (float) computeCoastNoise(noiseOffX + worldX, noiseOffZ + worldZ) * 0.08f * rocky;
        }
        return water;
    }

    static boolean isWaterColumn(int worldX, int worldZ) {
        return waterness(worldX, worldZ) > WATER_THRESHOLD;
    }

    private static float smooth(float t) {
        t = Mth.clamp(t, 0f, 1f);
        return t * t * (3f - 2f * t);
    }

    private static float computeNaturalSurfaceY(int worldX, int worldZ) {
        float cx = worldX / (float) BiomemapLoader.MAP_SCALE
                + BiomemapLoader.getWidth()  * 0.5f;
        float cz = worldZ / (float) BiomemapLoader.MAP_SCALE
                + BiomemapLoader.getHeight() * 0.5f;

        int   ipx = (int) Math.floor(cx);
        int   ipz = (int) Math.floor(cz);
        float fx  = cx - ipx;
        float fz  = cz - ipz;

        // Land and water cells are blended separately, so high ground can't drag a river bed up
        // and a river bed can't drag the land down.
        float[] landH = new float[16], landV = new float[16], landShare = new float[16];
        float[] bedH  = new float[16], bedV  = new float[16], bedShare  = new float[16];
        float[] d = new float[16]; // per-cell desert-noise weight (0 = normal terrain noise, 1 = desert noise)

        for (int row = 0; row < 4; row++) {
            for (int col = 0; col < 4; col++) {
                int px = ipx + col - 1;
                int pz = ipz + row - 1;
                int i = row * 4 + col;
                BiomeTerrainParams.Params p = paramsAt(px, pz);

                float cellH = p.baseHeight();
                float cellV = p.heightVariation();

                if (p.isWater()) {
                    bedH[i] = cellH;
                    bedV[i] = cellV;
                    bedShare[i] = 1f;
                    continue;
                }

                float[] noiseOut = { -1f };
                SubbiomeDef sub = SubbiomeResolver.resolveTerrain(p.biomeId(), worldX, worldZ, noiseOut);
                if (sub != null && noiseOut[0] >= 0f) {
                    float weight = (float) Math.pow(Mth.clamp(noiseOut[0], 0f, 1f), HEIGHT_BLEND_CURVE);
                    float subH = sub.baseHeight()      >= 0 ? sub.baseHeight()      : cellH;
                    float subV = sub.heightVariation() >= 0 ? sub.heightVariation() : cellV;
                    cellH = Mth.lerp(weight, cellH, subH);
                    cellV = Mth.lerp(weight, cellV, subV);
                }

                if (MountainSlopemapResolver.isLoaded()) {
                    float rampWeight = MountainSlopemapResolver.rampWeight(px, pz);
                    if (rampWeight > 0f) {
                        cellH = Mth.lerp(rampWeight, MountainSlopemapResolver.FOOT_HEIGHT, cellH);
                        cellV = Mth.lerp(rampWeight, FOOT_HEIGHT_VARIATION, cellV);

                        float ridgeWeight  = MountainSlopemapResolver.ridgeWeight(px, pz);
                        float ridgeFactor  = RIDGE_VALLEY_FLOOR
                                + (RIDGE_SHOULDER_FRACTION - RIDGE_VALLEY_FLOOR) * ridgeWeight;

                        float passWeight = MountainSlopemapResolver.passWeight(px, pz) * ridgeWeight;
                        ridgeFactor = ridgeFactor + (RIDGE_VALLEY_FLOOR - ridgeFactor) * passWeight;

                        float peakWeight   = MountainSlopemapResolver.peakWeight(px, pz);
                        float totalFactor  = ridgeFactor + peakWeight * (1f - ridgeFactor);

                        float foldWeight = MountainSlopemapResolver.foldWeight(px, pz);
                        float foldFactor = 1f - MountainSlopemapResolver.FOLD_STRENGTH * rampWeight * (1f - foldWeight);
                        totalFactor *= foldFactor;

                        cellH = MountainSlopemapResolver.FOOT_HEIGHT
                                + (cellH - MountainSlopemapResolver.FOOT_HEIGHT) * totalFactor;
                    }
                }

                landH[i] = cellH;
                landV[i] = cellV;
                landShare[i] = 1f;
                d[i] = p.dunes();
            }
        }

        double ox = noiseOffX + worldX;
        double oz = noiseOffZ + worldZ;
        float water = waterness(worldX, worldZ);

        if (water > WATER_THRESHOLD) {
            // ---- river, lake or sea bed: drops to full depth within a few blocks of the shore
            float share = bicubicBspline(bedShare, fx, fz);
            float bed = share > 0.001f ? bicubicBspline(bedH, fx, fz) / share : 50f;
            float bedVar = share > 0.001f ? bicubicBspline(bedV, fx, fz) / share : 1f;
            bed += (float) computeTerrainNoise(ox, oz) * bedVar;
            // shallow shelf first, full depth well out from the bank
        float off = water - WATER_THRESHOLD;
        float depth = 0.6f * smooth(off / 0.20f) + 0.4f * smooth(off / 0.50f);
            return Math.min(SEA_LEVEL - 0.1f, Mth.lerp(depth, SEA_LEVEL - 0.6f, bed));
        }

        // ---- land
        float share = bicubicBspline(landShare, fx, fz);
        float rawHeight       = share > 0.001f ? bicubicBspline(landH, fx, fz) / share : SEA_LEVEL + 3f;
        float heightVariation = share > 0.001f ? bicubicBspline(landV, fx, fz) / share : 1f;

        // Desert biomes use the same simplex noise, retuned.
        float desertWeight = share > 0.001f ? Mth.clamp(bicubicBspline(d, fx, fz) / share, 0f, 1f) : 0f;
        double noiseVal = computeTerrainNoise(ox, oz);
        if (desertWeight > 0.001f) {
            noiseVal = Mth.lerp(desertWeight, noiseVal, computeDesertNoise(ox, oz));
        }

        float rocky = coastZone(worldX, worldZ);
        float beach = rocky > 0.001f ? rocky * beachMask(worldX, worldZ) : 0f;
        if (rocky > 0.001f) {
            noiseVal = Mth.lerp(rocky, noiseVal, computeCoastNoise(ox, oz));
            heightVariation = Mth.lerp(rocky, heightVariation, Math.max(heightVariation, COAST_VARIATION));
        }
        float ground = rawHeight + (float) noiseVal * heightVariation;

        // Ease up from the water: a short bank, then a long climb that carries on well inland.
        float inland = WATER_THRESHOLD - water;
        float shelf = beach * BEACH_WIDTH;           // flat sand in front of the cliff
        float footY = Mth.lerp(beach, SEA_LEVEL + 0.2f, SEA_LEVEL + 1.5f);
        float shore = smooth((inland - shelf) / Mth.lerp(rocky, 0.40f, 0.05f));
        float far = 0.35f + 0.65f * smooth((pixelsToWater(cx, cz) - 0.5f) / 2.5f);
        float rise = shore * Mth.lerp(rocky, far, 1f);   // sea cliffs stay sheer
        float y = Mth.lerp(rise, footY, ground);

        // uneven hummocks so the ground beside the water isn't a smooth lip
        y += (float) Math.abs(computeCoastNoise(ox, oz)) * 4f * (1f - rise) * (1f - rocky)
                * smooth(inland / 0.06f);

        // Near water, land never dips under sea level (away from it, ponds and swamp pools still form).
        if (inland < 0.25f) y = Math.max(y, SEA_LEVEL + 0.05f);
        return y;
    }

    /** Distance to the nearest water pixel of the biome map, in pixels, capped at 3. */
    private static float pixelsToWater(float cx, float cz) {
        int ipx = (int) Math.floor(cx);
        int ipz = (int) Math.floor(cz);
        float best = 9f;
        for (int px = ipx - 2; px <= ipx + 3; px++) {
            for (int pz = ipz - 2; pz <= ipz + 3; pz++) {
                float dist = (px - cx) * (px - cx) + (pz - cz) * (pz - cz);
                if (dist < best && paramsAt(px, pz).isWater()) best = dist;
            }
        }
        return (float) Math.sqrt(best);
    }

    // Ported from Middle Earth mod's MiddleEarthChunkGenerator#buildSurface structure-adaptation logic.
    // Rigid, beard_box pieces get a hard flatten to their floor level directly under their footprint,
    // fading back out to natural terrain over a margin around the edges.
    private static final float STRUCTURE_ADAPT_MARGIN = 10f;
    // 0 = the ground is leveled to the piece's bottom layer (y0), so the foundation layer sits IN the
    // ground, flush with the surface. (Was 1, which leveled the ground one block below y0 and left
    // the foundation standing on top of a dug-out shelf.)
    private static final float STRUCTURE_ADAPT_DIRT_HEIGHT = 0f;

    private static float computeBlendedSurfaceY(int wx, int wz, List<StructureStart> starts) {
        float naturalY = computeRawSurfaceY(wx, wz);
        if (starts.isEmpty()) return naturalY;

        float newHeight = naturalY;
        float bestInfluence = 0f;

        outer:
        for (StructureStart start : starts) {
            Structure structure = start.getStructure();
            if (structure.terrainAdaptation() != TerrainAdjustment.BEARD_BOX) continue;

            for (StructurePiece piece : start.getPieces()) {
                if (!(piece instanceof PoolElementStructurePiece pep)) continue;
                if (pep.getElement().getProjection() != StructureTemplatePool.Projection.RIGID) continue;

                BoundingBox box = piece.getBoundingBox();
                float floorY = box.minY() - STRUCTURE_ADAPT_DIRT_HEIGHT
                        + (pep.getElement().toString().contains("wolfswood_center") ? 2 : 0);

                int minX = box.minX(), maxX = box.maxX();
                int minZ = box.minZ(), maxZ = box.maxZ();

                // quick reject: outside the margin-expanded box entirely
                if (wx < minX - STRUCTURE_ADAPT_MARGIN - 1 || wx > maxX + STRUCTURE_ADAPT_MARGIN + 1
                        || wz < minZ - STRUCTURE_ADAPT_MARGIN - 1 || wz > maxZ + STRUCTURE_ADAPT_MARGIN + 1) {
                    continue;
                }

                if (wx >= minX && wx <= maxX && wz >= minZ && wz <= maxZ) {
                    // directly under the piece's footprint: fully flatten to its floor
                    bestInfluence = 1.0f;
                    newHeight = floorY;
                    break outer;
                } else {
                    // within the margin outside the footprint: fade toward the floor by distance to the nearest edge
                    double dx = Math.max(0, Math.max(minX - wx, wx - maxX));
                    double dz = Math.max(0, Math.max(minZ - wz, wz - maxZ));
                    float distanceToEdge = (float) Math.sqrt(dx * dx + dz * dz);

                    float influence = 1.0f - Math.min(1.0f, distanceToEdge / STRUCTURE_ADAPT_MARGIN);
                    if (influence > bestInfluence) {
                        bestInfluence = influence;
                        newHeight = Mth.lerp(influence, naturalY, floorY);
                    }
                }
            }
        }
        return newHeight;
    }

    static float bicubicBspline(float[] grid, float fx, float fz) {
        float r0 = cubicBspline1D(grid[0],  grid[1],  grid[2],  grid[3],  fx);
        float r1 = cubicBspline1D(grid[4],  grid[5],  grid[6],  grid[7],  fx);
        float r2 = cubicBspline1D(grid[8],  grid[9],  grid[10], grid[11], fx);
        float r3 = cubicBspline1D(grid[12], grid[13], grid[14], grid[15], fx);
        return cubicBspline1D(r0, r1, r2, r3, fz);
    }

    private static float cubicBspline1D(float p0, float p1, float p2, float p3, float t) {
        float t2 = t * t;
        float t3 = t2 * t;
        return (1f / 6f) * (
                (-p0 + 3f * p1 - 3f * p2 + p3) * t3
                        + ( 3f * p0 - 6f * p1 + 3f * p2)  * t2
                        + (-3f * p0              + 3f * p2)  * t
                        + (       p0 + 4f * p1  +       p2)
        );
    }

    private static BiomeTerrainParams.Params paramsAt(int px, int pz) {
        if (px < 0 || pz < 0
                || px >= BiomemapLoader.getWidth()
                || pz >= BiomemapLoader.getHeight()) {
            return BiomeTerrainParams.FALLBACK;
        }
        return BiomeTerrainParams.forColor(BiomemapLoader.getRawPixel(px, pz));
    }

    @Override
    public int getBaseHeight(int x, int z, Heightmap.@NotNull Types type,
                             @NotNull LevelHeightAccessor level,
                             @NotNull RandomState random) {
        // Vanilla contract: getBaseHeight returns the FIRST FREE y (top solid block + 1), not the top
        // solid block itself. Jigsaw placement (getFirstFreeHeight) relies on this to put rigid pieces'
        // jigsaw-aligned layer on the ground surface. Returning the top solid y made every rigid
        // building spawn one block too low.
        int surface = computeSurfaceY(x, z);

        if (type == Heightmap.Types.WORLD_SURFACE || type == Heightmap.Types.WORLD_SURFACE_WG) {
            int sea = getSeaLevel();
            if (surface < sea) return sea + 1;
        }
        return surface + 1;
    }

    @Override
    public @NotNull NoiseColumn getBaseColumn(int x, int z,
                                              @NotNull LevelHeightAccessor level,
                                              @NotNull RandomState random) {
        int minY    = level.getMinY();
        int surface = computeSurfaceY(x, z);
        int sea     = getSeaLevel();

        BlockState[] states = new BlockState[level.getHeight()];
        for (int i = 0; i < states.length; i++) {
            int y = minY + i;
            states[i] = y <= surface ? Blocks.STONE.defaultBlockState()
                    : y <= sea       ? settings.value().defaultFluid()
                    : Blocks.AIR.defaultBlockState();
        }
        return new NoiseColumn(minY, states);
    }

    @Override
    public void applyCarvers(@NotNull WorldGenRegion region, long seed,
                             @NotNull RandomState random,
                             @NotNull BiomeManager biomeManager,
                             @NotNull StructureManager structures,
                             @NotNull ChunkAccess chunk) {
        NoiseSettings ns = settings.value().noiseSettings();
        int minY = ns.minY();
        int maxY = minY + ns.height();
        int sea  = getSeaLevel();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        // Remember where the real terrain top is in every column BEFORE carving. fillFromNoise only ever
        // places stone below it and water/air above it, so anything that turns up as water underneath it
        // after carving came from the carver's aquifer.
        int[] floor = new int[256];
        for (int lx = 0; lx < 16; lx++) {
            for (int lz = 0; lz < 16; lz++) {
                int y = maxY - 1;
                while (y >= minY) {
                    BlockState st = chunk.getBlockState(pos.set(lx, y, lz));
                    if (!st.isAir() && st.getFluidState().isEmpty()) break;
                    y--;
                }
                floor[(lz << 4) | lx] = y;
            }
        }

        vanilla.applyCarvers(region, seed, random, biomeManager, structures, chunk);

        // Vanilla's aquifer decides cave fluid from the vanilla noise router's own idea of where the
        // surface is, which has nothing to do with our custom heightmap terrain. So it thinks big chunks
        // of our land are open sky/sea and floods every carved cave below sea level. Fix it up here:
        //  - carved cells are dry (air), and
        //  - the only water kept is a vertical shaft straight down from an open seabed/riverbed/lakebed,
        //    so a cave that breaks through the floor of a body of water doesn't leave air pockets under it.
        // Lava (carver lava at the bottom, aquifer lava pockets) is left alone.
        BlockState water = Blocks.WATER.defaultBlockState();
        BlockState air   = Blocks.AIR.defaultBlockState();
        for (int lx = 0; lx < 16; lx++) {
            for (int lz = 0; lz < 16; lz++) {
                int top = floor[(lz << 4) | lx];
                if (top < minY) continue;

                boolean wet = top < sea;
                for (int y = top; y >= minY; y--) {
                    pos.set(lx, y, lz);
                    BlockState st = chunk.getBlockState(pos);
                    boolean isWater = st.is(Blocks.WATER);
                    if (!isWater && !st.isAir()) {   // solid rock or lava: ends any flooded shaft
                        wet = false;
                        continue;
                    }
                    if (wet) {
                        if (!isWater) chunk.setBlockState(pos, water, 3);
                        chunk.markPosForPostprocessing(pos);
                    } else if (isWater) {
                        chunk.setBlockState(pos, air, 3);
                    }
                }
            }
        }
    }

    @Override
    public void spawnOriginalMobs(@NotNull WorldGenRegion region) {
        ChunkPos pos = region.getCenter();
        Holder<Biome> b = region.getBiome(
                pos.getWorldPosition().atY(region.getMaxY() - 1));
        WorldgenRandom rand = new WorldgenRandom(RandomSource.create());
        rand.setDecorationSeed(region.getSeed(),
                pos.getMinBlockX(), pos.getMinBlockZ());
        NaturalSpawner.spawnMobsForChunkGeneration(region, b, pos, rand);
    }

    @Override public int getSeaLevel() { return SEA_LEVEL; }
    @Override public int getMinY()     { return settings.value().noiseSettings().minY(); }
    @Override public int getGenDepth() { return settings.value().noiseSettings().height(); }

    @Override
    public void addDebugScreenInfo(java.util.List<String> info,
                                   RandomState random, BlockPos pos) {
        if (!BiomemapLoader.isLoaded()) return;

        float cx = pos.getX() / (float) BiomemapLoader.MAP_SCALE
                + BiomemapLoader.getWidth()  * 0.5f;
        float cz = pos.getZ() / (float) BiomemapLoader.MAP_SCALE
                + BiomemapLoader.getHeight() * 0.5f;
        int px = Math.round(cx);
        int pz = Math.round(cz);

        BiomeTerrainParams.Params p =
                BiomeTerrainParams.forColor(BiomemapLoader.getRawPixel(px, pz));
        float rawY  = computeRawSurfaceY(pos.getX(), pos.getZ());
        int   surfY = Mth.floor(rawY);

        info.add(String.format(
                "[GoT] Y=%d  raw=%.1f  nearestPixelBase=%.0f  px=(%d,%d)",
                surfY, rawY, p.baseHeight(), px, pz));
        info.add("[GoT] " + SlopeSurfaceResolver.debugInfo(p.biomeId(), pos.getX(), pos.getZ()));
    }

    public static double computeTerrainNoise(double x, double z) {
        // Base shape — large smooth hills
        double base       = simplexEval(noisePerm,           x / BASE_NOISE_SCALE_X,       z / BASE_NOISE_SCALE_Z);
        // Detail layer — smaller rolling ridges, weighted down
        double detail      = simplexEval(noisePermDetail,     x / DETAIL_SCALE_X,           z / DETAIL_SCALE_Z);
        // Third hill layer — even smaller rolling hills, blended in as real shape
        double fineDetail  = simplexEval(noisePermFineDetail, x / FINE_DETAIL_SCALE_X,      z / FINE_DETAIL_SCALE_Z);

        double sum = base + detail * DETAIL_WEIGHT + fineDetail * FINE_DETAIL_WEIGHT;
        return sum / (1.0 + DETAIL_WEIGHT + FINE_DETAIL_WEIGHT);
    }

    public static double computeDesertNoise(double x, double z) {
        double base      = simplexEval(noisePerm,           x / DESERT_BASE_SCALE_X,   z / DESERT_BASE_SCALE_Z);
        double detail    = simplexEval(noisePermDetail,     x / DESERT_DETAIL_SCALE_X, z / DESERT_DETAIL_SCALE_Z);
        double fineDetail = simplexEval(noisePermFineDetail, x / DESERT_FINE_SCALE_X,   z / DESERT_FINE_SCALE_Z);

        double sum = base + detail * DESERT_DETAIL_WEIGHT + fineDetail * DESERT_FINE_WEIGHT;
        return sum / (1.0 + DESERT_DETAIL_WEIGHT + DESERT_FINE_WEIGHT);
    }

    public static double computeCoastNoise(double x, double z) {
        double base       = simplexEval(noisePerm,           x / COAST_BASE_SCALE,   z / COAST_BASE_SCALE);
        double detail     = simplexEval(noisePermDetail,     x / COAST_DETAIL_SCALE, z / COAST_DETAIL_SCALE);
        double fineDetail = simplexEval(noisePermFineDetail, x / COAST_FINE_SCALE,   z / COAST_FINE_SCALE);

        double sum = base + detail * COAST_DETAIL_WEIGHT + fineDetail * COAST_FINE_WEIGHT;
        return sum / (1.0 + COAST_DETAIL_WEIGHT + COAST_FINE_WEIGHT);
    }

    public static double computeTerrainNoiseAtWorldPos(double worldX, double worldZ) {
        return computeTerrainNoise(noiseOffX + worldX, noiseOffZ + worldZ);
    }

    private static short[] buildPerm(long seed) {
        short[] p = new short[256];
        for (short i = 0; i < 256; i++) p[i] = i;
        long rng = seed ^ 0x6C62272E07BB0142L;
        for (int i = 255; i > 0; i--) {
            rng = rng * 6364136223846793005L + 1442695040888963407L;
            int j = (int) ((rng >>> 33) % (i + 1));
            short tmp = p[i]; p[i] = p[j]; p[j] = tmp;
        }
        short[] perm = new short[512];
        for (int i = 0; i < 512; i++) perm[i] = p[i & 255];
        return perm;
    }

    private static double simplexEval(short[] perm, double xin, double yin) {
        double s  = (xin + yin) * F2;
        int i     = (int) Math.floor(xin + s);
        int j     = (int) Math.floor(yin + s);
        double t  = (i + j) * G2;
        double x0 = xin - (i - t), y0 = yin - (j - t);
        int i1 = x0 > y0 ? 1 : 0, j1 = x0 > y0 ? 0 : 1;
        double x1 = x0 - i1 + G2,        y1 = y0 - j1 + G2;
        double x2 = x0 - 1.0 + 2.0 * G2, y2 = y0 - 1.0 + 2.0 * G2;
        int gi0 = perm[(i      + perm[ j      & 255]) & 255] & 7;
        int gi1 = perm[(i + i1 + perm[(j + j1) & 255]) & 255] & 7;
        int gi2 = perm[(i + 1  + perm[(j + 1)  & 255]) & 255] & 7;
        double n0 = 0, n1 = 0, n2 = 0;
        double t0 = 0.5 - x0*x0 - y0*y0; if (t0 > 0) { t0*=t0; n0 = t0*t0*(GRAD2[gi0][0]*x0 + GRAD2[gi0][1]*y0); }
        double t1 = 0.5 - x1*x1 - y1*y1; if (t1 > 0) { t1*=t1; n1 = t1*t1*(GRAD2[gi1][0]*x1 + GRAD2[gi1][1]*y1); }
        double t2 = 0.5 - x2*x2 - y2*y2; if (t2 > 0) { t2*=t2; n2 = t2*t2*(GRAD2[gi2][0]*x2 + GRAD2[gi2][1]*y2); }
        return 70.0 * (n0 + n1 + n2);
    }

}