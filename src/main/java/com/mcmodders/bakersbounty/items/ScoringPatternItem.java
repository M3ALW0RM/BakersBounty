package com.mcmodders.bakersbounty.items;

import com.mcmodders.bakersbounty.dough.Scoring;
import net.minecraft.world.item.Item;

/** A pattern to cut into loaves (see ScoringMenu). Cutting doesn't use it up. */
public class ScoringPatternItem extends Item {

    private final Scoring scoring;

    public ScoringPatternItem(Scoring scoring, Properties properties) {
        super(properties);
        this.scoring = scoring;
    }

    public Scoring getScoring() {
        return scoring;
    }
}
