package net.got.sign;

import net.minecraft.world.item.Item;

/** A reusable pattern: right-click a hanging sign with it to paint its emblem. */
public class TradeSignPatternItem extends Item {

    private final TradeSign trade;

    public TradeSignPatternItem(TradeSign trade, Properties properties) {
        super(properties);
        this.trade = trade;
    }

    public TradeSign trade() {
        return trade;
    }
}
