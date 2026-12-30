package net.got.worldgen;

import net.got.event.entity.npc.data.NpcOccupation;
import net.got.event.entity.npc.smallfolk.SmallfolkEntity;
import net.got.init.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Globalized structure-piece NPC spawner. Matches jigsaw template names across all regions
 * by role keyword and automatically locates valid standing spots inside the placed piece.
 */
public final class StructureNpcSpawner {

    private record RoleEntry(@Nullable NpcOccupation occupation, boolean beggar, boolean terrainMatching, float chance,
                             @Nullable Boolean male, boolean child) {
        static RoleEntry indoor(NpcOccupation occupation) {
            return new RoleEntry(occupation, false, false, 1.0F, null, false);
        }

        static RoleEntry field(NpcOccupation occupation) {
            return new RoleEntry(occupation, false, true, 1.0F, null, false);
        }

        static RoleEntry beggar(float chance) {
            return new RoleEntry(null, true, true, chance, null, false);
        }
    }

    /** The farmstead household: father, mother and 1-3 children. */
    private static List<RoleEntry> family(RandomSource random) {
        List<RoleEntry> family = new ArrayList<>();
        family.add(new RoleEntry(NpcOccupation.FARMER, false, false, 1.0F, true, false));
        family.add(new RoleEntry(NpcOccupation.FARMHAND, false, false, 1.0F, false, false));
        int children = 1 + random.nextInt(3);
        for (int i = 0; i < children; i++) {
            family.add(new RoleEntry(NpcOccupation.NONE, false, false, 1.0F, random.nextBoolean(), true));
        }
        return family;
    }

    private record Rule(String keyword, List<RoleEntry> roles) {}

    private static final List<Rule> RULES = List.of(
            new Rule("alehouse",       List.of(RoleEntry.indoor(NpcOccupation.BARKEEP), RoleEntry.indoor(NpcOccupation.BREWER))),
            new Rule("tavern",         List.of(RoleEntry.indoor(NpcOccupation.BARKEEP), RoleEntry.indoor(NpcOccupation.BREWER))),
            new Rule("baker",          List.of(RoleEntry.indoor(NpcOccupation.BAKER))),
            new Rule("bowyer",         List.of(RoleEntry.indoor(NpcOccupation.BOWYER))),
            new Rule("carpenter",      List.of(RoleEntry.indoor(NpcOccupation.CARPENTER))),
            new Rule("fletcher",       List.of(RoleEntry.indoor(NpcOccupation.FLETCHER))),
            new Rule("butcher",        List.of(RoleEntry.indoor(NpcOccupation.BUTCHER))),
            new Rule("smithy",         List.of(RoleEntry.indoor(NpcOccupation.SMITH))),
            new Rule("blacksmith",     List.of(RoleEntry.indoor(NpcOccupation.SMITH))),
            new Rule("barn_farm",      List.of(RoleEntry.indoor(NpcOccupation.FARMER), RoleEntry.indoor(NpcOccupation.FARMHAND), RoleEntry.indoor(NpcOccupation.FARMHAND))),
            new Rule("farmhouse",      List.of(RoleEntry.indoor(NpcOccupation.CROFTER))),
            new Rule("crofter_house",  List.of(RoleEntry.indoor(NpcOccupation.CROFTER))),
            // The other hamlet houses hold jobless folk, free to take up a settlement's workshops.
            new Rule("hamlet/houses/north_small_house",       List.of(RoleEntry.indoor(NpcOccupation.NONE))),
            new Rule("hamlet/houses/barrowlands_small_house", List.of(RoleEntry.indoor(NpcOccupation.NONE))),
            new Rule("hamlet/houses/rills_small_house",       List.of(RoleEntry.indoor(NpcOccupation.NONE))),
            new Rule("fields/",        List.of(RoleEntry.field(NpcOccupation.FARMHAND))),
            new Rule("well_ring",      List.of(RoleEntry.beggar(1.0F), RoleEntry.beggar(1.0F))),
            new Rule("streets/",       List.of(RoleEntry.beggar(0.35F)))
    );

    private StructureNpcSpawner() {}

    public static void spawnForPiece(
            Identifier templateId,
            StructureTemplateManager templateManager,
            WorldGenLevel level,
            BlockPos offset,
            Rotation rotation,
            BoundingBox chunkBox,
            RandomSource random
    ) {
        String path = templateId.getPath();
        if (!path.contains("_hamlet/")) return;   // only hamlets are populated
        // The farmstead is home to one family, so its fields get no extra farmhands.
        if (path.startsWith("north_farmstead/fields/")) return;
        if (path.contains("_hamlet/streets/")) return;   // hamlet streets stay empty, as before
        // Seeded by position: place() runs once per chunk and every run must agree on the number of children.
        List<RoleEntry> roles = path.contains("farmstead_barn")
                ? family(RandomSource.create(level.getSeed() ^ offset.asLong()))
                : matchRoles(path);
        if (roles.isEmpty()) return;

        StructureTemplate template = templateManager.get(templateId).orElse(null);
        if (template == null) return;

        BoundingBox pieceBox = template.getBoundingBox(offset, rotation, BlockPos.ZERO, Mirror.NONE);
        int centerX = pieceBox.minX() + pieceBox.getXSpan() / 2;
        int centerZ = pieceBox.minZ() + pieceBox.getZSpan() / 2;

        for (int i = 0; i < roles.size(); i++) {
            RoleEntry entry = roles.get(i);
            if (entry.chance() < 1.0F && random.nextFloat() >= entry.chance()) {
                continue;
            }

            // Slight spread for multi-NPC pieces so characters don't spawn stacked together
            int spreadX = (i == 0) ? 0 : ((i % 2 == 1) ? -2 : 2);
            int spreadZ = (i <= 1) ? 0 : 2;
            int targetX = Math.clamp(centerX + spreadX, pieceBox.minX(), pieceBox.maxX());
            int targetZ = Math.clamp(centerZ + spreadZ, pieceBox.minZ(), pieceBox.maxZ());

            // Multi-chunk pieces execute place() per chunk; spawn each role once in its owning chunk
            if (targetX < chunkBox.minX() || targetX > chunkBox.maxX()
                    || targetZ < chunkBox.minZ() || targetZ > chunkBox.maxZ()) {
                continue;
            }

            BlockPos spawnPos = entry.terrainMatching()
                    ? findTerrainPos(level, targetX, targetZ)
                    : findIndoorPos(level, pieceBox, targetX, targetZ);
            if (spawnPos == null) continue;

            EntityType<? extends SmallfolkEntity> entityType = resolveSmallfolkType(templateId, level, spawnPos);
            SmallfolkEntity npc = entityType.create(level.getLevel(), EntitySpawnReason.STRUCTURE);
            if (npc == null) continue;

            float yaw = random.nextFloat() * 360.0F;
            npc.snapTo(spawnPos.getX() + 0.5, spawnPos.getY(), spawnPos.getZ() + 0.5, yaw, 0.0F);
            npc.setYBodyRot(yaw);
            npc.setYHeadRot(yaw);

            SmallfolkEntity.RoleSpawnData roleData = entry.beggar()
                    ? SmallfolkEntity.RoleSpawnData.beggar()
                    : entry.male() != null
                    ? SmallfolkEntity.RoleSpawnData.familyMember(entry.occupation(), entry.male(), entry.child())
                    : SmallfolkEntity.RoleSpawnData.occupation(entry.occupation());
            npc.finalizeSpawn(level, level.getCurrentDifficultyAt(spawnPos), EntitySpawnReason.STRUCTURE, roleData);
            // home = the middle of the piece it spawned in: it stays around it and goes back there to sleep
            npc.setHome(new BlockPos(centerX, spawnPos.getY(), centerZ));
            level.addFreshEntity(npc);
        }
    }

    private static List<RoleEntry> matchRoles(String path) {
        for (Rule rule : RULES) {
            if (path.contains(rule.keyword())) {
                return rule.roles();
            }
        }
        return List.of();
    }

    private static EntityType<? extends SmallfolkEntity> resolveSmallfolkType(
            Identifier templateId, WorldGenLevel level, BlockPos pos) {
        // Extend here when additional regional civilian entities are registered
        return ModEntities.NORTHMAN.get();
    }

    private static @Nullable BlockPos findIndoorPos(
            WorldGenLevel level, BoundingBox pieceBox, int targetX, int targetZ) {
        int minY = pieceBox.minY() + 1;
        int maxY = Math.min(pieceBox.maxY() - 1, pieceBox.minY() + 5);
        for (int radius = 0; radius <= 3; radius++) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != radius) continue;
                    int x = targetX + dx;
                    int z = targetZ + dz;
                    if (x < pieceBox.minX() || x > pieceBox.maxX()
                            || z < pieceBox.minZ() || z > pieceBox.maxZ()) {
                        continue;
                    }
                    for (int y = minY; y <= maxY; y++) {
                        BlockPos candidate = new BlockPos(x, y, z);
                        if (isValidStandingSpot(level, candidate)) {
                            return candidate;
                        }
                    }
                }
            }
        }
        return null;
    }

    private static @Nullable BlockPos findTerrainPos(WorldGenLevel level, int targetX, int targetZ) {
        int surfaceY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, targetX, targetZ);
        int topY = Math.min(level.getMaxY() - 2, surfaceY + 3);
        int minY = Math.max(level.getMinY() + 1, surfaceY - 12);
        for (int y = topY; y >= minY; y--) {
            BlockPos candidate = new BlockPos(targetX, y, targetZ);
            if (isValidStandingSpot(level, candidate)) {
                return candidate;
            }
        }
        return null;
    }

    private static boolean isValidStandingSpot(WorldGenLevel level, BlockPos pos) {
        BlockPos below = pos.below();
        BlockState belowState = level.getBlockState(below);
        if (belowState.getCollisionShape(level, below).isEmpty() || !level.getFluidState(below).isEmpty()) {
            return false;
        }
        BlockPos above = pos.above();
        return level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()
                && level.getFluidState(pos).isEmpty()
                && level.getBlockState(above).getCollisionShape(level, above).isEmpty()
                && level.getFluidState(above).isEmpty();
    }
}
