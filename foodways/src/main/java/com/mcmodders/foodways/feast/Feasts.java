package com.mcmodders.foodways.feast;

import com.mcmodders.foodways.Foodways;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;

/** Everything that feasts add to the game. */
public final class Feasts {

    private static final DeferredRegister.DataComponents DATA_COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, Foodways.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Foodways.MODID);
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Foodways.MODID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Foodways.MODID);
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, Foodways.MODID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, Foodways.MODID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, Foodways.MODID);
    private static final DeferredRegister<MapCodec<? extends IGlobalLootModifier>> LOOT_MODIFIERS =
            DeferredRegister.create(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, Foodways.MODID);

    /** What the villagers of a profession like to eat and what they give: data/foodways/data_maps/villager_profession/guest.json. */
    public static final DataMapType<VillagerProfession, GuestKind> GUEST = DataMapType
            .builder(Foodways.id("guest"), Registries.VILLAGER_PROFESSION, GuestKind.CODEC)
            .synced(GuestKind.CODEC, false)
            .build();

    /** On a triangle: its dining room. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<DiningRoom>> ROOM =
            DATA_COMPONENTS.registerComponentType("dining_room", builder -> builder
                    .persistent(DiningRoom.CODEC)
                    .networkSynchronized(DiningRoom.STREAM_CODEC));

    /** On a beater: what it marks. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Mark>> MARK =
            DATA_COMPONENTS.registerComponentType("mark", builder -> builder
                    .persistent(Mark.CODEC)
                    .networkSynchronized(Mark.STREAM_CODEC));

    /** On an invitation: who it is for. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Invited>> INVITED =
            DATA_COMPONENTS.registerComponentType("invited", builder -> builder
                    .persistent(Invited.CODEC)
                    .networkSynchronized(Invited.STREAM_CODEC));

    public static final DeferredBlock<TriangleBlock> TRIANGLE = BLOCKS.registerBlock("triangle", TriangleBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE).sound(SoundType.COPPER).strength(1)
                    .noCollission().noOcclusion().pushReaction(PushReaction.DESTROY));
    public static final DeferredBlock<GiftBlock> GIFT = BLOCKS.registerBlock("gift", GiftBlock::new,
            BlockBehaviour.Properties.of().sound(SoundType.WOOL).instabreak().noCollission().noOcclusion()
                    .noLootTable().pushReaction(PushReaction.DESTROY));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TriangleBlockEntity>> TRIANGLE_ENTITY =
            BLOCK_ENTITIES.register("triangle", () -> BlockEntityType.Builder.of(TriangleBlockEntity::new, TRIANGLE.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<GiftBlockEntity>> GIFT_ENTITY =
            BLOCK_ENTITIES.register("gift", () -> BlockEntityType.Builder.of(GiftBlockEntity::new, GIFT.get()).build(null));

    public static final DeferredItem<TriangleItem> TRIANGLE_ITEM = ITEMS.register("triangle",
            () -> new TriangleItem(TRIANGLE.get(), new Item.Properties().stacksTo(1)));
    public static final DeferredItem<BeaterItem> BEATER = ITEMS.register("triangle_beater",
            () -> new BeaterItem(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<BlankInvitationItem> BLANK_INVITATION = ITEMS.register("blank_invitation",
            () -> new BlankInvitationItem(new Item.Properties()));
    public static final DeferredItem<InvitationItem> INVITATION = ITEMS.register("invitation",
            () -> new InvitationItem(new Item.Properties().stacksTo(16)));

    public static final DeferredHolder<EntityType<?>, EntityType<GuestEntity>> GUEST_ENTITY = ENTITIES.register("guest",
            () -> EntityType.Builder.of(GuestEntity::new, MobCategory.MISC).sized(0.6F, 1.95F).eyeHeight(1.62F)
                    .clientTrackingRange(10).build("guest"));

    public static final DeferredHolder<MenuType<?>, MenuType<PlannerMenu>> PLANNER =
            MENUS.register("planner", () -> IMenuTypeExtension.create(PlannerMenu::new));

    private static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("foodways", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.foodways"))
            .icon(TRIANGLE_ITEM::toStack)
            .displayItems((parameters, output) -> {
                output.accept(TRIANGLE_ITEM);
                output.accept(BEATER);
                output.accept(BLANK_INVITATION);
                BuiltInRegistries.VILLAGER_PROFESSION.stream().filter(Invited::canInvite).map(InvitationItem::of).forEach(output::accept);
            }).build());

    private Feasts() {
    }

    public static void register(IEventBus modEventBus) {
        DATA_COMPONENTS.register(modEventBus);
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        BLOCK_ENTITIES.register(modEventBus);
        ENTITIES.register(modEventBus);
        MENUS.register(modEventBus);
        TABS.register(modEventBus);
        LOOT_MODIFIERS.register("add_invitation", () -> AddInvitationModifier.CODEC);
        LOOT_MODIFIERS.register(modEventBus);
        modEventBus.addListener(RegisterDataMapTypesEvent.class, event -> event.register(GUEST));
        modEventBus.addListener(EntityAttributeCreationEvent.class, event -> event.put(GUEST_ENTITY.get(), GuestEntity.createAttributes().build()));
    }
}
