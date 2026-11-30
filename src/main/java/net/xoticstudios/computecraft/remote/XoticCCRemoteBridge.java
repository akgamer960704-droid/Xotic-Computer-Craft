package net.xoticstudios.computecraft.remote;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.Nameable;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.PlayerEnderChestContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.WrittenBookItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EnderChestBlock;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.player.PlayerContainerEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.network.NetworkHooks;
import net.xoticstudios.computecraft.block.XoticDesktopUnitBlock;
import net.xoticstudios.computecraft.blockentity.XoticDesktopBlockEntity;
import net.xoticstudios.computecraft.data.XoticCCLinkedNode;
import net.xoticstudios.computecraft.registry.XoticCCBlockRegistry;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class XoticCCRemoteBridge {
    private static final double COMPUTER_REACH_SQR = 72.25D;

    public record RemoteSession(
            ResourceLocation dimensionId,
            BlockPos computerPos,
            BlockPos targetPos,
            AbstractContainerMenu activeMenu,
            boolean openingInProgress
    ) {}

    private static final Map<UUID, RemoteSession> ACTIVE_SESSIONS = new ConcurrentHashMap<>();

    private XoticCCRemoteBridge() {
    }

    public static boolean isLinkableBlock(Level level, BlockPos pos, BlockState state) {
        Block block = state.getBlock();
        if (block instanceof XoticDesktopUnitBlock) {
            return false;
        }
        if (block instanceof LecternBlock) {
            return state.getValue(LecternBlock.HAS_BOOK);
        }
        if (block instanceof EnderChestBlock) {
            return true;
        }
        if (state.getMenuProvider(level, pos) != null) {
            return true;
        }
        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (blockEntity instanceof MenuProvider) {
            return true;
        }
        ResourceLocation blockKey = BuiltInRegistries.BLOCK.getKey(block);
        return blockEntity != null && !"minecraft".equals(blockKey.getNamespace());
    }

    public static String resolveDefaultBlockName(Level level, BlockPos pos, BlockState state) {
        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (blockEntity instanceof LecternBlockEntity lectern && lectern.hasBook()) {
            ItemStack book = lectern.getBook();
            if (book.getItem() instanceof WrittenBookItem && book.hasTag() && book.getTag().contains("title")) {
                String title = book.getTag().getString("title").trim();
                if (!title.isEmpty()) {
                    return XoticCCLinkedNode.sanitizeName("Lectern: " + title);
                }
            }
            if (book.hasCustomHoverName()) {
                return XoticCCLinkedNode.sanitizeName("Lectern: " + book.getHoverName().getString());
            }
        }
        if (blockEntity instanceof Nameable nameable && nameable.hasCustomName()) {
            Component custom = nameable.getCustomName();
            if (custom != null) {
                return XoticCCLinkedNode.sanitizeName(custom.getString());
            }
        }
        return XoticCCLinkedNode.sanitizeName(state.getBlock().getName().getString());
    }

    public static void openRemoteNode(ServerPlayer player, BlockPos computerPos, UUID entryId) {
        ServerLevel level = player.serverLevel();
        if (!isComputerAccessible(player, computerPos)) {
            player.displayClientMessage(
                    Component.translatable("message.xotic_computecraft.computer_too_far").withStyle(ChatFormatting.RED),
                    true
            );
            return;
        }

        if (!(level.getBlockEntity(computerPos) instanceof XoticDesktopBlockEntity computerBe)) {
            return;
        }

        XoticCCLinkedNode entry = computerBe.findNodeById(entryId).orElse(null);
        if (entry == null) {
            player.displayClientMessage(
                    Component.translatable("message.xotic_computecraft.entry_not_found").withStyle(ChatFormatting.RED),
                    true
            );
            return;
        }

        ResourceLocation currentDim = level.dimension().location();
        if (!currentDim.equals(entry.getDimensionId())) {
            player.displayClientMessage(
                    Component.translatable("message.xotic_computecraft.wrong_dimension").withStyle(ChatFormatting.RED),
                    true
            );
            return;
        }

        BlockPos targetPos = entry.getTargetPos();
        if (!level.isLoaded(targetPos)) {
            player.displayClientMessage(
                    Component.translatable("message.xotic_computecraft.chunk_unloaded").withStyle(ChatFormatting.RED),
                    true
            );
            return;
        }

        BlockState targetState = level.getBlockState(targetPos);
        if (targetState.isAir()) {
            player.displayClientMessage(
                    Component.translatable("message.xotic_computecraft.block_missing").withStyle(ChatFormatting.RED),
                    true
            );
            return;
        }

        if (targetState.getBlock() instanceof LecternBlock && !targetState.getValue(LecternBlock.HAS_BOOK)) {
            player.displayClientMessage(
                    Component.translatable("message.xotic_computecraft.lectern_no_book").withStyle(ChatFormatting.YELLOW),
                    true
            );
            return;
        }

        clearSession(player);
        player.closeContainer();

        ACTIVE_SESSIONS.put(player.getUUID(),
                new RemoteSession(currentDim, computerPos.immutable(), targetPos.immutable(), null, true));

        boolean opened;
        try {
            opened = invokeTargetBlockUi(player, level, targetPos, targetState, entry.getHitFace());
        } catch (Exception ex) {
            ACTIVE_SESSIONS.remove(player.getUUID());
            player.displayClientMessage(
                    Component.translatable("message.xotic_computecraft.open_failed").withStyle(ChatFormatting.RED),
                    true
            );
            return;
        }

        if (opened && player.containerMenu != player.inventoryMenu) {
            ACTIVE_SESSIONS.put(player.getUUID(),
                    new RemoteSession(currentDim, computerPos.immutable(), targetPos.immutable(), player.containerMenu, false));
        } else {
            ACTIVE_SESSIONS.remove(player.getUUID());
            player.displayClientMessage(
                    Component.translatable("message.xotic_computecraft.open_failed").withStyle(ChatFormatting.YELLOW),
                    true
            );
        }
    }

    private static boolean invokeTargetBlockUi(ServerPlayer player,
                                               ServerLevel level,
                                               BlockPos targetPos,
                                               BlockState targetState,
                                               Direction hitFace) {
        Block block = targetState.getBlock();

        if (block instanceof LecternBlock) {
            BlockEntity be = level.getBlockEntity(targetPos);
            if (be instanceof LecternBlockEntity lectern && targetState.getValue(LecternBlock.HAS_BOOK)) {
                player.openMenu(lectern);
                player.awardStat(Stats.INTERACT_WITH_LECTERN);
                return player.containerMenu != player.inventoryMenu;
            }
            return false;
        }

        if (block instanceof EnderChestBlock) {
            PlayerEnderChestContainer enderChest = player.getEnderChestInventory();
            player.openMenu(new SimpleMenuProvider(
                    (id, inv, p) -> ChestMenu.threeRows(id, inv, enderChest),
                    Component.translatable("container.enderchest")
            ));
            player.awardStat(Stats.OPEN_ENDERCHEST);
            return player.containerMenu != player.inventoryMenu;
        }

        ItemStack savedMainHand = player.getMainHandItem();
        BlockHitResult hitResult = new BlockHitResult(Vec3.atCenterOf(targetPos), hitFace, targetPos, false);
        try {
            player.getInventory().items.set(player.getInventory().selected, ItemStack.EMPTY);
            targetState.use(level, player, InteractionHand.MAIN_HAND, hitResult);
        } finally {
            player.getInventory().items.set(player.getInventory().selected, savedMainHand);
        }

        if (player.containerMenu != player.inventoryMenu) {
            return true;
        }

        MenuProvider provider = targetState.getMenuProvider(level, targetPos);
        if (provider == null) {
            BlockEntity be = level.getBlockEntity(targetPos);
            if (be instanceof MenuProvider beProvider) {
                provider = beProvider;
            }
        }
        if (provider != null) {
            NetworkHooks.openScreen(player, provider, targetPos);
            return player.containerMenu != player.inventoryMenu;
        }

        return false;
    }

    public static boolean isComputerAccessible(ServerPlayer player, BlockPos computerPos) {
        ServerLevel level = player.serverLevel();
        if (!level.isLoaded(computerPos)) {
            return false;
        }
        if (!level.getBlockState(computerPos).is(XoticCCBlockRegistry.XOTIC_DESKTOP_UNIT.get())) {
            return false;
        }
        return player.distanceToSqr(
                computerPos.getX() + 0.5D,
                computerPos.getY() + 0.5D,
                computerPos.getZ() + 0.5D
        ) <= COMPUTER_REACH_SQR;
    }

    public static boolean isValidRemoteSession(ServerPlayer player, AbstractContainerMenu menu) {
        RemoteSession session = ACTIVE_SESSIONS.get(player.getUUID());
        if (session == null) {
            return false;
        }
        if (!session.openingInProgress() && session.activeMenu() != menu) {
            return false;
        }
        ServerLevel level = player.serverLevel();
        if (!level.dimension().location().equals(session.dimensionId())) {
            ACTIVE_SESSIONS.remove(player.getUUID());
            return false;
        }
        if (!isComputerAccessible(player, session.computerPos())) {
            ACTIVE_SESSIONS.remove(player.getUUID());
            return false;
        }
        BlockPos targetPos = session.targetPos();
        if (!level.isLoaded(targetPos)) {
            ACTIVE_SESSIONS.remove(player.getUUID());
            return false;
        }
        BlockState targetState = level.getBlockState(targetPos);
        if (targetState.isAir()) {
            ACTIVE_SESSIONS.remove(player.getUUID());
            return false;
        }
        if (targetState.getBlock() instanceof LecternBlock && !targetState.getValue(LecternBlock.HAS_BOOK)) {
            ACTIVE_SESSIONS.remove(player.getUUID());
            return false;
        }
        return true;
    }

    public static boolean isValidRemoteLevelAccess(ServerPlayer player, ContainerLevelAccess access, Block expectedBlock) {
        RemoteSession session = ACTIVE_SESSIONS.get(player.getUUID());
        if (session == null) {
            return false;
        }
        return access.evaluate((level, pos) ->
                session.targetPos().equals(pos)
                        && level.isLoaded(pos)
                        && level.getBlockState(pos).is(expectedBlock)
                        && isComputerAccessible(player, session.computerPos()),
                false
        );
    }

    public static void clearSession(Player player) {
        if (player != null) {
            ACTIVE_SESSIONS.remove(player.getUUID());
        }
    }

    @SubscribeEvent
    public static void onContainerClosed(PlayerContainerEvent.Close event) {
        Player player = event.getEntity();
        RemoteSession session = ACTIVE_SESSIONS.get(player.getUUID());
        if (session != null && !session.openingInProgress() && session.activeMenu() == event.getContainer()) {
            ACTIVE_SESSIONS.remove(player.getUUID());
        }
    }

    @SubscribeEvent
    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        clearSession(event.getEntity());
    }
}
