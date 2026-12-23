package net.got.event.entity.npc.smallfolk;

import net.minecraft.util.RandomSource;

/**
 * All Free Folk subcultures referenced in {@code Factions} plus the generic Wildling Raider.
 * One {@code FreefolkEntity} type and one spawn egg represent every entry here.
 */
public enum FreefolkSubculture {

    WILDLING_RAIDER("freefolk",       "Wildling Raider"),
    THENN          ("thenn",          "Thenn"),
    HORNFOOT       ("hornfoot",       "Hornfoot"),
    FROZEN_SHORE   ("frozen_shore",   "Frozen Shore Raider"),
    ICE_RIVER_CLAN ("ice_river_clan", "Ice-River Clansman"),
    NIGHTRUNNER    ("nightrunners",   "Nightrunner"),
    CAVE_DWELLER   ("cave_dwellers",  "Cave Dweller"),
    SKAGOS         ("skagos",         "Skagosi");

    public static final String NBT_KEY = "Subculture";

    public final String id;
    public final String label;

    FreefolkSubculture(String id, String label) {
        this.id = id;
        this.label = label;
    }

    public static FreefolkSubculture fromId(String id) {
        if (id == null || id.isEmpty()) return WILDLING_RAIDER;
        for (FreefolkSubculture s : values()) {
            if (s.id.equals(id)) return s;
        }
        return WILDLING_RAIDER;
    }

    public static boolean isValid(String id) {
        if (id == null || id.isEmpty()) return false;
        for (FreefolkSubculture s : values()) {
            if (s.id.equals(id)) return true;
        }
        return false;
    }

    public static boolean isFreefolkRegion(String region) {
        return isValid(region);
    }

    public static FreefolkSubculture random(RandomSource rand) {
        FreefolkSubculture[] all = values();
        return all[rand.nextInt(all.length)];
    }
}
