package net.xoticstudios.computecraft.registry;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import net.xoticstudios.computecraft.XoticCCMod;
import net.xoticstudios.computecraft.block.XoticDesktopUnitBlock;

import java.util.function.Supplier;

public final class XoticCCBlockRegistry {
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, XoticCCMod.MOD_ID);

    public static final RegistryObject<Block> XOTIC_DESKTOP_UNIT = registerBlockWithItem(
            "xotic_desktop_unit",
            () -> new XoticDesktopUnitBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(3.5F, 6.0F)
                    .sound(SoundType.METAL)
                    .requiresCorrectToolForDrops()
                    .noOcclusion()
                    .lightLevel(state -> 6))
    );

    private static <T extends Block> RegistryObject<T> registerBlockWithItem(String name, Supplier<T> blockSupplier) {
        RegistryObject<T> registered = BLOCKS.register(name, blockSupplier);
        XoticCCItemRegistry.ITEMS.register(name, () -> new BlockItem(registered.get(), new Item.Properties()));
        return registered;
    }

    private XoticCCBlockRegistry() {
    }
}
