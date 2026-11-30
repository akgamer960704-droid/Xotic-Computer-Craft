package net.xoticstudios.computecraft.registry;

import net.minecraft.world.inventory.MenuType;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import net.xoticstudios.computecraft.XoticCCMod;
import net.xoticstudios.computecraft.menu.XoticDesktopMenu;

public final class XoticCCMenuRegistry {
    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(ForgeRegistries.MENU_TYPES, XoticCCMod.MOD_ID);

    public static final RegistryObject<MenuType<XoticDesktopMenu>> XOTIC_DESKTOP_MENU =
            MENUS.register("xotic_desktop_menu", () -> IForgeMenuType.create(XoticDesktopMenu::new));

    private XoticCCMenuRegistry() {
    }
}
