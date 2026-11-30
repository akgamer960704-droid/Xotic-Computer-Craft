package net.xoticstudios.computecraft.blockentity;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.xoticstudios.computecraft.data.XoticCCLinkedNode;
import net.xoticstudios.computecraft.menu.XoticDesktopMenu;
import net.xoticstudios.computecraft.network.XoticCCNetworkChannel;
import net.xoticstudios.computecraft.network.XoticCCSyncComputerS2CPacket;
import net.xoticstudios.computecraft.registry.XoticCCBlockEntityRegistry;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public class XoticDesktopBlockEntity extends BlockEntity implements MenuProvider {
    private static final String TAG_NODES = "XccStoredNodes";
    private static final String TAG_WALLPAPER = "XccWallpaper";
    private static final String TAG_CURSOR_ENABLED = "XccCursorEnabled";
    private static final String TAG_CURSOR_THEME = "XccCursorTheme";
    private static final String TAG_NOTEPAD = "XccNotepadText";

    public static final int MAX_LINKED_NODES = 128;
    public static final int MAX_NOTEPAD_LENGTH = 4096;
    public static final int MAX_WALLPAPER_LENGTH = 128;

    private final List<XoticCCLinkedNode> linkedNodes = new ArrayList<>();
    private String wallpaperId = "builtin:bloom_dark";
    private boolean customCursorEnabled = true;
    private int cursorTheme = 0; // 0 = Cyan Aero, 1 = Minimal White, 2 = Emerald Cyber
    private String notepadText = "Welcome to Xotic OS 11!\n\n- Use the Nexus Link Key (Shift + Right-Click) on any block with a UI.\n- Right-click this computer to store it in Nexus Connect.\n- Click Personalize to switch wallpapers or upload your own.";

    public XoticDesktopBlockEntity(BlockPos pos, BlockState state) {
        super(XoticCCBlockEntityRegistry.XOTIC_DESKTOP_ENTITY.get(), pos, state);
    }

    public List<XoticCCLinkedNode> getLinkedNodes() {
        return Collections.unmodifiableList(linkedNodes);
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

    public void updateDesktopSettings(String wallpaperId, boolean customCursorEnabled, int cursorTheme, String notepadText) {
        if (wallpaperId != null && !wallpaperId.isBlank()) {
            this.wallpaperId = wallpaperId.length() > MAX_WALLPAPER_LENGTH
                    ? wallpaperId.substring(0, MAX_WALLPAPER_LENGTH)
                    : wallpaperId;
        }
        this.customCursorEnabled = customCursorEnabled;
        this.cursorTheme = Math.max(0, Math.min(2, cursorTheme));
        if (notepadText != null) {
            this.notepadText = notepadText.length() > MAX_NOTEPAD_LENGTH
                    ? notepadText.substring(0, MAX_NOTEPAD_LENGTH)
                    : notepadText;
        }
        markDirtyAndSync();
    }

    public boolean containsNodeAt(BlockPos targetPos, ResourceLocation dimensionId) {
        for (XoticCCLinkedNode entry : linkedNodes) {
            if (entry.getTargetPos().equals(targetPos) && entry.getDimensionId().equals(dimensionId)) {
                return true;
            }
        }
        return false;
    }

    public boolean addNode(XoticCCLinkedNode entry) {
        if (linkedNodes.size() >= MAX_LINKED_NODES) {
            return false;
        }
        if (containsNodeAt(entry.getTargetPos(), entry.getDimensionId())) {
            return false;
        }
        linkedNodes.add(entry);
        markDirtyAndSync();
        return true;
    }

    public Optional<XoticCCLinkedNode> findNodeById(UUID entryId) {
        for (XoticCCLinkedNode entry : linkedNodes) {
            if (entry.getEntryId().equals(entryId)) {
                return Optional.of(entry);
            }
        }
        return Optional.empty();
    }

    public boolean updateNode(UUID entryId, String newName, String newIconKey) {
        for (XoticCCLinkedNode entry : linkedNodes) {
            if (entry.getEntryId().equals(entryId)) {
                entry.setDisplayName(newName);
                entry.setIconKey(newIconKey);
                markDirtyAndSync();
                return true;
            }
        }
        return false;
    }

    public boolean removeNode(UUID entryId) {
        boolean removed = linkedNodes.removeIf(e -> e.getEntryId().equals(entryId));
        if (removed) {
            markDirtyAndSync();
        }
        return removed;
    }

    public void markDirtyAndSync() {
        setChanged();
        if (this.level != null && !this.level.isClientSide) {
            BlockState state = getBlockState();
            this.level.sendBlockUpdated(this.worldPosition, state, state, Block.UPDATE_ALL);
            syncToOpenViewers();
        }
    }

    public void syncToOpenViewers() {
        if (this.level instanceof ServerLevel serverLevel) {
            XoticCCSyncComputerS2CPacket packet = new XoticCCSyncComputerS2CPacket(
                    this.worldPosition,
                    new ArrayList<>(linkedNodes),
                    this.wallpaperId,
                    this.customCursorEnabled,
                    this.cursorTheme,
                    this.notepadText
            );
            for (ServerPlayer player : serverLevel.players()) {
                if (player.containerMenu instanceof XoticDesktopMenu desktopMenu
                        && this.worldPosition.equals(desktopMenu.getComputerPos())) {
                    XoticCCNetworkChannel.sendToPlayer(packet, player);
                }
            }
        }
    }

    public void writeMenuOpenData(FriendlyByteBuf buf) {
        buf.writeBlockPos(this.worldPosition);
        buf.writeVarInt(linkedNodes.size());
        for (XoticCCLinkedNode entry : linkedNodes) {
            entry.writeToBuf(buf);
        }
        buf.writeUtf(this.wallpaperId, MAX_WALLPAPER_LENGTH);
        buf.writeBoolean(this.customCursorEnabled);
        buf.writeVarInt(this.cursorTheme);
        buf.writeUtf(this.notepadText, MAX_NOTEPAD_LENGTH);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        ListTag listTag = new ListTag();
        for (XoticCCLinkedNode entry : linkedNodes) {
            listTag.add(entry.toNbt());
        }
        tag.put(TAG_NODES, listTag);
        tag.putString(TAG_WALLPAPER, this.wallpaperId);
        tag.putBoolean(TAG_CURSOR_ENABLED, this.customCursorEnabled);
        tag.putInt(TAG_CURSOR_THEME, this.cursorTheme);
        tag.putString(TAG_NOTEPAD, this.notepadText);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        linkedNodes.clear();
        if (tag.contains(TAG_NODES, Tag.TAG_LIST)) {
            ListTag listTag = tag.getList(TAG_NODES, Tag.TAG_COMPOUND);
            for (int i = 0; i < listTag.size(); i++) {
                linkedNodes.add(XoticCCLinkedNode.fromNbt(listTag.getCompound(i)));
            }
        }
        if (tag.contains(TAG_WALLPAPER, Tag.TAG_STRING)) {
            this.wallpaperId = tag.getString(TAG_WALLPAPER);
        }
        if (tag.contains(TAG_CURSOR_ENABLED)) {
            this.customCursorEnabled = tag.getBoolean(TAG_CURSOR_ENABLED);
        }
        if (tag.contains(TAG_CURSOR_THEME)) {
            this.cursorTheme = Math.max(0, Math.min(2, tag.getInt(TAG_CURSOR_THEME)));
        }
        if (tag.contains(TAG_NOTEPAD, Tag.TAG_STRING)) {
            this.notepadText = tag.getString(TAG_NOTEPAD);
        }
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = super.getUpdateTag();
        saveAdditional(tag);
        return tag;
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.xotic_computecraft.xotic_desktop_unit");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new XoticDesktopMenu(containerId, playerInventory, this);
    }
}
