package com.mcmodders.bakersbounty.network;

import com.mcmodders.bakersbounty.BakersBounty;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@EventBusSubscriber(modid = BakersBounty.MODID)
public class ModNetworking {

    private static final String VERSION = "1";

    @SubscribeEvent
    public static void registerPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar(VERSION)
                .playToServer(ShapeDoughPayload.TYPE, ShapeDoughPayload.STREAM_CODEC, ShapeDoughPayload::handle)
                .playToServer(ShapeDoughBlockPayload.TYPE, ShapeDoughBlockPayload.STREAM_CODEC, ShapeDoughBlockPayload::handle);
    }
}
