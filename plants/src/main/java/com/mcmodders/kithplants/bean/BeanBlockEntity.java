package com.mcmodders.kithplants.bean;

import com.mcmodders.foodways.breeding.Climate;
import com.mcmodders.foodways.breeding.Looks;
import com.mcmodders.foodways.breeding.Strain;
import com.mcmodders.kithplants.KithPlants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * In the foot, everything about a bean plant. In the blocks above, only which fence the vine climbs there. It never ticks, so
 * a big field costs nothing.
 *
 * <p>The plant climbs first and flowers once it can go no further. Pods that are picked green come again. Once one has dried,
 * the plant makes no more, and it is gone when the last one is picked.
 */
public class BeanBlockEntity extends BlockEntity {

    /** What the model needs to know about the plant, for each of its blocks from the foot up. */
    public record View(List<Integer> foliage, List<Pods> pods, boolean withered, Looks looks, long seed) {
    }

    /** In the foot. */
    public static final ModelProperty<View> VIEW = new ModelProperty<>();
    /** In every block with a post. */
    public static final ModelProperty<Block> FENCE = new ModelProperty<>();

    public static final BlockState PLAIN_POST = Blocks.OAK_FENCE.defaultBlockState();

    /** Steps for the leaves of each block. */
    public static final int FULL = 2;

    /** For each random tick, which comes about once in 68 seconds. */
    private static final float GROWTH_CHANCE = 1 / 3F;
    /** They wait for about 7 minutes before they take whatever pollen comes. */
    private static final float LOSE_FLOWERS_CHANCE = 0.5F;
    /** In blocks (Benji's idea), to flowers that this one can be pollinated from without help. */
    private static final int POLLEN_REACH = 8;
    /** Of the pods on a wild vine. The others have dried. */
    private static final float WILD_GREEN = 0.3F;

    private Block fence = Blocks.AIR;

    // Only in the foot
    private Bean bean = Bean.pure(BeanLooks.WILD);
    /** Two for each block. */
    private int grown;
    private final Pods[] pods = new Pods[BeanLooks.TALLEST];
    /** Whether any pod has dried yet. */
    private boolean dried;

    private boolean lost;
    private boolean dropsNothing;

    /** Without anything planted or loaded into it, one on a sapling is a wild plant with its pods. */
    public BeanBlockEntity(BlockPos pos, BlockState state) {
        super(KithPlants.BEAN_ENTITY.get(), pos, state);
        Arrays.fill(pods, Pods.EMPTY);
        if (state.getBlock() instanceof BeanPlantBlock && state.getValue(BeanPlantBlock.ON_SAPLING) && state.getValue(BeanPart.SECTION) == 0) {
            RandomSource random = RandomSource.create(Mth.getSeed(pos));
            bean = Bean.wild(random);
            grown = BeanLooks.TALLEST * FULL;
            dried = true;
            int alwaysDry = random.nextInt(BeanLooks.TALLEST);
            for (int section = 0; section < BeanLooks.TALLEST; section++) {
                pods[section] = new Pods(section != alwaysDry && random.nextFloat() < WILD_GREEN ? Pods.GREEN : Pods.DRY, 1,
                        Optional.of(Bean.cross(random, bean, bean, bean.suits())));
            }
        }
    }

    // What it is

    void plant(Bean bean) {
        this.bean = bean;
        grown = 0;
        dried = false;
        Arrays.fill(pods, Pods.EMPTY);
        changed();
    }

    public Bean getBean() {
        return bean;
    }

    public Strain getStrain() {
        return bean.strain();
    }

    ItemStack getSeed() {
        return BeanItem.of(bean, 1);
    }

    public int getBredHeight() {
        return BeanLooks.height(getStrain().looks());
    }

    public int getHeight() {
        return Math.max(1, Mth.positiveCeilDiv(grown, FULL));
    }

    /** From 0, just sprouted or just started in this block, to {@link #FULL}. */
    public int getFoliage(int section) {
        return Math.clamp(grown - section * FULL, 0, FULL);
    }

    public Pods getPods(int section) {
        return pods[section];
    }

    public boolean isGrown() {
        return grown >= FULL;
    }

    public boolean isWithered() {
        return dried;
    }

    private int getStepsOff() {
        return bean.suits().distance(getClimate());
    }

    private Climate getClimate() {
        return Climate.of(level.getBiome(worldPosition).value());
    }

    // The post

    void setFence(Block block) {
        fence = block;
        changed();
    }

    /** What is left of this block without the vine. */
    BlockState getPost(BlockState state) {
        if (!(fence instanceof FenceBlock)) {
            return state.getBlock() instanceof BeanVineBlock ? copyConnections(state, PLAIN_POST) : Blocks.AIR.defaultBlockState();
        }
        return copyConnections(state, fence.defaultBlockState());
    }

    public static BlockState copyConnections(BlockState from, BlockState to) {
        for (Property<?> property : List.<Property<?>>of(FenceBlock.NORTH, FenceBlock.EAST, FenceBlock.SOUTH, FenceBlock.WEST, FenceBlock.WATERLOGGED)) {
            to = copy(from, to, property);
        }
        return to;
    }

    private static <T extends Comparable<T>> BlockState copy(BlockState from, BlockState to, Property<T> property) {
        return from.hasProperty(property) ? to.trySetValue(property, from.getValue(property)) : to;
    }

    /** Puts the vine on a fence that stands here. */
    static void wrap(Level level, BlockPos pos, BlockState post, int section) {
        level.setBlock(pos, copyConnections(post, KithPlants.BEAN_VINE.get().defaultBlockState()).setValue(BeanPart.SECTION, section), Block.UPDATE_ALL);
        if (level.getBlockEntity(pos) instanceof BeanBlockEntity part) {
            part.setFence(post.getBlock());
        }
    }

    /** Somebody put in the post that this plant was missing. The plant moves into the block that has one. */
    void putPost(BlockState post) {
        Level level = this.level;
        CompoundTag plant = saveWithoutMetadata(level.registryAccess());
        wrap(level, worldPosition, Block.updateFromNeighbourShapes(post, level, worldPosition), 0);
        if (level.getBlockEntity(worldPosition) instanceof BeanBlockEntity moved && moved != this) {
            moved.loadWithComponents(plant, level.registryAccess());
            moved.setFence(post.getBlock());
        }
    }

    // Growing

    /** Whether there is a post for it to climb on to, or its leaves aren't out yet. */
    private boolean canClimb() {
        if (dried || grown >= getBredHeight() * FULL && grown >= FULL) {
            return false;
        }
        return grown < FULL || grown % FULL != 0
                || getBlockState().getBlock() instanceof BeanVineBlock && BeanPart.isPost(level.getBlockState(worldPosition.above(grown / FULL)));
    }

    private void climb(RandomSource random) {
        grown++;
        if (grown > FULL && grown % FULL == 1) {
            BlockPos next = worldPosition.above(getHeight() - 1);
            wrap(level, next, level.getBlockState(next), getHeight() - 1);
        }
        changed();
    }

    private boolean canFlower(int section) {
        return pods[section].isEmpty() && !dried && !canClimb() && BeanLooks.pods(getStrain(), section, getHeight(), getStepsOff()) > 0;
    }

    private void ripen(int section, RandomSource random) {
        if (pods[section].isFlowering()) {
            pollinate(section, findMate(random), random);
            return;
        }
        pods[section] = pods[section].isEmpty() ? Pods.flowers(BeanLooks.pods(getStrain(), section, getHeight(), getStepsOff())) : pods[section].next();
        dried |= pods[section].isDry();
        changed();
    }

    /** One block of it, for one random tick. */
    void grow(int section, RandomSource random) {
        if (section >= getHeight() || random.nextFloat() >= GROWTH_CHANCE) {
            return;
        }
        if (section == getHeight() - 1 && canClimb()) {
            climb(random);
        } else if (pods[section].isFlowering() && random.nextFloat() >= LOSE_FLOWERS_CHANCE) {
            // Time for somebody with a feather
            return;
        } else if (pods[section].stage() == Pods.YOUNG && random.nextFloat() * BeanLooks.fillingTime(getStrain().looks()) >= 1) {
            // Bigger beans take longer to fill their pods
            return;
        } else if (canFlower(section) || !pods[section].isEmpty() && !pods[section].isDry()) {
            ripen(section, random);
        }
    }

    /** Bone meal never dries a pod, or it would end a plant that somebody wanted more green ones from. */
    boolean canBoost(int section) {
        return canClimb() || canFlower(section) || !pods[section].isEmpty() && !pods[section].canPick();
    }

    void boost(int section, RandomSource random) {
        if (canClimb()) {
            climb(random);
        } else if (canBoost(section)) {
            ripen(section, random);
        }
    }

    // Pollinating

    public boolean isFlowering(int section) {
        return pods[section].isFlowering();
    }

    /** What is in every pod of this block from now on. Each block is pollinated by itself. */
    void pollinate(int section, Bean father, RandomSource random) {
        pods[section] = pods[section].pollinated(Bean.cross(random, bean, father, getClimate()));
        changed();
    }

    /** Another plant that flowers nearby, or this one if there is none. */
    private Bean findMate(RandomSource random) {
        List<Bean> mates = new ArrayList<>();
        ChunkPos from = new ChunkPos(worldPosition.offset(-POLLEN_REACH, 0, -POLLEN_REACH));
        ChunkPos to = new ChunkPos(worldPosition.offset(POLLEN_REACH, 0, POLLEN_REACH));
        ChunkPos.rangeClosed(from, to).forEach(pos -> {
            LevelChunk chunk = level.getChunkSource().getChunkNow(pos.x, pos.z);
            if (chunk != null) {
                chunk.getBlockEntities().forEach((where, other) -> {
                    if (other != this && where.closerThan(worldPosition, POLLEN_REACH + 1) && other instanceof BeanBlockEntity plant
                            && Arrays.stream(plant.pods).anyMatch(Pods::isFlowering)) {
                        mates.add(plant.bean);
                    }
                });
            }
        });
        return mates.isEmpty() ? bean : mates.get(random.nextInt(mates.size()));
    }

    // Feeding

    boolean isFeeding() {
        return !dried && !lost && grown >= FULL;
    }

    void feed(ServerLevel level, RandomSource random) {
        if (isFeeding()) {
            Feeding.feed(level, worldPosition, getStrain(), random);
        }
    }

    // Harvest

    private List<ItemStack> takePods(int section) {
        Pods taken = pods[section];
        pods[section] = Pods.EMPTY;
        if (taken.isDry()) {
            Bean inside = taken.beans().orElse(bean);
            return List.of(BeanItem.of(inside, taken.count() * BeanLooks.beansInPod(inside.strain().looks())));
        }
        return taken.isGreen() ? List.of(GreenBeanItem.of(getStrain(), taken.count())) : List.of();
    }

    List<ItemStack> pick(int section) {
        List<ItemStack> harvest = takePods(section);
        changed();
        endIfEmpty();
        return harvest;
    }

    /** Nothing more comes of a plant that has started to dry. */
    private void endIfEmpty() {
        if (!lost && dried && Arrays.stream(pods).allMatch(Pods::isEmpty)) {
            lose(0);
            takeOff(0);
        }
    }

    // Losing it

    /** Leaves the posts from this block up, or nothing where there are none. */
    private void takeOff(int from) {
        Level level = this.level;
        for (int section = BeanLooks.TALLEST - 1; section >= from; section--) {
            BlockPos pos = worldPosition.above(section);
            BlockState state = level.getBlockState(pos);
            if (BeanPart.isPart(state, section) && level.getBlockEntity(pos) instanceof BeanBlockEntity part) {
                level.setBlock(pos, part.getPost(state), Block.UPDATE_ALL);
            }
        }
    }

    void dropNothing() {
        dropsNothing = true;
    }

    /** The vine is gone from this block, so it comes down from there up. */
    void lose(int from) {
        int height = getHeight();
        if (lost || from >= height) {
            return;
        }
        boolean onSapling = getBlockState().getBlock() instanceof BeanPlantBlock && getBlockState().getValue(BeanPlantBlock.ON_SAPLING);
        List<ItemStack> drops = new ArrayList<>();
        for (int section = from; section < height; section++) {
            drops.addAll(takePods(section));
            if (onSapling) {
                drops.add(new ItemStack(Items.STICK));
            }
        }
        if (from == 0) {
            lost = true;
            if (!dried) {
                drops.add(getSeed());
            }
        } else {
            grown = from * FULL;
        }
        if (!dropsNothing) {
            drops.forEach(stack -> Block.popResource(level, worldPosition.above(from), stack));
        }
        dropsNothing = false;
        takeOff(from + 1);
        if (!lost) {
            changed();
            endIfEmpty();
        }
    }

    // Saving and sending

    private void changed() {
        setChanged();
        if (level == null) {
            return;
        }
        if (level.isClientSide) {
            requestModelDataUpdate();
        }
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (fence != Blocks.AIR) {
            tag.putString("Fence", BuiltInRegistries.BLOCK.getKey(fence).toString());
        }
        if (getBlockState().getValue(BeanPart.SECTION) > 0) {
            return;
        }
        Bean.CODEC.encodeStart(NbtOps.INSTANCE, bean).ifSuccess(saved -> tag.put("Bean", saved));
        tag.putInt("Grown", grown);
        tag.putBoolean("Dried", dried);
        Pods.CODEC.listOf().encodeStart(NbtOps.INSTANCE, List.of(pods)).ifSuccess(saved -> tag.put("Pods", saved));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        ResourceLocation id = ResourceLocation.tryParse(tag.getString("Fence"));
        fence = id == null || !tag.contains("Fence") ? Blocks.AIR : BuiltInRegistries.BLOCK.get(id);
        if (!tag.contains("Bean")) {
            return;
        }
        bean = Bean.CODEC.parse(NbtOps.INSTANCE, tag.get("Bean")).result().orElse(Bean.pure(BeanLooks.WILD));
        grown = Math.clamp(tag.getInt("Grown"), 0, BeanLooks.TALLEST * FULL);
        dried = tag.getBoolean("Dried");
        Pods.CODEC.listOf(pods.length, pods.length).parse(NbtOps.INSTANCE, tag.get("Pods")).ifSuccess(saved -> saved.toArray(pods));
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveCustomOnly(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(Connection connection, ClientboundBlockEntityDataPacket packet, HolderLookup.Provider registries) {
        super.onDataPacket(connection, packet, registries);
        requestModelDataUpdate();
        // All of the plant is drawn from this, and it can be in two sections of the chunk
        for (int section = 0; section < BeanLooks.TALLEST; section++) {
            BlockPos pos = worldPosition.above(section);
            level.sendBlockUpdated(pos, level.getBlockState(pos), level.getBlockState(pos), Block.UPDATE_ALL);
        }
    }

    @Override
    public ModelData getModelData() {
        ModelData.Builder data = ModelData.builder();
        if (fence != Blocks.AIR) {
            data.with(FENCE, fence);
        }
        if (getBlockState().getValue(BeanPart.SECTION) == 0) {
            data.with(VIEW, new View(List.of(getFoliage(0), getFoliage(1), getFoliage(2)), List.of(pods), dried, getStrain().looks(), Mth.getSeed(worldPosition)));
        }
        return data.build();
    }
}
