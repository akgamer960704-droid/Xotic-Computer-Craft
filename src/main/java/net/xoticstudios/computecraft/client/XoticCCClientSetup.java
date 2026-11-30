package net.xoticstudios.computecraft.client;

import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.xoticstudios.computecraft.XoticCCMod;
import net.xoticstudios.computecraft.registry.XoticCCMenuRegistry;

@Mod.EventBusSubscriber(modid = XoticCCMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class XoticCCClientSetup {

    private XoticCCClientSetup() {
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            XoticCCLocalMediaManager.ensureDirectories();
            MenuScreens.register(XoticCCMenuRegistry.XOTIC_DESKTOP_MENU.get(), XoticDesktopScreen::new);
        });
    }
}
