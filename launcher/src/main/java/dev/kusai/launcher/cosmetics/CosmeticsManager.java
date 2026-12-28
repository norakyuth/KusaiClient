package dev.kusai.launcher.cosmetics;

import dev.kusai.launcher.core.*;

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
        Path dir = Dirs.ensure(inst.dir().resolve("kusai"));
        Path cape = dir.resolve("cape.png");
        Path anim = dir.resolve("cape_anim.txt"); // "frames milliseconds" when cape.png is an animation strip
        Files.deleteIfExists(anim);
        takeChoiceFromGame(dir);
        takeShieldChoiceFromGame(dir);
        writeWardrobe(dir);
        OwnerShields.writeToGame(dir);
        try { Files.writeString(dir.resolve("shield_id.txt"), Settings.get().selectedShield == null ? "none" : Settings.get().selectedShield); }
        catch (IOException e) { System.err.println("[KusaiClient] Could not set the shield: " + e); }
        String sel = Settings.get().selectedCape;
        Files.writeString(dir.resolve("cape_id.txt"), sel == null ? "none" : sel);
        if (sel == null || sel.equals("none")) {
            Files.deleteIfExists(cape);
        } else if (sel.startsWith("custom:")) {
            Path src = Paths.get(sel.substring(7));
            if (Files.exists(src)) Files.copy(src, cape, StandardCopyOption.REPLACE_EXISTING);
            else Files.deleteIfExists(cape);
        } else {
            CapeLibrary.Cape c = CapeLibrary.CAPES.get(sel);
            if (c != null && c.animated()) {
                ImageIO.write(CapeLibrary.strip(c), "png", cape.toFile());
                Files.writeString(anim, c.frames() + " " + c.frameMs());
            } else if (c != null) ImageIO.write(CapeLibrary.texture(c), "png", cape.toFile());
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

    /** A cape picked in the game's Wardrobe becomes the launcher's choice too. */
    /** Picks made in the game's Wardrobe since the last look become the launcher's picks (shown in Capes &amp; Skins). */
    public static void syncFromGame() {
        try {
            var inst = Settings.get().instance();
            if (inst == null) return;
            Path dir = inst.dir().resolve("kusai");
            if (!Files.isDirectory(dir)) return;
            takeChoiceFromGame(dir);
            takeShieldChoiceFromGame(dir);
        } catch (Exception ignored) {}
    }

    /** A pick made in the launcher wins over an older one from the game. */
    public static void forgetGamePick(String kind) {
        try {
            var inst = Settings.get().instance();
            if (inst != null) Files.deleteIfExists(inst.dir().resolve("kusai").resolve(kind + "_choice.txt"));
        } catch (Exception ignored) {}
    }

    /** A shield style picked in the game's Wardrobe becomes the launcher's choice too. */
    private static void takeShieldChoiceFromGame(Path dir) {
        Path f = dir.resolve("shield_choice.txt");
        try {
            if (!Files.exists(f)) return;
            String id = Files.readString(f).trim();
            Files.deleteIfExists(f);
            if (!id.isEmpty()) {
                Settings.get().selectedShield = id;
                Settings.get().save();
            }
        } catch (IOException ignored) {}
    }

    private static void takeChoiceFromGame(Path dir) {
        Path f = dir.resolve("cape_choice.txt");
        try {
            if (!Files.exists(f)) return;
            String id = Files.readString(f).trim();
            Files.deleteIfExists(f);
            if (id.equals("none") || id.startsWith("custom:") || CapeLibrary.CAPES.containsKey(id)) {
                Settings.get().selectedCape = id;
                Settings.get().save();
            }
        } catch (IOException ignored) {}
    }

    /**
     * Puts every cape (the admin's uploads and the built-in ones, minus deleted ones) into {@code kusai/capes/}
     * with an index, so the game's Wardrobe can switch capes without the launcher. Files that are already there
     * from this launcher version are kept, so this is only slow the first time.
     */
    private static void writeWardrobe(Path dir) {
        try {
            Path cd = Dirs.ensure(dir.resolve("capes"));
            Path index = cd.resolve("index.txt");
            java.util.Map<String, String> old = new java.util.HashMap<>();
            if (Files.exists(index))
                for (String line : Files.readAllLines(index)) {
                    String[] p = line.split("\t");
                    if (p.length >= 6) old.put(p[1], p[5]);
                }
            StringBuilder out = new StringBuilder();
            java.util.Set<String> keep = new java.util.HashSet<>();
            for (CapeLibrary.Cape c : new java.util.ArrayList<>(CapeLibrary.CAPES.values())) {
                String file = c.id().replaceAll("[^A-Za-z0-9_.-]", "_") + ".png";
                String stamp = dev.kusai.launcher.Main.VERSION;
                keep.add(file);
                if (!stamp.equals(old.get(file)) || !Files.exists(cd.resolve(file))) {
                    BufferedImage img = c.animated() ? CapeLibrary.strip(c) : CapeLibrary.texture(c);
                    ImageIO.write(img, "png", cd.resolve(file).toFile());
                }
                out.append(c.id()).append('\t').append(file).append('\t').append(c.animated() ? c.frames() : 1).append('\t')
                        .append(c.animated() ? c.frameMs() : 0).append('\t').append(c.name().replace('\t', ' ')).append('\t').append(stamp).append('\n');
            }
            Files.writeString(index, out.toString());
            try (var list = Files.list(cd)) {
                for (Path p : list.toList()) {
                    String n = p.getFileName().toString();
                    if (n.endsWith(".png") && !keep.contains(n)) Files.deleteIfExists(p);
                }
            }
        } catch (Exception e) {
            System.err.println("[KusaiClient] Could not prepare the in-game cape list: " + e);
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

    /** The texture of the cape picked in Capes &amp; Skins, or null for no cape. */
    public static BufferedImage selectedCapeImage() {
        try {
            String sel = Settings.get().selectedCape;
            if (sel == null || sel.equals("none")) return null;
            if (sel.startsWith("custom:")) {
                Path src = Paths.get(sel.substring(7));
                return Files.exists(src) ? ImageIO.read(src.toFile()) : null;
            }
            CapeLibrary.Cape c = CapeLibrary.CAPES.get(sel);
            return c == null ? null : CapeLibrary.texture(c);
        } catch (Exception e) {
            return null;
        }
    }

    /** Frames of the chosen cape when it is animated, else null. */
    public record CapeAnim(BufferedImage[] frames, int frameMs) {}

    public static CapeAnim selectedCapeAnim() {
        String sel = Settings.get().selectedCape;
        CapeLibrary.Cape c = sel == null ? null : CapeLibrary.CAPES.get(sel);
        return c != null && c.animated() ? new CapeAnim(CapeLibrary.frames(c), c.frameMs()) : null;
    }

    private static BufferedImage defaultSkin;

    /** A plain black-and-white skin used when the account has none. */
    public static synchronized BufferedImage defaultSkin() {
        if (defaultSkin != null) return defaultSkin;
        // KusaiClient's own avatar skin, bundled with the launcher
        try (var in = CosmeticsManager.class.getResourceAsStream("/skin/default.png")) {
            if (in != null) {
                BufferedImage img = ImageIO.read(in);
                if (img != null) return defaultSkin = img;
            }
        } catch (IOException ignored) {}
        BufferedImage img = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        int skinTone = 0xB4, hair = 0x22, shirt = 0x26, pants = 0x4E, shoe = 0x14;
        java.util.function.BiConsumer<int[], Integer> fill = (r, v) -> {
            g.setColor(new Color(v, v, v));
            g.fillRect(r[0], r[1], r[2], r[3]);
        };
        // head: skin, hair on top, back and upper sides
        fill.accept(new int[]{0, 0, 32, 16}, skinTone);
        fill.accept(new int[]{8, 0, 8, 8}, hair);
        fill.accept(new int[]{0, 8, 8, 3}, hair);
        fill.accept(new int[]{16, 8, 8, 3}, hair);
        fill.accept(new int[]{24, 8, 8, 8}, hair);
        fill.accept(new int[]{8, 8, 8, 2}, hair);
        fill.accept(new int[]{9, 12, 2, 1}, 0xF4);
        fill.accept(new int[]{10, 12, 1, 1}, 0x0A);
        fill.accept(new int[]{13, 12, 2, 1}, 0xF4);
        fill.accept(new int[]{13, 12, 1, 1}, 0x0A);
        fill.accept(new int[]{11, 14, 2, 1}, 0x6A);
        // body
        fill.accept(new int[]{16, 16, 24, 16}, shirt);
        fill.accept(new int[]{20, 20, 8, 1}, 0x3A);
        // arms: sleeve then hand
        for (int[] a : new int[][]{{40, 16}, {32, 48}}) {
            fill.accept(new int[]{a[0], a[1], 16, 16}, skinTone);
            fill.accept(new int[]{a[0], a[1] + 4, 16, 5}, shirt);
            fill.accept(new int[]{a[0] + 4, a[1], 4, 4}, shirt);
        }
        // legs: trousers then shoes
        for (int[] l : new int[][]{{0, 16}, {16, 48}}) {
            fill.accept(new int[]{l[0], l[1], 16, 16}, pants);
            fill.accept(new int[]{l[0], l[1] + 13, 16, 3}, shoe);
            fill.accept(new int[]{l[0] + 8, l[1], 4, 4}, shoe);
        }
        g.dispose();
        return defaultSkin = img;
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
            if (skin == null && acc != null) skin = defaultSkin(); // the KusaiClient skin, as in the 3D view
            if (skin != null) {
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
                g.drawImage(skin, 0, 0, size, size, 8, 8, 16, 16, null);
                g.drawImage(skin, 0, 0, size, size, 40, 8, 48, 16, null);
                frame(g, size);
                return out;
            }
            String name = acc == null ? "?" : acc.username;
            drawPixelFace(g, size, name.hashCode());
        } catch (IOException ignored) {
        } finally {
            g.dispose();
        }
        return out;
    }

    /** An original blocky black-and-white face, used when the account has no skin yet. */
    private static void drawPixelFace(Graphics2D g, int size, int seed) {
        String[] face = {"HHHHHHHH", "HHHHHHHH", "HSSSSSSH", "SSSSSSSS", "SWESSEWS", "SSSSSSSS", "SSMMMMSS", "SSSSSSSS"};
        int hair = 0x1C + Math.floorMod(seed, 4) * 0x0C;
        int skinTone = 0xA8 + Math.floorMod(seed >> 3, 3) * 0x10;
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
        float px = size / 8f;
        java.util.Random r = new java.util.Random(seed);
        for (int y = 0; y < 8; y++) for (int x = 0; x < 8; x++) {
            int v = switch (face[y].charAt(x)) {
                case 'H' -> hair + r.nextInt(12);
                case 'W' -> 0xF4;
                case 'E' -> 0x0A;
                case 'M' -> 0x50;
                default -> skinTone - y * 3 + r.nextInt(8);
            };
            g.setColor(new Color(v, v, v));
            g.fillRect(Math.round(x * px), Math.round(y * px), Math.round((x + 1) * px) - Math.round(x * px), Math.round((y + 1) * px) - Math.round(y * px));
        }
        frame(g, size);
    }

    private static void frame(Graphics2D g, int size) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
        int t = Math.max(1, size / 24);
        g.setColor(new Color(255, 255, 255, 90));
        g.fillRect(0, 0, size, t); g.fillRect(0, 0, t, size);
        g.setColor(new Color(0, 0, 0, 140));
        g.fillRect(0, size - t, size, t); g.fillRect(size - t, 0, t, size);
    }
}
