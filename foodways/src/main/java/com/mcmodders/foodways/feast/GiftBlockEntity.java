package com.mcmodders.foodways.feast;

import com.mcmodders.foodways.meal.SettingBlockEntity;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/** Wrapped gifts on one block, in the same four spots as food at a table. */
public class GiftBlockEntity extends BlockEntity {

    public static final int SPOTS = SettingBlockEntity.SPOTS;
    /** How many kinds of wrapping paper there are. */
    public static final int PAPERS = 3;
    /** Half the width and the height of one, in pixels. */
    private static final int HALF = 3;
    private static final int HEIGHT = 5;

    private final Gift[] gifts = new Gift[SPOTS];

    public record Gift(Invited from, int paper, List<ItemStack> items) {
        private static final Codec<Gift> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Invited.CODEC.fieldOf("from").forGetter(Gift::from),
                Codec.INT.fieldOf("paper").forGetter(Gift::paper),
                ItemStack.CODEC.listOf().optionalFieldOf("items", List.of()).forGetter(Gift::items)
        ).apply(instance, Gift::new));
    }

    public GiftBlockEntity(BlockPos pos, BlockState state) {
        super(Feasts.GIFT_ENTITY.get(), pos, state);
    }

    // --- Gift tables -----------------------------------------------------------------------------------------------

    private static int countFree(Level level, BlockPos table) {
        BlockPos pos = table.above();
        if (!level.getBlockState(table).isFaceSturdy(level, table, Direction.UP)) {
            return 0;
        }
        return level.getBlockEntity(pos) instanceof GiftBlockEntity gift ? (int) Arrays.stream(gift.gifts).filter(there -> there == null).count()
                : level.getBlockState(pos).isAir() ? SPOTS : 0;
    }

    /** How many more gifts the gift tables of this room can take. */
    static int countFree(Level level, DiningRoom room) {
        return room.getAll(Mark.GIFT_TABLE).stream().mapToInt(table -> countFree(level, table)).sum();
    }

    /** The closest gift table with room on it. */
    static Optional<BlockPos> findTable(Level level, DiningRoom room, BlockPos from) {
        return room.getAll(Mark.GIFT_TABLE).stream().filter(table -> countFree(level, table) > 0)
                .min((a, b) -> Double.compare(a.distSqr(from), b.distSqr(from)));
    }

    static void leave(ServerLevel level, BlockPos table, Gift gift) {
        BlockPos pos = table.above();
        if (!level.getBlockState(pos).is(Feasts.GIFT)) {
            level.setBlockAndUpdate(pos, Feasts.GIFT.get().defaultBlockState());
        }
        if (level.getBlockEntity(pos) instanceof GiftBlockEntity there) {
            for (int spot = 0; spot < SPOTS; spot++) {
                if (there.gifts[spot] == null) {
                    there.gifts[spot] = gift;
                    there.sync();
                    level.playSound(null, pos, SoundEvents.WOOL_PLACE, SoundSource.BLOCKS, 0.8F, 1.3F);
                    return;
                }
            }
        }
    }

    // --- Opening them ----------------------------------------------------------------------------------------------

    @Nullable
    public Gift getGift(int spot) {
        return gifts[spot];
    }

    /** The gift closest to there, or -1. */
    public int getNearest(Vec3 location) {
        int nearest = -1;
        for (int spot = 0; spot < SPOTS; spot++) {
            if (gifts[spot] != null && (nearest < 0 || getCenter(spot).distanceToSqr(location) < getCenter(nearest).distanceToSqr(location))) {
                nearest = spot;
            }
        }
        return nearest;
    }

    private Vec3 getCenter(int spot) {
        return Vec3.atLowerCornerOf(worldPosition).add(SettingBlockEntity.getX(spot), 0, SettingBlockEntity.getZ(spot));
    }

    void open(Player player, int spot) {
        Gift gift = gifts[spot];
        gifts[spot] = null;
        if (level instanceof ServerLevel server) {
            Vec3 center = getCenter(spot);
            server.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Items.PAPER)),
                    center.x, center.y + 0.2, center.z, 14, 0.12, 0.1, 0.12, 0.08);
        }
        level.playSound(null, worldPosition, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 1, 0.8F);
        gift.items.forEach(item -> player.getInventory().placeItemBackInInventory(item.copy()));
        if (Arrays.stream(gifts).allMatch(there -> there == null)) {
            level.removeBlock(worldPosition, false);
        } else {
            sync();
        }
    }

    void dropAll() {
        for (int spot = 0; spot < SPOTS; spot++) {
            if (gifts[spot] != null) {
                Vec3 center = getCenter(spot);
                gifts[spot].items.forEach(item -> Containers.dropItemStack(level, center.x, center.y, center.z, item.copy()));
                gifts[spot] = null;
            }
        }
    }

    VoxelShape getOutline() {
        VoxelShape shape = Shapes.empty();
        for (int spot = 0; spot < SPOTS; spot++) {
            if (gifts[spot] != null) {
                double x = SettingBlockEntity.getX(spot) * 16;
                double z = SettingBlockEntity.getZ(spot) * 16;
                shape = Shapes.or(shape, Block.box(x - HALF, 0, z - HALF, x + HALF, HEIGHT, z + HALF));
            }
        }
        return shape;
    }

    // --- Keeping and sending ---------------------------------------------------------------------------------------

    private void sync() {
        setChanged();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
    }

    private CompoundTag save(CompoundTag tag, HolderLookup.Provider registries, boolean withItems) {
        RegistryOps<Tag> ops = registries.createSerializationContext(NbtOps.INSTANCE);
        for (int spot = 0; spot < SPOTS; spot++) {
            Gift gift = gifts[spot];
            if (gift != null) {
                tag.put("Gift" + spot, Gift.CODEC.encodeStart(ops, withItems ? gift : new Gift(gift.from, gift.paper, List.of())).getOrThrow());
            }
        }
        return tag;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        save(tag, registries, true);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        RegistryOps<Tag> ops = registries.createSerializationContext(NbtOps.INSTANCE);
        for (int spot = 0; spot < SPOTS; spot++) {
            gifts[spot] = tag.contains("Gift" + spot) ? Gift.CODEC.parse(ops, tag.get("Gift" + spot)).result().orElse(null) : null;
        }
    }

    /** What is in them stays a surprise, also for the client. */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return save(new CompoundTag(), registries, false);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
