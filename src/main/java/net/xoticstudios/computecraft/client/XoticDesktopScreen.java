package net.xoticstudios.computecraft.client;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.xoticstudios.computecraft.blockentity.XoticDesktopBlockEntity;
import net.xoticstudios.computecraft.data.XoticCCLinkedNode;
import net.xoticstudios.computecraft.menu.XoticDesktopMenu;
import net.xoticstudios.computecraft.network.XoticCCNetworkChannel;
import net.xoticstudios.computecraft.network.XoticCCOpenNodeC2SPacket;
import net.xoticstudios.computecraft.network.XoticCCRemoveNodeC2SPacket;
import net.xoticstudios.computecraft.network.XoticCCUpdateNodeC2SPacket;
import net.xoticstudios.computecraft.network.XoticCCUpdateSettingsC2SPacket;
import org.lwjgl.glfw.GLFW;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Deque;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

public class XoticDesktopScreen extends AbstractContainerScreen<XoticDesktopMenu> {
    // Monitor & Desktop layout bounds (computed dynamically in init)
    private int bezelX, bezelY, bezelW, bezelH;
    private int deskX, deskY, deskW, deskH;
    private int taskbarY;
    private static final int TASKBAR_HEIGHT = 24;
    private static final int TITLEBAR_HEIGHT = 18;

    // Color palette (Windows 11 Dark Mica + Xotic Cyan accent)
    private static final int COL_BEZEL_OUTER  = 0xFF0A0D12;
    private static final int COL_BEZEL_MID    = 0xFF161C26;
    private static final int COL_BEZEL_TRIM   = 0xFF283548;
    private static final int COL_ACCENT       = 0xFF38BDF8;
    private static final int COL_ACCENT_DARK  = 0xFF0284C7;
    private static final int COL_WIN_BG       = 0xF2141A24;
    private static final int COL_WIN_HEADER   = 0xFA0E131B;
    private static final int COL_WIN_BORDER   = 0xFF2B3A4E;
    private static final int COL_WIN_BORDER_A = 0xFF38BDF8;
    private static final int COL_CARD_BG      = 0xFF1B2432;
    private static final int COL_CARD_HOVER   = 0xFF233246;
    private static final int COL_BTN_BG       = 0xFF223044;
    private static final int COL_BTN_HOVER    = 0xFF2D4360;
    private static final int COL_BTN_PRIMARY  = 0xFF0369A1;
    private static final int COL_BTN_PRIM_HV  = 0xFF0284C7;
    private static final int COL_BTN_DANGER   = 0xFF5C1F2A;
    private static final int COL_BTN_DANG_HV  = 0xFFDC2626;
    private static final int COL_TASKBAR_BG   = 0xDC0C1119;
    private static final int COL_TEXT         = 0xFFF1F5F9;
    private static final int COL_TEXT_MUTED   = 0xFF94A3B8;

    // Desktop Window Manager
    private final Map<XoticCCAppId, XoticCCDesktopWindow> windows = new EnumMap<>(XoticCCAppId.class);
    private int nextZOrder = 1;
    private XoticCCAppId focusedApp = null;
    private XoticCCDesktopWindow draggingWindow = null;
    private int dragOffsetX = 0;
    private int dragOffsetY = 0;
    private boolean startMenuOpen = false;

    // Custom OS Cursor state
    private boolean customCursorEnabled = true;
    private int cursorTheme = 0;
    private boolean hardwareCursorHidden = false;
    private boolean mouseOverClickable = false;
    private boolean mouseOverPaintCanvas = false;

    // Wallpaper & Status toast
    private String wallpaperId = "builtin:bloom_dark";
    private String toastMessage = "";
    private int toastTicks = 0;

    // --- App 1: Nexus Connect ---
    private EditBox nexusSearchBox;
    private final List<XoticCCLinkedNode> filteredNodes = new ArrayList<>();
    private int nexusScroll = 0;
    // Edit Modal (Rename + Icon Picker)
    private UUID editingNodeId = null;
    private EditBox renameEditBox;
    private String editingIconKey = "";
    private List<String> cachedLocalIcons = new ArrayList<>();
    private int localIconPage = 0;

    // --- App 3: Notepad ---
    private String notepadContent = "";
    private int notepadCursor = 0;
    private boolean notepadFocused = false;
    private int notepadScrollLine = 0;
    private int cursorBlinkTicks = 0;

    // --- App 4: Xotic Paint ---
    private static final int PAINT_W = 36;
    private static final int PAINT_H = 22;
    private final int[] paintCanvas = new int[PAINT_W * PAINT_H];
    private static final int[] PAINT_PALETTE = {
            0xFF0F172A, 0xFFF8FAFC, 0xFF38BDF8, 0xFF2563EB,
            0xFF22C55E, 0xFF14B8A6, 0xFFFACC15, 0xFFF97316,
            0xFFEF4444, 0xFFEC4899, 0xFFA855F7, 0xFF94A3B8
    };
    private int paintColor = 0xFF38BDF8;
    private int paintTool = 0; // 0 = Pencil, 1 = Eraser, 2 = Bucket Fill
    private boolean isPainting = false;

    // --- App 5: Calculator ---
    private String calcDisplay = "0";
    private double calcAccumulator = 0.0D;
    private String calcPendingOp = "";
    private boolean calcResetNext = false;

    // --- App 6: Clock ---
    private boolean stopwatchRunning = false;
    private long stopwatchElapsedMs = 0L;
    private long stopwatchLastTickMs = 0L;
    private boolean timerRunning = false;
    private long timerRemainingMs = 60_000L;
    private long timerLastTickMs = 0L;

    // --- App 7: Personalize ---
    private List<String> cachedLocalWallpapers = new ArrayList<>();
    private int localWpOffset = 0;

    // Hover tooltip defer queue
    private Component pendingTooltip = null;

    public XoticDesktopScreen(XoticDesktopMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        Arrays.fill(paintCanvas, 0xFF0F172A);
    }

    @Override
    protected void init() {
        super.init();

        // Sync initial settings from menu
        this.wallpaperId = this.menu.getWallpaperId();
        this.customCursorEnabled = this.menu.isCustomCursorEnabled();
        this.cursorTheme = this.menu.getCursorTheme();
        this.notepadContent = this.menu.getNotepadText();
        this.notepadCursor = this.notepadContent.length();

        // Compute large responsive computer monitor frame
        int maxW = Math.max(340, this.width - 26);
        int maxH = Math.max(210, this.height - 34);
        this.bezelW = Math.min(maxW, 560);
        this.bezelH = Math.min(maxH, 326);
        this.bezelX = (this.width - this.bezelW) / 2;
        this.bezelY = Math.max(6, (this.height - this.bezelH - 18) / 2);

        this.deskX = this.bezelX + 8;
        this.deskY = this.bezelY + 10;
        this.deskW = this.bezelW - 16;
        this.deskH = this.bezelH - 22;
        this.taskbarY = this.deskY + this.deskH - TASKBAR_HEIGHT;

        this.imageWidth = this.bezelW;
        this.imageHeight = this.bezelH;
        this.leftPos = this.bezelX;
        this.topPos = this.bezelY;

        // Initialize windows only once, or clamp positions on resize
        if (windows.isEmpty()) {
            int idx = 0;
            for (XoticCCAppId app : XoticCCAppId.values()) {
                int ww = Math.min(app.getDefaultWidth(), deskW - 24);
                int wh = Math.min(app.getDefaultHeight(), deskH - TASKBAR_HEIGHT - 16);
                int wx = deskX + Math.max(54, (deskW - ww) / 2) + (idx % 3) * 10 - 10;
                int wy = deskY + Math.max(8, (deskH - TASKBAR_HEIGHT - wh) / 2) + (idx % 3) * 8 - 8;
                XoticCCDesktopWindow win = new XoticCCDesktopWindow(app, wx, wy, ww, wh);
                clampWindow(win);
                windows.put(app, win);
                idx++;
            }
        } else {
            for (XoticCCDesktopWindow win : windows.values()) {
                win.width = Math.min(win.appId.getDefaultWidth(), deskW - 24);
                win.height = Math.min(win.appId.getDefaultHeight(), deskH - TASKBAR_HEIGHT - 16);
                clampWindow(win);
            }
        }

        // Create managed EditBoxes (NOT added to renderables so we control exact Z-layering!)
        String prevSearch = this.nexusSearchBox != null ? this.nexusSearchBox.getValue() : "";
        this.nexusSearchBox = new EditBox(this.font, 0, 0, 140, 14, Component.literal("Search"));
        this.nexusSearchBox.setMaxLength(32);
        this.nexusSearchBox.setValue(prevSearch);
        this.nexusSearchBox.setHint(Component.translatable("gui.xotic_computecraft.nexus_search"));
        this.nexusSearchBox.setResponder(s -> {
            this.nexusScroll = 0;
            rebuildFilteredNodes();
        });

        String prevRename = this.renameEditBox != null ? this.renameEditBox.getValue() : "";
        this.renameEditBox = new EditBox(this.font, 0, 0, 210, 16, Component.literal("Rename"));
        this.renameEditBox.setMaxLength(XoticCCLinkedNode.MAX_NAME_LENGTH);
        this.renameEditBox.setValue(prevRename);

        refreshLocalMediaLists();
        rebuildFilteredNodes();
    }

    public void onComputerStateSynced() {
        this.wallpaperId = this.menu.getWallpaperId();
        this.customCursorEnabled = this.menu.isCustomCursorEnabled();
        this.cursorTheme = this.menu.getCursorTheme();
        if (!this.notepadFocused) {
            this.notepadContent = this.menu.getNotepadText();
            this.notepadCursor = Mth.clamp(this.notepadCursor, 0, this.notepadContent.length());
        }
        rebuildFilteredNodes();
    }

    private void refreshLocalMediaLists() {
        this.cachedLocalIcons = XoticCCLocalMediaManager.listLocalFiles(XoticCCLocalMediaManager.getIconsDir());
        this.cachedLocalWallpapers = XoticCCLocalMediaManager.listLocalFiles(XoticCCLocalMediaManager.getWallpapersDir());
    }

    private void rebuildFilteredNodes() {
        filteredNodes.clear();
        String query = nexusSearchBox == null ? "" : nexusSearchBox.getValue().trim().toLowerCase(Locale.ROOT);
        for (XoticCCLinkedNode node : this.menu.getNodes()) {
            if (query.isEmpty() || node.getDisplayName().toLowerCase(Locale.ROOT).contains(query)) {
                filteredNodes.add(node);
            }
        }
        int visibleRows = getNexusVisibleRows();
        int maxScroll = Math.max(0, filteredNodes.size() - visibleRows);
        nexusScroll = Mth.clamp(nexusScroll, 0, maxScroll);
    }

    private int getNexusVisibleRows() {
        XoticCCDesktopWindow win = windows.get(XoticCCAppId.NEXUS_CONNECT);
        if (win == null) return 5;
        return Math.max(3, (win.height - TITLEBAR_HEIGHT - 34) / 24);
    }

    private void showToast(String msg) {
        this.toastMessage = msg;
        this.toastTicks = 70;
    }

    private void pushSettingsToServer() {
        XoticCCNetworkChannel.sendToServer(new XoticCCUpdateSettingsC2SPacket(
                this.menu.getComputerPos(),
                this.wallpaperId,
                this.customCursorEnabled,
                this.cursorTheme,
                this.notepadContent
        ));
    }

    private void openOrFocusApp(XoticCCAppId appId) {
        XoticCCDesktopWindow win = windows.get(appId);
        if (win == null) return;
        win.open = true;
        win.minimized = false;
        bringToFront(win);
        startMenuOpen = false;
        if (appId == XoticCCAppId.PERSONALIZE) {
            refreshLocalMediaLists();
        }
    }

    private void bringToFront(XoticCCDesktopWindow win) {
        win.zOrder = nextZOrder++;
        focusedApp = win.appId;
        if (win.appId != XoticCCAppId.NOTEPAD) {
            notepadFocused = false;
        }
        if (win.appId != XoticCCAppId.NEXUS_CONNECT && nexusSearchBox != null) {
            nexusSearchBox.setFocused(false);
        }
    }

    private void clampWindow(XoticCCDesktopWindow win) {
        int maxX = Math.max(deskX, deskX + deskW - win.width);
        int maxY = Math.max(deskY, taskbarY - win.height);
        win.x = Mth.clamp(win.x, deskX, maxX);
        win.y = Mth.clamp(win.y, deskY, maxY);
    }

    private List<XoticCCDesktopWindow> getVisibleWindowsSorted() {
        List<XoticCCDesktopWindow> list = new ArrayList<>();
        for (XoticCCDesktopWindow w : windows.values()) {
            if (w.isVisible()) {
                list.add(w);
            }
        }
        list.sort(Comparator.comparingInt(w -> w.zOrder));
        return list;
    }

    // ==========================================================================
    // CURSOR LIFECYCLE & TICKING
    // ==========================================================================

    private void updateHardwareCursor(int mouseX, int mouseY) {
        boolean insideScreen = isInside(mouseX, mouseY, deskX, deskY, deskW, deskH);
        boolean shouldHide = this.customCursorEnabled && insideScreen && !XoticCCLocalMediaManager.isPickerBusy();
        if (shouldHide != this.hardwareCursorHidden) {
            long handle = Minecraft.getInstance().getWindow().getWindow();
            GLFW.glfwSetInputMode(handle, GLFW.GLFW_CURSOR,
                    shouldHide ? GLFW.GLFW_CURSOR_HIDDEN : GLFW.GLFW_CURSOR_NORMAL);
            this.hardwareCursorHidden = shouldHide;
        }
    }

    private void restoreHardwareCursor() {
        if (this.hardwareCursorHidden) {
            long handle = Minecraft.getInstance().getWindow().getWindow();
            GLFW.glfwSetInputMode(handle, GLFW.GLFW_CURSOR, GLFW.GLFW_CURSOR_NORMAL);
            this.hardwareCursorHidden = false;
        }
    }

    @Override
    public void onClose() {
        restoreHardwareCursor();
        super.onClose();
    }

    @Override
    public void removed() {
        restoreHardwareCursor();
        super.removed();
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        cursorBlinkTicks++;
        if (toastTicks > 0) {
            toastTicks--;
        }
        if (nexusSearchBox != null) {
            nexusSearchBox.tick();
        }
        if (renameEditBox != null && editingNodeId != null) {
            renameEditBox.tick();
        }

        // Update Stopwatch & Timer
        long now = System.currentTimeMillis();
        if (stopwatchRunning) {
            if (stopwatchLastTickMs > 0) {
                stopwatchElapsedMs += (now - stopwatchLastTickMs);
            }
            stopwatchLastTickMs = now;
        }
        if (timerRunning) {
            if (timerLastTickMs > 0) {
                timerRemainingMs -= (now - timerLastTickMs);
                if (timerRemainingMs <= 0L) {
                    timerRemainingMs = 0L;
                    timerRunning = false;
                    playChimeSound();
                    showToast("Timer finished!");
                }
            }
            timerLastTickMs = now;
        }
    }

    // ==========================================================================
    // MASTER RENDER PIPELINE (STRICT Z-LAYERING)
    // ==========================================================================

    @Override
    public void render(GuiGraphics gui, int mouseX, int mouseY, float partialTick) {
        this.pendingTooltip = null;
        this.mouseOverClickable = false;
        this.mouseOverPaintCanvas = false;

        this.renderBackground(gui);
        updateHardwareCursor(mouseX, mouseY);

        // Layer 0: Computer Monitor Hardware Frame & Stand
        renderMonitorFrame(gui);

        // Layer 10: Desktop Wallpaper, Icons, Centered Taskbar
        gui.pose().pushPose();
        gui.pose().translate(0.0F, 0.0F, 10.0F);
        renderWallpaper(gui);
        renderDesktopShortcuts(gui, mouseX, mouseY);
        renderTaskbar(gui, mouseX, mouseY);
        gui.pose().popPose();

        // Layer 60+: Open Windows sorted back-to-front (260 Z-stride guarantees 3D items never leak across windows)
        List<XoticCCDesktopWindow> visibleWindows = getVisibleWindowsSorted();
        int windowLayerZ = 60;
        for (XoticCCDesktopWindow win : visibleWindows) {
            gui.pose().pushPose();
            gui.pose().translate(0.0F, 0.0F, (float) windowLayerZ);
            renderWindow(gui, win, mouseX, mouseY, partialTick);
            gui.pose().popPose();
            windowLayerZ += 260;
        }

        // Layer 2200: Windows 11 Centered Start Menu
        if (startMenuOpen) {
            gui.pose().pushPose();
            gui.pose().translate(0.0F, 0.0F, 2200.0F);
            renderStartMenu(gui, mouseX, mouseY);
            gui.pose().popPose();
        }

        // Layer 2700: Nexus Connect Edit Modal (Rename + Icon Picker) — completely above all block icons!
        if (editingNodeId != null) {
            gui.pose().pushPose();
            gui.pose().translate(0.0F, 0.0F, 2700.0F);
            renderEditNodeModal(gui, mouseX, mouseY, partialTick);
            gui.pose().popPose();
        }

        // Layer 3000: Toast notification pill
        if (toastTicks > 0 && !toastMessage.isEmpty()) {
            gui.pose().pushPose();
            gui.pose().translate(0.0F, 0.0F, 3000.0F);
            int tw = this.font.width(toastMessage) + 16;
            int tx = deskX + (deskW - tw) / 2;
            int ty = taskbarY - 22;
            gui.fill(tx - 1, ty - 1, tx + tw + 1, ty + 15, COL_ACCENT);
            gui.fill(tx, ty, tx + tw, ty + 14, 0xEE0B1220);
            gui.drawCenteredString(this.font, toastMessage, tx + tw / 2, ty + 3, COL_TEXT);
            gui.pose().popPose();
        }

        // Layer 3200: Deferred Hover Tooltip
        if (pendingTooltip != null) {
            gui.pose().pushPose();
            gui.pose().translate(0.0F, 0.0F, 3200.0F);
            gui.renderTooltip(this.font, pendingTooltip, mouseX, mouseY);
            gui.pose().popPose();
        }

        // Layer 3600: Custom Small Themed OS Cursor (always topmost!)
        if (this.hardwareCursorHidden) {
            gui.pose().pushPose();
            gui.pose().translate(0.0F, 0.0F, 3600.0F);
            renderCustomOsCursor(gui, mouseX, mouseY);
            gui.pose().popPose();
        }
    }

    @Override
    protected void renderBg(GuiGraphics guiGraphics, float partialTick, int mouseX, int mouseY) {
        // Rendered via layered pipeline in render()
    }

    @Override
    protected void renderLabels(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        // Suppressed
    }

    // ==========================================================================
    // MONITOR CHASSIS, WALLPAPER, SHORTCUTS, TASKBAR & START MENU
    // ==========================================================================

    private void renderMonitorFrame(GuiGraphics gui) {
        // Monitor stand neck & wide metallic base underneath bezel
        int neckW = 46;
        int neckX = bezelX + (bezelW - neckW) / 2;
        int neckY = bezelY + bezelH;
        gui.fill(neckX, neckY, neckX + neckW, neckY + 12, 0xFF1E293B);
        gui.fill(neckX + 4, neckY, neckX + neckW - 4, neckY + 12, 0xFF334155);

        int baseW = Math.min(168, bezelW / 2);
        int baseX = bezelX + (bezelW - baseW) / 2;
        int baseY = neckY + 11;
        gui.fill(baseX, baseY, baseX + baseW, baseY + 5, 0xFF0F172A);
        gui.fill(baseX + 2, baseY, baseX + baseW - 2, baseY + 3, 0xFF475569);
        gui.fill(baseX + 12, baseY + 1, baseX + baseW - 12, baseY + 2, COL_ACCENT_DARK);

        // Outer metallic monitor frame & bevel highlight
        gui.fill(bezelX - 2, bezelY - 2, bezelX + bezelW + 2, bezelY + bezelH + 2, 0xFF05080D);
        gui.fill(bezelX - 1, bezelY - 1, bezelX + bezelW + 1, bezelY + bezelH + 1, COL_BEZEL_TRIM);
        gui.fill(bezelX, bezelY, bezelX + bezelW, bezelY + bezelH, COL_BEZEL_MID);
        gui.fill(bezelX + 3, bezelY + 3, bezelX + bezelW - 3, bezelY + bezelH - 3, COL_BEZEL_OUTER);

        // Top-center webcam lens + tiny indicator dot
        int camX = bezelX + bezelW / 2;
        gui.fill(camX - 4, bezelY + 3, camX + 4, bezelY + 7, 0xFF020617);
        gui.fill(camX - 1, bezelY + 4, camX + 1, bezelY + 6, 0xFF1E3A5F);
        gui.fill(camX + 6, bezelY + 4, camX + 8, bezelY + 6, 0xFF22C55E);

        // Bottom monitor chin branding + power LED
        gui.drawCenteredString(this.font, "XOTIC", bezelX + bezelW / 2, bezelY + bezelH - 10, 0xFF64748B);
        gui.fill(bezelX + bezelW - 18, bezelY + bezelH - 8, bezelX + bezelW - 12, bezelY + bezelH - 5, COL_ACCENT);
        gui.fill(deskX - 1, deskY - 1, deskX + deskW + 1, deskY + deskH + 1, 0xFF1E293B);
    }

    private void renderWallpaper(GuiGraphics gui) {
        XoticCCLocalMediaManager.LoadedTexture wp = XoticCCLocalMediaManager.resolveWallpaper(this.wallpaperId);
        RenderSystem.enableBlend();
        gui.blit(wp.location(), deskX, deskY, deskW, deskH, 0.0F, 0.0F, wp.width(), wp.height(), wp.width(), wp.height());
    }

    private void renderDesktopShortcuts(GuiGraphics gui, int mouseX, int mouseY) {
        int colX = deskX + 8;
        int startY = deskY + 8;
        int cellW = 46;
        int cellH = 38;
        int maxRows = Math.max(1, (deskH - TASKBAR_HEIGHT - 12) / cellH);

        XoticCCAppId[] apps = XoticCCAppId.values();
        for (int i = 0; i < apps.length; i++) {
            int col = i / maxRows;
            int row = i % maxRows;
            int sx = colX + col * (cellW + 4);
            int sy = startY + row * cellH;

            boolean hovered = editingNodeId == null && !startMenuOpen
                    && isTopDesktopArea(mouseX, mouseY)
                    && isInside(mouseX, mouseY, sx, sy, cellW, cellH - 2);
            if (hovered) {
                mouseOverClickable = true;
                gui.fill(sx, sy, sx + cellW, sy + cellH - 2, 0x4438BDF8);
                drawOutline(gui, sx, sy, cellW, cellH - 2, 0x887DD3FC);
            }

            RenderSystem.enableBlend();
            gui.blit(apps[i].getIconTexture(), sx + (cellW - 16) / 2, sy + 4, 16, 16, 0, 0, 16, 16, 16, 16);
            gui.drawCenteredString(this.font, apps[i].getShortLabel(), sx + cellW / 2, sy + 23, COL_TEXT);
        }
    }

    private void renderTaskbar(GuiGraphics gui, int mouseX, int mouseY) {
        // Glassmorphic Windows 11 taskbar strip
        gui.fill(deskX, taskbarY, deskX + deskW, deskY + deskH, COL_TASKBAR_BG);
        gui.fill(deskX, taskbarY, deskX + deskW, taskbarY + 1, 0x66475569);

        // Centered Start + App Icons
        XoticCCAppId[] apps = XoticCCAppId.values();
        int btnSize = 20;
        int gap = 4;
        int totalItems = 1 + apps.length;
        int stripW = totalItems * btnSize + (totalItems - 1) * gap;
        int startX = deskX + (deskW - stripW) / 2;
        int btnY = taskbarY + 2;

        // Start button (Windows 11 4-tile glowing cyan icon)
        boolean hoverStart = editingNodeId == null && isInside(mouseX, mouseY, startX, btnY, btnSize, btnSize);
        if (hoverStart) mouseOverClickable = true;
        if (startMenuOpen || hoverStart) {
            gui.fill(startX, btnY, startX + btnSize, btnY + btnSize, startMenuOpen ? 0x5538BDF8 : 0x33FFFFFF);
        }
        int tx = startX + 4;
        int ty = btnY + 4;
        gui.fill(tx, ty, tx + 5, ty + 5, 0xFF38BDF8);
        gui.fill(tx + 7, ty, tx + 12, ty + 5, 0xFF60A5FA);
        gui.fill(tx, ty + 7, tx + 5, ty + 12, 0xFF0EA5E9);
        gui.fill(tx + 7, ty + 7, tx + 12, ty + 12, 0xFF818CF8);

        // Pinned / Running App buttons
        for (int i = 0; i < apps.length; i++) {
            XoticCCAppId app = apps[i];
            XoticCCDesktopWindow win = windows.get(app);
            int bx = startX + (i + 1) * (btnSize + gap);
            boolean hovered = editingNodeId == null && isInside(mouseX, mouseY, bx, btnY, btnSize, btnSize);
            if (hovered) {
                mouseOverClickable = true;
                pendingTooltip = Component.literal(app.getTitle());
            }

            boolean isActive = win != null && win.isVisible() && focusedApp == app;
            if (isActive) {
                gui.fill(bx, btnY, bx + btnSize, btnY + btnSize, 0x4438BDF8);
            } else if (hovered) {
                gui.fill(bx, btnY, bx + btnSize, btnY + btnSize, 0x2BFFFFFF);
            }

            RenderSystem.enableBlend();
            gui.blit(app.getIconTexture(), bx + 2, btnY + 2, 16, 16, 0, 0, 16, 16, 16, 16);

            // Windows 11 active/running pill underneath icon
            if (win != null && win.open) {
                int pillW = isActive ? 10 : 4;
                int px = bx + (btnSize - pillW) / 2;
                gui.fill(px, btnY + btnSize - 2, px + pillW, btnY + btnSize, isActive ? COL_ACCENT : 0xFF94A3B8);
            }
        }

        // Right system tray: Cursor quick toggle + Live Clock
        String timeText = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"));
        int clockW = this.font.width(timeText) + 10;
        int clockX = deskX + deskW - clockW - 4;
        boolean hoverClock = editingNodeId == null && isInside(mouseX, mouseY, clockX, btnY, clockW, btnSize);
        if (hoverClock) {
            mouseOverClickable = true;
            gui.fill(clockX, btnY, clockX + clockW, btnY + btnSize, 0x28FFFFFF);
            pendingTooltip = Component.literal(LocalDate.now().toString() + " — Click for Clock");
        }
        gui.drawCenteredString(this.font, timeText, clockX + clockW / 2, btnY + 6, COL_TEXT);

        int curBtnX = clockX - 20;
        boolean hoverCur = editingNodeId == null && isInside(mouseX, mouseY, curBtnX, btnY, 18, btnSize);
        if (hoverCur) {
            mouseOverClickable = true;
            gui.fill(curBtnX, btnY, curBtnX + 18, btnY + btnSize, 0x28FFFFFF);
            pendingTooltip = Component.literal("OS Cursor: " + (customCursorEnabled ? "ON" : "OFF"));
        }
        gui.drawCenteredString(this.font, customCursorEnabled ? "+" : "-", curBtnX + 9, btnY + 6,
                customCursorEnabled ? COL_ACCENT : COL_TEXT_MUTED);
    }

    private void renderStartMenu(GuiGraphics gui, int mouseX, int mouseY) {
        int menuW = 216;
        int menuH = 160;
        int mx = deskX + (deskW - menuW) / 2;
        int my = taskbarY - menuH - 4;

        gui.fill(mx - 1, my - 1, mx + menuW + 1, my + menuH + 1, COL_WIN_BORDER_A);
        gui.fill(mx, my, mx + menuW, my + menuH, 0xF50E1520);

        gui.drawString(this.font, "Pinned Apps", mx + 10, my + 8, COL_TEXT, false);
        gui.fill(mx + 8, my + 20, mx + menuW - 8, my + 21, COL_WIN_BORDER);

        XoticCCAppId[] apps = XoticCCAppId.values();
        int cols = 4;
        int tileW = 48;
        int tileH = 44;
        for (int i = 0; i < apps.length; i++) {
            int c = i % cols;
            int r = i / cols;
            int tx = mx + 10 + c * (tileW + 2);
            int ty = my + 26 + r * (tileH + 4);
            boolean hov = isInside(mouseX, mouseY, tx, ty, tileW, tileH);
            if (hov) {
                mouseOverClickable = true;
                gui.fill(tx, ty, tx + tileW, ty + tileH, 0x3338BDF8);
            }
            RenderSystem.enableBlend();
            gui.blit(apps[i].getIconTexture(), tx + (tileW - 16) / 2, ty + 6, 16, 16, 0, 0, 16, 16, 16, 16);
            gui.drawCenteredString(this.font, apps[i].getShortLabel(), tx + tileW / 2, ty + 27, COL_TEXT);
        }

        // Start Menu Footer (OS label + Power Off button)
        int footY = my + menuH - 24;
        gui.fill(mx, footY, mx + menuW, my + menuH, 0xFF0A0F18);
        gui.fill(mx, footY, mx + menuW, footY + 1, COL_WIN_BORDER);
        gui.drawString(this.font, "Xotic OS 11", mx + 10, footY + 8, COL_TEXT_MUTED, false);

        int pwrW = 64;
        int pwrX = mx + menuW - pwrW - 8;
        int pwrY = footY + 4;
        boolean hovPwr = isInside(mouseX, mouseY, pwrX, pwrY, pwrW, 16);
        if (hovPwr) mouseOverClickable = true;
        gui.fill(pwrX, pwrY, pwrX + pwrW, pwrY + 16, hovPwr ? COL_BTN_DANG_HV : COL_BTN_DANGER);
        gui.drawCenteredString(this.font, "Shut Down", pwrX + pwrW / 2, pwrY + 4, COL_TEXT);
    }

    // ==========================================================================
    // WINDOW CHROME & APP ROUTING
    // ==========================================================================

    private void renderWindow(GuiGraphics gui, XoticCCDesktopWindow win, int mouseX, int mouseY, float partialTick) {
        boolean isFocused = (focusedApp == win.appId) && editingNodeId == null;
        int borderCol = isFocused ? COL_WIN_BORDER_A : COL_WIN_BORDER;

        // Subtle drop shadow + window frame
        gui.fill(win.x + 2, win.y + 2, win.x + win.width + 2, win.y + win.height + 2, 0x55000000);
        gui.fill(win.x - 1, win.y - 1, win.x + win.width + 1, win.y + win.height + 1, borderCol);
        gui.fill(win.x, win.y, win.x + win.width, win.y + win.height, COL_WIN_BG);

        // Title bar
        gui.fill(win.x, win.y, win.x + win.width, win.y + TITLEBAR_HEIGHT, COL_WIN_HEADER);
        gui.fill(win.x, win.y + TITLEBAR_HEIGHT - 1, win.x + win.width, win.y + TITLEBAR_HEIGHT, COL_WIN_BORDER);

        RenderSystem.enableBlend();
        gui.blit(win.appId.getIconTexture(), win.x + 4, win.y + 3, 12, 12, 0, 0, 16, 16, 16, 16);
        gui.drawString(this.font, win.appId.getTitle(), win.x + 20, win.y + 5, COL_TEXT, false);

        // Minimize & Close controls
        int closeX = win.x + win.width - 17;
        int minX = closeX - 17;
        int btnY = win.y + 2;
        boolean allowHover = (editingNodeId == null && !startMenuOpen && isWindowTopAt(win, mouseX, mouseY));
        boolean hovMin = allowHover && isInside(mouseX, mouseY, minX, btnY, 15, 13);
        boolean hovClose = allowHover && isInside(mouseX, mouseY, closeX, btnY, 15, 13);
        if (hovMin || hovClose) mouseOverClickable = true;

        gui.fill(minX, btnY, minX + 15, btnY + 13, hovMin ? COL_BTN_HOVER : 0x00000000);
        gui.drawCenteredString(this.font, "_", minX + 7, btnY + 1, COL_TEXT);

        gui.fill(closeX, btnY, closeX + 15, btnY + 13, hovClose ? COL_BTN_DANG_HV : 0x00000000);
        gui.drawCenteredString(this.font, "x", closeX + 7, btnY + 2, COL_TEXT);

        int cx = win.x + 4;
        int cy = win.y + TITLEBAR_HEIGHT + 3;
        int cw = win.width - 8;
        int ch = win.height - TITLEBAR_HEIGHT - 6;

        switch (win.appId) {
            case NEXUS_CONNECT -> renderNexusConnectApp(gui, win, cx, cy, cw, ch, mouseX, mouseY, partialTick, allowHover);
            case MY_COMPUTER -> renderMyComputerApp(gui, cx, cy, cw, ch, mouseX, mouseY, allowHover);
            case NOTEPAD -> renderNotepadApp(gui, cx, cy, cw, ch, mouseX, mouseY, allowHover);
            case PAINT -> renderPaintApp(gui, cx, cy, cw, ch, mouseX, mouseY, allowHover);
            case CALCULATOR -> renderCalculatorApp(gui, cx, cy, cw, ch, mouseX, mouseY, allowHover);
            case CLOCK -> renderClockApp(gui, cx, cy, cw, ch, mouseX, mouseY, allowHover);
            case PERSONALIZE -> renderPersonalizeApp(gui, cx, cy, cw, ch, mouseX, mouseY, allowHover);
        }
    }

    // ==========================================================================
    // APP 1: NEXUS CONNECT (LINKED BLOCKS + EDIT RENAME/ICON MODAL)
    // ==========================================================================

    private void renderNexusConnectApp(GuiGraphics gui, XoticCCDesktopWindow win,
                                       int cx, int cy, int cw, int ch,
                                       int mouseX, int mouseY, float partialTick, boolean allowHover) {
        // Search bar + count badge
        String badge = this.menu.getNodes().size() + " Linked";
        int badgeW = this.font.width(badge) + 10;
        int searchW = cw - badgeW - 6;

        nexusSearchBox.setX(cx);
        nexusSearchBox.setY(cy);
        nexusSearchBox.setWidth(Math.max(60, searchW));
        nexusSearchBox.render(gui, mouseX, mouseY, partialTick);

        gui.fill(cx + cw - badgeW, cy, cx + cw, cy + 14, 0xFF0C2438);
        drawOutline(gui, cx + cw - badgeW, cy, badgeW, 14, COL_ACCENT_DARK);
        gui.drawCenteredString(this.font, badge, cx + cw - badgeW / 2, cy + 3, COL_ACCENT);

        int listY = cy + 18;
        int listH = ch - 28;
        int listW = cw - 7;
        gui.fill(cx, listY, cx + listW, listY + listH, 0xFF0C1119);
        drawOutline(gui, cx, listY, listW, listH, COL_WIN_BORDER);

        int rowH = 24;
        int visibleRows = Math.max(1, listH / rowH);

        if (filteredNodes.isEmpty()) {
            Component msg = this.menu.getNodes().isEmpty()
                    ? Component.translatable("gui.xotic_computecraft.nexus_empty")
                    : Component.translatable("gui.xotic_computecraft.nexus_no_match");
            gui.drawCenteredString(this.font, msg, cx + listW / 2, listY + listH / 2 - 4, COL_TEXT_MUTED);
        } else {
            for (int row = 0; row < visibleRows; row++) {
                int idx = nexusScroll + row;
                if (idx >= filteredNodes.size()) break;
                XoticCCLinkedNode node = filteredNodes.get(idx);
                int ry = listY + 2 + row * rowH;
                if (ry + rowH - 2 > listY + listH) break;

                int delX = cx + listW - 19;
                int editX = delX - 20;
                int btnY = ry + 3;

                boolean overRow = allowHover && isInside(mouseX, mouseY, cx + 2, ry, listW - 4, rowH - 2);
                boolean overEdit = allowHover && isInside(mouseX, mouseY, editX, btnY, 17, 16);
                boolean overDel = allowHover && isInside(mouseX, mouseY, delX, btnY, 17, 16);
                if (overRow) mouseOverClickable = true;

                int rowBg = (overRow && !overEdit && !overDel) ? COL_CARD_HOVER : COL_CARD_BG;
                gui.fill(cx + 2, ry, cx + listW - 2, ry + rowH - 2, rowBg);
                if (overRow && !overEdit && !overDel) {
                    gui.fill(cx + 2, ry, cx + 4, ry + rowH - 2, COL_ACCENT);
                }

                // Render custom icon (builtin or local PC upload) OR actual Minecraft block icon
                renderNodeIcon(gui, node, cx + 6, ry + 3);

                int maxTextW = editX - (cx + 28) - 4;
                String name = this.font.plainSubstrByWidth(node.getDisplayName(), Math.max(20, maxTextW));
                gui.drawString(this.font, name, cx + 26, ry + 2, COL_TEXT, false);

                BlockPos p = node.getTargetPos();
                String coords = "[" + p.getX() + ", " + p.getY() + ", " + p.getZ() + "]";
                gui.drawString(this.font, coords, cx + 26, ry + 12, COL_TEXT_MUTED, false);

                gui.fill(editX, btnY, editX + 17, btnY + 16, overEdit ? COL_BTN_PRIM_HV : COL_BTN_PRIMARY);
                gui.drawCenteredString(this.font, "E", editX + 8, btnY + 4, COL_TEXT);

                gui.fill(delX, btnY, delX + 17, btnY + 16, overDel ? COL_BTN_DANG_HV : COL_BTN_DANGER);
                gui.drawCenteredString(this.font, "X", delX + 8, btnY + 4, COL_TEXT);

                if (overEdit) pendingTooltip = Component.literal("Rename & Change Icon");
                else if (overDel) pendingTooltip = Component.literal("Unlink Block");
            }
        }

        // Scrollbar
        int sbX = cx + listW + 2;
        gui.fill(sbX, listY, sbX + 4, listY + listH, 0xFF0A0E14);
        if (filteredNodes.size() > visibleRows) {
            int maxScr = filteredNodes.size() - visibleRows;
            int thumbH = Math.max(14, (int) ((float) visibleRows / filteredNodes.size() * listH));
            int thumbY = listY + (int) ((float) nexusScroll / maxScr * (listH - thumbH));
            gui.fill(sbX, thumbY, sbX + 4, thumbY + thumbH, COL_ACCENT);
        }

        gui.drawString(this.font, "Click block to open UI  |  [E] Rename & Icon  [X] Unlink",
                cx + 2, listY + listH + 2, COL_TEXT_MUTED, false);
    }

    private void renderNodeIcon(GuiGraphics gui, XoticCCLinkedNode node, int x, int y) {
        XoticCCLocalMediaManager.LoadedTexture customTex = XoticCCLocalMediaManager.resolveCustomBlockIcon(node.getIconKey());
        if (customTex != null) {
            RenderSystem.enableBlend();
            gui.blit(customTex.location(), x, y, 16, 16, 0.0F, 0.0F,
                    customTex.width(), customTex.height(), customTex.width(), customTex.height());
            return;
        }
        ItemStack iconStack = resolveBlockItemStack(node);
        gui.renderItem(iconStack, x, y);
    }

    private ItemStack resolveBlockItemStack(XoticCCLinkedNode node) {
        Block block = BuiltInRegistries.BLOCK.getOptional(node.getBlockId()).orElse(Blocks.AIR);
        if (block != Blocks.AIR) {
            ItemStack stack = new ItemStack(block.asItem());
            if (!stack.isEmpty()) return stack;
        }
        return new ItemStack(Items.CRAFTING_TABLE);
    }

    private void openEditNodeModal(XoticCCLinkedNode node) {
        this.editingNodeId = node.getEntryId();
        this.editingIconKey = node.getIconKey();
        this.renameEditBox.setValue(node.getDisplayName());
        this.renameEditBox.setFocused(true);
        if (this.nexusSearchBox != null) {
            this.nexusSearchBox.setFocused(false);
        }
        this.localIconPage = 0;
        refreshLocalMediaLists();
    }

    private void closeEditNodeModal() {
        this.editingNodeId = null;
        if (this.renameEditBox != null) {
            this.renameEditBox.setFocused(false);
        }
    }

    private void saveEditNodeModal() {
        if (this.editingNodeId != null) {
            String newName = XoticCCLinkedNode.sanitizeName(this.renameEditBox.getValue());
            XoticCCNetworkChannel.sendToServer(new XoticCCUpdateNodeC2SPacket(
                    this.menu.getComputerPos(),
                    this.editingNodeId,
                    newName,
                    this.editingIconKey
            ));
            closeEditNodeModal();
            showToast("Block updated!");
        }
    }

    private void renderEditNodeModal(GuiGraphics gui, int mouseX, int mouseY, float partialTick) {
        // Full-desktop opaque dark scrim so nothing underneath interferes visually
        gui.fill(deskX, deskY, deskX + deskW, deskY + deskH, 0xCC05080E);

        int mw = Math.min(286, deskW - 24);
        int mh = 186;
        int mx = deskX + (deskW - mw) / 2;
        int my = deskY + (deskH - mh) / 2;

        gui.fill(mx - 1, my - 1, mx + mw + 1, my + mh + 1, COL_ACCENT);
        gui.fill(mx, my, mx + mw, my + mh, 0xFF101722);
        gui.fill(mx, my, mx + mw, my + 18, 0xFF0A101A);
        gui.drawString(this.font, "Edit Linked Block (Name & Icon)", mx + 8, my + 5, COL_TEXT, false);

        // Name field (rendered cleanly in front of opaque panel)
        gui.drawString(this.font, "Display Name:", mx + 10, my + 24, COL_TEXT_MUTED, false);
        renameEditBox.setX(mx + 10);
        renameEditBox.setY(my + 35);
        renameEditBox.setWidth(mw - 20);
        renameEditBox.render(gui, mouseX, mouseY, partialTick);

        // Built-in Windows-style icons + Default Block option
        gui.drawString(this.font, "Select Icon (Default / Windows Style):", mx + 10, my + 56, COL_TEXT_MUTED, false);

        int gridX = mx + 10;
        int gridY = my + 67;
        int slot = 20;
        int gap = 3;

        // Slot 0: Default block icon
        boolean selDef = editingIconKey.isEmpty();
        boolean hovDef = isInside(mouseX, mouseY, gridX, gridY, slot, slot);
        if (hovDef) {
            mouseOverClickable = true;
            pendingTooltip = Component.literal("Default Block Icon");
        }
        gui.fill(gridX, gridY, gridX + slot, gridY + slot, selDef ? 0xFF0C3854 : (hovDef ? COL_CARD_HOVER : COL_CARD_BG));
        drawOutline(gui, gridX, gridY, slot, slot, selDef ? COL_ACCENT : COL_WIN_BORDER);
        gui.drawCenteredString(this.font, "B", gridX + slot / 2, gridY + 6, COL_TEXT);

        // Slots 1..12: Built-in icons (2 rows)
        List<XoticCCLocalMediaManager.BuiltinMedia> icons = XoticCCLocalMediaManager.BUILTIN_ICONS;
        int cols = Math.max(6, (mw - 20) / (slot + gap));
        for (int i = 0; i < icons.size(); i++) {
            int posIdx = i + 1;
            int col = posIdx % cols;
            int row = posIdx / cols;
            int ix = gridX + col * (slot + gap);
            int iy = gridY + row * (slot + gap);
            XoticCCLocalMediaManager.BuiltinMedia ic = icons.get(i);
            boolean sel = ic.id().equals(editingIconKey);
            boolean hov = isInside(mouseX, mouseY, ix, iy, slot, slot);
            if (hov) {
                mouseOverClickable = true;
                pendingTooltip = Component.literal(ic.displayName());
            }
            gui.fill(ix, iy, ix + slot, iy + slot, sel ? 0xFF0C3854 : (hov ? COL_CARD_HOVER : COL_CARD_BG));
            drawOutline(gui, ix, iy, slot, slot, sel ? COL_ACCENT : COL_WIN_BORDER);
            RenderSystem.enableBlend();
            gui.blit(ic.texture(), ix + 2, iy + 2, 16, 16, 0, 0, 16, 16, 16, 16);
        }

        // Local PC Custom Icons row + Upload & Open Folder buttons
        int localY = my + 116;
        gui.drawString(this.font, "PC Custom Icons:", mx + 10, localY, COL_TEXT_MUTED, false);

        int upW = 74;
        int fldW = 48;
        int upX = mx + mw - upW - fldW - 14;
        int fldX = mx + mw - fldW - 10;
        boolean hovUp = isInside(mouseX, mouseY, upX, localY - 2, upW, 14);
        boolean hovFld = isInside(mouseX, mouseY, fldX, localY - 2, fldW, 14);
        if (hovUp || hovFld) mouseOverClickable = true;

        gui.fill(upX, localY - 2, upX + upW, localY + 12, hovUp ? COL_BTN_PRIM_HV : COL_BTN_PRIMARY);
        gui.drawCenteredString(this.font, "+ Upload PC", upX + upW / 2, localY + 1, COL_TEXT);

        gui.fill(fldX, localY - 2, fldX + fldW, localY + 12, hovFld ? COL_BTN_HOVER : COL_BTN_BG);
        gui.drawCenteredString(this.font, "Folder", fldX + fldW / 2, localY + 1, COL_TEXT);

        int locRowY = localY + 16;
        if (cachedLocalIcons.isEmpty()) {
            gui.drawString(this.font, "Click '+ Upload PC' to import PNG/JPG from your PC.",
                    mx + 10, locRowY + 4, 0xFF64748B, false);
        } else {
            int maxVisibleLocal = Math.max(1, (mw - 20) / (slot + gap));
            int start = localIconPage * maxVisibleLocal;
            for (int i = 0; i < maxVisibleLocal && (start + i) < cachedLocalIcons.size(); i++) {
                String fname = cachedLocalIcons.get(start + i);
                String key = "local:" + fname;
                int ix = gridX + i * (slot + gap);
                boolean sel = key.equals(editingIconKey);
                boolean hov = isInside(mouseX, mouseY, ix, locRowY, slot, slot);
                if (hov) {
                    mouseOverClickable = true;
                    pendingTooltip = Component.literal("PC Icon: " + fname);
                }
                gui.fill(ix, locRowY, ix + slot, locRowY + slot, sel ? 0xFF0C3854 : (hov ? COL_CARD_HOVER : COL_CARD_BG));
                drawOutline(gui, ix, locRowY, slot, slot, sel ? COL_ACCENT : COL_WIN_BORDER);
                XoticCCLocalMediaManager.LoadedTexture lt = XoticCCLocalMediaManager.resolveCustomBlockIcon(key);
                if (lt != null) {
                    RenderSystem.enableBlend();
                    gui.blit(lt.location(), ix + 2, locRowY + 2, 16, 16, 0, 0, lt.width(), lt.height(), lt.width(), lt.height());
                }
            }
        }

        // Save & Cancel buttons
        int btnY = my + mh - 24;
        int btnW = (mw - 28) / 2;
        boolean hovSave = isInside(mouseX, mouseY, mx + 10, btnY, btnW, 17);
        boolean hovCancel = isInside(mouseX, mouseY, mx + 18 + btnW, btnY, btnW, 17);
        if (hovSave || hovCancel) mouseOverClickable = true;

        gui.fill(mx + 10, btnY, mx + 10 + btnW, btnY + 17, hovSave ? COL_BTN_PRIM_HV : COL_BTN_PRIMARY);
        gui.drawCenteredString(this.font, "Save Changes", mx + 10 + btnW / 2, btnY + 5, COL_TEXT);

        gui.fill(mx + 18 + btnW, btnY, mx + 18 + btnW * 2, btnY + 17, hovCancel ? COL_BTN_HOVER : COL_BTN_BG);
        gui.drawCenteredString(this.font, "Cancel", mx + 18 + btnW + btnW / 2, btnY + 5, COL_TEXT);
    }

    // ==========================================================================
    // APP 2: MY COMPUTER (THIS PC)
    // ==========================================================================

    private void renderMyComputerApp(GuiGraphics gui, int cx, int cy, int cw, int ch,
                                     int mouseX, int mouseY, boolean allowHover) {
        gui.drawString(this.font, "Devices and Drives", cx + 4, cy + 2, COL_TEXT, false);

        // Drive 1: Local System (C:) -> JVM Memory
        Runtime rt = Runtime.getRuntime();
        long maxMb = Math.max(1L, rt.maxMemory() / (1024L * 1024L));
        long usedMb = Math.max(0L, (rt.totalMemory() - rt.freeMemory()) / (1024L * 1024L));
        float memFrac = Mth.clamp((float) usedMb / (float) maxMb, 0.0F, 1.0F);

        int cardW = (cw - 8) / 2;
        int cardH = 44;
        int d1x = cx + 2;
        int d1y = cy + 15;
        gui.fill(d1x, d1y, d1x + cardW, d1y + cardH, COL_CARD_BG);
        drawOutline(gui, d1x, d1y, cardW, cardH, COL_WIN_BORDER);
        gui.drawString(this.font, "System (C:)", d1x + 6, d1y + 5, COL_TEXT, false);
        gui.fill(d1x + 6, d1y + 18, d1x + cardW - 6, d1y + 25, 0xFF0A0F18);
        gui.fill(d1x + 6, d1y + 18, d1x + 6 + (int) ((cardW - 12) * memFrac), d1y + 25, COL_ACCENT);
        gui.drawString(this.font, usedMb + " / " + maxMb + " MB", d1x + 6, d1y + 30, COL_TEXT_MUTED, false);

        // Drive 2: Nexus Drive (N:) -> Linked Blocks (clickable to open Nexus Connect!)
        int d2x = d1x + cardW + 4;
        int linked = this.menu.getNodes().size();
        float linkFrac = Mth.clamp((float) linked / (float) XoticDesktopBlockEntity.MAX_LINKED_NODES, 0.0F, 1.0F);
        boolean hovN = allowHover && isInside(mouseX, mouseY, d2x, d1y, cardW, cardH);
        if (hovN) mouseOverClickable = true;
        gui.fill(d2x, d1y, d2x + cardW, d1y + cardH, hovN ? COL_CARD_HOVER : COL_CARD_BG);
        drawOutline(gui, d2x, d1y, cardW, cardH, hovN ? COL_ACCENT : COL_WIN_BORDER);
        gui.drawString(this.font, "Nexus Drive (N:)", d2x + 6, d1y + 5, COL_ACCENT, false);
        gui.fill(d2x + 6, d1y + 18, d2x + cardW - 6, d1y + 25, 0xFF0A0F18);
        gui.fill(d2x + 6, d1y + 18, d2x + 6 + (int) ((cardW - 12) * linkFrac), d1y + 25, 0xFF22C55E);
        gui.drawString(this.font, linked + " / " + XoticDesktopBlockEntity.MAX_LINKED_NODES + " Nodes", d2x + 6, d1y + 30, COL_TEXT_MUTED, false);

        // System Information Box
        int infoY = d1y + cardH + 8;
        int infoH = 66;
        gui.fill(cx + 2, infoY, cx + cw - 2, infoY + infoH, 0xFF0E141F);
        drawOutline(gui, cx + 2, infoY, cw - 4, infoH, COL_WIN_BORDER);
        Minecraft mc = Minecraft.getInstance();
        String playerName = mc.player != null ? mc.player.getName().getString() : "Operator";
        String dim = mc.level != null ? mc.level.dimension().location().toString() : "overworld";
        BlockPos cp = this.menu.getComputerPos();
        gui.drawString(this.font, "Xotic OS 11 — Workstation Info", cx + 8, infoY + 6, COL_ACCENT, false);
        gui.drawString(this.font, "User: " + playerName, cx + 8, infoY + 19, COL_TEXT, false);
        gui.drawString(this.font, "Unit Coords: " + cp.getX() + ", " + cp.getY() + ", " + cp.getZ(), cx + 8, infoY + 31, COL_TEXT_MUTED, false);
        gui.drawString(this.font, "Dimension: " + dim, cx + 8, infoY + 43, COL_TEXT_MUTED, false);
        gui.drawString(this.font, "Java Runtime: " + System.getProperty("java.version"), cx + 8, infoY + 54, COL_TEXT_MUTED, false);

        // Local Folder Shortcuts
        int btnY = infoY + infoH + 6;
        int bw = (cw - 12) / 3;
        drawSimpleButton(gui, cx + 2, btnY, bw, 18, "Icons Folder", mouseX, mouseY, allowHover, false);
        drawSimpleButton(gui, cx + 6 + bw, btnY, bw, 18, "Wallpapers", mouseX, mouseY, allowHover, false);
        drawSimpleButton(gui, cx + 10 + bw * 2, btnY, bw, 18, "Paintings", mouseX, mouseY, allowHover, false);
    }

    // ==========================================================================
    // APP 3: NOTEPAD (MULTI-LINE PERSISTENT EDITOR)
    // ==========================================================================

    private void renderNotepadApp(GuiGraphics gui, int cx, int cy, int cw, int ch,
                                  int mouseX, int mouseY, boolean allowHover) {
        // Toolbar
        drawSimpleButton(gui, cx, cy, 48, 15, "Save", mouseX, mouseY, allowHover, true);
        drawSimpleButton(gui, cx + 52, cy, 48, 15, "Clear", mouseX, mouseY, allowHover, false);
        String stats = notepadContent.length() + "/" + XoticDesktopBlockEntity.MAX_NOTEPAD_LENGTH + " chars";
        gui.drawString(this.font, stats, cx + cw - this.font.width(stats) - 2, cy + 4, COL_TEXT_MUTED, false);

        // Editor canvas
        int edY = cy + 19;
        int edH = ch - 21;
        gui.fill(cx, edY, cx + cw, edY + edH, 0xFF0A0F17);
        drawOutline(gui, cx, edY, cw, edH, notepadFocused ? COL_ACCENT : COL_WIN_BORDER);

        List<String> lines = wrapNotepadLines(cw - 12);
        int lineH = 10;
        int visibleLines = Math.max(1, (edH - 8) / lineH);
        int maxScroll = Math.max(0, lines.size() - visibleLines);
        notepadScrollLine = Mth.clamp(notepadScrollLine, 0, maxScroll);

        for (int i = 0; i < visibleLines; i++) {
            int li = notepadScrollLine + i;
            if (li >= lines.size()) break;
            gui.drawString(this.font, lines.get(li), cx + 6, edY + 5 + i * lineH, COL_TEXT, false);
        }

        // Blinking caret at end of text when focused
        if (notepadFocused && (cursorBlinkTicks / 10) % 2 == 0 && !lines.isEmpty()) {
            int lastIdx = lines.size() - 1;
            int visIdx = lastIdx - notepadScrollLine;
            if (visIdx >= 0 && visIdx < visibleLines) {
                int caretX = cx + 6 + this.font.width(lines.get(lastIdx));
                int caretY = edY + 4 + visIdx * lineH;
                gui.fill(caretX, caretY, caretX + 1, caretY + 9, COL_ACCENT);
            }
        }
    }

    private List<String> wrapNotepadLines(int maxWidth) {
        List<String> out = new ArrayList<>();
        String[] paragraphs = notepadContent.split("\n", -1);
        for (String para : paragraphs) {
            if (para.isEmpty()) {
                out.add("");
                continue;
            }
            String remaining = para;
            while (!remaining.isEmpty()) {
                String part = this.font.plainSubstrByWidth(remaining, Math.max(20, maxWidth));
                if (part.isEmpty()) {
                    part = remaining.substring(0, 1);
                }
                out.add(part);
                remaining = remaining.substring(part.length());
            }
        }
        return out;
    }

    // ==========================================================================
    // APP 4: XOTIC PAINT (PIXEL CANVAS + TOOLS + PNG EXPORT)
    // ==========================================================================

    private void renderPaintApp(GuiGraphics gui, int cx, int cy, int cw, int ch,
                                int mouseX, int mouseY, boolean allowHover) {
        // Tool buttons
        drawSimpleButton(gui, cx, cy, 42, 15, "Pen", mouseX, mouseY, allowHover, paintTool == 0);
        drawSimpleButton(gui, cx + 45, cy, 48, 15, "Erase", mouseX, mouseY, allowHover, paintTool == 1);
        drawSimpleButton(gui, cx + 96, cy, 38, 15, "Fill", mouseX, mouseY, allowHover, paintTool == 2);
        drawSimpleButton(gui, cx + 137, cy, 42, 15, "Clear", mouseX, mouseY, allowHover, false);
        drawSimpleButton(gui, cx + cw - 62, cy, 62, 15, "Save PNG", mouseX, mouseY, allowHover, true);

        // Color swatches row
        int palY = cy + 19;
        for (int i = 0; i < PAINT_PALETTE.length; i++) {
            int sx = cx + i * 16;
            boolean sel = (paintColor == PAINT_PALETTE[i] && paintTool != 1);
            boolean hov = allowHover && isInside(mouseX, mouseY, sx, palY, 13, 12);
            if (hov) mouseOverClickable = true;
            gui.fill(sx, palY, sx + 13, palY + 12, PAINT_PALETTE[i]);
            drawOutline(gui, sx, palY, 13, 12, sel ? 0xFFFFFFFF : 0xFF334155);
        }

        // Pixel canvas
        int canvasY = palY + 16;
        int availW = cw;
        int availH = ch - 38;
        int cell = Math.max(3, Math.min(availW / PAINT_W, availH / PAINT_H));
        int drawW = cell * PAINT_W;
        int drawH = cell * PAINT_H;
        int drawX = cx + (cw - drawW) / 2;

        drawOutline(gui, drawX - 1, canvasY - 1, drawW + 2, drawH + 2, COL_WIN_BORDER_A);
        for (int py = 0; py < PAINT_H; py++) {
            for (int px = 0; px < PAINT_W; px++) {
                int col = paintCanvas[py * PAINT_W + px];
                gui.fill(drawX + px * cell, canvasY + py * cell,
                        drawX + (px + 1) * cell, canvasY + (py + 1) * cell, col);
            }
        }

        if (allowHover && isInside(mouseX, mouseY, drawX, canvasY, drawW, drawH)) {
            mouseOverPaintCanvas = true;
            int gx = (mouseX - drawX) / cell;
            int gy = (mouseY - canvasY) / cell;
            drawOutline(gui, drawX + gx * cell, canvasY + gy * cell, cell, cell, 0xAAFFFFFF);
        }
    }

    private void applyPaintAt(XoticCCDesktopWindow win, double mouseX, double mouseY, boolean allowFlood) {
        int cx = win.x + 4;
        int cy = win.y + TITLEBAR_HEIGHT + 3;
        int cw = win.width - 8;
        int ch = win.height - TITLEBAR_HEIGHT - 6;
        int canvasY = cy + 35;
        int cell = Math.max(3, Math.min(cw / PAINT_W, (ch - 38) / PAINT_H));
        int drawW = cell * PAINT_W;
        int drawH = cell * PAINT_H;
        int drawX = cx + (cw - drawW) / 2;

        if (!isInside(mouseX, mouseY, drawX, canvasY, drawW, drawH)) return;
        int gx = Mth.clamp((int) ((mouseX - drawX) / cell), 0, PAINT_W - 1);
        int gy = Mth.clamp((int) ((mouseY - canvasY) / cell), 0, PAINT_H - 1);
        int targetColor = (paintTool == 1) ? 0xFF0F172A : paintColor;

        if (paintTool == 2 && allowFlood) {
            floodFillPaint(gx, gy, targetColor);
        } else if (paintTool != 2) {
            paintCanvas[gy * PAINT_W + gx] = targetColor;
        }
    }

    private void floodFillPaint(int sx, int sy, int replacement) {
        int original = paintCanvas[sy * PAINT_W + sx];
        if (original == replacement) return;
        Deque<int[]> queue = new ArrayDeque<>();
        queue.add(new int[]{sx, sy});
        while (!queue.isEmpty()) {
            int[] p = queue.poll();
            int x = p[0], y = p[1];
            if (x < 0 || x >= PAINT_W || y < 0 || y >= PAINT_H) continue;
            if (paintCanvas[y * PAINT_W + x] != original) continue;
            paintCanvas[y * PAINT_W + x] = replacement;
            queue.add(new int[]{x + 1, y});
            queue.add(new int[]{x - 1, y});
            queue.add(new int[]{x, y + 1});
            queue.add(new int[]{x, y - 1});
        }
    }

    // ==========================================================================
    // APP 5: CALCULATOR
    // ==========================================================================

    private static final String[][] CALC_KEYS = {
            {"C", "<-", "%", "/"},
            {"7", "8", "9", "*"},
            {"4", "5", "6", "-"},
            {"1", "2", "3", "+"},
            {"+/-", "0", ".", "="}
    };

    private void renderCalculatorApp(GuiGraphics gui, int cx, int cy, int cw, int ch,
                                     int mouseX, int mouseY, boolean allowHover) {
        // Display box
        gui.fill(cx, cy, cx + cw, cy + 32, 0xFF0A0F17);
        drawOutline(gui, cx, cy, cw, 32, COL_WIN_BORDER);
        if (!calcPendingOp.isEmpty()) {
            String expr = formatCalcNumber(calcAccumulator) + " " + calcPendingOp;
            gui.drawString(this.font, expr, cx + cw - this.font.width(expr) - 6, cy + 4, COL_TEXT_MUTED, false);
        }
        String shown = this.font.plainSubstrByWidth(calcDisplay, cw - 12);
        gui.drawString(this.font, shown, cx + cw - this.font.width(shown) - 6, cy + 17, COL_TEXT, false);

        // Keypad grid
        int gridY = cy + 37;
        int gap = 3;
        int bw = (cw - gap * 3) / 4;
        int bh = Math.max(18, (ch - 40 - gap * 4) / 5);

        for (int r = 0; r < 5; r++) {
            for (int c = 0; c < 4; c++) {
                String label = CALC_KEYS[r][c];
                int bx = cx + c * (bw + gap);
                int by = gridY + r * (bh + gap);
                boolean isEquals = "=".equals(label);
                drawSimpleButton(gui, bx, by, bw, bh, label, mouseX, mouseY, allowHover, isEquals);
            }
        }
    }

    private void pressCalcKey(String key) {
        switch (key) {
            case "C" -> {
                calcDisplay = "0";
                calcAccumulator = 0.0D;
                calcPendingOp = "";
                calcResetNext = false;
            }
            case "<-" -> {
                if (!calcResetNext && calcDisplay.length() > 1) {
                    calcDisplay = calcDisplay.substring(0, calcDisplay.length() - 1);
                } else {
                    calcDisplay = "0";
                }
            }
            case "+/-" -> {
                if (calcDisplay.startsWith("-")) calcDisplay = calcDisplay.substring(1);
                else if (!"0".equals(calcDisplay)) calcDisplay = "-" + calcDisplay;
            }
            case "%" -> {
                double val = parseCalcDouble(calcDisplay) / 100.0D;
                calcDisplay = formatCalcNumber(val);
            }
            case "+", "-", "*", "/" -> {
                if (!calcPendingOp.isEmpty() && !calcResetNext) {
                    evaluateCalc();
                } else {
                    calcAccumulator = parseCalcDouble(calcDisplay);
                }
                calcPendingOp = key;
                calcResetNext = true;
            }
            case "=" -> {
                if (!calcPendingOp.isEmpty()) {
                    evaluateCalc();
                    calcPendingOp = "";
                }
            }
            case "." -> {
                if (calcResetNext) {
                    calcDisplay = "0.";
                    calcResetNext = false;
                } else if (!calcDisplay.contains(".")) {
                    calcDisplay += ".";
                }
            }
            default -> {
                if (calcResetNext || "0".equals(calcDisplay)) {
                    calcDisplay = key;
                    calcResetNext = false;
                } else if (calcDisplay.length() < 16) {
                    calcDisplay += key;
                }
            }
        }
    }

    private void evaluateCalc() {
        double rhs = parseCalcDouble(calcDisplay);
        double res = switch (calcPendingOp) {
            case "+" -> calcAccumulator + rhs;
            case "-" -> calcAccumulator - rhs;
            case "*" -> calcAccumulator * rhs;
            case "/" -> rhs == 0.0D ? Double.NaN : calcAccumulator / rhs;
            default -> rhs;
        };
        if (Double.isNaN(res) || Double.isInfinite(res)) {
            calcDisplay = "Error";
            calcAccumulator = 0.0D;
        } else {
            calcAccumulator = res;
            calcDisplay = formatCalcNumber(res);
        }
        calcResetNext = true;
    }

    private static double parseCalcDouble(String s) {
        try {
            return Double.parseDouble(s);
        } catch (NumberFormatException ex) {
            return 0.0D;
        }
    }

    private static String formatCalcNumber(double v) {
        if (v == (long) v) {
            return String.format(Locale.ROOT, "%d", (long) v);
        }
        return String.format(Locale.ROOT, "%.6f", v).replaceAll("0+$", "").replaceAll("\\.$", "");
    }

    // ==========================================================================
    // APP 6: CLOCK (WORLD TIME, REAL TIME, STOPWATCH, TIMER)
    // ==========================================================================

    private void renderClockApp(GuiGraphics gui, int cx, int cy, int cw, int ch,
                                int mouseX, int mouseY, boolean allowHover) {
        // Real Time & Minecraft World Time card
        gui.fill(cx, cy, cx + cw, cy + 44, COL_CARD_BG);
        drawOutline(gui, cx, cy, cw, 44, COL_WIN_BORDER);
        String realTime = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"));
        String realDate = LocalDate.now().toString();
        gui.drawString(this.font, "Local: " + realTime, cx + 8, cy + 7, COL_ACCENT, false);
        gui.drawString(this.font, realDate, cx + cw - this.font.width(realDate) - 8, cy + 7, COL_TEXT_MUTED, false);

        Minecraft mc = Minecraft.getInstance();
        long dayTime = mc.level != null ? mc.level.getDayTime() : 0L;
        long mcDay = dayTime / 24000L;
        long mcHour = ((dayTime / 1000L) + 6L) % 24L;
        long mcMin = (dayTime % 1000L) * 60L / 1000L;
        String mcStr = String.format(Locale.ROOT, "World Day %d  |  %02d:%02d", mcDay, mcHour, mcMin);
        gui.drawString(this.font, mcStr, cx + 8, cy + 25, COL_TEXT, false);

        // Stopwatch Card
        int swY = cy + 50;
        gui.fill(cx, swY, cx + cw, swY + 46, 0xFF0E141F);
        drawOutline(gui, cx, swY, cw, 46, COL_WIN_BORDER);
        gui.drawString(this.font, "Stopwatch: " + formatDuration(stopwatchElapsedMs), cx + 8, swY + 7, COL_TEXT, false);
        drawSimpleButton(gui, cx + 8, swY + 23, 64, 16, stopwatchRunning ? "Pause" : "Start", mouseX, mouseY, allowHover, stopwatchRunning);
        drawSimpleButton(gui, cx + 78, swY + 23, 56, 16, "Reset", mouseX, mouseY, allowHover, false);

        // Countdown Timer Card
        int tmY = swY + 52;
        gui.fill(cx, tmY, cx + cw, tmY + 52, 0xFF0E141F);
        drawOutline(gui, cx, tmY, cw, 52, COL_WIN_BORDER);
        gui.drawString(this.font, "Timer: " + formatDuration(timerRemainingMs), cx + 8, tmY + 7, COL_ACCENT, false);
        drawSimpleButton(gui, cx + 8, tmY + 26, 48, 16, timerRunning ? "Pause" : "Start", mouseX, mouseY, allowHover, timerRunning);
        drawSimpleButton(gui, cx + 60, tmY + 26, 36, 16, "+1m", mouseX, mouseY, allowHover, false);
        drawSimpleButton(gui, cx + 100, tmY + 26, 36, 16, "+10s", mouseX, mouseY, allowHover, false);
        drawSimpleButton(gui, cx + 140, tmY + 26, 46, 16, "Reset", mouseX, mouseY, allowHover, false);
    }

    private static String formatDuration(long ms) {
        long totalSec = Math.max(0L, ms / 1000L);
        long mins = totalSec / 60L;
        long secs = totalSec % 60L;
        long tenths = (ms % 1000L) / 100L;
        return String.format(Locale.ROOT, "%02d:%02d.%d", mins, secs, tenths);
    }

    // ==========================================================================
    // APP 7: PERSONALIZE (WALLPAPERS + PC UPLOAD + CURSOR OPTIONS)
    // ==========================================================================

    private void renderPersonalizeApp(GuiGraphics gui, int cx, int cy, int cw, int ch,
                                      int mouseX, int mouseY, boolean allowHover) {
        gui.drawString(this.font, "Built-in Wallpapers:", cx + 2, cy + 2, COL_TEXT, false);

        // 5 built-in wallpaper thumbnails
        List<XoticCCLocalMediaManager.BuiltinMedia> wps = XoticCCLocalMediaManager.BUILTIN_WALLPAPERS;
        int thumbW = (cw - 20) / 5;
        int thumbH = 34;
        int wpY = cy + 14;
        for (int i = 0; i < wps.size(); i++) {
            XoticCCLocalMediaManager.BuiltinMedia wp = wps.get(i);
            int tx = cx + i * (thumbW + 5);
            boolean sel = wp.id().equals(this.wallpaperId);
            boolean hov = allowHover && isInside(mouseX, mouseY, tx, wpY, thumbW, thumbH);
            if (hov) {
                mouseOverClickable = true;
                pendingTooltip = Component.literal(wp.displayName());
            }
            RenderSystem.enableBlend();
            gui.blit(wp.texture(), tx, wpY, thumbW, thumbH, 0.0F, 0.0F, 160, 100, 160, 100);
            drawOutline(gui, tx - 1, wpY - 1, thumbW + 2, thumbH + 2, sel ? COL_ACCENT : (hov ? 0xFFFFFFFF : COL_WIN_BORDER));
        }

        // Local PC Wallpaper Upload
        int pcY = wpY + thumbH + 10;
        gui.drawString(this.font, "Custom PC Wallpapers:", cx + 2, pcY, COL_TEXT, false);
        drawSimpleButton(gui, cx + cw - 134, pcY - 2, 78, 15, "+ Upload PC", mouseX, mouseY, allowHover, true);
        drawSimpleButton(gui, cx + cw - 52, pcY - 2, 50, 15, "Folder", mouseX, mouseY, allowHover, false);

        int listY = pcY + 17;
        if (cachedLocalWallpapers.isEmpty()) {
            gui.drawString(this.font, "No custom wallpapers yet. Upload any PNG or JPG.",
                    cx + 2, listY + 4, COL_TEXT_MUTED, false);
        } else {
            int chipW = (cw - 8) / 3;
            for (int i = 0; i < Math.min(3, cachedLocalWallpapers.size()); i++) {
                String fname = cachedLocalWallpapers.get((localWpOffset + i) % cachedLocalWallpapers.size());
                String wpKey = "local:" + fname;
                String shortName = this.font.plainSubstrByWidth(fname, chipW - 8);
                drawSimpleButton(gui, cx + i * (chipW + 4), listY, chipW, 18, shortName,
                        mouseX, mouseY, allowHover, wpKey.equals(this.wallpaperId));
            }
        }

        // Cursor Customization Section
        int curY = listY + 28;
        gui.fill(cx, curY - 4, cx + cw, curY - 3, COL_WIN_BORDER);
        gui.drawString(this.font, "Desktop Cursor Settings:", cx + 2, curY + 2, COL_TEXT, false);

        drawSimpleButton(gui, cx + 2, curY + 15, 118, 17,
                "OS Cursor: " + (customCursorEnabled ? "ENABLED" : "OFF"),
                mouseX, mouseY, allowHover, customCursorEnabled);

        String[] themes = {"Cyan", "White", "Emerald"};
        int tStart = cx + 126;
        int tw = Math.max(44, (cw - 132) / 3);
        for (int i = 0; i < 3; i++) {
            drawSimpleButton(gui, tStart + i * (tw + 3), curY + 15, tw, 17,
                    themes[i], mouseX, mouseY, allowHover, cursorTheme == i);
        }

        gui.drawString(this.font, "Move pointer inside monitor to transition to OS cursor.",
                cx + 2, curY + 38, COL_TEXT_MUTED, false);
    }

    // ==========================================================================
    // CUSTOM SMALL THEMED OS CURSOR
    // ==========================================================================

    private void renderCustomOsCursor(GuiGraphics gui, int mx, int my) {
        int fillCol = switch (cursorTheme) {
            case 1 -> 0xFFF8FAFC;
            case 2 -> 0xFF34D399;
            default -> 0xFF38BDF8;
        };
        int borderCol = 0xFF060A10;

        if (mouseOverPaintCanvas) {
            // Precision small crosshair inside Paint canvas
            gui.fill(mx - 4, my, mx + 5, my + 1, borderCol);
            gui.fill(mx, my - 4, mx + 1, my + 5, borderCol);
            gui.fill(mx - 3, my, mx + 4, my + 1, fillCol);
            gui.fill(mx, my - 3, mx + 1, my + 4, fillCol);
            return;
        }

        // Sleek small 9x11 cyber pointer matching Xotic OS 11
        int[][] shape = {
                {1, 0, 0, 0, 0, 0, 0},
                {1, 1, 0, 0, 0, 0, 0},
                {1, 2, 1, 0, 0, 0, 0},
                {1, 2, 2, 1, 0, 0, 0},
                {1, 2, 2, 2, 1, 0, 0},
                {1, 2, 2, 2, 2, 1, 0},
                {1, 2, 2, 2, 2, 2, 1},
                {1, 2, 2, 1, 1, 1, 1},
                {1, 2, 1, 2, 1, 0, 0},
                {1, 1, 0, 1, 2, 1, 0},
                {0, 0, 0, 0, 1, 1, 0}
        };

        int activeFill = mouseOverClickable ? 0xFFFFFFFF : fillCol;
        for (int r = 0; r < shape.length; r++) {
            for (int c = 0; c < shape[r].length; c++) {
                int v = shape[r][c];
                if (v == 1) {
                    gui.fill(mx + c, my + r, mx + c + 1, my + r + 1, borderCol);
                } else if (v == 2) {
                    gui.fill(mx + c, my + r, mx + c + 1, my + r + 1, activeFill);
                }
            }
        }
    }

    // ==========================================================================
    // INPUT HANDLING (MOUSE CLICK, DRAG, RELEASE, SCROLL, KEYBOARD)
    // ==========================================================================

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) {
            return super.mouseClicked(mouseX, mouseY, button);
        }

        // 1. Edit Node Modal captures all clicks when active
        if (editingNodeId != null) {
            handleEditModalClick(mouseX, mouseY);
            return true;
        }

        // 2. Start Menu click handling
        if (startMenuOpen) {
            if (handleStartMenuClick(mouseX, mouseY)) {
                return true;
            }
            startMenuOpen = false;
        }

        // 3. Taskbar click handling
        if (isInside(mouseX, mouseY, deskX, taskbarY, deskW, TASKBAR_HEIGHT)) {
            handleTaskbarClick(mouseX, mouseY);
            return true;
        }

        // 4. Open Windows (check front-to-back!)
        List<XoticCCDesktopWindow> sorted = getVisibleWindowsSorted();
        for (int i = sorted.size() - 1; i >= 0; i--) {
            XoticCCDesktopWindow win = sorted.get(i);
            if (isInside(mouseX, mouseY, win.x, win.y, win.width, win.height)) {
                bringToFront(win);
                handleWindowClick(win, mouseX, mouseY);
                return true;
            }
        }

        // 5. Desktop Shortcuts
        notepadFocused = false;
        if (nexusSearchBox != null) nexusSearchBox.setFocused(false);
        handleDesktopShortcutClick(mouseX, mouseY);
        return true;
    }

    private void handleEditModalClick(double mouseX, double mouseY) {
        int mw = Math.min(286, deskW - 24);
        int mh = 186;
        int mx = deskX + (deskW - mw) / 2;
        int my = deskY + (deskH - mh) / 2;

        if (renameEditBox.mouseClicked(mouseX, mouseY, 0)) {
            renameEditBox.setFocused(true);
            return;
        }
        renameEditBox.setFocused(false);

        int gridX = mx + 10;
        int gridY = my + 67;
        int slot = 20;
        int gap = 3;

        if (isInside(mouseX, mouseY, gridX, gridY, slot, slot)) {
            playClickSound();
            editingIconKey = "";
            return;
        }

        List<XoticCCLocalMediaManager.BuiltinMedia> icons = XoticCCLocalMediaManager.BUILTIN_ICONS;
        int cols = Math.max(6, (mw - 20) / (slot + gap));
        for (int i = 0; i < icons.size(); i++) {
            int posIdx = i + 1;
            int col = posIdx % cols;
            int row = posIdx / cols;
            int ix = gridX + col * (slot + gap);
            int iy = gridY + row * (slot + gap);
            if (isInside(mouseX, mouseY, ix, iy, slot, slot)) {
                playClickSound();
                editingIconKey = icons.get(i).id();
                return;
            }
        }

        int localY = my + 116;
        int upW = 74;
        int fldW = 48;
        int upX = mx + mw - upW - fldW - 14;
        int fldX = mx + mw - fldW - 10;

        if (isInside(mouseX, mouseY, upX, localY - 2, upW, 14)) {
            playClickSound();
            restoreHardwareCursor();
            showToast("Opening PC file picker...");
            XoticCCLocalMediaManager.pickAndImportLocalImage(
                    "Choose Block Icon (PNG / JPG)",
                    XoticCCLocalMediaManager.getIconsDir(),
                    64, 64,
                    filename -> {
                        refreshLocalMediaLists();
                        this.editingIconKey = "local:" + filename;
                    },
                    this::showToast
            );
            return;
        }

        if (isInside(mouseX, mouseY, fldX, localY - 2, fldW, 14)) {
            playClickSound();
            restoreHardwareCursor();
            XoticCCLocalMediaManager.openFolderInExplorer(XoticCCLocalMediaManager.getIconsDir());
            showToast("Opened custom_icons folder.");
            return;
        }

        int locRowY = localY + 16;
        int maxVisibleLocal = Math.max(1, (mw - 20) / (slot + gap));
        int start = localIconPage * maxVisibleLocal;
        for (int i = 0; i < maxVisibleLocal && (start + i) < cachedLocalIcons.size(); i++) {
            int ix = gridX + i * (slot + gap);
            if (isInside(mouseX, mouseY, ix, locRowY, slot, slot)) {
                playClickSound();
                editingIconKey = "local:" + cachedLocalIcons.get(start + i);
                return;
            }
        }

        int btnY = my + mh - 24;
        int btnW = (mw - 28) / 2;
        if (isInside(mouseX, mouseY, mx + 10, btnY, btnW, 17)) {
            playClickSound();
            saveEditNodeModal();
            return;
        }
        if (isInside(mouseX, mouseY, mx + 18 + btnW, btnY, btnW, 17)) {
            playClickSound();
            closeEditNodeModal();
        }
    }

    private boolean handleStartMenuClick(double mouseX, double mouseY) {
        int menuW = 216;
        int menuH = 160;
        int mx = deskX + (deskW - menuW) / 2;
        int my = taskbarY - menuH - 4;
        if (!isInside(mouseX, mouseY, mx, my, menuW, menuH)) {
            return false;
        }

        XoticCCAppId[] apps = XoticCCAppId.values();
        int cols = 4;
        int tileW = 48;
        int tileH = 44;
        for (int i = 0; i < apps.length; i++) {
            int c = i % cols;
            int r = i / cols;
            int tx = mx + 10 + c * (tileW + 2);
            int ty = my + 26 + r * (tileH + 4);
            if (isInside(mouseX, mouseY, tx, ty, tileW, tileH)) {
                playClickSound();
                openOrFocusApp(apps[i]);
                return true;
            }
        }

        int footY = my + menuH - 24;
        int pwrW = 64;
        int pwrX = mx + menuW - pwrW - 8;
        if (isInside(mouseX, mouseY, pwrX, footY + 4, pwrW, 16)) {
            playClickSound();
            this.onClose();
            return true;
        }
        return true;
    }

    private void handleTaskbarClick(double mouseX, double mouseY) {
        XoticCCAppId[] apps = XoticCCAppId.values();
        int btnSize = 20;
        int gap = 4;
        int totalItems = 1 + apps.length;
        int stripW = totalItems * btnSize + (totalItems - 1) * gap;
        int startX = deskX + (deskW - stripW) / 2;
        int btnY = taskbarY + 2;

        if (isInside(mouseX, mouseY, startX, btnY, btnSize, btnSize)) {
            playClickSound();
            startMenuOpen = !startMenuOpen;
            return;
        }

        for (int i = 0; i < apps.length; i++) {
            int bx = startX + (i + 1) * (btnSize + gap);
            if (isInside(mouseX, mouseY, bx, btnY, btnSize, btnSize)) {
                playClickSound();
                XoticCCDesktopWindow win = windows.get(apps[i]);
                if (win.open && !win.minimized && focusedApp == apps[i]) {
                    win.minimized = true;
                    focusedApp = null;
                } else {
                    openOrFocusApp(apps[i]);
                }
                return;
            }
        }

        String timeText = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"));
        int clockW = this.font.width(timeText) + 10;
        int clockX = deskX + deskW - clockW - 4;
        if (isInside(mouseX, mouseY, clockX, btnY, clockW, btnSize)) {
            playClickSound();
            openOrFocusApp(XoticCCAppId.CLOCK);
            return;
        }

        int curBtnX = clockX - 20;
        if (isInside(mouseX, mouseY, curBtnX, btnY, 18, btnSize)) {
            playClickSound();
            customCursorEnabled = !customCursorEnabled;
            pushSettingsToServer();
            showToast("OS Cursor " + (customCursorEnabled ? "Enabled" : "Disabled"));
        }
    }

    private void handleDesktopShortcutClick(double mouseX, double mouseY) {
        int colX = deskX + 8;
        int startY = deskY + 8;
        int cellW = 46;
        int cellH = 38;
        int maxRows = Math.max(1, (deskH - TASKBAR_HEIGHT - 12) / cellH);

        XoticCCAppId[] apps = XoticCCAppId.values();
        for (int i = 0; i < apps.length; i++) {
            int col = i / maxRows;
            int row = i % maxRows;
            int sx = colX + col * (cellW + 4);
            int sy = startY + row * cellH;
            if (isInside(mouseX, mouseY, sx, sy, cellW, cellH - 2)) {
                playClickSound();
                openOrFocusApp(apps[i]);
                return;
            }
        }
    }

    private void handleWindowClick(XoticCCDesktopWindow win, double mouseX, double mouseY) {
        int closeX = win.x + win.width - 17;
        int minX = closeX - 17;
        int btnY = win.y + 2;

        if (isInside(mouseX, mouseY, closeX, btnY, 15, 13)) {
            playClickSound();
            win.open = false;
            win.minimized = false;
            if (win.appId == XoticCCAppId.NOTEPAD) notepadFocused = false;
            if (focusedApp == win.appId) focusedApp = null;
            return;
        }
        if (isInside(mouseX, mouseY, minX, btnY, 15, 13)) {
            playClickSound();
            win.minimized = true;
            if (win.appId == XoticCCAppId.NOTEPAD) notepadFocused = false;
            if (focusedApp == win.appId) focusedApp = null;
            return;
        }
        if (isInside(mouseX, mouseY, win.x, win.y, win.width, TITLEBAR_HEIGHT)) {
            draggingWindow = win;
            dragOffsetX = (int) mouseX - win.x;
            dragOffsetY = (int) mouseY - win.y;
            return;
        }

        int cx = win.x + 4;
        int cy = win.y + TITLEBAR_HEIGHT + 3;
        int cw = win.width - 8;
        int ch = win.height - TITLEBAR_HEIGHT - 6;

        switch (win.appId) {
            case NEXUS_CONNECT -> handleNexusClick(cx, cy, cw, ch, mouseX, mouseY);
            case MY_COMPUTER -> handleMyComputerClick(cx, cy, cw, mouseX, mouseY);
            case NOTEPAD -> handleNotepadClick(cx, cy, cw, ch, mouseX, mouseY);
            case PAINT -> handlePaintClick(win, cx, cy, cw, mouseX, mouseY);
            case CALCULATOR -> handleCalculatorClick(cx, cy, cw, ch, mouseX, mouseY);
            case CLOCK -> handleClockClick(cx, cy, mouseX, mouseY);
            case PERSONALIZE -> handlePersonalizeClick(cx, cy, cw, mouseX, mouseY);
        }
    }

    private void handleNexusClick(int cx, int cy, int cw, int ch, double mouseX, double mouseY) {
        if (nexusSearchBox.mouseClicked(mouseX, mouseY, 0)) {
            nexusSearchBox.setFocused(true);
            return;
        }
        nexusSearchBox.setFocused(false);

        int listY = cy + 18;
        int listH = ch - 28;
        int listW = cw - 7;
        int rowH = 24;
        int visibleRows = Math.max(1, listH / rowH);

        for (int row = 0; row < visibleRows; row++) {
            int idx = nexusScroll + row;
            if (idx >= filteredNodes.size()) break;
            XoticCCLinkedNode node = filteredNodes.get(idx);
            int ry = listY + 2 + row * rowH;
            if (ry + rowH - 2 > listY + listH) break;

            int delX = cx + listW - 19;
            int editX = delX - 20;
            int btnY = ry + 3;

            if (isInside(mouseX, mouseY, editX, btnY, 17, 16)) {
                playClickSound();
                openEditNodeModal(node);
                return;
            }
            if (isInside(mouseX, mouseY, delX, btnY, 17, 16)) {
                playClickSound();
                XoticCCNetworkChannel.sendToServer(new XoticCCRemoveNodeC2SPacket(
                        this.menu.getComputerPos(), node.getEntryId()));
                return;
            }
            if (isInside(mouseX, mouseY, cx + 2, ry, listW - 4, rowH - 2)) {
                playClickSound();
                restoreHardwareCursor();
                XoticCCNetworkChannel.sendToServer(new XoticCCOpenNodeC2SPacket(
                        this.menu.getComputerPos(), node.getEntryId()));
                return;
            }
        }
    }

    private void handleMyComputerClick(int cx, int cy, int cw, double mouseX, double mouseY) {
        int cardW = (cw - 8) / 2;
        int d1y = cy + 15;
        int d2x = cx + 2 + cardW + 4;
        if (isInside(mouseX, mouseY, d2x, d1y, cardW, 44)) {
            playClickSound();
            openOrFocusApp(XoticCCAppId.NEXUS_CONNECT);
            return;
        }

        int btnY = d1y + 44 + 8 + 66 + 6;
        int bw = (cw - 12) / 3;
        if (isInside(mouseX, mouseY, cx + 2, btnY, bw, 18)) {
            playClickSound();
            restoreHardwareCursor();
            XoticCCLocalMediaManager.openFolderInExplorer(XoticCCLocalMediaManager.getIconsDir());
        } else if (isInside(mouseX, mouseY, cx + 6 + bw, btnY, bw, 18)) {
            playClickSound();
            restoreHardwareCursor();
            XoticCCLocalMediaManager.openFolderInExplorer(XoticCCLocalMediaManager.getWallpapersDir());
        } else if (isInside(mouseX, mouseY, cx + 10 + bw * 2, btnY, bw, 18)) {
            playClickSound();
            restoreHardwareCursor();
            XoticCCLocalMediaManager.openFolderInExplorer(XoticCCLocalMediaManager.getPaintingsDir());
        }
    }

    private void handleNotepadClick(int cx, int cy, int cw, int ch, double mouseX, double mouseY) {
        if (isInside(mouseX, mouseY, cx, cy, 48, 15)) {
            playClickSound();
            pushSettingsToServer();
            showToast("Note saved to computer!");
            return;
        }
        if (isInside(mouseX, mouseY, cx + 52, cy, 48, 15)) {
            playClickSound();
            notepadContent = "";
            notepadCursor = 0;
            pushSettingsToServer();
            showToast("Notepad cleared.");
            return;
        }
        notepadFocused = isInside(mouseX, mouseY, cx, cy + 19, cw, ch - 21);
    }

    private void handlePaintClick(XoticCCDesktopWindow win, int cx, int cy, int cw, double mouseX, double mouseY) {
        if (isInside(mouseX, mouseY, cx, cy, 42, 15)) {
            playClickSound();
            paintTool = 0;
            return;
        }
        if (isInside(mouseX, mouseY, cx + 45, cy, 48, 15)) {
            playClickSound();
            paintTool = 1;
            return;
        }
        if (isInside(mouseX, mouseY, cx + 96, cy, 38, 15)) {
            playClickSound();
            paintTool = 2;
            return;
        }
        if (isInside(mouseX, mouseY, cx + 137, cy, 42, 15)) {
            playClickSound();
            Arrays.fill(paintCanvas, 0xFF0F172A);
            return;
        }
        if (isInside(mouseX, mouseY, cx + cw - 62, cy, 62, 15)) {
            playClickSound();
            String saved = XoticCCLocalMediaManager.exportPaintingPng(paintCanvas, PAINT_W, PAINT_H);
            showToast(saved != null ? "Saved " + saved : "Export failed.");
            return;
        }

        int palY = cy + 19;
        for (int i = 0; i < PAINT_PALETTE.length; i++) {
            if (isInside(mouseX, mouseY, cx + i * 16, palY, 13, 12)) {
                playClickSound();
                paintColor = PAINT_PALETTE[i];
                if (paintTool == 1) paintTool = 0;
                return;
            }
        }

        isPainting = true;
        applyPaintAt(win, mouseX, mouseY, true);
    }

    private void handleCalculatorClick(int cx, int cy, int cw, int ch, double mouseX, double mouseY) {
        int gridY = cy + 37;
        int gap = 3;
        int bw = (cw - gap * 3) / 4;
        int bh = Math.max(18, (ch - 40 - gap * 4) / 5);
        for (int r = 0; r < 5; r++) {
            for (int c = 0; c < 4; c++) {
                int bx = cx + c * (bw + gap);
                int by = gridY + r * (bh + gap);
                if (isInside(mouseX, mouseY, bx, by, bw, bh)) {
                    playClickSound();
                    pressCalcKey(CALC_KEYS[r][c]);
                    return;
                }
            }
        }
    }

    private void handleClockClick(int cx, int cy, double mouseX, double mouseY) {
        int swY = cy + 50;
        if (isInside(mouseX, mouseY, cx + 8, swY + 23, 64, 16)) {
            playClickSound();
            stopwatchRunning = !stopwatchRunning;
            stopwatchLastTickMs = System.currentTimeMillis();
            return;
        }
        if (isInside(mouseX, mouseY, cx + 78, swY + 23, 56, 16)) {
            playClickSound();
            stopwatchRunning = false;
            stopwatchElapsedMs = 0L;
            return;
        }

        int tmY = swY + 52;
        if (isInside(mouseX, mouseY, cx + 8, tmY + 26, 48, 16)) {
            playClickSound();
            if (timerRemainingMs > 0L) {
                timerRunning = !timerRunning;
                timerLastTickMs = System.currentTimeMillis();
            }
        } else if (isInside(mouseX, mouseY, cx + 60, tmY + 26, 36, 16)) {
            playClickSound();
            timerRemainingMs += 60_000L;
        } else if (isInside(mouseX, mouseY, cx + 100, tmY + 26, 36, 16)) {
            playClickSound();
            timerRemainingMs += 10_000L;
        } else if (isInside(mouseX, mouseY, cx + 140, tmY + 26, 46, 16)) {
            playClickSound();
            timerRunning = false;
            timerRemainingMs = 60_000L;
        }
    }

    private void handlePersonalizeClick(int cx, int cy, int cw, double mouseX, double mouseY) {
        List<XoticCCLocalMediaManager.BuiltinMedia> wps = XoticCCLocalMediaManager.BUILTIN_WALLPAPERS;
        int thumbW = (cw - 20) / 5;
        int thumbH = 34;
        int wpY = cy + 14;
        for (int i = 0; i < wps.size(); i++) {
            int tx = cx + i * (thumbW + 5);
            if (isInside(mouseX, mouseY, tx, wpY, thumbW, thumbH)) {
                playClickSound();
                this.wallpaperId = wps.get(i).id();
                pushSettingsToServer();
                showToast("Wallpaper: " + wps.get(i).displayName());
                return;
            }
        }

        int pcY = wpY + thumbH + 10;
        if (isInside(mouseX, mouseY, cx + cw - 134, pcY - 2, 78, 15)) {
            playClickSound();
            restoreHardwareCursor();
            showToast("Opening PC wallpaper picker...");
            XoticCCLocalMediaManager.pickAndImportLocalImage(
                    "Choose Desktop Wallpaper (PNG / JPG)",
                    XoticCCLocalMediaManager.getWallpapersDir(),
                    480, 300,
                    filename -> {
                        refreshLocalMediaLists();
                        this.wallpaperId = "local:" + filename;
                        pushSettingsToServer();
                    },
                    this::showToast
            );
            return;
        }

        if (isInside(mouseX, mouseY, cx + cw - 52, pcY - 2, 50, 15)) {
            playClickSound();
            restoreHardwareCursor();
            XoticCCLocalMediaManager.openFolderInExplorer(XoticCCLocalMediaManager.getWallpapersDir());
            return;
        }

        int listY = pcY + 17;
        if (!cachedLocalWallpapers.isEmpty()) {
            int chipW = (cw - 8) / 3;
            for (int i = 0; i < Math.min(3, cachedLocalWallpapers.size()); i++) {
                if (isInside(mouseX, mouseY, cx + i * (chipW + 4), listY, chipW, 18)) {
                    playClickSound();
                    String fname = cachedLocalWallpapers.get((localWpOffset + i) % cachedLocalWallpapers.size());
                    this.wallpaperId = "local:" + fname;
                    pushSettingsToServer();
                    showToast("Wallpaper: " + fname);
                    return;
                }
            }
        }

        int curY = listY + 28;
        if (isInside(mouseX, mouseY, cx + 2, curY + 15, 118, 17)) {
            playClickSound();
            this.customCursorEnabled = !this.customCursorEnabled;
            pushSettingsToServer();
            showToast("OS Cursor " + (customCursorEnabled ? "Enabled" : "Disabled"));
            return;
        }

        int tStart = cx + 126;
        int tw = Math.max(44, (cw - 132) / 3);
        for (int i = 0; i < 3; i++) {
            if (isInside(mouseX, mouseY, tStart + i * (tw + 3), curY + 15, tw, 17)) {
                playClickSound();
                this.cursorTheme = i;
                pushSettingsToServer();
                return;
            }
        }
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (draggingWindow != null && button == 0) {
            draggingWindow.x = (int) mouseX - dragOffsetX;
            draggingWindow.y = (int) mouseY - dragOffsetY;
            clampWindow(draggingWindow);
            return true;
        }
        if (isPainting && button == 0 && focusedApp == XoticCCAppId.PAINT) {
            XoticCCDesktopWindow paintWin = windows.get(XoticCCAppId.PAINT);
            if (paintWin != null && paintWin.isVisible()) {
                applyPaintAt(paintWin, mouseX, mouseY, false);
                return true;
            }
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        draggingWindow = null;
        isPainting = false;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (editingNodeId != null) {
            return true;
        }
        XoticCCDesktopWindow nexus = windows.get(XoticCCAppId.NEXUS_CONNECT);
        if (nexus != null && nexus.isVisible() && isWindowTopAt(nexus, (int) mouseX, (int) mouseY)) {
            int vis = getNexusVisibleRows();
            int maxScr = Math.max(0, filteredNodes.size() - vis);
            nexusScroll = Mth.clamp(nexusScroll - (int) Math.signum(delta), 0, maxScr);
            return true;
        }
        XoticCCDesktopWindow note = windows.get(XoticCCAppId.NOTEPAD);
        if (note != null && note.isVisible() && isWindowTopAt(note, (int) mouseX, (int) mouseY)) {
            notepadScrollLine = Math.max(0, notepadScrollLine - (int) Math.signum(delta));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, delta);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (editingNodeId != null) {
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                saveEditNodeModal();
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                closeEditNodeModal();
                return true;
            }
            return renameEditBox.keyPressed(keyCode, scanCode, modifiers) || true;
        }

        if (nexusSearchBox != null && nexusSearchBox.isFocused()) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                nexusSearchBox.setFocused(false);
                return true;
            }
            return nexusSearchBox.keyPressed(keyCode, scanCode, modifiers) || true;
        }

        if (notepadFocused && focusedApp == XoticCCAppId.NOTEPAD) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                notepadFocused = false;
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_BACKSPACE) {
                if (!notepadContent.isEmpty()) {
                    notepadContent = notepadContent.substring(0, notepadContent.length() - 1);
                }
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                if (notepadContent.length() < XoticDesktopBlockEntity.MAX_NOTEPAD_LENGTH) {
                    notepadContent += "\n";
                }
                return true;
            }
            return true;
        }

        if (focusedApp == XoticCCAppId.CALCULATOR) {
            if (keyCode == GLFW.GLFW_KEY_BACKSPACE) {
                pressCalcKey("<-");
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                pressCalcKey("=");
                return true;
            }
        }

        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            if (startMenuOpen) {
                startMenuOpen = false;
                return true;
            }
            this.onClose();
            return true;
        }

        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean charTyped(char codePoint, int modifiers) {
        if (editingNodeId != null) {
            return renameEditBox.charTyped(codePoint, modifiers);
        }
        if (nexusSearchBox != null && nexusSearchBox.isFocused()) {
            return nexusSearchBox.charTyped(codePoint, modifiers);
        }
        if (notepadFocused && focusedApp == XoticCCAppId.NOTEPAD) {
            if (codePoint >= 32 && notepadContent.length() < XoticDesktopBlockEntity.MAX_NOTEPAD_LENGTH) {
                notepadContent += codePoint;
                return true;
            }
            return true;
        }
        if (focusedApp == XoticCCAppId.CALCULATOR) {
            String s = String.valueOf(codePoint);
            if ("0123456789.+-*/%=".contains(s)) {
                pressCalcKey(s);
                return true;
            }
        }
        return super.charTyped(codePoint, modifiers);
    }

    // ==========================================================================
    // HELPERS
    // ==========================================================================

    private boolean isWindowTopAt(XoticCCDesktopWindow target, int mx, int my) {
        List<XoticCCDesktopWindow> sorted = getVisibleWindowsSorted();
        for (int i = sorted.size() - 1; i >= 0; i--) {
            XoticCCDesktopWindow w = sorted.get(i);
            if (isInside(mx, my, w.x, w.y, w.width, w.height)) {
                return w == target;
            }
        }
        return false;
    }

    private boolean isTopDesktopArea(int mx, int my) {
        for (XoticCCDesktopWindow w : windows.values()) {
            if (w.isVisible() && isInside(mx, my, w.x, w.y, w.width, w.height)) {
                return false;
            }
        }
        return true;
    }

    private void drawSimpleButton(GuiGraphics gui, int x, int y, int w, int h, String label,
                                  int mouseX, int mouseY, boolean allowHover, boolean accent) {
        boolean hov = allowHover && isInside(mouseX, mouseY, x, y, w, h);
        if (hov) mouseOverClickable = true;
        int bg = accent ? (hov ? COL_BTN_PRIM_HV : COL_BTN_PRIMARY) : (hov ? COL_BTN_HOVER : COL_BTN_BG);
        gui.fill(x, y, x + w, y + h, bg);
        drawOutline(gui, x, y, w, h, accent ? COL_ACCENT : COL_WIN_BORDER);
        gui.drawCenteredString(this.font, label, x + w / 2, y + (h - 8) / 2, COL_TEXT);
    }

    private static void drawOutline(GuiGraphics gui, int x, int y, int w, int h, int color) {
        gui.fill(x, y, x + w, y + 1, color);
        gui.fill(x, y + h - 1, x + w, y + h, color);
        gui.fill(x, y, x + 1, y + h, color);
        gui.fill(x + w - 1, y, x + w, y + h, color);
    }

    private void playClickSound() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }

    private void playChimeSound() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.AMETHYST_BLOCK_CHIME, 1.2F));
    }

    private static boolean isInside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }
}
