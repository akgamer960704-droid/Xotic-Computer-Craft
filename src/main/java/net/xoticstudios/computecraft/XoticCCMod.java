package net.xoticstudios.computecraft;

import com.mojang.logging.LogUtils;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.xoticstudios.computecraft.network.XoticCCNetworkChannel;
import net.xoticstudios.computecraft.registry.XoticCCBlockEntityRegistry;
import net.xoticstudios.computecraft.registry.XoticCCBlockRegistry;
import net.xoticstudios.computecraft.registry.XoticCCItemRegistry;
import net.xoticstudios.computecraft.registry.XoticCCMenuRegistry;
import net.xoticstudios.computecraft.registry.XoticCCTabRegistry;
import net.xoticstudios.computecraft.remote.XoticCCRemoteBridge;
import org.slf4j.Logger;

@Mod(XoticCCMod.MOD_ID)
public class XoticCCMod {
    public static final String MOD_ID = "xotic_computecraft";
    public static final Logger LOGGER = LogUtils.getLogger();

    public XoticCCMod() {
        IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();

        XoticCCBlockRegistry.BLOCKS.register(modEventBus);
        XoticCCItemRegistry.ITEMS.register(modEventBus);
        XoticCCBlockEntityRegistry.BLOCK_ENTITIES.register(modEventBus);
        XoticCCMenuRegistry.MENUS.register(modEventBus);
        XoticCCTabRegistry.CREATIVE_TABS.register(modEventBus);

        modEventBus.addListener(this::onCommonSetup);

        MinecraftForge.EVENT_BUS.register(XoticCCRemoteBridge.class);
    }

    private void onCommonSetup(final FMLCommonSetupEvent event) {
        event.enqueueWork(XoticCCNetworkChannel::registerPackets);
    }
}
