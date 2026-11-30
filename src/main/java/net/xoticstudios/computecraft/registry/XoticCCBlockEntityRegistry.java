package net.xoticstudios.computecraft.registry;

import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import net.xoticstudios.computecraft.XoticCCMod;
import net.xoticstudios.computecraft.blockentity.XoticDesktopBlockEntity;

public final class XoticCCBlockEntityRegistry {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, XoticCCMod.MOD_ID);

    public static final RegistryObject<BlockEntityType<XoticDesktopBlockEntity>> XOTIC_DESKTOP_ENTITY =
            BLOCK_ENTITIES.register(
                    "xotic_desktop_entity",
                    () -> BlockEntityType.Builder.of(
                            XoticDesktopBlockEntity::new,
                            XoticCCBlockRegistry.XOTIC_DESKTOP_UNIT.get()
                    ).build(null)
            );

    private XoticCCBlockEntityRegistry() {
    }
}
