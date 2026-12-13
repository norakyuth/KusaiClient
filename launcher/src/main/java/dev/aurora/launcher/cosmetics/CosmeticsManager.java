package dev.aurora.launcher.cosmetics;

import dev.aurora.launcher.core.*;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.*;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Writes the chosen cape and skin into a profile so the in-game client shows them, and draws avatars. */
public final class CosmeticsManager {
    private CosmeticsManager() {}

    private static final Map<String, BufferedImage> skinCache = new ConcurrentHashMap<>();

    public static void applyTo(Instance inst, Account acc) throws IOException {
        Path dir = Dirs.ensure(inst.dir().resolve("aurora"));
        Path cape = dir.resolve("cape.png");
        String sel = Settings.get().selectedCape;
        if (sel == null || sel.equals("none")) {
            Files.deleteIfExists(cape);
        } else if (sel.startsWith("custom:")) {
            Path src = Paths.get(sel.substring(7));
            if (Files.exists(src)) Files.copy(src, cape, StandardCopyOption.REPLACE_EXISTING);
            else Files.deleteIfExists(cape);
        } else {
            CapeLibrary.Cape c = CapeLibrary.CAPES.get(sel);
            if (c != null) ImageIO.write(CapeLibrary.texture(c), "png", cape.toFile());
            else Files.deleteIfExists(cape);
        }

        Path skin = dir.resolve("skin.png");
        Path model = dir.resolve("skin_model.txt");
        if (acc.localSkin != null && Files.exists(Paths.get(acc.localSkin))) {
            Files.copy(Paths.get(acc.localSkin), skin, StandardCopyOption.REPLACE_EXISTING);
            Files.writeString(model, acc.skinModel == null ? "classic" : acc.skinModel);
        } else {
            Files.deleteIfExists(skin);
            Files.deleteIfExists(model);
        }
    }

    /** Validates a skin PNG (64x64 or legacy 64x32) and stores a copy for the account. */
    public static Path importSkin(Account acc, Path file) throws IOException {
        BufferedImage img = ImageIO.read(file.toFile());
        if (img == null || img.getWidth() != 64 || (img.getHeight() != 64 && img.getHeight() != 32))
            throw new IOException("A skin must be a 64x64 (or 64x32) PNG image.");
        Path dest = Dirs.ensure(Dirs.skins()).resolve(Instance.safeName(acc.username) + "-" + System.currentTimeMillis() + ".png");
        Files.copy(file, dest);
        skinCache.clear();
        return dest;
    }

    /** Validates a cape image: 64x32 layout at any multiple (e.g. 64x32, 128x64, 512x256). */
    public static Path importCape(Path file) throws IOException {
        BufferedImage img = ImageIO.read(file.toFile());
        if (img == null || img.getWidth() != img.getHeight() * 2 || img.getWidth() % 64 != 0)
            throw new IOException("A cape must be a PNG in the Minecraft cape layout (64x32, 128x64, 256x128, …).");
        Path dest = Dirs.ensure(Dirs.capes()).resolve("custom-" + System.currentTimeMillis() + ".png");
        Files.copy(file, dest);
        return dest;
    }

    public static BufferedImage skinImage(Account acc) {
        try {
            if (acc.localSkin != null && Files.exists(Paths.get(acc.localSkin))) {
                return skinCache.computeIfAbsent("file:" + acc.localSkin, k -> read(Paths.get(acc.localSkin)));
            }
            if (acc.skinUrl != null) {
                BufferedImage cached = skinCache.get(acc.skinUrl);
                if (cached != null) return cached;
                BufferedImage img = ImageIO.read(new ByteArrayInputStream(Http.getBytes(acc.skinUrl)));
                if (img != null) skinCache.put(acc.skinUrl, img);
                return img;
            }
        } catch (Exception ignored) {}
        return null;
    }

    private static BufferedImage read(Path p) {
        try { return ImageIO.read(p.toFile()); } catch (IOException e) { return null; }
    }

    /** The launcher avatar: custom picture, else the face from the skin, else a coloured initial. */
    public static BufferedImage avatar(Account acc, int size) {
        BufferedImage out = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        try {
            if (acc != null && acc.avatarImage != null && Files.exists(Paths.get(acc.avatarImage))) {
                BufferedImage pic = ImageIO.read(Paths.get(acc.avatarImage).toFile());
                if (pic != null) {
                    g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                    g.setClip(new java.awt.geom.RoundRectangle2D.Float(0, 0, size, size, size / 4f, size / 4f));
                    int side = Math.min(pic.getWidth(), pic.getHeight());
                    g.drawImage(pic, 0, 0, size, size, (pic.getWidth() - side) / 2, (pic.getHeight() - side) / 2,
                            (pic.getWidth() + side) / 2, (pic.getHeight() + side) / 2, null);
                    return out;
                }
            }
            BufferedImage skin = acc == null ? null : skinImage(acc);
            if (skin != null) {
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
                g.drawImage(skin, 0, 0, size, size, 8, 8, 16, 16, null);
                g.drawImage(skin, 0, 0, size, size, 40, 8, 48, 16, null);
                return out;
            }
            String name = acc == null ? "?" : acc.username;
            float hue = (Math.abs(name.hashCode()) % 360) / 360f;
            g.setColor(Color.getHSBColor(hue, 0.55f, 0.75f));
            g.fillRoundRect(0, 0, size, size, size / 4, size / 4);
            g.setColor(Color.WHITE);
            g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, (int) (size * 0.55)));
            String ch = name.substring(0, 1).toUpperCase();
            FontMetrics fm = g.getFontMetrics();
            g.drawString(ch, (size - fm.stringWidth(ch)) / 2, (size - fm.getHeight()) / 2 + fm.getAscent());
        } catch (IOException ignored) {
        } finally {
            g.dispose();
        }
        return out;
    }
}
