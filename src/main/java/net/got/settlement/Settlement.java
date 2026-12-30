package net.got.settlement;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.got.block.CarpentryBenchBlock;
import net.got.block.ForgeBlock;
import net.got.event.entity.npc.data.NpcOccupation;
import net.got.event.entity.npc.smallfolk.SmallfolkEntity;
import net.got.init.ModBlocks;
import net.got.init.ModEntities;
import net.got.network.SettlementInfoPayload;
import net.got.sign.TradeSign;
import net.got.sign.TradeSignAttachments;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.HangingSignBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/** Homes, workshops and settlers around a charter. */
public final class Settlement {

    static final int INTERVAL = 100;                  // ticks between checks
    private static final int ARRIVAL_EVERY = 12;      // checks between arrivals (one minute)
    private static final int RANGE = 64;
    private static final int VILLAGE_WORKSHOPS = 2;
    private static final int TOWN_WORKSHOPS = 4;

    private static final String CHARTER = "got_charter";
    private static final String BED = "got_bed";
    private static final String STATION = "got_station";

    record Workshop(BlockPos station, NpcOccupation job) {}

    record Scan(List<BlockPos> homes, List<Workshop> workshops, boolean complete, int noRoof, int noDoor) {}

    private static final int RESIDENTS_PER_HOME = 2;

    /** Groups beds into houses: beds you can walk between without passing a door share one. */
    private static List<List<BlockPos>> houses(ServerLevel level, List<BlockPos> beds) {
        List<List<BlockPos>> houses = new ArrayList<>();
        Set<BlockPos> grouped = new HashSet<>();
        for (BlockPos start : beds) {
            if (grouped.contains(start)) continue;
            Set<BlockPos> seen = new HashSet<>();
            List<BlockPos> queue = new ArrayList<>();
            seen.add(start);
            queue.add(start);
            for (int i = 0; i < queue.size() && queue.size() < 1500; i++) {
                for (Direction direction : Direction.values()) {
                    BlockPos next = queue.get(i).relative(direction);
                    if (Math.abs(next.getX() - start.getX()) > 12 || Math.abs(next.getZ() - start.getZ()) > 12
                            || Math.abs(next.getY() - start.getY()) > 6 || !seen.add(next)) continue;
                    BlockState state = level.getBlockState(next);
                    boolean open = state.getBlock() instanceof BedBlock || state.getBlock() instanceof LadderBlock
                            || !(state.getBlock() instanceof DoorBlock) && state.getCollisionShape(level, next).isEmpty();
                    if (open && hasRoof(level, next)) queue.add(next);
                }
            }
            List<BlockPos> house = beds.stream().filter(b -> !grouped.contains(b) && queue.contains(b)).toList();
            grouped.addAll(house);
            houses.add(house);
        }
        return houses;
    }

    /** The settlers who sleep in this house. */
    private static List<SmallfolkEntity> residents(List<SmallfolkEntity> settlers, List<BlockPos> house) {
        return settlers.stream().filter(n -> n.getPersistentData().contains(BED)
                && house.contains(BlockPos.of(n.getPersistentData().getLongOr(BED, 0L)))).toList();
    }

    /** A man and a woman sharing a home. */
    private static boolean isFamily(List<SmallfolkEntity> residents) {
        return residents.stream().anyMatch(SmallfolkEntity::isMale)
                && residents.stream().anyMatch(n -> !n.isMale());
    }

    static Scan scan(ServerLevel level, BlockPos charter) {
        List<BlockPos> homes = new ArrayList<>();
        List<Workshop> workshops = new ArrayList<>();
        Set<BlockPos> stations = new HashSet<>();
        boolean complete = true;
        int noRoof = 0;
        int noDoor = 0;

        for (int cx = SectionPos.blockToSectionCoord(charter.getX() - RANGE);
             cx <= SectionPos.blockToSectionCoord(charter.getX() + RANGE); cx++) {
            for (int cz = SectionPos.blockToSectionCoord(charter.getZ() - RANGE);
                 cz <= SectionPos.blockToSectionCoord(charter.getZ() + RANGE); cz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) {
                    complete = false;
                    continue;
                }
                // Workshops: painted hanging signs next to their work block.
                for (BlockEntity be : new ArrayList<>(chunk.getBlockEntities().values())) {
                    if (!(be instanceof HangingSignBlockEntity sign) || !sign.hasData(TradeSignAttachments.EMBLEM)
                            || !inRange(charter, sign.getBlockPos())) continue;
                    TradeSign trade = sign.getData(TradeSignAttachments.EMBLEM);
                    for (BlockPos p : BlockPos.betweenClosed(sign.getBlockPos().offset(-4, -4, -4),
                            sign.getBlockPos().offset(4, 4, 4))) {
                        if (isStation(level.getBlockState(p), trade) && !stations.contains(p)
                                && !(trade == TradeSign.ALEHOUSE && besides(level, p, Blocks.COMPOSTER))) {
                            stations.add(p.immutable());
                            workshops.add(new Workshop(p.immutable(), jobFor(trade)));
                            break;
                        }
                    }
                }
                // Beds and farms: only search sections that actually hold a bed or composter.
                LevelChunkSection[] sections = chunk.getSections();
                for (int i = 0; i < sections.length; i++) {
                    int baseY = SectionPos.sectionToBlockCoord(level.getSectionYFromSectionIndex(i));
                    if (baseY > charter.getY() + RANGE || baseY + 15 < charter.getY() - RANGE
                            || !sections[i].maybeHas(s -> s.getBlock() instanceof BedBlock || s.is(Blocks.COMPOSTER))) {
                        continue;
                    }
                    for (int x = 0; x < 16; x++) {
                        for (int y = 0; y < 16; y++) {
                            for (int z = 0; z < 16; z++) {
                                BlockState state = sections[i].getBlockState(x, y, z);
                                boolean bed = state.getBlock() instanceof BedBlock
                                        && state.getValue(BedBlock.PART) == BedPart.HEAD;
                                if (!bed && !state.is(Blocks.COMPOSTER)) continue;
                                BlockPos p = new BlockPos(SectionPos.sectionToBlockCoord(cx) + x, baseY + y,
                                        SectionPos.sectionToBlockCoord(cz) + z);
                                if (!inRange(charter, p)) continue;
                                if (bed) {
                                    if (!hasRoof(level, p)) noRoof++;
                                    else if (!hasDoor(level, p)) noDoor++;
                                    else homes.add(p);
                                }
                                if (!bed && besides(level, p, Blocks.BARREL)) workshops.add(new Workshop(p, NpcOccupation.FARMER));
                            }
                        }
                    }
                }
            }
        }
        return new Scan(homes, workshops, complete, noRoof, noDoor);
    }

    static void update(ServerLevel level, BlockPos charter) {
        // Only act while someone is around and everything is loaded, or settlers could be counted twice.
        if (!level.hasNearbyAlivePlayer(charter.getX(), charter.getY(), charter.getZ(), 48)) return;
        Scan scan = scan(level, charter);
        if (!scan.complete()) return;

        adopt(level, charter, scan);
        List<SmallfolkEntity> all = settlers(level, charter);
        List<SmallfolkEntity> ours = new ArrayList<>(all.stream().filter(n -> belongs(n, charter)).toList());
        Set<Long> takenBeds = new HashSet<>();
        Set<Long> takenStations = new HashSet<>();
        for (SmallfolkEntity npc : all) {
            takenBeds.add(npc.getPersistentData().getLongOr(BED, 0L));
            if (npc.getPersistentData().contains(STATION)) {
                takenStations.add(npc.getPersistentData().getLongOr(STATION, 0L));
            }
        }

        boolean arrivalDue = ours.isEmpty() || (level.getGameTime() / INTERVAL) % ARRIVAL_EVERY == 0;
        if (arrivalDue) {
            for (List<BlockPos> house : houses(level, scan.homes())) {
                List<SmallfolkEntity> living = residents(all, house);
                if (living.size() >= RESIDENTS_PER_HOME) continue;
                BlockPos bed = house.stream().filter(b -> !takenBeds.contains(b.asLong())).findFirst().orElse(null);
                if (bed == null) continue;
                // A man moves into an empty house; whoever joins is the opposite of who is there.
                boolean male = living.isEmpty() || !living.get(0).isMale();
                SmallfolkEntity npc = arrive(level, charter, bed, male);
                if (npc == null) continue;
                ours.add(npc);
                boolean family = !living.isEmpty() && living.get(0).isMale() != npc.isMale();
                announce(level, charter, family
                        ? "A new family has formed: " + living.get(0).getTitledName() + " and " + npc.getTitledName() + "."
                        : npc.getTitledName() + " has arrived, looking for work.");
                break;
            }
        }

        // Jobless settlers take empty workshops.
        for (Workshop shop : scan.workshops()) {
            if (takenStations.contains(shop.station().asLong())) continue;
            // An adopted local who already has this trade keeps it and takes the workshop.
            SmallfolkEntity npc = unplaced(ours, shop.job());
            boolean newHire = npc == null;
            if (newHire) npc = jobless(ours, shop.job().maleOnly, shop.station());
            if (npc == null) continue;
            if (newHire) npc.setOccupation(shop.job());
            npc.getPersistentData().putLong(STATION, shop.station().asLong());
            employ(npc, shop.station());
            if (newHire) announce(level, charter, npc.getTitledName() + " has taken up work.");
        }

        if (rank(ours) == 3) promote(level, charter, ours);
    }

    /** The charter claims the place: unclaimed villagers in range become its settlers. */
    private static void adopt(ServerLevel level, BlockPos charter, Scan scan) {
        List<SmallfolkEntity> locals = level.getEntitiesOfClass(SmallfolkEntity.class,
                new AABB(charter).inflate(RANGE), n -> n.isAlive() && !n.isChild() && n.isCivilian()
                        && !n.getPersistentData().contains(CHARTER));
        if (locals.isEmpty()) return;

        Set<Long> takenBeds = new HashSet<>();
        for (SmallfolkEntity npc : settlers(level, charter)) {
            if (npc.getPersistentData().contains(BED)) takenBeds.add(npc.getPersistentData().getLongOr(BED, 0L));
        }
        List<List<BlockPos>> houses = houses(level, scan.homes());
        for (SmallfolkEntity npc : locals) {
            npc.getPersistentData().putLong(CHARTER, charter.asLong());
            npc.setPersistenceRequired();
            // Give them the nearest free bed to where they already live, so newcomers don't take it.
            BlockPos home = npc.getHome() != null ? npc.getHome() : npc.blockPosition();
            BlockPos best = null;
            for (BlockPos bed : scan.homes()) {
                boolean full = houses.stream().anyMatch(h -> h.contains(bed)
                        && h.stream().filter(b -> takenBeds.contains(b.asLong())).count() >= RESIDENTS_PER_HOME);
                if (!full && !takenBeds.contains(bed.asLong()) && bed.closerThan(home, 16)
                        && (best == null || bed.distSqr(home) < best.distSqr(home))) {
                    best = bed;
                }
            }
            if (best != null) {
                npc.getPersistentData().putLong(BED, best.asLong());
                takenBeds.add(best.asLong());
            }
        }
        announce(level, charter, locals.size() == 1 ? "A local has accepted your charter."
                : locals.size() + " locals have accepted your charter.");
    }

    private static @Nullable SmallfolkEntity unplaced(List<SmallfolkEntity> ours, NpcOccupation job) {
        for (SmallfolkEntity npc : ours) {
            boolean sameTrade = npc.getOccupation() == job
                    || job == NpcOccupation.FARMER && npc.getOccupation() == NpcOccupation.CROFTER
                    || job == NpcOccupation.SMITH && npc.getOccupation() == NpcOccupation.MASTER_ARMORER;
            if (sameTrade && !npc.getPersistentData().contains(STATION)) return npc;
        }
        return null;
    }

    /** In a town the smith becomes master armorer, and a jobless man becomes his apprentice. */
    private static void promote(ServerLevel level, BlockPos charter, List<SmallfolkEntity> ours) {
        SmallfolkEntity master = null;
        for (SmallfolkEntity npc : ours) {
            if (npc.getOccupation() == NpcOccupation.MASTER_ARMORER) master = npc;
        }
        if (master == null) {
            for (SmallfolkEntity npc : ours) {
                if (npc.getOccupation() != NpcOccupation.SMITH) continue;
                npc.setOccupation(NpcOccupation.MASTER_ARMORER);
                announce(level, charter, npc.getTitledName() + " has earned the rank of master.");
                master = npc;
                break;
            }
        }
        if (master == null || master.getHome() == null
                || ours.stream().anyMatch(n -> n.getOccupation() == NpcOccupation.APPRENTICE)) return;
        SmallfolkEntity apprentice = jobless(ours, true, master.getHome());
        if (apprentice == null) return;
        apprentice.setOccupation(NpcOccupation.APPRENTICE);
        employ(apprentice, master.getHome());
        announce(level, charter, apprentice.getTitledName() + " is now the master's apprentice.");
    }

    static void sendInfo(ServerLevel level, BlockPos charter, ServerPlayer player) {
        Scan scan = scan(level, charter);
        List<SmallfolkEntity> ours = settlers(level, charter).stream().filter(n -> belongs(n, charter)).toList();

        List<List<BlockPos>> houses = houses(level, scan.homes());
        int beds = houses.stream().mapToInt(h -> Math.min(h.size(), RESIDENTS_PER_HOME)).sum();
        int families = (int) houses.stream().filter(h -> isFamily(residents(ours, h))).count();

        Map<NpcOccupation, int[]> counts = new LinkedHashMap<>();   // {staffed, built}
        for (Workshop shop : scan.workshops()) {
            int[] c = counts.computeIfAbsent(shop.job(), k -> new int[2]);
            c[1]++;
            if (ours.stream().anyMatch(n -> n.getPersistentData().getLongOr(STATION, 0L) == shop.station().asLong())) {
                c[0]++;
            }
        }
        StringBuilder lines = new StringBuilder();
        counts.forEach((job, c) -> lines.append(job.label).append(": ").append(c[0]).append('/').append(c[1]).append('\n'));

        int jobless = (int) ours.stream().filter(n -> n.getOccupation() == NpcOccupation.NONE).count();
        String rank = switch (rank(ours)) { case 3 -> "Town"; case 2 -> "Village"; default -> "Hamlet"; };
        PacketDistributor.sendToPlayer(player, new SettlementInfoPayload(
                charter, ours.size(), jobless, houses.size(), beds, families, scan.noRoof(), scan.noDoor(),
                rank, lines.toString()));
    }

    /** For the screen's Refresh button: the position comes from the client, so check it. */
    public static void refresh(ServerPlayer player, BlockPos pos) {
        ServerLevel level = (ServerLevel) player.level();
        if (player.blockPosition().closerThan(pos, 10) && level.hasChunkAt(pos)
                && level.getBlockState(pos).getBlock() instanceof SettlementCharterBlock) {
            sendInfo(level, pos, player);
        }
    }

    private static int rank(List<SmallfolkEntity> ours) {
        long staffed = ours.stream().filter(n -> n.getOccupation() != NpcOccupation.NONE
                && n.getOccupation() != NpcOccupation.APPRENTICE).count();
        return staffed >= TOWN_WORKSHOPS ? 3 : staffed >= VILLAGE_WORKSHOPS ? 2 : 1;
    }

    private static List<SmallfolkEntity> settlers(ServerLevel level, BlockPos charter) {
        return level.getEntitiesOfClass(SmallfolkEntity.class, new AABB(charter).inflate(RANGE + 32),
                n -> n.isAlive() && !n.isChild() && n.getPersistentData().contains(CHARTER));
    }

    private static boolean belongs(SmallfolkEntity npc, BlockPos charter) {
        return npc.getPersistentData().getLongOr(CHARTER, 0L) == charter.asLong();
    }

    private static @Nullable SmallfolkEntity jobless(List<SmallfolkEntity> ours, boolean needsMan, BlockPos near) {
        SmallfolkEntity best = null;
        double bestDistance = Double.MAX_VALUE;
        for (SmallfolkEntity npc : ours) {
            if (npc.getOccupation() != NpcOccupation.NONE || needsMan && !npc.isMale()) continue;
            BlockPos lives = npc.getPersistentData().contains(BED)
                    ? BlockPos.of(npc.getPersistentData().getLongOr(BED, 0L)) : npc.blockPosition();
            double distance = lives.distSqr(near);
            if (distance < bestDistance) {
                best = npc;
                bestDistance = distance;
            }
        }
        return best;
    }

    private static void employ(SmallfolkEntity npc, BlockPos workplace) {
        npc.setHome(workplace);
        npc.getNavigation().moveTo(workplace.getX() + 0.5, workplace.getY(), workplace.getZ() + 0.5, 1.0);
    }

    private static @Nullable SmallfolkEntity arrive(ServerLevel level, BlockPos charter, BlockPos bed, boolean male) {
        BlockPos spot = null;
        for (BlockPos p : BlockPos.betweenClosed(bed.offset(-2, 0, -2), bed.offset(2, 0, 2))) {
            if (level.getBlockState(p).getCollisionShape(level, p).isEmpty()
                    && level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty()
                    && level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP)) {
                spot = p.immutable();
                break;
            }
        }
        if (spot == null) return null;

        SmallfolkEntity npc = ModEntities.NORTHMAN.get().create(level, EntitySpawnReason.STRUCTURE);
        if (npc == null) return null;
        npc.snapTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, 0.0F, 0.0F);
        npc.finalizeSpawn(level, level.getCurrentDifficultyAt(spot), EntitySpawnReason.STRUCTURE,
                SmallfolkEntity.RoleSpawnData.familyMember(NpcOccupation.NONE, male, false));
        npc.getPersistentData().putLong(CHARTER, charter.asLong());
        npc.getPersistentData().putLong(BED, bed.asLong());
        npc.setHome(bed);
        npc.setPersistenceRequired();
        level.addFreshEntity(npc);
        return npc;
    }

    private static boolean inRange(BlockPos charter, BlockPos p) {
        return Math.abs(p.getX() - charter.getX()) <= RANGE && Math.abs(p.getY() - charter.getY()) <= RANGE
                && Math.abs(p.getZ() - charter.getZ()) <= RANGE;
    }

    /** Any solid block overhead, high enough for a tall hall. Leaves don't count. */
    private static boolean hasRoof(ServerLevel level, BlockPos bed) {
        for (int up = 1; up <= 16; up++) {
            BlockPos p = bed.above(up);
            BlockState state = level.getBlockState(p);
            if (!state.is(BlockTags.LEAVES) && !state.getCollisionShape(level, p).isEmpty()) return true;
        }
        return false;
    }

    private static boolean hasDoor(ServerLevel level, BlockPos bed) {
        for (BlockPos p : BlockPos.betweenClosed(bed.offset(-12, -3, -12), bed.offset(12, 3, 12))) {
            if (level.getBlockState(p).getBlock() instanceof DoorBlock) return true;
        }
        return false;
    }

    private static boolean besides(ServerLevel level, BlockPos pos, Block block) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (level.getBlockState(pos.relative(side)).is(block)) return true;
        }
        return false;
    }

    private static boolean isStation(BlockState state, TradeSign trade) {
        return switch (trade) {
            case SMITH     -> state.getBlock() instanceof ForgeBlock;
            case BAKER     -> state.is(ModBlocks.OVEN.get());
            case CARPENTER -> state.getBlock() instanceof CarpentryBenchBlock;
            case BOWYER    -> state.is(ModBlocks.BOWYER_BENCH.get());
            case FLETCHER  -> state.is(Blocks.FLETCHING_TABLE);
            case BUTCHER   -> state.is(Blocks.SMOKER);
            case MASON     -> state.is(Blocks.STONECUTTER);
            case ALEHOUSE  -> state.is(Blocks.BARREL);
        };
    }

    private static NpcOccupation jobFor(TradeSign trade) {
        return switch (trade) {
            case SMITH     -> NpcOccupation.SMITH;
            case BAKER     -> NpcOccupation.BAKER;
            case CARPENTER -> NpcOccupation.CARPENTER;
            case BOWYER    -> NpcOccupation.BOWYER;
            case FLETCHER  -> NpcOccupation.FLETCHER;
            case BUTCHER   -> NpcOccupation.BUTCHER;
            case MASON     -> NpcOccupation.MASON;
            case ALEHOUSE  -> NpcOccupation.BARKEEP;
        };
    }

    private static void announce(ServerLevel level, BlockPos pos, String message) {
        for (ServerPlayer player : level.players()) {
            if (player.blockPosition().closerThan(pos, RANGE)) player.sendSystemMessage(Component.literal(message));
        }
    }

    private Settlement() {}
}
