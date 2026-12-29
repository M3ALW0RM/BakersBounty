package com.mcmodders.bakersbounty.recipes;

import com.mcmodders.bakersbounty.registry.ModRecipes;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.neoforged.fml.util.thread.EffectiveSide;
import net.neoforged.neoforge.common.conditions.ICondition;
import org.jetbrains.annotations.Nullable;

import java.util.concurrent.ThreadLocalRandom;

/**
 * A shapeless recipe that sometimes gives an extra item. The extra is left behind like an empty bucket is,
 * so it is rolled once for each craft, also when shift-clicking and in a crafter.
 */
public class BonusShapelessRecipe extends ShapelessRecipe {

    private final ItemStack bonus;
    private final float chance;

    public BonusShapelessRecipe(ShapelessRecipe base, ItemStack bonus, float chance) {
        super(base.getGroup(), base.category(), base.getResultItem(RegistryAccess.EMPTY), base.getIngredients());
        this.bonus = bonus;
        this.chance = chance;
    }

    /** Pass this to a shapeless recipe builder's save to add the bonus. */
    public static RecipeOutput addTo(RecipeOutput output, ItemStack bonus, float chance) {
        return new RecipeOutput() {
            @Override
            public Advancement.Builder advancement() {
                return output.advancement();
            }

            @Override
            public void accept(ResourceLocation id, Recipe<?> recipe, @Nullable AdvancementHolder advancement, ICondition... conditions) {
                output.accept(id, new BonusShapelessRecipe((ShapelessRecipe) recipe, bonus, chance), advancement, conditions);
            }
        };
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
        NonNullList<ItemStack> left = super.getRemainingItems(input);
        // The client also asks, to predict the click. Only the server rolls, and it sends the result.
        if (EffectiveSide.get().isServer() && ThreadLocalRandom.current().nextFloat() < chance) {
            for (int i = 0; i < left.size(); i++) {
                if (left.get(i).isEmpty()) {
                    left.set(i, bonus.copy());
                    break;
                }
            }
        }
        return left;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipes.BONUS_SHAPELESS_SERIALIZER.get();
    }

    public static class Serializer implements RecipeSerializer<BonusShapelessRecipe> {

        private static final MapCodec<BonusShapelessRecipe> CODEC = RecordCodecBuilder.mapCodec(inst -> inst.group(
                RecipeSerializer.SHAPELESS_RECIPE.codec().forGetter(r -> r),
                ItemStack.STRICT_CODEC.fieldOf("bonus").forGetter(r -> r.bonus),
                Codec.floatRange(0, 1).fieldOf("bonus_chance").forGetter(r -> r.chance)
        ).apply(inst, BonusShapelessRecipe::new));

        private static final StreamCodec<RegistryFriendlyByteBuf, BonusShapelessRecipe> STREAM_CODEC = StreamCodec.composite(
                RecipeSerializer.SHAPELESS_RECIPE.streamCodec(), r -> r,
                ItemStack.STREAM_CODEC, r -> r.bonus,
                ByteBufCodecs.FLOAT, r -> r.chance,
                BonusShapelessRecipe::new);

        @Override
        public MapCodec<BonusShapelessRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, BonusShapelessRecipe> streamCodec() {
            return STREAM_CODEC;
        }
    }
}
