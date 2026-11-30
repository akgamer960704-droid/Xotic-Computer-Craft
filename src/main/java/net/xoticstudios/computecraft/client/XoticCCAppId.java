package net.xoticstudios.computecraft.client;

import net.minecraft.resources.ResourceLocation;
import net.xoticstudios.computecraft.XoticCCMod;

public enum XoticCCAppId {
    NEXUS_CONNECT("Nexus Connect", "Nexus", "textures/gui/apps/app_nexus.png", 320, 210),
    MY_COMPUTER("My Computer", "This PC", "textures/gui/apps/app_my_computer.png", 295, 195),
    NOTEPAD("Notepad", "Notepad", "textures/gui/apps/app_notepad.png", 285, 195),
    PAINT("Xotic Paint", "Paint", "textures/gui/apps/app_paint.png", 310, 205),
    CALCULATOR("Calculator", "Calc", "textures/gui/apps/app_calculator.png", 174, 212),
    CLOCK("Clock", "Clock", "textures/gui/apps/app_clock.png", 250, 185),
    PERSONALIZE("Personalize", "Settings", "textures/gui/apps/app_settings.png", 312, 205);

    private final String title;
    private final String shortLabel;
    private final ResourceLocation iconTexture;
    private final int defaultWidth;
    private final int defaultHeight;

    XoticCCAppId(String title, String shortLabel, String texturePath, int defaultWidth, int defaultHeight) {
        this.title = title;
        this.shortLabel = shortLabel;
        this.iconTexture = new ResourceLocation(XoticCCMod.MOD_ID, texturePath);
        this.defaultWidth = defaultWidth;
        this.defaultHeight = defaultHeight;
    }

    public String getTitle() {
        return title;
    }

    public String getShortLabel() {
        return shortLabel;
    }

    public ResourceLocation getIconTexture() {
        return iconTexture;
    }

    public int getDefaultWidth() {
        return defaultWidth;
    }

    public int getDefaultHeight() {
        return defaultHeight;
    }
}
