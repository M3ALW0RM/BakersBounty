package com.mcmodders.bakersbounty.items;

import com.mcmodders.bakersbounty.dough.Scoring;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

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

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.bakersbounty.scoring_pattern").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.bakersbounty.scoring_pattern.kept").withStyle(ChatFormatting.GRAY));
    }
}
