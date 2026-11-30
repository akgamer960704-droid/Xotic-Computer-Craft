package net.xoticstudios.computecraft.menu;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.xoticstudios.computecraft.blockentity.XoticDesktopBlockEntity;
import net.xoticstudios.computecraft.data.XoticCCLinkedNode;
import net.xoticstudios.computecraft.registry.XoticCCBlockRegistry;
import net.xoticstudios.computecraft.registry.XoticCCMenuRegistry;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class XoticDesktopMenu extends AbstractContainerMenu {
    private final BlockPos computerPos;
    private final Level level;
    private final List<XoticCCLinkedNode> nodes = new ArrayList<>();
    private String wallpaperId;
    private boolean customCursorEnabled;
    private int cursorTheme;
    private String notepadText;

    public XoticDesktopMenu(int containerId, Inventory playerInventory, XoticDesktopBlockEntity computerBe) {
        super(XoticCCMenuRegistry.XOTIC_DESKTOP_MENU.get(), containerId);
        this.computerPos = computerBe.getBlockPos();
        this.level = playerInventory.player.level();
        this.nodes.addAll(computerBe.getLinkedNodes());
        this.wallpaperId = computerBe.getWallpaperId();
        this.customCursorEnabled = computerBe.isCustomCursorEnabled();
        this.cursorTheme = computerBe.getCursorTheme();
        this.notepadText = computerBe.getNotepadText();
    }

    public XoticDesktopMenu(int containerId, Inventory playerInventory, FriendlyByteBuf extraData) {
        super(XoticCCMenuRegistry.XOTIC_DESKTOP_MENU.get(), containerId);
        this.computerPos = extraData.readBlockPos();
        this.level = playerInventory.player.level();
        int count = extraData.readVarInt();
        for (int i = 0; i < count; i++) {
            this.nodes.add(XoticCCLinkedNode.readFromBuf(extraData));
        }
        this.wallpaperId = extraData.readUtf(XoticDesktopBlockEntity.MAX_WALLPAPER_LENGTH);
        this.customCursorEnabled = extraData.readBoolean();
        this.cursorTheme = extraData.readVarInt();
        this.notepadText = extraData.readUtf(XoticDesktopBlockEntity.MAX_NOTEPAD_LENGTH);
    }

    public BlockPos getComputerPos() {
        return computerPos;
    }

    public List<XoticCCLinkedNode> getNodes() {
        return Collections.unmodifiableList(nodes);
    }

    public String getWallpaperId() {
        return wallpaperId;
    }

    public boolean isCustomCursorEnabled() {
        return customCursorEnabled;
    }

    public int getCursorTheme() {
        return cursorTheme;
    }

    public String getNotepadText() {
        return notepadText;
    }

    public void applyClientSync(List<XoticCCLinkedNode> updatedNodes,
                                String wallpaperId,
                                boolean customCursorEnabled,
                                int cursorTheme,
                                String notepadText) {
        this.nodes.clear();
        this.nodes.addAll(updatedNodes);
        this.wallpaperId = wallpaperId;
        this.customCursorEnabled = customCursorEnabled;
        this.cursorTheme = cursorTheme;
        this.notepadText = notepadText;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return computerPos != null
                && level != null
                && level.getBlockState(computerPos).is(XoticCCBlockRegistry.XOTIC_DESKTOP_UNIT.get())
                && player.distanceToSqr(
                        computerPos.getX() + 0.5D,
                        computerPos.getY() + 0.5D,
                        computerPos.getZ() + 0.5D) <= 64.0D;
    }
}
