package com.mcmodders.foodways.feast;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;

import java.util.List;

/** Now and then adds the invitation of some villager to all loot tables whose path starts like this. */
public class AddInvitationModifier extends LootModifier {

    public static final MapCodec<AddInvitationModifier> CODEC = RecordCodecBuilder.mapCodec(instance ->
            LootModifier.codecStart(instance).and(instance.group(
                    Codec.STRING.fieldOf("path").forGetter(modifier -> modifier.path),
                    Codec.floatRange(0, 1).fieldOf("chance").forGetter(modifier -> modifier.chance)
            )).apply(instance, AddInvitationModifier::new));

    private final String path;
    private final float chance;

    public AddInvitationModifier(LootItemCondition[] conditions, String path, float chance) {
        super(conditions);
        this.path = path;
        this.chance = chance;
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext context) {
        if (context.getQueriedLootTableId().getPath().startsWith(path) && context.getRandom().nextFloat() < chance) {
            List<VillagerProfession> professions = BuiltInRegistries.VILLAGER_PROFESSION.stream().filter(Invited::canInvite).toList();
            loot.add(InvitationItem.of(professions.get(context.getRandom().nextInt(professions.size()))));
        }
        return loot;
    }

    @Override
    public MapCodec<? extends IGlobalLootModifier> codec() {
        return CODEC;
    }
}
