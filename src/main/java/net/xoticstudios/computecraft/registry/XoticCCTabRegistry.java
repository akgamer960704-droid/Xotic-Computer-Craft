package net.xoticstudios.computecraft.registry;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;
import net.xoticstudios.computecraft.XoticCCMod;

public final class XoticCCTabRegistry {
    public static final DeferredRegister<CreativeModeTab> CREATIVE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, XoticCCMod.MOD_ID);

    public static final RegistryObject<CreativeModeTab> XOTIC_CC_TAB = CREATIVE_TABS.register(
            "xotic_cc_main_tab",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.xotic_computecraft.xotic_cc_main_tab"))
                    .icon(() -> new ItemStack(XoticCCBlockRegistry.XOTIC_DESKTOP_UNIT.get()))
                    .displayItems((parameters, output) -> {
                        output.accept(XoticCCBlockRegistry.XOTIC_DESKTOP_UNIT.get());
                        output.accept(XoticCCItemRegistry.XOTIC_LINK_KEY.get());
                    })
                    .build()
    );

    private XoticCCTabRegistry() {
    }
}
