package com.mcmodders.bakersbounty.registry;

import com.mcmodders.bakersbounty.BakersBounty;
import com.mcmodders.bakersbounty.blockentities.DoughBlockEntity;
import com.mcmodders.bakersbounty.blockentities.QuernBlockEntity;
import com.mcmodders.bakersbounty.blockentities.StarterBlockEntity;
import com.mcmodders.bakersbounty.blockentities.StoneOvenBlockEntity;
import com.mcmodders.bakersbounty.blockentities.StookBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, BakersBounty.MODID);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<QuernBlockEntity>> QUERN =
            BLOCK_ENTITIES.register("quern", () ->
                    BlockEntityType.Builder.of(QuernBlockEntity::new, ModBlocks.QUERN.get())
                            .build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<StookBlockEntity>> STOOK =
            BLOCK_ENTITIES.register("stook", () ->
                    BlockEntityType.Builder.of(StookBlockEntity::new,
                                    ModBlocks.WHEAT_STOOK.get(), ModBlocks.EINKORN_STOOK.get())
                            .build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<StoneOvenBlockEntity>> STONE_OVEN =
            BLOCK_ENTITIES.register("stone_oven", () ->
                    BlockEntityType.Builder.of(StoneOvenBlockEntity::new, ModBlocks.STONE_OVEN.get())
                            .build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DoughBlockEntity>> DOUGH =
            BLOCK_ENTITIES.register("dough", () ->
                    BlockEntityType.Builder.of(DoughBlockEntity::new, ModBlocks.DOUGH.get())
                            .build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<StarterBlockEntity>> STARTER =
            BLOCK_ENTITIES.register("starter", () ->
                    BlockEntityType.Builder.of(StarterBlockEntity::new, ModBlocks.STARTER.get())
                            .build(null));
}
