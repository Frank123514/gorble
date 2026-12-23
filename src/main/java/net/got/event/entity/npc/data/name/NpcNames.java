package net.got.event.entity.npc.data.name;

import net.minecraft.resources.Identifier;

public final class NpcNames {

    private NpcNames() {}

    private static SimpleGenderedNameGenerator gendered(String culture) {
        return new SimpleGenderedNameGenerator(
                rl(culture + "_male"),
                rl(culture + "_female"));
    }

    private static Identifier rl(String path) {
        return Identifier.fromNamespaceAndPath("got", path);
    }

    public static final NameGenerator NORTHMAN    = gendered("northman");
    public static final NameGenerator FREEFOLK    = gendered("freefolk");

    // Crownlands


}