package com.mcmodders.foodways.feast;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.ChatFormatting;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.player.Player;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Who an invitation is for: a player, or any villager of a profession.
 *
 * @param name the player's, empty for a villager
 */
public record Invited(Optional<UUID> player, String name, Optional<ResourceLocation> villager) {

    public static final Codec<Invited> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            UUIDUtil.CODEC.optionalFieldOf("player").forGetter(Invited::player),
            Codec.STRING.optionalFieldOf("name", "").forGetter(Invited::name),
            ResourceLocation.CODEC.optionalFieldOf("villager").forGetter(Invited::villager)
    ).apply(instance, Invited::new));
    public static final StreamCodec<ByteBuf, Invited> STREAM_CODEC = ByteBufCodecs.fromCodec(CODEC);

    public static Invited of(Player player) {
        return new Invited(Optional.of(player.getUUID()), player.getGameProfile().getName(), Optional.empty());
    }

    public static Invited of(VillagerProfession profession) {
        return new Invited(Optional.empty(), "", Optional.of(BuiltInRegistries.VILLAGER_PROFESSION.getKey(profession)));
    }

    /** Those without a trade don't send or get invitations. */
    public static boolean canInvite(VillagerProfession profession) {
        return profession != VillagerProfession.NONE && profession != VillagerProfession.NITWIT;
    }

    /** Empty for a player, and for a villager whose mod is gone. */
    public Optional<VillagerProfession> getProfession() {
        return villager.flatMap(BuiltInRegistries.VILLAGER_PROFESSION::getOptional);
    }

    public boolean isPlayer(UUID id) {
        return player.filter(id::equals).isPresent();
    }

    public boolean isSamePlayer(Invited other) {
        return player.isPresent() && Objects.equals(player, other.player);
    }

    public MutableComponent getName() {
        return villager.map(id -> Component.translatable("entity.minecraft.villager."
                        + (id.getNamespace().equals(ResourceLocation.DEFAULT_NAMESPACE) ? "" : id.getNamespace() + ".") + id.getPath()))
                .orElseGet(() -> Component.literal(name));
    }

    /** Such as "Likes fish". Empty for players, who know it themselves. */
    public Optional<Component> describeLikes() {
        return getProfession().map(GuestKind::of).filter(kind -> !kind.likes().isEmpty()).map(kind -> {
            MutableComponent likes = Component.empty();
            kind.likes().forEach(like -> likes.append(likes.getSiblings().isEmpty() ? "" : ", ").append(like.getName()));
            return Component.translatable("like.foodways", likes).withStyle(ChatFormatting.GRAY);
        });
    }
}
