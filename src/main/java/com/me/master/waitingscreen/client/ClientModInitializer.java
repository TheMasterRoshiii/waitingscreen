package com.me.master.waitingscreen.client;

import com.me.master.waitingscreen.Waitingscreen;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid = Waitingscreen.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class ClientModInitializer {

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        WaitingscreenClient.init();
    }
}
