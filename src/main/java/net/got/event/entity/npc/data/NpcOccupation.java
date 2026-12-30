package net.got.event.entity.npc.data;

import net.minecraft.util.StringRepresentable;

public enum NpcOccupation implements StringRepresentable {

    NONE      ("none",       "None",      false),
    SMITH     ("smith",      "Smith",     true),
    MASTER_ARMORER("master_armorer", "Master Armorer", true),
    APPRENTICE("apprentice", "Apprentice", true),
    BOWYER    ("bowyer",     "Bowyer",    true),
    FLETCHER  ("fletcher",   "Fletcher",  true),
    CARPENTER ("carpenter",  "Carpenter", true),
    FARMER    ("farmer",     "Farmer",    true),
    FARMHAND  ("farmhand",   "Farmhand",  false),
    BARKEEP   ("barkeep",    "Barkeep",   false),
    MINER     ("miner",      "Miner",     true),
    FORESTER  ("forester",   "Forester",  true),
    MASON     ("mason",      "Mason",     true),
    BREWER    ("brewer",     "Brewer",    false),
    FLORIST   ("florist",    "Florist",   false),
    BUTCHER   ("butcher",    "Butcher",   false),
    BAKER     ("baker",      "Baker",     false),
    FISHERMAN ("fisherman",  "Fisherman", false),
    CROFTER   ("crofter",    "Crofter",   false),
    SHEPHERD  ("shepherd",   "Shepherd",  false),
    /** Free Folk only: not in HIREABLE, so other regions never roll it. */
    BARD      ("bard",       "Bard",      false);

    public final String  id;
    public final String  label;
    
    public final boolean maleOnly;

    NpcOccupation(String id, String label, boolean maleOnly) {
        this.id       = id;
        this.label    = label;
        this.maleOnly = maleOnly;
    }

    @Override public String getSerializedName() { return id; }

    public static NpcOccupation fromString(String s) {
        for (NpcOccupation o : values()) if (o.id.equals(s)) return o;
        return NONE;
    }

    public boolean isEmployed() { return this != NONE; }

    public boolean canTrade() {
        return this == SMITH || this == BAKER || this == BARKEEP || this == FARMER
                || this == BOWYER || this == FLETCHER || this == CARPENTER
                || this == MASTER_ARMORER;
    }

    /** Smiths and master armorers: they wear the apron and work at forges. */
    public boolean worksForge() {
        return this == SMITH || this == MASTER_ARMORER || this == APPRENTICE;
    }

    /** Only a master armorer hammers weapons and armour out on the smithing anvil. */
    public boolean worksAnvil() {
        return this == MASTER_ARMORER;
    }

    /** Trades with a shop, workshop or tavern of their own: they stay close to it. */
    public boolean isBusiness() {
        return this == SMITH || this == BAKER || this == BARKEEP || this == BREWER
                || this == BUTCHER || this == FLORIST || this == FARMER
                || this == BOWYER || this == FLETCHER || this == CARPENTER
                || this == MASTER_ARMORER || this == APPRENTICE || this == MASON;
    }

    public static final NpcOccupation[] HIREABLE = {
        SMITH, BOWYER, FLETCHER, CARPENTER, FARMER, FARMHAND, BARKEEP, MINER,
        FORESTER, MASON, BREWER, FLORIST, BUTCHER, BAKER, FISHERMAN, CROFTER, SHEPHERD
    };

    public static final NpcOccupation[] HIREABLE_FEMALE = java.util.Arrays.stream(HIREABLE)
            .filter(o -> !o.maleOnly)
            .toArray(NpcOccupation[]::new);

    public static final String NBT_KEY = "Occupation";
}
