package com.mcmodders.foodways.feast;

import com.mcmodders.foodways.meal.MealReading;
import com.mcmodders.foodways.meal.SettingBlockEntity;
import com.mojang.serialization.Dynamic;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.npc.VillagerData;
import net.minecraft.world.entity.npc.VillagerDataHolder;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.VillagerType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.pathfinder.PathFinder;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.PathfindingContext;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * A villager who comes to a feast from elsewhere: walks in over the entrance, sits down, eats, leaves a gift if there
 * was something they like, and walks out again. Nobody can hurt or keep one, and none trades.
 */
public class GuestEntity extends PathfinderMob implements VillagerDataHolder {

    /** What a happy villager always gives (Benji's rule). */
    private static final int EMERALDS = 2;
    private static final int BITES = 6;
    private static final int TICKS_PER_BITE = 35;
    private static final int SETTLING_TICKS = 50;
    /** How long a guest waits for food that isn't there. */
    private static final int PATIENCE = 20 * 20;
    private static final double FOOD_REACH = 2.5;
    private static final double SPEED = 0.6;
    /** Whoever can't find the way for this long is taken there. */
    private static final int LOST_TICKS = 30 * 20;
    private static final int REPATH_TICKS = 20;
    /** From the feet of a standing villager to where it bends when it sits, less half a leg. */
    private static final double HIP = 0.586;
    /** Away from the back of a chair. */
    private static final double OFF_THE_BACK = 0.15;

    private static final EntityDataAccessor<VillagerData> VILLAGER_DATA =
            SynchedEntityData.defineId(GuestEntity.class, EntityDataSerializers.VILLAGER_DATA);
    private static final EntityDataAccessor<Boolean> SITTING =
            SynchedEntityData.defineId(GuestEntity.class, EntityDataSerializers.BOOLEAN);

    private enum Phase implements StringRepresentable {
        ARRIVING, EATING, GIVING, LEAVING;

        private static final StringRepresentable.EnumCodec<Phase> CODEC = StringRepresentable.fromEnum(Phase::values);

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    private Phase phase = Phase.ARRIVING;
    private int phaseTicks;
    private BlockPos triangle = BlockPos.ZERO;
    private BlockPos chair = BlockPos.ZERO;
    private BlockPos entrance = BlockPos.ZERO;
    private int bites;
    private boolean happy;
    private int hungryTicks;
    private final Set<Object> tasted = new HashSet<>();

    public GuestEntity(EntityType<? extends GuestEntity> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        setInvulnerable(true);
        ((GroundPathNavigation) getNavigation()).setCanOpenDoors(true);
        getNavigation().setCanFloat(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        // Far enough to find the way from the entrance
        return Mob.createMobAttributes().add(Attributes.MOVEMENT_SPEED, 0.5).add(Attributes.FOLLOW_RANGE, 64);
    }

    /** Around the furniture, never over it. */
    @Override
    protected PathNavigation createNavigation(Level level) {
        return new GroundPathNavigation(this, level) {
            @Override
            protected PathFinder createPathFinder(int maxVisitedNodes) {
                nodeEvaluator = new WalkNodeEvaluator() {
                    @Override
                    public PathType getPathType(PathfindingContext context, int x, int y, int z) {
                        BlockPos pos = new BlockPos(x, y, z);
                        return isFurniture(pos) || isFurniture(pos.below()) ? PathType.BLOCKED : super.getPathType(context, x, y, z);
                    }
                };
                nodeEvaluator.setCanPassDoors(true);
                return new PathFinder(nodeEvaluator, maxVisitedNodes);
            }
        };
    }

    private boolean isFurniture(BlockPos pos) {
        TriangleBlockEntity found = DiningRooms.get(level(), triangle);
        Mark mark = found == null ? Mark.NONE : found.getRoom().orElseThrow().getMark(pos);
        return mark == Mark.CHAIR || mark == Mark.TABLE || mark == Mark.GIFT_TABLE;
    }

    /**
     * Lets the guest invited to this chair walk in.
     *
     * @return whether there is one
     */
    static boolean appear(ServerLevel level, TriangleBlockEntity triangle, BlockPos chair) {
        VillagerProfession profession = triangle.getGuest(chair).flatMap(Invited::getProfession).orElse(null);
        BlockPos entrance = triangle.getRoom().flatMap(DiningRoom::getEntrance).orElse(null);
        GuestEntity guest = Feasts.GUEST_ENTITY.get().create(level);
        if (profession == null || entrance == null || guest == null) {
            return false;
        }
        guest.triangle = triangle.getBlockPos();
        guest.chair = chair;
        guest.entrance = entrance.above();
        guest.setVillagerData(new VillagerData(VillagerType.byBiome(level.getBiome(entrance)), profession, VillagerData.MAX_VILLAGER_LEVEL));
        Vec3 at = Vec3.atBottomCenterOf(guest.entrance);
        float turn = (float) Math.toDegrees(Math.atan2(-(chair.getX() + 0.5 - at.x), chair.getZ() + 0.5 - at.z));
        guest.moveTo(at.x, at.y, at.z, turn, 0);
        guest.setYHeadRot(turn);
        level.addFreshEntity(guest);
        guest.puff();
        return true;
    }

    // --- What a guest does -----------------------------------------------------------------------------------------

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new OpenDoorGoal(this, true));
        goalSelector.addGoal(2, new LookAtPlayerGoal(this, Player.class, 6, 0.03F));
        goalSelector.addGoal(2, new LookAtPlayerGoal(this, GuestEntity.class, 4, 0.03F));
        goalSelector.addGoal(3, new RandomLookAroundGoal(this));
    }

    @Override
    public void tick() {
        super.tick();
        if (isSitting()) {
            yBodyRot = getYRot();
        }
        // Near the edge of what is loaded, the guest waits for the rest of the room
        if (level() instanceof ServerLevel server && isAlive() && server.isLoaded(triangle)) {
            phaseTicks++;
            switch (phase) {
                case ARRIVING -> arrive();
                case EATING -> eat(server);
                case GIVING -> give(server);
                case LEAVING -> leave();
            }
        }
    }

    private void enter(Phase next) {
        phase = next;
        phaseTicks = 0;
        getNavigation().stop();
    }

    /** The feast this guest was invited to, or empty once it is over. */
    private Optional<Feast> getFeast() {
        return Optional.ofNullable(DiningRooms.get(level(), triangle)).map(TriangleBlockEntity::getFeast);
    }

    private Optional<Seating.Seat> getSeat() {
        return Optional.ofNullable(DiningRooms.get(level(), triangle)).flatMap(found -> found.getSeating().at(chair));
    }

    private void arrive() {
        Seating.Seat seat = getSeat().orElse(null);
        if (seat == null || getFeast().isEmpty()) {
            finish();
            enter(Phase.LEAVING);
            return;
        }
        boolean there = seat.getSpaces().stream().anyMatch(space -> isAt(space, 0.7));
        if (there || phaseTicks > LOST_TICKS) {
            enter(Phase.EATING);
            sit(seat);
        } else {
            walkTo(Set.copyOf(seat.getSpaces()), 0);
        }
    }

    private void sit(Seating.Seat seat) {
        boolean back = level().getBlockState(chair).getBlock() instanceof StairBlock;
        Vec3 at = Vec3.atBottomCenterOf(chair).add(0, seat.height() - HIP, 0)
                .relative(seat.facing(), back ? OFF_THE_BACK : 0);
        entityData.set(SITTING, true);
        setNoGravity(true);
        noPhysics = true;
        setYRot(seat.facing().toYRot());
        yBodyRot = getYRot();
        setYHeadRot(getYRot());
        setPos(at);
    }

    /** Nothing moves whoever sits, not even a jump they were about to make. */
    @Override
    public void travel(Vec3 wish) {
        if (isSitting()) {
            setDeltaMovement(Vec3.ZERO);
        } else {
            super.travel(wish);
        }
    }

    private void standUp() {
        if (!isSitting()) {
            return;
        }
        entityData.set(SITTING, false);
        setNoGravity(false);
        noPhysics = false;
        BlockPos space = getSeat().map(seat -> seat.getSpaces().stream()
                        .filter(free -> Seating.isFree(level(), free) && Seating.isFree(level(), free.above()))
                        .min((a, b) -> Double.compare(a.distSqr(entrance), b.distSqr(entrance))).orElse(chair.above()))
                .orElse(chair.above());
        Vec3 at = Vec3.atBottomCenterOf(space);
        setPos(at);
    }

    private void eat(ServerLevel level) {
        Seating.Seat seat = getSeat().orElse(null);
        boolean over = getFeast().isEmpty();
        if (seat == null || over || bites >= BITES || hungryTicks > PATIENCE) {
            finish();
            standUp();
            if (bites > 0) {
                playSound(happy ? SoundEvents.VILLAGER_YES : SoundEvents.VILLAGER_NO, 1, getVoicePitch());
            }
            enter(happy && seat != null ? Phase.GIVING : Phase.LEAVING);
            return;
        }
        if (phaseTicks < SETTLING_TICKS) {
            return;
        }
        hungryTicks++;
        // Not everyone at the same moment
        if ((phaseTicks + getId() * 7) % TICKS_PER_BITE == 0 && bite(level)) {
            hungryTicks = 0;
            bites++;
        }
    }

    private boolean bite(ServerLevel level) {
        GuestKind kind = GuestKind.of(getVillagerData().getProfession());
        SettingBlockEntity best = null;
        int bestSpot = 0;
        double bestWish = 0;
        for (SettingBlockEntity setting : Feast.findFood(level, DiningRooms.get(level, triangle))) {
            for (int spot = 0; spot < SettingBlockEntity.SPOTS; spot++) {
                ItemStack food = setting.getFood(spot);
                double distance = setting.getCenter(spot).subtract(Vec3.atBottomCenterOf(chair)).horizontalDistance();
                if (food.isEmpty() || distance > FOOD_REACH || Math.abs(setting.getBlockPos().getY() - chair.getY()) > 2) {
                    continue;
                }
                // What they like, then something new, then what is close
                double wish = 1 + (kind.likes(food) ? 20 : 0) + (tasted.contains(MealReading.getSameness(food)) ? 0 : 10) - distance / 10;
                if (wish > bestWish) {
                    bestWish = wish;
                    best = setting;
                    bestSpot = spot;
                }
            }
        }
        if (best == null) {
            return false;
        }
        Vec3 at = best.getCenter(bestSpot);
        ItemStack food = best.biteByGuest(this, bestSpot);
        if (food.isEmpty()) {
            return false;
        }
        getLookControl().setLookAt(at.x, at.y, at.z);
        tasted.add(MealReading.getSameness(food));
        if (kind.likes(food)) {
            happy = true;
            Vec3 head = getEyePosition();
            level.sendParticles(ParticleTypes.HEART, head.x, head.y + 0.6, head.z, 1, 0.2, 0.1, 0.2, 0);
        }
        return true;
    }

    private void give(ServerLevel level) {
        DiningRoom room = Optional.ofNullable(DiningRooms.get(level, triangle)).flatMap(TriangleBlockEntity::getRoom).orElse(null);
        BlockPos table = room == null ? null : GiftBlockEntity.findTable(level, room, blockPosition()).orElse(null);
        boolean there = table != null && Vec3.atCenterOf(table).distanceTo(position().add(0, 0.5, 0)) < 2;
        if (table == null || there || phaseTicks > LOST_TICKS) {
            List<ItemStack> items = getGift(level);
            if (table == null) {
                items.forEach(this::spawnAtLocation);
            } else {
                getLookControl().setLookAt(Vec3.atCenterOf(table));
                GiftBlockEntity.leave(level, table, new GiftBlockEntity.Gift(Invited.of(getVillagerData().getProfession()),
                        random.nextInt(GiftBlockEntity.PAPERS), items));
            }
            enter(Phase.LEAVING);
        } else {
            walkTo(Set.of(table), 1);
        }
    }

    private List<ItemStack> getGift(ServerLevel level) {
        List<ItemStack> items = new ArrayList<>(List.of(new ItemStack(Items.EMERALD, EMERALDS)));
        GuestKind.of(getVillagerData().getProfession()).gift().ifPresent(gift -> {
            LootTable table = level.getServer().reloadableRegistries().getLootTable(gift);
            items.addAll(table.getRandomItems(new LootParams.Builder(level)
                    .withParameter(LootContextParams.ORIGIN, position())
                    .withParameter(LootContextParams.THIS_ENTITY, this).create(LootContextParamSets.GIFT)));
        });
        return items;
    }

    private void leave() {
        if (isAt(entrance, 1) || phaseTicks > LOST_TICKS) {
            puff();
            discard();
        } else {
            walkTo(Set.of(entrance), 0);
        }
    }

    private void walkTo(Set<BlockPos> targets, int accuracy) {
        if (phaseTicks % REPATH_TICKS == 1) {
            getNavigation().moveTo(getNavigation().createPath(targets, accuracy), SPEED);
        }
    }

    private boolean isAt(BlockPos pos, double distance) {
        return Math.abs(getY() - pos.getY()) < 1.1 && Vec3.atBottomCenterOf(pos).subtract(position()).horizontalDistance() < distance;
    }

    private void finish() {
        getFeast().ifPresent(feast -> feast.finish(chair));
    }

    private void puff() {
        ((ServerLevel) level()).sendParticles(ParticleTypes.POOF, getX(), getY() + 1, getZ(), 8, 0.2, 0.4, 0.2, 0.01);
    }

    // --- A visitor, not one to keep --------------------------------------------------------------------------------

    public boolean isSitting() {
        return entityData.get(SITTING);
    }

    @Override
    public void remove(RemovalReason reason) {
        if (reason.shouldDestroy() && !level().isClientSide) {
            finish();
        }
        super.remove(reason);
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    @Override
    protected boolean canRide(Entity vehicle) {
        return false;
    }

    @Override
    public boolean canUsePortal(boolean allowPassengers) {
        return false;
    }

    @Override
    public boolean isPushable() {
        return !isSitting() && super.isPushable();
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    protected boolean shouldDropLoot() {
        return false;
    }

    @Nullable
    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.VILLAGER_AMBIENT;
    }

    @Override
    public int getAmbientSoundInterval() {
        return 240;
    }

    @Override
    public VillagerData getVillagerData() {
        return entityData.get(VILLAGER_DATA);
    }

    @Override
    public void setVillagerData(VillagerData data) {
        entityData.set(VILLAGER_DATA, data);
    }

    @Override
    protected Component getTypeName() {
        return Invited.of(getVillagerData().getProfession()).getName();
    }

    // --- Keeping ---------------------------------------------------------------------------------------------------

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(VILLAGER_DATA, new VillagerData(VillagerType.PLAINS, VillagerProfession.NONE, 1));
        builder.define(SITTING, false);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        VillagerData.CODEC.encodeStart(NbtOps.INSTANCE, getVillagerData()).result().ifPresent(data -> tag.put("VillagerData", data));
        tag.putString("Phase", phase.getSerializedName());
        tag.putInt("PhaseTicks", phaseTicks);
        tag.put("Triangle", NbtUtils.writeBlockPos(triangle));
        tag.put("Chair", NbtUtils.writeBlockPos(chair));
        tag.put("Entrance", NbtUtils.writeBlockPos(entrance));
        tag.putInt("Bites", bites);
        tag.putBoolean("Happy", happy);
        tag.putBoolean("Sitting", isSitting());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("VillagerData", Tag.TAG_COMPOUND)) {
            VillagerData.CODEC.parse(new Dynamic<>(NbtOps.INSTANCE, tag.get("VillagerData"))).result().ifPresent(this::setVillagerData);
        }
        phase = Phase.CODEC.byName(tag.getString("Phase"), Phase.LEAVING);
        phaseTicks = tag.getInt("PhaseTicks");
        triangle = NbtUtils.readBlockPos(tag, "Triangle").orElse(blockPosition());
        chair = NbtUtils.readBlockPos(tag, "Chair").orElse(blockPosition());
        entrance = NbtUtils.readBlockPos(tag, "Entrance").orElse(blockPosition());
        bites = tag.getInt("Bites");
        happy = tag.getBoolean("Happy");
        entityData.set(SITTING, tag.getBoolean("Sitting"));
        noPhysics = isSitting();
    }
}
