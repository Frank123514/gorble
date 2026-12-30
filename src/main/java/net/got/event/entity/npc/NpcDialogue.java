package net.got.event.entity.npc;

import net.got.event.entity.npc.data.NpcOccupation;
import net.minecraft.util.RandomSource;

import java.util.List;

/**
 * Dialogue pools focused on greetings, salutations, trade prompts,
 * and Kingdom Come: Deliverance-style bartering responses.
 */
public final class NpcDialogue {

    private NpcDialogue() {}

    private static final List<String> TRADER_SMITH_GREETINGS = List.of(
            "Good day. Looking for iron, steel, or honest bladework?",
            "Well met! Step up to the forge and inspect my wares.",
            "Hail, traveler. Need tools, mail, or silver spent?",
            "A good day to strike a deal at the anvil."
    );

    private static final List<String> TRADER_BOWYER_GREETINGS = List.of(
            "Good day. A bow is only as good as its stave.",
            "Well met. Looking for something with a strong draw?"
    );

    private static final List<String> TRADER_CARPENTER_GREETINGS = List.of(
            "Good day. Measure twice, cut once.",
            "Well met. Need a hilt, a shaft, a good board?"
    );

    private static final List<String> TRADER_FLETCHER_GREETINGS = List.of(
            "Good day. Need arrows? Straight ones, mind.",
            "Well met. Goose feathers and true shafts, that's my trade."
    );

    private static final List<String> TRADER_BAKER_GREETINGS = List.of(
            "Good day to you! Fresh loaves straight from the hearth.",
            "Well met! Care to trade for bread, pies, or flour?",
            "Greetings! Nothing warms the belly like hot crust.",
            "Hail, friend. Take a look at what came out of the oven."
    );

    private static final List<String> TRADER_BARKEEP_GREETINGS = List.of(
            "Good day! Step inside and have a look at my cellar.",
            "Well met, traveler. Ale, meat, or a fair coin exchange?",
            "Greetings! Pull up a stool or see what I've got to trade.",
            "Hail! A fresh cup or provisions for the road?"
    );

    private static final List<String> TRADER_FARMER_GREETINGS = List.of(
            "Good day! Honest harvest, straight from the fields.",
            "Well met! Seeking grain, produce, or a fair bargain?",
            "Hail, friend. Care to buy or sell from the harvest?",
            "Greetings! We've good seed, grain, and fresh victuals to trade."
    );

    private static final List<String> BEGGAR_GREETINGS = List.of(
            "Spare a halfpenny, kind traveler? Good day to you.",
            "Blessings on you, my lord. Fair winds to you.",
            "Good morrow, stranger. Be gentle on an old soul."
    );

    private static final List<String> TRADER_ARMORER_GREETINGS = List.of(
            "Blades and plate are my craft. What do you need?",
            "Good steel takes patience. Have a look.",
            "If it must turn a sword, you've come to the right anvil."
    );

    private static final List<String> SHEPHERD_GREETINGS = List.of(
            "Good day to you! Mind the flock as you pass.",
            "Well met out on the pasture. Fair weather to you.",
            "Hail, traveler. Safe roads to you and yours."
    );

    private static final List<String> SALUTATIONS = List.of(
            "Farewell, traveler. Safe roads to you.",
            "Go in peace, friend.",
            "May the Seven keep you until we meet again.",
            "Fare thee well.",
            "Safe travels on the road ahead."
    );

    private static final List<String> TRADE_OPEN = List.of(
            "Look over my stock. Name what you'll buy or sell.",
            "Everything's laid out plain. Pick your goods and settle or haggle.",
            "See what catches your eye. My prices are fair."
    );

    private static final List<String> TRADE_COMPLETE = List.of(
            "Coin counted and goods packed. Pleasure dealing with you.",
            "A clean bargain. Thank you kindly.",
            "May it serve you well. Come back anytime."
    );

    private static final List<String> BARTER_START = List.of(
            "You want to haggle? Very well, name your figure.",
            "Think you can talk my price down? Let's hear your offer.",
            "A keen eye for a bargain, then. What price do you propose?"
    );

    private static final List<String> BARTER_COUNTER_MILD = List.of(
            "Close, friend, though still short of the mark. How about %s?",
            "I've a living to earn, yet I'll meet you nearer at %s.",
            "Not quite there. Let's call it %s and shake on it."
    );

    private static final List<String> BARTER_COUNTER_STERN = List.of(
            "Now you're squeezing me dry! I won't go past %s.",
            "That's a poor offer. Step up to %s if you mean to deal.",
            "You're trying my patience. Take %s or leave it."
    );

    private static final List<String> BARTER_ACCEPTED = List.of(
            "Done! You drive a sharp bargain. Pleasure doing business.",
            "Aye, that's fair enough. We have a deal!",
            "You've talked me into it. Here are your goods."
    );

    private static final List<String> BARTER_FAILED = List.of(
            "Enough! Come back when you're ready to speak sense!",
            "You insult an honest trader! We're done here.",
            "Save your breath. I've lost all patience for your haggling!"
    );

    public static String greetingFor(NpcOccupation occupation, boolean isBeggar, RandomSource rand) {
        if (isBeggar) {
            return pick(BEGGAR_GREETINGS, rand);
        }
        return switch (occupation) {
            case SMITH -> pick(TRADER_SMITH_GREETINGS, rand);
            case MASTER_ARMORER -> pick(TRADER_ARMORER_GREETINGS, rand);
            case BOWYER -> pick(TRADER_BOWYER_GREETINGS, rand);
            case CARPENTER -> pick(TRADER_CARPENTER_GREETINGS, rand);
            case FLETCHER -> pick(TRADER_FLETCHER_GREETINGS, rand);
            case BAKER -> pick(TRADER_BAKER_GREETINGS, rand);
            case BARKEEP -> pick(TRADER_BARKEEP_GREETINGS, rand);
            case FARMER -> pick(TRADER_FARMER_GREETINGS, rand);
            case SHEPHERD -> pick(SHEPHERD_GREETINGS, rand);
            default -> NpcSpeechBank.SMALLFOLK_CIVILIAN.randomLine(rand);
        };
    }

    public static String randomSalutation(RandomSource rand) {
        return pick(SALUTATIONS, rand);
    }

    public static String randomTradeOpen(RandomSource rand) {
        return pick(TRADE_OPEN, rand);
    }

    public static String randomTradeComplete(RandomSource rand) {
        return pick(TRADE_COMPLETE, rand);
    }

    public static String randomBarterStart(RandomSource rand) {
        return pick(BARTER_START, rand);
    }

    public static String formatCounterOffer(boolean stern, String formattedCoinAmount, RandomSource rand) {
        String template = pick(stern ? BARTER_COUNTER_STERN : BARTER_COUNTER_MILD, rand);
        return String.format(template, formattedCoinAmount);
    }

    public static String randomBarterAccepted(RandomSource rand) {
        return pick(BARTER_ACCEPTED, rand);
    }

    public static String randomBarterFailed(RandomSource rand) {
        return pick(BARTER_FAILED, rand);
    }

    private static String pick(List<String> pool, RandomSource rand) {
        return pool.get(rand.nextInt(pool.size()));
    }
}
