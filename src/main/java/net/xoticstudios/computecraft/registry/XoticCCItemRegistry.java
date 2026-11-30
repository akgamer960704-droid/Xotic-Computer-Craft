package net.xoticstudios.computecraft.registry;

import net.minecraft.world.item.Item;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import net.xoticstudios.computecraft.XoticCCMod;
import net.xoticstudios.computecraft.item.XoticLinkKeyItem;

public final class XoticCCItemRegistry {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, XoticCCMod.MOD_ID);

    public static final RegistryObject<Item> XOTIC_LINK_KEY = ITEMS.register(
            "xotic_link_key",
            () -> new XoticLinkKeyItem(new Item.Properties().stacksTo(1))
    );

    private XoticCCItemRegistry() {
    }
}
