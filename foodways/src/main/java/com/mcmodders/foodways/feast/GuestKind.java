package com.mcmodders.foodways.feast;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootTable;
import net.neoforged.neoforge.common.Tags;

import java.util.List;
import java.util.Optional;

/**
 * What villagers of a profession are like as guests: the data map foodways:guest. Professions of other mods that say
 * nothing like bread.
 *
 * @param likes one of these on the table makes them happy
 * @param gift  what they leave besides emeralds
 */
public record GuestKind(List<Like> likes, Optional<ResourceKey<LootTable>> gift) {

    public static final Codec<GuestKind> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Like.CODEC.listOf().fieldOf("likes").forGetter(GuestKind::likes),
            ResourceKey.codec(Registries.LOOT_TABLE).optionalFieldOf("gift").forGetter(GuestKind::gift)
    ).apply(instance, GuestKind::new));

    private static final GuestKind DEFAULT = new GuestKind(List.of(Like.food(Tags.Items.FOODS_BREAD)), Optional.empty());

    public static GuestKind of(VillagerProfession profession) {
        GuestKind kind = BuiltInRegistries.VILLAGER_PROFESSION.wrapAsHolder(profession).getData(Feasts.GUEST);
        return kind == null ? DEFAULT : kind;
    }

    public boolean likes(ItemStack food) {
        return likes.stream().anyMatch(like -> like.matches(food));
    }
}
