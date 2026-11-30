package net.xoticstudios.computecraft.client;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.xoticstudios.computecraft.XoticCCMod;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.stream.Stream;

public final class XoticCCLocalMediaManager {
    public record LoadedTexture(ResourceLocation location, int width, int height) {}

    public record BuiltinMedia(String id, String displayName, ResourceLocation texture) {}

    public static final List<BuiltinMedia> BUILTIN_WALLPAPERS = List.of(
            new BuiltinMedia("builtin:bloom_dark", "Xotic Bloom",
                    new ResourceLocation(XoticCCMod.MOD_ID, "textures/gui/wallpapers/bloom_dark.png")),
            new BuiltinMedia("builtin:aurora_teal", "Aurora Wave",
                    new ResourceLocation(XoticCCMod.MOD_ID, "textures/gui/wallpapers/aurora_teal.png")),
            new BuiltinMedia("builtin:sunset_mica", "Crimson Mica",
                    new ResourceLocation(XoticCCMod.MOD_ID, "textures/gui/wallpapers/sunset_mica.png")),
            new BuiltinMedia("builtin:emerald_grid", "Emerald Grid",
                    new ResourceLocation(XoticCCMod.MOD_ID, "textures/gui/wallpapers/emerald_grid.png")),
            new BuiltinMedia("builtin:obsidian_minimal", "Obsidian Glass",
                    new ResourceLocation(XoticCCMod.MOD_ID, "textures/gui/wallpapers/obsidian_minimal.png"))
    );

    public static final List<BuiltinMedia> BUILTIN_ICONS = List.of(
            new BuiltinMedia("builtin:folder", "Folder",
                    new ResourceLocation(XoticCCMod.MOD_ID, "textures/gui/icons/icon_folder.png")),
            new BuiltinMedia("builtin:craft", "Workbench",
                    new ResourceLocation(XoticCCMod.MOD_ID, "textures/gui/icons/icon_craft.png")),
            new BuiltinMedia("builtin:storage", "Vault Drive",
                    new ResourceLocation(XoticCCMod.MOD_ID, "textures/gui/icons/icon_storage.png")),
            new BuiltinMedia("builtin:furnace", "Thermal Core",
                    new ResourceLocation(XoticCCMod.MOD_ID, "textures/gui/icons/icon_furnace.png")),
            new BuiltinMedia("builtin:enchant", "Arcane Table",
                    new ResourceLocation(XoticCCMod.MOD_ID, "textures/gui/icons/icon_enchant.png")),
            new BuiltinMedia("builtin:book", "Library Tome",
                    new ResourceLocation(XoticCCMod.MOD_ID, "textures/gui/icons/icon_book.png")),
            new BuiltinMedia("builtin:potion", "Alchemy Lab",
                    new ResourceLocation(XoticCCMod.MOD_ID, "textures/gui/icons/icon_potion.png")),
            new BuiltinMedia("builtin:redstone", "Circuit Chip",
                    new ResourceLocation(XoticCCMod.MOD_ID, "textures/gui/icons/icon_redstone.png")),
            new BuiltinMedia("builtin:gear", "Machinery",
                    new ResourceLocation(XoticCCMod.MOD_ID, "textures/gui/icons/icon_gear.png")),
            new BuiltinMedia("builtin:network", "Net Hub",
                    new ResourceLocation(XoticCCMod.MOD_ID, "textures/gui/icons/icon_network.png")),
            new BuiltinMedia("builtin:chest", "Archive Box",
                    new ResourceLocation(XoticCCMod.MOD_ID, "textures/gui/icons/icon_chest.png")),
            new BuiltinMedia("builtin:shield", "Security",
                    new ResourceLocation(XoticCCMod.MOD_ID, "textures/gui/icons/icon_shield.png"))
    );

    private static final Map<String, ResourceLocation> BUILTIN_WALLPAPER_MAP = new LinkedHashMap<>();
    private static final Map<String, ResourceLocation> BUILTIN_ICON_MAP = new LinkedHashMap<>();
    private static final Map<String, LoadedTexture> LOCAL_TEXTURE_CACHE = new ConcurrentHashMap<>();
    private static final Map<String, Boolean> FAILED_LOCAL_KEYS = new ConcurrentHashMap<>();
    private static final AtomicBoolean PICKER_BUSY = new AtomicBoolean(false);

    static {
        for (BuiltinMedia wp : BUILTIN_WALLPAPERS) {
            BUILTIN_WALLPAPER_MAP.put(wp.id(), wp.texture());
        }
        for (BuiltinMedia ic : BUILTIN_ICONS) {
            BUILTIN_ICON_MAP.put(ic.id(), ic.texture());
        }
    }

    private XoticCCLocalMediaManager() {
    }

    public static Path getBaseDir() {
        return Minecraft.getInstance().gameDirectory.toPath()
                .resolve("config")
                .resolve(XoticCCMod.MOD_ID);
    }

    public static Path getIconsDir() {
        return getBaseDir().resolve("custom_icons");
    }

    public static Path getWallpapersDir() {
        return getBaseDir().resolve("wallpapers");
    }

    public static Path getPaintingsDir() {
        return getBaseDir().resolve("paintings");
    }

    public static void ensureDirectories() {
        try {
            Files.createDirectories(getIconsDir());
            Files.createDirectories(getWallpapersDir());
            Files.createDirectories(getPaintingsDir());
        } catch (Exception ex) {
            XoticCCMod.LOGGER.warn("Could not create Xotic Computer Craft local media folders: {}", ex.getMessage());
        }
    }

    public static void openFolderInExplorer(Path dir) {
        ensureDirectories();
        Util.getPlatform().openFile(dir.toFile());
    }

    public static List<String> listLocalFiles(Path dir) {
        ensureDirectories();
        List<String> results = new ArrayList<>();
        try (Stream<Path> stream = Files.list(dir)) {
            stream.filter(Files::isRegularFile)
                    .map(p -> p.getFileName().toString())
                    .filter(name -> {
                        String lower = name.toLowerCase(Locale.ROOT);
                        return lower.endsWith(".png") || lower.endsWith(".jpg") || lower.endsWith(".jpeg");
                    })
                    .sorted(Comparator.naturalOrder())
                    .forEach(results::add);
        } catch (Exception ignored) {
        }
        return results;
    }

    public static LoadedTexture resolveWallpaper(String wallpaperId) {
        if (wallpaperId != null && wallpaperId.startsWith("local:")) {
            String filename = sanitizeFilename(wallpaperId.substring("local:".length()));
            LoadedTexture local = loadLocalTexture("wp:" + filename, getWallpapersDir().resolve(filename), 480, 300);
            if (local != null) {
                return local;
            }
        }
        ResourceLocation builtin = BUILTIN_WALLPAPER_MAP.getOrDefault(
                wallpaperId,
                BUILTIN_WALLPAPERS.get(0).texture()
        );
        return new LoadedTexture(builtin, 160, 100);
    }

    public static LoadedTexture resolveCustomBlockIcon(String iconKey) {
        if (iconKey == null || iconKey.isBlank()) {
            return null;
        }
        if (iconKey.startsWith("builtin:")) {
            ResourceLocation rl = BUILTIN_ICON_MAP.get(iconKey);
            if (rl != null) {
                return new LoadedTexture(rl, 16, 16);
            }
            return null;
        }
        if (iconKey.startsWith("local:")) {
            String filename = sanitizeFilename(iconKey.substring("local:".length()));
            return loadLocalTexture("ic:" + filename, getIconsDir().resolve(filename), 64, 64);
        }
        return null;
    }

    private static LoadedTexture loadLocalTexture(String cacheKey, Path filePath, int maxW, int maxH) {
        LoadedTexture cached = LOCAL_TEXTURE_CACHE.get(cacheKey);
        if (cached != null) {
            return cached;
        }
        if (FAILED_LOCAL_KEYS.containsKey(cacheKey)) {
            return null;
        }
        if (!Files.isRegularFile(filePath)) {
            FAILED_LOCAL_KEYS.put(cacheKey, Boolean.TRUE);
            return null;
        }

        try {
            BufferedImage raw = ImageIO.read(filePath.toFile());
            if (raw == null) {
                FAILED_LOCAL_KEYS.put(cacheKey, Boolean.TRUE);
                return null;
            }
            BufferedImage scaled = scaleIfNeeded(raw, maxW, maxH);
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            ImageIO.write(scaled, "png", baos);
            NativeImage nativeImage = NativeImage.read(new ByteArrayInputStream(baos.toByteArray()));
            DynamicTexture dynamicTexture = new DynamicTexture(nativeImage);
            String regKey = "xotic_cc_" + Math.abs(cacheKey.hashCode()) + "_" + System.nanoTime() % 100000;
            ResourceLocation rl = Minecraft.getInstance().getTextureManager().register(regKey, dynamicTexture);
            LoadedTexture loaded = new LoadedTexture(rl, scaled.getWidth(), scaled.getHeight());
            LOCAL_TEXTURE_CACHE.put(cacheKey, loaded);
            return loaded;
        } catch (Exception ex) {
            XoticCCMod.LOGGER.warn("Failed loading local image {}: {}", filePath, ex.getMessage());
            FAILED_LOCAL_KEYS.put(cacheKey, Boolean.TRUE);
            return null;
        }
    }

    private static BufferedImage scaleIfNeeded(BufferedImage src, int maxW, int maxH) {
        int w = src.getWidth();
        int h = src.getHeight();
        double ratio = Math.min(1.0D, Math.min((double) maxW / w, (double) maxH / h));
        int targetW = Math.max(1, (int) Math.round(w * ratio));
        int targetH = Math.max(1, (int) Math.round(h * ratio));

        BufferedImage out = new BufferedImage(targetW, targetH, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2d = out.createGraphics();
        g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g2d.drawImage(src, 0, 0, targetW, targetH, null);
        g2d.dispose();
        return out;
    }

    public static String sanitizeFilename(String name) {
        if (name == null) {
            return "image.png";
        }
        String base = Path.of(name).getFileName().toString();
        String cleaned = base.replaceAll("[^a-zA-Z0-9._-]", "_");
        if (cleaned.isBlank()) {
            cleaned = "image.png";
        }
        return cleaned;
    }

    public static boolean isPickerBusy() {
        return PICKER_BUSY.get();
    }

    public static void pickAndImportLocalImage(String dialogTitle,
                                               Path destinationDir,
                                               int maxW,
                                               int maxH,
                                               Consumer<String> onSuccessFilename,
                                               Consumer<String> onStatusMessage) {
        if (!PICKER_BUSY.compareAndSet(false, true)) {
            if (onStatusMessage != null) {
                onStatusMessage.accept("File picker is already open...");
            }
            return;
        }

        ensureDirectories();

        Thread worker = new Thread(() -> {
            try {
                Path chosen = launchOsFilePicker(dialogTitle);
                if (chosen == null || !Files.isRegularFile(chosen)) {
                    Minecraft.getInstance().execute(() -> {
                        if (onStatusMessage != null) {
                            onStatusMessage.accept("Selection cancelled.");
                        }
                    });
                    return;
                }

                BufferedImage raw = ImageIO.read(chosen.toFile());
                if (raw == null) {
                    Minecraft.getInstance().execute(() -> {
                        if (onStatusMessage != null) {
                            onStatusMessage.accept("Unsupported image file.");
                        }
                    });
                    return;
                }

                BufferedImage normalized = scaleIfNeeded(raw, maxW, maxH);
                String stem = sanitizeFilename(chosen.getFileName().toString());
                int dot = stem.lastIndexOf('.');
                if (dot > 0) {
                    stem = stem.substring(0, dot);
                }
                if (stem.length() > 36) {
                    stem = stem.substring(0, 36);
                }
                String outFileName = stem + ".png";
                Path outPath = destinationDir.resolve(outFileName);
                ImageIO.write(normalized, "png", outPath.toFile());

                // Clear caches for both icon and wallpaper prefixes so updated files reload immediately
                LOCAL_TEXTURE_CACHE.remove("ic:" + outFileName);
                FAILED_LOCAL_KEYS.remove("ic:" + outFileName);
                LOCAL_TEXTURE_CACHE.remove("wp:" + outFileName);
                FAILED_LOCAL_KEYS.remove("wp:" + outFileName);

                Minecraft.getInstance().execute(() -> {
                    if (onSuccessFilename != null) {
                        onSuccessFilename.accept(outFileName);
                    }
                    if (onStatusMessage != null) {
                        onStatusMessage.accept("Imported: " + outFileName);
                    }
                });
            } catch (Exception ex) {
                XoticCCMod.LOGGER.warn("Local image import failed: {}", ex.getMessage());
                Minecraft.getInstance().execute(() -> {
                    if (onStatusMessage != null) {
                        onStatusMessage.accept("Could not import image.");
                    }
                });
            } finally {
                PICKER_BUSY.set(false);
            }
        }, "XoticCC-FilePicker");
        worker.setDaemon(true);
        worker.start();
    }

    private static Path launchOsFilePicker(String title) {
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        String safeTitle = title.replace("'", "").replace("\"", "");
        try {
            ProcessBuilder pb;
            if (os.contains("win")) {
                String psScript = "Add-Type -AssemblyName System.Windows.Forms; "
                        + "$dlg = New-Object System.Windows.Forms.OpenFileDialog; "
                        + "$dlg.Title = '" + safeTitle + "'; "
                        + "$dlg.Filter = 'Image Files (*.png;*.jpg;*.jpeg)|*.png;*.jpg;*.jpeg'; "
                        + "$dlg.Multiselect = $false; "
                        + "if ($dlg.ShowDialog() -eq [System.Windows.Forms.DialogResult]::OK) { Write-Output $dlg.FileName }";
                pb = new ProcessBuilder("powershell", "-NoProfile", "-Sta", "-Command", psScript);
            } else if (os.contains("mac")) {
                pb = new ProcessBuilder("osascript", "-e",
                        "POSIX path of (choose file with prompt \"" + safeTitle + "\" of type {\"public.png\", \"public.jpeg\"})");
            } else {
                pb = new ProcessBuilder("zenity", "--file-selection",
                        "--title=" + safeTitle,
                        "--file-filter=Image files | *.png *.jpg *.jpeg");
            }

            pb.redirectErrorStream(true);
            Process process = pb.start();
            StringBuilder output = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (!line.isBlank()) {
                        output.append(line.trim());
                    }
                }
            }
            process.waitFor();
            String pathStr = output.toString().trim();
            if (!pathStr.isEmpty()) {
                return Path.of(pathStr);
            }
        } catch (Exception ex) {
            XoticCCMod.LOGGER.warn("OS file picker unavailable: {}", ex.getMessage());
        }
        return null;
    }

    public static String exportPaintingPng(int[] argbPixels, int width, int height) {
        ensureDirectories();
        try {
            int scale = 8;
            BufferedImage img = new BufferedImage(width * scale, height * scale, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = img.createGraphics();
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    int argb = argbPixels[y * width + x];
                    g.setColor(new java.awt.Color(argb, true));
                    g.fillRect(x * scale, y * scale, scale, scale);
                }
            }
            g.dispose();
            String stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
            String filename = "xotic_art_" + stamp + ".png";
            Path out = getPaintingsDir().resolve(filename);
            ImageIO.write(img, "png", out.toFile());
            return filename;
        } catch (Exception ex) {
            XoticCCMod.LOGGER.warn("Failed exporting painting PNG: {}", ex.getMessage());
            return null;
        }
    }
}
