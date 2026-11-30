package net.xoticstudios.computecraft.data;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

import java.util.UUID;

public final class XoticCCLinkedNode {
    public static final int MAX_NAME_LENGTH = 40;
    public static final int MAX_ICON_KEY_LENGTH = 128;

    private final UUID entryId;
    private final BlockPos targetPos;
    private final ResourceLocation dimensionId;
    private final Direction hitFace;
    private final ResourceLocation blockId;
    private String displayName;
    private String iconKey; // "", "builtin:<name>", or "local:<filename>"

    public XoticCCLinkedNode(UUID entryId,
                             BlockPos targetPos,
                             ResourceLocation dimensionId,
                             Direction hitFace,
                             ResourceLocation blockId,
                             String displayName,
                             String iconKey) {
        this.entryId = entryId;
        this.targetPos = targetPos.immutable();
        this.dimensionId = dimensionId;
        this.hitFace = hitFace == null ? Direction.UP : hitFace;
        this.blockId = blockId;
        this.displayName = sanitizeName(displayName);
        this.iconKey = sanitizeIconKey(iconKey);
    }

    public static String sanitizeName(String raw) {
        if (raw == null) {
            return "Linked Block";
        }
        String trimmed = raw.trim();
        if (trimmed.isEmpty()) {
            return "Linked Block";
        }
        return trimmed.length() > MAX_NAME_LENGTH ? trimmed.substring(0, MAX_NAME_LENGTH) : trimmed;
    }

    public static String sanitizeIconKey(String raw) {
        if (raw == null) {
            return "";
        }
        String trimmed = raw.trim();
        if (trimmed.length() > MAX_ICON_KEY_LENGTH) {
            trimmed = trimmed.substring(0, MAX_ICON_KEY_LENGTH);
        }
        return trimmed;
    }

    public UUID getEntryId() {
        return entryId;
    }

    public BlockPos getTargetPos() {
        return targetPos;
    }

    public ResourceLocation getDimensionId() {
        return dimensionId;
    }

    public Direction getHitFace() {
        return hitFace;
    }

    public ResourceLocation getBlockId() {
        return blockId;
    }

    public String getDisplayName() {
        return displayName;
    }

    public void setDisplayName(String newName) {
        this.displayName = sanitizeName(newName);
    }

    public String getIconKey() {
        return iconKey;
    }

    public void setIconKey(String newIconKey) {
        this.iconKey = sanitizeIconKey(newIconKey);
    }

    public CompoundTag toNbt() {
        CompoundTag tag = new CompoundTag();
        tag.putUUID("XccEntryId", entryId);
        tag.putInt("XccX", targetPos.getX());
        tag.putInt("XccY", targetPos.getY());
        tag.putInt("XccZ", targetPos.getZ());
        tag.putString("XccDim", dimensionId.toString());
        tag.putString("XccFace", hitFace.getName());
        tag.putString("XccBlockId", blockId.toString());
        tag.putString("XccName", displayName);
        tag.putString("XccIcon", iconKey);
        return tag;
    }

    public static XoticCCLinkedNode fromNbt(CompoundTag tag) {
        UUID id = tag.hasUUID("XccEntryId") ? tag.getUUID("XccEntryId") : UUID.randomUUID();
        BlockPos pos = new BlockPos(tag.getInt("XccX"), tag.getInt("XccY"), tag.getInt("XccZ"));
        ResourceLocation dim = ResourceLocation.tryParse(tag.getString("XccDim"));
        if (dim == null) {
            dim = new ResourceLocation("minecraft", "overworld");
        }
        Direction face = Direction.byName(tag.getString("XccFace"));
        if (face == null) {
            face = Direction.UP;
        }
        ResourceLocation blk = ResourceLocation.tryParse(tag.getString("XccBlockId"));
        if (blk == null) {
            blk = new ResourceLocation("minecraft", "crafting_table");
        }
        String name = tag.getString("XccName");
        String icon = tag.getString("XccIcon");
        return new XoticCCLinkedNode(id, pos, dim, face, blk, name, icon);
    }

    public void writeToBuf(FriendlyByteBuf buf) {
        buf.writeUUID(entryId);
        buf.writeBlockPos(targetPos);
        buf.writeResourceLocation(dimensionId);
        buf.writeEnum(hitFace);
        buf.writeResourceLocation(blockId);
        buf.writeUtf(displayName, MAX_NAME_LENGTH);
        buf.writeUtf(iconKey, MAX_ICON_KEY_LENGTH);
    }

    public static XoticCCLinkedNode readFromBuf(FriendlyByteBuf buf) {
        UUID id = buf.readUUID();
        BlockPos pos = buf.readBlockPos();
        ResourceLocation dim = buf.readResourceLocation();
        Direction face = buf.readEnum(Direction.class);
        ResourceLocation blk = buf.readResourceLocation();
        String name = buf.readUtf(MAX_NAME_LENGTH);
        String icon = buf.readUtf(MAX_ICON_KEY_LENGTH);
        return new XoticCCLinkedNode(id, pos, dim, face, blk, name, icon);
    }
}
