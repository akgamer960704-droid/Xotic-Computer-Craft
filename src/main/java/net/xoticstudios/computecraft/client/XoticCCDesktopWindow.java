package net.xoticstudios.computecraft.client;

public final class XoticCCDesktopWindow {
    public final XoticCCAppId appId;
    public int x;
    public int y;
    public int width;
    public int height;
    public boolean open;
    public boolean minimized;
    public int zOrder;

    public XoticCCDesktopWindow(XoticCCAppId appId, int x, int y, int width, int height) {
        this.appId = appId;
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        this.open = false;
        this.minimized = false;
        this.zOrder = 0;
    }

    public boolean isVisible() {
        return open && !minimized;
    }
}
