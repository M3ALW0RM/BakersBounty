package com.mcmodders.kithplants.tree;

import com.mcmodders.foodways.breeding.Climate;
import com.mcmodders.foodways.breeding.Strain;
import com.mcmodders.kithplants.Feedable;
import com.mcmodders.kithplants.KithPlants;
import com.mcmodders.kithplants.bean.Feeding;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Everything about one tree, in its root. The other blocks follow from it (see {@link TreeShape}) and are put in place by
 * {@link #build}, which also grows back leaves that are missing. It never ticks.
 */
public class TreeBlockEntity extends BlockEntity implements Feedable {

    /** What the model needs to know. */
    public record View(TreeKind kind, int strength, int grown, List<Branch> branches, List<TreeShape.Slot> slots, int off, long seed) {
    }

    public static final ModelProperty<View> VIEW = new ModelProperty<>();
    private static final int UNKNOWN = -1;

    /** A tree takes so much longer than a crop that one from seed counts for a few generations. */
    private static final int GENERATIONS = 3;

    // For each random tick, which comes about once in 68 seconds
    private static final float GROWTH_CHANCE = 1 / 5F;
    private static final float BRANCH_CHANCE = 1 / 3F;
    /** For a stub to sprout by itself, so that there is time to graft something onto it. */
    private static final float SPROUT_CHANCE = 1 / 12F;
    private static final float FRUIT_CHANCE = 1 / 5F;
    private static final float FALL_CHANCE = 1 / 2F;
    /** Nuts only fall with somebody around, or they would be gone before anybody came. */
    private static final int FALLS_NEAR = 24;

    /** That come back at a time, of those that were broken off. */
    private static final int LEAVES_PER_TICK = 2;

    private static final int CUTTINGS = 2;
    private static final int BRANCHES_PER_SHAKE = 2;
    /** A trunk thinner than this has no log in it. */
    private static final int LOG_THICKNESS = 2;

    private TreeKind kind = TreeKind.CHESTNUT;
    private Strain strain = kind.getWild();
    /** What the seed was, or null for wild trees. */
    @Nullable
    private Strain planted;
    /** Whether it has had ripe fruit of its own. */
    private boolean proven;
    private int grown;
    /** By slot. Those it hasn't grown yet aren't in it. */
    private final List<Branch> branches = new ArrayList<>();
    /** Where leaves were broken off and have not come back yet, from the root. In the order they were lost. */
    private final Set<BlockPos> bare = new LinkedHashSet<>();
    /** Only used on the client, as in the chili. */
    private int sentOff = UNKNOWN;

    /** While it changes its own blocks. */
    private boolean building;
    private boolean dropsNothing;

    public TreeBlockEntity(BlockPos pos, BlockState state) {
        super(KithPlants.TREE_ENTITY.get(), pos, state);
    }

    // What it is

    void plant(TreeKind kind, Strain seed) {
        this.kind = kind;
        strain = seed;
        planted = seed;
        proven = false;
        grown = 0;
        branches.clear();
        changed();
    }

    /** Full-grown, by the world generator. */
    void growWild(TreeKind kind, Strain strain, RandomSource random) {
        this.kind = kind;
        this.strain = strain;
        proven = true;
        grown = TreeShape.getMostGrown(TreeLooks.strength(strain));
        branches.clear();
        int season = random.nextInt(Branch.IN_FLOWER, Branch.RIPE + 1);
        for (int i = 0; i < getSlots().size(); i++) {
            branches.add(Branch.own(kind, strain, TreeShape.GROWN_BRANCH).withFruit(season));
        }
    }

    public TreeKind getKind() {
        return kind;
    }

    public Strain getStrain() {
        return strain;
    }

    /** What it leaves when it is dug up. Until it has borne, that is the seed that was planted, as with chilies (Benji's rule). */
    public Strain getSeedStrain() {
        return proven || planted == null ? strain : planted;
    }

    public int getGrown() {
        return grown;
    }

    private int getStrength() {
        return TreeLooks.strength(strain);
    }

    public int getHeight() {
        return TreeShape.getHeight(grown);
    }

    private long getSeed() {
        return Mth.getSeed(worldPosition);
    }

    public List<TreeShape.Slot> getSlots() {
        return TreeShape.getSlots(getStrength(), getHeight(), getSeed());
    }

    public List<Branch> getBranches() {
        return List.copyOf(branches);
    }

    @Nullable
    public Branch getBranch(int slot) {
        return slot >= 0 && slot < branches.size() ? branches.get(slot) : null;
    }

    /** How many steps the climate here is off from what the trunk likes. Its grafts don't have to mind. */
    public int getStepsOff() {
        return level.isClientSide && sentOff != UNKNOWN ? sentOff : getStepsOff(level);
    }

    private int getStepsOff(LevelAccessor level) {
        return strain.suits().distance(Climate.of(level.getBiome(worldPosition).value()));
    }

    @Override
    public boolean canGrowFaster() {
        return getStepsOff(level) == 0;
    }

    @Override
    public boolean isFed() {
        return branches.stream().anyMatch(branch -> branch.fed() && branch.fruit() != Branch.BARE);
    }

    // Its blocks

    private boolean isOwn(LevelAccessor level, BlockPos pos, BlockState state) {
        return state.getBlock() instanceof TreePart part && worldPosition.equals(part.getRoot(level, pos, state));
    }

    /** Whether something of the tree can go here. */
    private boolean isFree(LevelAccessor level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return !level.isOutsideBuildHeight(pos) && (state.isAir() || state.canBeReplaced() && state.getFluidState().isEmpty() || isOwn(level, pos, state));
    }

    /** Puts every block where it belongs, if there is room, and takes away what no longer does. */
    void build(LevelAccessor level) {
        building = true;
        int height = getHeight();
        int off = getStepsOff(level);
        Map<BlockPos, BlockState> wanted = new HashMap<>();
        BlockState trunk = KithPlants.TREE_TRUNK.get().defaultBlockState();
        for (int at = 0; at < height; at++) {
            wanted.put(worldPosition.above(at), trunk.setValue(TrunkBlock.HEIGHT, at)
                    .setValue(TrunkBlock.THICKNESS, TreeShape.getThickness(getStrength(), height, at)));
        }
        List<TreeShape.Slot> slots = getSlots();
        for (int i = 0; i < slots.size() && i < branches.size(); i++) {
            TreeShape.Slot slot = slots.get(i);
            Branch branch = branches.get(i);
            BlockPos limb = slot.getLimb(worldPosition);
            if (!isFree(level, limb)) {
                continue;
            }
            wanted.put(limb, KithPlants.TREE_LIMB.get().defaultBlockState().setValue(LimbBlock.FACING, slot.facing()).setValue(LimbBlock.STUB, branch.isStub()));
            List<TreeShape.Cell> cells = TreeShape.getCells(slot.facing());
            for (int part = 0; part < cells.size(); part++) {
                BlockPos pos = cells.get(part).from(limb, slot.facing());
                if (TreeShape.hasCell(slot, part, branch.growth(), off, getSeed()) && !bare.contains(pos.subtract(worldPosition))) {
                    wanted.putIfAbsent(pos, KithPlants.TREE_LEAVES.get().defaultBlockState()
                            .setValue(LimbBlock.FACING, slot.facing()).setValue(TreeLeavesBlock.PART, part));
                }
            }
        }
        List<BlockPos> gone = new ArrayList<>();
        for (BlockPos pos : getSpace()) {
            if (!wanted.containsKey(pos) && !pos.equals(worldPosition) && isOwn(level, pos, level.getBlockState(pos))) {
                gone.add(pos.immutable());
            }
        }
        wanted.entrySet().removeIf(entry -> !isFree(level, entry.getKey()));
        gone.forEach(pos -> level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL));
        wanted.forEach((pos, state) -> {
            if (level.getBlockState(pos) != state) {
                level.setBlock(pos, state, Block.UPDATE_ALL);
            }
        });
        building = false;
    }

    /** Somebody broke these leaves. They grow back later, a few at a time. */
    void loseLeaves(BlockPos pos) {
        bare.add(pos.subtract(worldPosition).immutable());
        setChanged();
    }

    private void regrowLeaves() {
        bare.removeAll(bare.stream().limit(LEAVES_PER_TICK).toList());
    }

    /** Everywhere it could have blocks. */
    private Iterable<BlockPos> getSpace() {
        return BlockPos.betweenClosed(worldPosition.offset(-TreeShape.REACH, 0, -TreeShape.REACH),
                worldPosition.offset(TreeShape.REACH, TreeShape.TALLEST + TreeShape.CROWN, TreeShape.REACH));
    }

    boolean isBuilding() {
        return building;
    }

    /** Not if something was built where the branch would be. */
    private boolean isThere(int slot) {
        BlockPos limb = getSlots().get(slot).getLimb(worldPosition);
        return level.getBlockState(limb).is(KithPlants.TREE_LIMB) && isOwn(level, limb, level.getBlockState(limb));
    }

    // Growing

    void grow(ServerLevel level, RandomSource random) {
        if (random.nextFloat() < GROWTH_CHANCE) {
            growTrunk(random);
        }
        for (int slot = 0; slot < branches.size(); slot++) {
            Branch branch = branches.get(slot);
            if (!isThere(slot)) {
                continue;
            }
            if (branch.isRipe()) {
                if (branch.kind().fallsByItself() && random.nextFloat() < FALL_CHANCE
                        && level.hasNearbyAlivePlayer(worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), FALLS_NEAR)) {
                    dropFruit(slot);
                }
            } else if (!branch.isGrown() && random.nextFloat() < (branch.isStub() ? SPROUT_CHANCE : BRANCH_CHANCE)) {
                growBranch(slot);
            }
        }
        for (Branch.Variety variety : getVarieties()) {
            if (canTurnSeason(variety) && random.nextFloat() < FRUIT_CHANCE / TreeLooks.fillingTime(variety.strain().looks())) {
                turnSeason(variety);
            }
        }
        regrowLeaves();
        build(level);
        changed();
    }

    /** Whether the trunk can still get taller. Something above it keeps it from doing so. */
    boolean canGrowTrunk() {
        int next = TreeShape.getHeight(grown + 1);
        return grown < TreeShape.getMostGrown(getStrength())
                && (next == 0 || isFree(level, worldPosition.above(next)) && (next < 2 || isFree(level, worldPosition.above(next - 1))));
    }

    void growTrunk(RandomSource random) {
        if (!canGrowTrunk()) {
            return;
        }
        grown++;
        if (grown == 1) {
            for (int i = 0; i < GENERATIONS; i++) {
                strain = strain.vary(random, Climate.of(level.getBiome(worldPosition).value()), TreeLooks.kinds(kind));
            }
        }
        while (branches.size() < getSlots().size()) {
            branches.add(Branch.own(kind, strain, 1));
        }
    }

    void growBranch(int slot) {
        branches.set(slot, branches.get(slot).grow());
    }

    private Set<Branch.Variety> getVarieties() {
        return branches.stream().map(Branch::variety).collect(Collectors.toCollection(LinkedHashSet::new));
    }

    /**
     * All branches of one variety flower and bear together, and grafts of another keep their own time (Benji's rule). One
     * that is bare in between has been picked, or wasn't grown in time.
     */
    private int getSeason(Branch.Variety variety) {
        return branches.stream().filter(branch -> branch.variety().equals(variety)).mapToInt(Branch::fruit).max().orElse(Branch.BARE);
    }

    /** It waits with flowering for young branches to grow, and for all of its fruit to be gone. */
    boolean canTurnSeason(Branch.Variety variety) {
        int season = getSeason(variety);
        if (season != Branch.BARE) {
            return season != Branch.RIPE;
        }
        boolean any = false;
        for (int slot = 0; slot < branches.size(); slot++) {
            Branch branch = branches.get(slot);
            if (branch.isStub() || !branch.variety().equals(variety) || !isThere(slot)) {
                continue;
            }
            if (!branch.isGrown()) {
                return false;
            }
            any = true;
        }
        return any;
    }

    /** One step on for all branches of a variety, from bare to ripe. */
    void turnSeason(Branch.Variety variety) {
        int season = getSeason(variety);
        boolean beans = season == Branch.BARE && Feeding.isFed(level, worldPosition);
        for (int slot = 0; slot < branches.size(); slot++) {
            Branch branch = branches.get(slot);
            if (branch.isGrown() && branch.fruit() == season && branch.variety().equals(variety) && isThere(slot)) {
                branches.set(slot, season == Branch.BARE ? branch.flower(beans) : branch.withFruit(season + 1));
                proven |= season + 1 == Branch.RIPE && !branch.grafted();
            }
        }
    }

    /** What bone meal helps: the branch it is used on, all of its variety once that one is grown, or the trunk. */
    boolean canBoost(int slot) {
        Branch branch = getBranch(slot);
        return branch == null ? canGrowTrunk() : !branch.isGrown() || canTurnSeason(branch.variety());
    }

    /** How many branches a boost helps, which makes it less likely to work. */
    int countBoosted(int slot) {
        Branch branch = getBranch(slot);
        return branch == null || !branch.isGrown() ? 1
                : (int) branches.stream().filter(other -> other.isGrown() && other.variety().equals(branch.variety())).count();
    }

    void boost(int slot, RandomSource random) {
        if (getBranch(slot) == null) {
            growTrunk(random);
        } else if (getBranch(slot).isGrown()) {
            turnSeason(getBranch(slot).variety());
        } else {
            growBranch(slot);
        }
        build(level);
        changed();
    }

    // Harvest

    public int countFruits(int slot) {
        return branches.get(slot).countFruits(getStepsOff());
    }

    private ItemStack takeFruit(int slot) {
        Branch branch = branches.get(slot);
        ItemStack fruit = TreeItem.of(branch.kind().getFruit(), branch.strain(), countFruits(slot));
        branches.set(slot, branch.withFruit(Branch.BARE));
        return fruit;
    }

    ItemStack pick(int slot) {
        ItemStack fruit = takeFruit(slot);
        changed();
        return fruit;
    }

    public boolean hasRipe() {
        return branches.stream().anyMatch(Branch::isRipe);
    }

    /** Shakes down what is on a few of the branches. */
    void shake() {
        List<Integer> ripe = new ArrayList<>();
        for (int slot = 0; slot < branches.size(); slot++) {
            if (branches.get(slot).isRipe() && isThere(slot)) {
                ripe.add(slot);
            }
        }
        for (int i = 0; i < BRANCHES_PER_SHAKE && !ripe.isEmpty(); i++) {
            dropFruit(ripe.remove(level.random.nextInt(ripe.size())));
        }
        changed();
    }

    /** Each lands on the ground under where it hung, rather than on the leaves below. */
    private void dropFruit(int slot) {
        ItemStack fruits = takeFruit(slot);
        TreeShape.Slot where = getSlots().get(slot);
        for (int i = 0; !fruits.isEmpty(); i++) {
            BlockPos hangs = TreeShape.getFruitPos(where, worldPosition, i % TreeLooks.MOST_FRUITS);
            BlockPos lowest = hangs;
            for (BlockPos pos = hangs; pos.getY() >= worldPosition.getY(); pos = pos.below()) {
                if (isOwn(level, pos, level.getBlockState(pos))) {
                    lowest = pos;
                }
            }
            Vec3 from = Vec3.atBottomCenterOf(lowest).subtract(0, 0.4, 0);
            ItemEntity falling = new ItemEntity(level, from.x, from.y, from.z, fruits.split(1),
                    (level.random.nextFloat() - 0.5) * 0.08, 0, (level.random.nextFloat() - 0.5) * 0.08);
            falling.setDefaultPickUpDelay();
            level.addFreshEntity(falling);
            if (level instanceof ServerLevel server) {
                server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, KithPlants.TREE_LEAVES.get().defaultBlockState()),
                        hangs.getX() + 0.5, hangs.getY(), hangs.getZ() + 0.5, 3, 0.4, 0.1, 0.4, 0);
            }
        }
        level.playSound(null, where.getLimb(worldPosition), SoundEvents.AZALEA_LEAVES_FALL, SoundSource.BLOCKS, 1, 0.8F + level.random.nextFloat() * 0.3F);
    }

    // Cutting and grafting

    public boolean canCut(int slot) {
        Branch branch = getBranch(slot);
        return branch != null && branch.isGrown();
    }

    /** What a branch bears shows only once it has. Otherwise players could cut young trees to read what they became. */
    public boolean isProven(int slot) {
        Branch branch = getBranch(slot);
        return branch != null && (branch.grafted() ? branch.proven() : proven);
    }

    ItemStack getCuttings(int slot, int count) {
        Branch branch = branches.get(slot);
        ItemStack cuttings = TreeItem.of(branch.kind().getBranch(), branch.strain(), count);
        if (!isProven(slot)) {
            cuttings.set(KithPlants.UNPROVEN, Unit.INSTANCE);
        }
        return cuttings;
    }

    /** Leaves a stub, which others can be grafted onto. If they aren't, the tree sprouts there again by itself. */
    List<ItemStack> cut(int slot, int cuttings) {
        List<ItemStack> drops = new ArrayList<>();
        Branch branch = branches.get(slot);
        if (branch.isRipe()) {
            drops.add(takeFruit(slot));
        }
        if (canCut(slot)) {
            drops.add(getCuttings(slot, cuttings));
        }
        branches.set(slot, Branch.own(kind, strain, 0));
        // What grows here next has all of its leaves
        TreeShape.Slot where = getSlots().get(slot);
        TreeShape.getCells(where.facing()).forEach(cell -> bare.remove(cell.from(where.getLimb(BlockPos.ZERO), where.facing())));
        return drops;
    }

    List<ItemStack> cut(int slot) {
        List<ItemStack> drops = cut(slot, CUTTINGS);
        build(level);
        changed();
        return drops;
    }

    public boolean canGraft(int slot) {
        Branch branch = getBranch(slot);
        return branch != null && branch.isStub();
    }

    void graft(int slot, TreeKind kind, Strain graft, boolean proven) {
        branches.set(slot, Branch.graft(kind, graft, proven));
        build(level);
        changed();
    }

    /** The limb was broken off. The tree puts back the stub later. */
    void loseLimb(int slot) {
        List<ItemStack> drops = cut(slot, 1);
        BlockPos limb = getSlots().get(slot).getLimb(worldPosition);
        drop(limb, drops);
        building = true;
        for (BlockPos pos : getSpace()) {
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof TreeLeavesBlock leaves && limb.equals(leaves.getLimb(pos, state))) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
        building = false;
        dropsNothing = false;
        changed();
    }

    // Felling

    void dropNothing() {
        dropsNothing = true;
    }

    private void drop(BlockPos pos, List<ItemStack> stacks) {
        if (!dropsNothing && level.getGameRules().getBoolean(GameRules.RULE_DOBLOCKDROPS)) {
            stacks.forEach(stack -> Block.popResource(level, pos, stack));
        }
    }

    /** The whole tree comes down with any part of its trunk. Its grafts can be used again. */
    void fell(BlockPos broken) {
        List<ItemStack> drops = new ArrayList<>();
        drops.add(TreeItem.of(kind.getSeed(), getSeedStrain(), 1));
        for (int at = 0; at < getHeight(); at++) {
            drops.add(TreeShape.getThickness(getStrength(), getHeight(), at) < LOG_THICKNESS ? new ItemStack(Items.STICK, 2) : new ItemStack(kind.getLog()));
        }
        for (int slot = 0; slot < branches.size(); slot++) {
            Branch branch = branches.get(slot);
            if (branch.isRipe()) {
                drops.add(takeFruit(slot));
            }
            if (branch.grafted()) {
                drops.add(getCuttings(slot, 1));
            }
        }
        drop(broken, drops);
        building = true;
        List<BlockPos> own = new ArrayList<>();
        for (BlockPos pos : getSpace()) {
            if (!pos.equals(broken) && !pos.equals(worldPosition) && isOwn(level, pos, level.getBlockState(pos))) {
                own.add(pos.immutable());
            }
        }
        own.forEach(pos -> {
            level.levelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, pos, Block.getId(level.getBlockState(pos)));
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        });
        if (!broken.equals(worldPosition)) {
            level.setBlock(worldPosition, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
    }

    // Saving and sending

    private void changed() {
        setChanged();
        if (level != null) {
            if (level.isClientSide) {
                requestModelDataUpdate();
            }
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putString("Kind", kind.key());
        Strain.CODEC.encodeStart(NbtOps.INSTANCE, strain).ifSuccess(saved -> tag.put("Strain", saved));
        if (planted != null) {
            Strain.CODEC.encodeStart(NbtOps.INSTANCE, planted).ifSuccess(saved -> tag.put("Planted", saved));
        }
        tag.putBoolean("Proven", proven);
        tag.putInt("Grown", grown);
        Branch.CODEC.listOf().encodeStart(NbtOps.INSTANCE, List.copyOf(branches)).ifSuccess(saved -> tag.put("Branches", saved));
        tag.putLongArray("Bare", bare.stream().mapToLong(BlockPos::asLong).toArray());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        kind = TreeKind.CODEC.parse(NbtOps.INSTANCE, tag.get("Kind")).result().orElse(TreeKind.CHESTNUT);
        strain = Strain.CODEC.parse(NbtOps.INSTANCE, tag.get("Strain")).result().orElse(kind.getWild());
        planted = tag.contains("Planted") ? Strain.CODEC.parse(NbtOps.INSTANCE, tag.get("Planted")).result().orElse(null) : null;
        proven = tag.getBoolean("Proven");
        grown = Math.clamp(tag.getInt("Grown"), 0, TreeShape.getMostGrown(getStrength()));
        branches.clear();
        Branch.CODEC.listOf().parse(NbtOps.INSTANCE, tag.get("Branches")).ifSuccess(branches::addAll);
        bare.clear();
        for (long pos : tag.getLongArray("Bare")) {
            bare.add(BlockPos.of(pos));
        }
        // As many as its height has, whatever was saved
        int slots = getSlots().size();
        while (branches.size() > slots) {
            branches.removeLast();
        }
        while (branches.size() < slots) {
            branches.add(Branch.own(kind, strain, 1));
        }
        // Trees from before they had seasons
        for (Branch.Variety variety : getVarieties()) {
            int season = getSeason(variety);
            branches.replaceAll(branch -> branch.fruit() == Branch.BARE || branch.fruit() == season || !branch.variety().equals(variety) ? branch
                    : branch.withFruit(season == Branch.RIPE ? Branch.BARE : season));
        }
        sentOff = tag.contains("StepsOff") ? tag.getInt("StepsOff") : UNKNOWN;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = saveCustomOnly(registries);
        tag.putInt("StepsOff", getStepsOff());
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(Connection connection, ClientboundBlockEntityDataPacket packet, HolderLookup.Provider registries) {
        super.onDataPacket(connection, packet, registries);
        requestModelDataUpdate();
        // All of the tree is drawn from this, and it can be in several sections of the chunk and its neighbors
        int top = TreeShape.TALLEST + TreeShape.CROWN;
        for (int x = -TreeShape.REACH; x <= TreeShape.REACH; x += TreeShape.REACH) {
            for (int z = -TreeShape.REACH; z <= TreeShape.REACH; z += TreeShape.REACH) {
                for (int y = 0; y <= top; y += top) {
                    BlockPos pos = worldPosition.offset(x, y, z);
                    level.sendBlockUpdated(pos, level.getBlockState(pos), level.getBlockState(pos), Block.UPDATE_ALL);
                }
            }
        }
    }

    @Override
    public ModelData getModelData() {
        return level == null ? ModelData.EMPTY : ModelData.builder().with(VIEW,
                new View(kind, getStrength(), grown, getBranches(), getSlots(), getStepsOff(), getSeed())).build();
    }
}
