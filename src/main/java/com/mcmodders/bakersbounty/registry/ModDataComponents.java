package com.mcmodders.bakersbounty.registry;

import com.mcmodders.bakersbounty.BakersBounty;
import com.mcmodders.bakersbounty.dough.Rise;
import com.mcmodders.bakersbounty.dough.Starter;
import com.mojang.serialization.Codec;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.Unit;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModDataComponents {
    public static final DeferredRegister.DataComponents DATA_COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, BakersBounty.MODID);

    /** On dough that was shaped before it was kneaded smooth, and on the bread baked from it. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Unit>> RUSTIC =
            DATA_COMPONENTS.registerComponentType("rustic", builder -> builder
                    .persistent(Unit.CODEC)
                    .networkSynchronized(StreamCodec.unit(Unit.INSTANCE)));

    /** On dough with starter in it, and on the bread that it changed: how far it has risen, in percent (see Rise). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> RISEN =
            DATA_COMPONENTS.registerComponentType("risen", builder -> builder
                    .persistent(Codec.intRange(0, Rise.TANGY.getPercent()))
                    .networkSynchronized(ByteBufCodecs.VAR_INT));

    /** What is in a bowl of starter. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Starter>> STARTER =
            DATA_COMPONENTS.registerComponentType("starter", builder -> builder
                    .persistent(Starter.CODEC)
                    .networkSynchronized(Starter.STREAM_CODEC));
}
