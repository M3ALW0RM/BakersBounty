package com.mcmodders.foodways.feast;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/** Holds a dining room, who sits where in it, and the feast while there is one. */
public class TriangleBlockEntity extends BlockEntity {

    private static final int LONG_AGO = 1000;

    @Nullable
    private DiningRoom room;
    /** The invitations by the chair they are for. */
    private final Map<BlockPos, ItemStack> invitations = new TreeMap<>(DiningRoom.ORDER);
    /** The player who gives the feast, and the chair they keep for themselves. */
    @Nullable
    private Host host;
    @Nullable
    private Feast feast;
    /** Only on the client, where there is no feast to ask. */
    private boolean feasting;
    private long struckAt = -LONG_AGO;

    /** Both sides read this often, and it only changes when blocks do. */
    @Nullable
    private Seating seating;
    private long seatingAt;

    private record Host(Invited invited, BlockPos seat) {
        private static final Codec<Host> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Invited.CODEC.fieldOf("invited").forGetter(Host::invited),
                BlockPos.CODEC.fieldOf("seat").forGetter(Host::seat)
        ).apply(instance, Host::new));
    }

    private record Seated(BlockPos seat, ItemStack invitation) {
        private static final Codec<Seated> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockPos.CODEC.fieldOf("seat").forGetter(Seated::seat),
                ItemStack.CODEC.fieldOf("invitation").forGetter(Seated::invitation)
        ).apply(instance, Seated::new));
    }

    public TriangleBlockEntity(BlockPos pos, BlockState state) {
        super(Feasts.TRIANGLE_ENTITY.get(), pos, state);
    }

    // --- The room --------------------------------------------------------------------------------------------------

    /** Empty only for a triangle that was not hung up by hand. */
    public Optional<DiningRoom> getRoom() {
        return Optional.ofNullable(room);
    }

    public Seating getSeating() {
        long now = level.getGameTime();
        if (seating == null || now != seatingAt) {
            seating = Seating.read(level, room);
            seatingAt = now;
        }
        return seating;
    }

    public void setMark(BlockPos pos, Mark mark) {
        room = room.with(pos, mark);
        if (mark != Mark.CHAIR) {
            if (invitations.containsKey(pos)) {
                Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), invitations.remove(pos));
            }
            if (host != null && host.seat.equals(pos)) {
                host = null;
            }
        }
        sync();
    }

    /** Where the food of this room is. */
    public List<BlockPos> getPlaces() {
        return room.getAll(Mark.TABLE).stream().map(BlockPos::above).toList();
    }

    // --- Who sits where --------------------------------------------------------------------------------------------

    public Optional<Invited> getGuest(BlockPos seat) {
        return isHostAt(seat) ? Optional.of(host.invited)
                : Optional.ofNullable(invitations.get(seat)).map(invitation -> invitation.get(Feasts.INVITED));
    }

    public boolean isHostAt(BlockPos seat) {
        return host != null && host.seat.equals(seat);
    }

    public ItemStack getInvitation(BlockPos seat) {
        return invitations.getOrDefault(seat, ItemStack.EMPTY);
    }

    /** How many were invited, without the host. */
    public int getGuestCount() {
        return invitations.size();
    }

    /** Whoever opens the planner first gives the feast, and gets the first free seat. They can move. */
    void seatHost(Player player) {
        if (room == null || host != null || isFeasting()) {
            return;
        }
        Invited invited = Invited.of(player);
        getFreeSeat(invited).ifPresent(seat -> {
            host = new Host(invited, seat);
            sync();
        });
    }

    private Optional<BlockPos> getFreeSeat(Invited invited) {
        return getSeating().getGood().stream().map(Seating.Seat::pos)
                .filter(seat -> getGuest(seat).isEmpty() && getProblemSeating(seat, invited) == null).findFirst();
    }

    /** Why this guest can't be put on this chair, or null. The planner shows it. */
    @Nullable
    public Component getProblemSeating(BlockPos seat, Invited invited) {
        if (isFeasting()) {
            return Component.translatable("message.foodways.feast.running");
        }
        Component problem = getSeating().at(seat).filter(found -> !found.isGood()).map(found -> found.problem().getText()).orElse(null);
        if (problem != null) {
            return problem;
        }
        boolean here = host != null && !host.seat.equals(seat) && host.invited.isSamePlayer(invited)
                || invitations.entrySet().stream().anyMatch(entry -> !entry.getKey().equals(seat)
                        && entry.getValue().getOrDefault(Feasts.INVITED, invited).isSamePlayer(invited));
        return here ? Component.translatable("message.foodways.planner.already_seated") : null;
    }

    /**
     * A click on a chair in the planner. With an invitation at the cursor it goes there, and one that is there is taken.
     * With nothing, an invitation is taken or a free chair becomes the host's.
     *
     * @return what is at the cursor afterwards
     */
    public ItemStack clickSeat(Player player, BlockPos seat, ItemStack carried) {
        if (isFeasting() || room.getMark(seat) != Mark.CHAIR) {
            return carried;
        }
        ItemStack there = getInvitation(seat);
        Invited invited = carried.get(Feasts.INVITED);
        if (carried.isEmpty() && !there.isEmpty()) {
            invitations.remove(seat);
            sync();
            return there;
        }
        if (carried.isEmpty() && !isHostAt(seat)) {
            Invited self = Invited.of(player);
            Host before = host;
            host = null;
            if (getProblemSeating(seat, self) == null) {
                host = new Host(self, seat);
                sync();
            } else {
                host = before;
            }
            return carried;
        }
        if (!carried.is(Feasts.INVITATION) || invited == null || isHostAt(seat) || getProblemSeating(seat, invited) != null
                || !there.isEmpty() && carried.getCount() > 1) {
            return carried;
        }
        invitations.put(seat, carried.copyWithCount(1));
        sync();
        return there.isEmpty() ? carried.copyWithCount(carried.getCount() - 1) : there;
    }

    /** Puts one of these on the first free chair. */
    public boolean seatAnywhere(ItemStack invitation) {
        Invited invited = invitation.get(Feasts.INVITED);
        if (!invitation.is(Feasts.INVITATION) || invited == null || isFeasting()) {
            return false;
        }
        Optional<BlockPos> seat = getFreeSeat(invited);
        seat.ifPresent(pos -> {
            invitations.put(pos, invitation.copyWithCount(1));
            sync();
        });
        return seat.isPresent();
    }

    void dropInvitations() {
        invitations.values().forEach(invitation ->
                Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), invitation));
        invitations.clear();
    }

    // --- The feast -------------------------------------------------------------------------------------------------

    public boolean isFeasting() {
        return feast != null || feasting;
    }

    @Nullable
    Feast getFeast() {
        return feast;
    }

    /** What is missing before the guests can be called. Empty if nothing is. */
    public List<Component> getProblems() {
        List<Component> problems = new ArrayList<>();
        Seating now = getSeating();
        if (now.getGood().isEmpty()) {
            problems.add(Component.translatable("message.foodways.feast.no_seats"));
        }
        if (invitations.isEmpty()) {
            problems.add(Component.translatable("message.foodways.feast.no_guests"));
        }
        long unseated = invitations.keySet().stream().filter(seat -> now.at(seat).filter(Seating.Seat::isGood).isEmpty()).count();
        if (unseated > 0) {
            problems.add(Component.translatable("message.foodways.feast.bad_seats", unseated));
        }
        int villagers = getVillagers().size();
        if (villagers > 0) {
            Optional<BlockPos> entrance = room.getEntrance();
            if (entrance.isEmpty()) {
                problems.add(Component.translatable("message.foodways.feast.no_entrance"));
            } else if (level.isLoaded(entrance.get()) && !(Seating.isFree(level, entrance.get().above()) && Seating.isFree(level, entrance.get().above(2)))) {
                problems.add(Component.translatable("message.foodways.beater.entrance_blocked"));
            }
            int gifts = GiftBlockEntity.countFree(level, room);
            if (gifts < villagers) {
                problems.add(Component.translatable("message.foodways.feast.no_gift_room", gifts, villagers));
            }
        }
        if (Feast.findFood(level, this).isEmpty()) {
            problems.add(Component.translatable("message.foodways.feast.no_food"));
        }
        return problems;
    }

    /** The chairs of the guests who have to walk in. */
    List<BlockPos> getVillagers() {
        return invitations.entrySet().stream()
                .filter(entry -> getGuest(entry.getKey()).flatMap(Invited::getProfession).isPresent())
                .map(Map.Entry::getKey).toList();
    }

    /**
     * Starts the feast.
     *
     * @return why it can't, or null
     */
    @Nullable
    Component call(Player player) {
        if (room == null) {
            return Component.translatable("message.foodways.room.none");
        }
        if (isFeasting()) {
            return Component.translatable("message.foodways.feast.running");
        }
        seatHost(player);
        List<Component> problems = getProblems();
        if (!problems.isEmpty()) {
            return problems.getFirst();
        }
        feast = new Feast(getVillagers());
        // Those who were invited and are somewhere in the world
        invitations.values().stream().map(invitation -> invitation.get(Feasts.INVITED)).filter(invited -> invited != null && invited.player().isPresent())
                .map(invited -> level.getServer().getPlayerList().getPlayer(invited.player().get())).filter(guest -> guest != null && guest != player)
                .forEach(guest -> guest.sendSystemMessage(Component.translatable("message.foodways.feast.invited", player.getDisplayName(),
                        worldPosition.getX(), worldPosition.getY(), worldPosition.getZ()).withStyle(ChatFormatting.GOLD)));
        sync();
        return null;
    }

    static void tick(Level level, BlockPos pos, BlockState state, TriangleBlockEntity triangle) {
        if (triangle.feast != null && triangle.room != null && level instanceof ServerLevel server) {
            if (triangle.feast.tick(server, triangle)) {
                // Villagers use their invitations up, players keep theirs
                triangle.feast.getCame().forEach(triangle.invitations::remove);
                triangle.feast = null;
                triangle.sync();
            } else {
                triangle.setChanged();
            }
        }
    }

    // --- Keeping and sending ---------------------------------------------------------------------------------------

    /** How long ago it was struck, which makes it swing. */
    public float getTicksSinceStruck(float partialTick) {
        return level.getGameTime() - struckAt + partialTick;
    }

    @Override
    public boolean triggerEvent(int id, int param) {
        struckAt = level.getGameTime();
        return true;
    }

    private void sync() {
        seating = null;
        setChanged();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        DiningRooms.add(level, worldPosition);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (level != null) {
            DiningRooms.remove(level, worldPosition);
        }
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        components.set(Feasts.ROOM, room);
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        room = input.get(Feasts.ROOM);
    }

    // It is in the component of the item instead
    @Override
    public void removeComponentsFromTag(CompoundTag tag) {
        tag.remove("Room");
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        RegistryOps<Tag> ops = registries.createSerializationContext(NbtOps.INSTANCE);
        if (room != null) {
            tag.put("Room", DiningRoom.CODEC.encodeStart(ops, room).getOrThrow());
        }
        if (host != null) {
            tag.put("Host", Host.CODEC.encodeStart(ops, host).getOrThrow());
        }
        tag.put("Invitations", Seated.CODEC.listOf().encodeStart(ops, invitations.entrySet().stream()
                .map(entry -> new Seated(entry.getKey(), entry.getValue())).toList()).getOrThrow());
        if (feast != null) {
            tag.put("Feast", Feast.CODEC.encodeStart(ops, feast).getOrThrow());
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        RegistryOps<Tag> ops = registries.createSerializationContext(NbtOps.INSTANCE);
        room = tag.contains("Room") ? DiningRoom.CODEC.parse(ops, tag.get("Room")).result().orElse(null) : null;
        host = tag.contains("Host") ? Host.CODEC.parse(ops, tag.get("Host")).result().orElse(null) : null;
        invitations.clear();
        if (tag.contains("Invitations")) {
            Seated.CODEC.listOf().parse(ops, tag.get("Invitations")).resultOrPartial()
                    .ifPresent(all -> all.forEach(seated -> invitations.put(seated.seat, seated.invitation)));
        }
        feast = tag.contains("Feast") ? Feast.CODEC.parse(ops, tag.get("Feast")).result().orElse(null) : null;
        feasting = tag.getBoolean("Feasting");
        seating = null;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = saveWithoutMetadata(registries);
        tag.remove("Feast");
        tag.putBoolean("Feasting", feast != null);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
