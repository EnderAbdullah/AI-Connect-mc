package com.enderabdullah.aiconnect;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value = "aiconnect", dist = Dist.CLIENT)
public final class AiConnectNeoForge {
    public AiConnectNeoForge() {
        NeoForge.EVENT_BUS.addListener((RegisterClientCommandsEvent event) ->
                AiCommands.register(event.getDispatcher(), FMLPaths.CONFIGDIR.get()));
    }
}
