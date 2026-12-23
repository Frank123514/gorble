package net.got.init;

/** The metal a piece of plate or mail armor is made of, and how that changes its stats. */
public enum ArmorMetal {
    //     id        durability  helmet defense  slot armor  toughness
    IRON   ("iron", 1.0, 0, 1.0, 0.0),
    BRONZE ("bronze", 0.75, -1, 0.8, 0.0),
    STEEL  ("steel", 1.5, 1, 1.25, 0.5);

    public final String id;
    private final double durability;
    private final int helmetBonus;
    private final double armorScale;
    public final double toughnessBonus;

    ArmorMetal(String id, double durability, int helmetBonus, double armorScale, double toughnessBonus) {
        this.id = id;
        this.durability = durability;
        this.helmetBonus = helmetBonus;
        this.armorScale = armorScale;
        this.toughnessBonus = toughnessBonus;
    }

    public int durability(int iron) { return (int) Math.round(iron * durability); }

    public int helmetDefense(int iron) { return Math.max(1, iron + helmetBonus); }

    /** For pieces worn in the extra slots, whose armor points are attribute modifiers. */
    public double armor(double iron) { return iron * armorScale; }
}
