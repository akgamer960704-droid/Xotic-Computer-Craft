package net.xoticstudios.computecraft.item;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.xoticstudios.computecraft.block.XoticDesktopUnitBlock;
import net.xoticstudios.computecraft.blockentity.XoticDesktopBlockEntity;
import net.xoticstudios.computecraft.data.XoticCCLinkedNode;
import net.xoticstudios.computecraft.remote.XoticCCRemoteBridge;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

public class XoticLinkKeyItem extends Item {
    private static final String TAG_ROOT = "XccLinkKeyData";

    public XoticLinkKeyItem(Properties properties) {
        super(properties);
    }

    @Override
    public boolean doesSneakBypassUse(ItemStack stack, LevelReader level, BlockPos pos, Player player) {
        return false;
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return hasStoredNode(stack) || super.isFoil(stack);
    }

    public static boolean hasStoredNode(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag != null && tag.contains(TAG_ROOT);
    }

    public static void storeNodeData(ItemStack stack, BlockPos pos, ResourceLocation dimId,
                                     Direction face, ResourceLocation blockId, String defaultName) {
        CompoundTag data = new CompoundTag();
        data.putInt("XccX", pos.getX());
        data.putInt("XccY", pos.getY());
        data.putInt("XccZ", pos.getZ());
        data.putString("XccDim", dimId.toString());
        data.putString("XccFace", face.getName());
        data.putString("XccBlockId", blockId.toString());
        data.putString("XccName", XoticCCLinkedNode.sanitizeName(defaultName));
        stack.getOrCreateTag().put(TAG_ROOT, data);
    }

    @Nullable
    public static XoticCCLinkedNode readStoredNode(ItemStack stack) {
        CompoundTag root = stack.getTag();
        if (root == null || !root.contains(TAG_ROOT)) {
            return null;
        }
        CompoundTag data = root.getCompound(TAG_ROOT);
        BlockPos pos = new BlockPos(data.getInt("XccX"), data.getInt("XccY"), data.getInt("XccZ"));
        ResourceLocation dim = ResourceLocation.tryParse(data.getString("XccDim"));
        Direction face = Direction.byName(data.getString("XccFace"));
        ResourceLocation blockId = ResourceLocation.tryParse(data.getString("XccBlockId"));
        String name = data.getString("XccName");
        if (dim == null || blockId == null) {
            return null;
        }
        return new XoticCCLinkedNode(UUID.randomUUID(), pos, dim, face == null ? Direction.UP : face, blockId, name, "");
    }

    public static void clearStoredNode(ItemStack stack) {
        CompoundTag root = stack.getTag();
        if (root != null) {
            root.remove(TAG_ROOT);
        }
    }

    public static void transferStoredNodeToComputer(ItemStack keyStack,
                                                    XoticDesktopBlockEntity computerBe,
                                                    ServerPlayer player) {
        XoticCCLinkedNode entry = readStoredNode(keyStack);
        if (entry == null) {
            player.displayClientMessage(
                    Component.translatable("message.xotic_computecraft.key_empty").withStyle(ChatFormatting.YELLOW),
                    true
            );
            return;
        }

        Level level = computerBe.getLevel();
        if (level == null) {
            return;
        }

        ResourceLocation computerDim = level.dimension().location();
        if (!computerDim.equals(entry.getDimensionId())) {
            player.displayClientMessage(
                    Component.translatable("message.xotic_computecraft.wrong_dimension").withStyle(ChatFormatting.RED),
                    true
            );
            return;
        }

        if (computerBe.containsNodeAt(entry.getTargetPos(), entry.getDimensionId())) {
            player.displayClientMessage(
                    Component.translatable("message.xotic_computecraft.already_linked").withStyle(ChatFormatting.YELLOW),
                    true
            );
            return;
        }

        if (computerBe.getLinkedNodes().size() >= XoticDesktopBlockEntity.MAX_LINKED_NODES) {
            player.displayClientMessage(
                    Component.translatable("message.xotic_computecraft.computer_full", XoticDesktopBlockEntity.MAX_LINKED_NODES)
                            .withStyle(ChatFormatting.RED),
                    true
            );
            return;
        }

        if (computerBe.addNode(entry)) {
            clearStoredNode(keyStack);
            level.playSound(null, computerBe.getBlockPos(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.85F, 1.3F);
            player.displayClientMessage(
                    Component.translatable("message.xotic_computecraft.linked_to_computer",
                            entry.getDisplayName(), computerBe.getLinkedNodes().size())
                            .withStyle(ChatFormatting.AQUA),
                    true
            );
        }
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Player player = context.getPlayer();
        ItemStack stack = context.getItemInHand();
        BlockState state = level.getBlockState(pos);

        if (player == null) {
            return InteractionResult.PASS;
        }

        if (state.getBlock() instanceof XoticDesktopUnitBlock) {
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof XoticDesktopBlockEntity computerBe) {
                if (hasStoredNode(stack)) {
                    if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
                        transferStoredNodeToComputer(stack, computerBe, serverPlayer);
                    }
                    return InteractionResult.sidedSuccess(level.isClientSide);
                } else if (player.isSecondaryUseActive()) {
                    if (!level.isClientSide) {
                        player.displayClientMessage(
                                Component.translatable("message.xotic_computecraft.cannot_link_self").withStyle(ChatFormatting.RED),
                                true
                        );
                    }
                    return InteractionResult.sidedSuccess(level.isClientSide);
                }
            }
            return InteractionResult.PASS;
        }

        if (!player.isSecondaryUseActive()) {
            return InteractionResult.PASS;
        }

        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }

        if (state.getBlock() instanceof LecternBlock && !state.getValue(LecternBlock.HAS_BOOK)) {
            player.displayClientMessage(
                    Component.translatable("message.xotic_computecraft.lectern_no_book").withStyle(ChatFormatting.YELLOW),
                    true
            );
            return InteractionResult.FAIL;
        }

        if (!XoticCCRemoteBridge.isLinkableBlock(level, pos, state)) {
            player.displayClientMessage(
                    Component.translatable("message.xotic_computecraft.not_linkable").withStyle(ChatFormatting.RED),
                    true
            );
            return InteractionResult.FAIL;
        }

        ResourceLocation blockId = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        ResourceLocation dimId = level.dimension().location();
        String defaultName = XoticCCRemoteBridge.resolveDefaultBlockName(level, pos, state);

        storeNodeData(stack, pos, dimId, context.getClickedFace(), blockId, defaultName);
        level.playSound(null, pos, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.7F, 1.4F);

        player.displayClientMessage(
                Component.translatable("message.xotic_computecraft.captured_block",
                        defaultName, pos.getX(), pos.getY(), pos.getZ())
                        .withStyle(ChatFormatting.GREEN),
                true
        );

        return InteractionResult.CONSUME;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        XoticCCLinkedNode stored = readStoredNode(stack);
        if (stored != null) {
            tooltip.add(Component.translatable("tooltip.xotic_computecraft.key_stored_name", stored.getDisplayName())
                    .withStyle(ChatFormatting.AQUA));
            BlockPos p = stored.getTargetPos();
            tooltip.add(Component.translatable("tooltip.xotic_computecraft.key_stored_pos", p.getX(), p.getY(), p.getZ())
                    .withStyle(ChatFormatting.GRAY));
            tooltip.add(Component.translatable("tooltip.xotic_computecraft.key_transfer_hint")
                    .withStyle(ChatFormatting.DARK_AQUA));
        } else {
            tooltip.add(Component.translatable("tooltip.xotic_computecraft.key_idle_hint")
                    .withStyle(ChatFormatting.GRAY));
        }
    }
}
