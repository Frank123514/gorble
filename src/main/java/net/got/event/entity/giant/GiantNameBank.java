package net.got.event.entity.giant;

import net.minecraft.util.RandomSource;

public final class GiantNameBank {

    private GiantNameBank() {}

    private static final String[] NAMES = {
            
            "Mag Mar Tun Doh Weg",
            "Wun Weg Wun Dar Wun",
            "Dongo",
            
            "Gur Mar Noth",
            "Bok Dun Wrath",
            "Tor Mag",
            "Grenn",
            "Dun Wun",
            "Vul Gar Mar",
            "Haggar",
            "Ruk Mag",
            "Bolg Dun Wun",
            "Nar Mar Dul",
            "Krog",
            "Yam Nag",
            "Grath Bon Wrath",
            "Dor Wun Doh",
            "Mag Bol",
            "Brun Nar",
    };

    public static String randomName(RandomSource rng) {
        return NAMES[rng.nextInt(NAMES.length)];
    }
}