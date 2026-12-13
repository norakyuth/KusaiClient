package dev.kusai.client.screen;

import dev.kusai.client.KusaiClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Your screenshots inside the game: a grid of pictures, click one to see it big. Take a new one too. */
public class ScreenshotsScreen extends Screen {
    private static final int THUMB_W = 160, THUMB_H = 90;
    private final Screen parent;
    private final List<File> files = new ArrayList<>();
    /** Loaded pictures: file -> {texture id, width, height}. */
    private final Map<File, Object[]> thumbs = new ConcurrentHashMap<>();
    private final Map<File, NativeImage> ready = new ConcurrentHashMap<>();
    private final Set<File> asked = ConcurrentHashMap.newKeySet();
    private final ExecutorService loader = Executors.newSingleThreadExecutor(r -> { Thread t = new Thread(r, "kusai-screenshots"); t.setDaemon(true); return t; });
    private final List<Identifier> registered = new ArrayList<>();
    private double scroll;
    private int open = -1;           // index of the picture shown big, or -1
    private Object[] big;            // its full-size texture
    private File bigFile;
    private boolean confirmDelete;
    private String message;

    public ScreenshotsScreen(Screen parent) {
        super(Text.literal("Screenshots"));
        this.parent = parent;
    }

    private File dir() { return new File(client.runDirectory, "screenshots"); }

    @Override
    protected void init() {
        files.clear();
        File[] l = dir().listFiles(f -> f.getName().toLowerCase(Locale.ROOT).endsWith(".png"));
        if (l != null) {
            Arrays.sort(l, Comparator.comparingLong(File::lastModified).reversed());
            files.addAll(Arrays.asList(l));
        }
    }

    // ---------------------------------------------------------------- layout

    private int cols() { return Math.max(1, (width - 40) / (THUMB_W + 8)); }
    private int gridX() { return (width - (cols() * (THUMB_W + 8) - 8)) / 2; }
    private int top() { return 44; }

    private int[] cell(int i) {
        int c = cols();
        return new int[]{gridX() + (i % c) * (THUMB_W + 8), top() + (i / c) * (THUMB_H + 8) - (int) scroll, THUMB_W, THUMB_H};
    }

    private int[][] headerButtons() {
        int y = 14;
        return new int[][]{{width - 12 - 70, y, 70, 18}, {width - 12 - 70 - 6 - 96, y, 96, 18}, {12, y, 60, 18}};
    }
    private static final String[] HEADER = {"Open folder", "Take screenshot", "Back"};

    private int[][] viewerButtons() {
        int y = height - 28, w = 80, gap = 6, total = 4 * w + 3 * gap, x = (width - total) / 2;
        return new int[][]{{x, y, w, 18}, {x + (w + gap), y, w, 18}, {x + 2 * (w + gap), y, w, 18}, {x + 3 * (w + gap), y, w, 18}};
    }
    private String[] viewerLabels() { return new String[]{"< Previous", confirmDelete ? "Really delete?" : "Delete", "Next >", "Close"}; }

    private static boolean in(int[] r, double x, double y) { return x >= r[0] && x < r[0] + r[2] && y >= r[1] && y < r[1] + r[3]; }

    // ---------------------------------------------------------------- loading

    private Object[] thumb(File f) {
        NativeImage img = ready.remove(f);
        if (img != null) thumbs.put(f, register(img));
        Object[] t = thumbs.get(f);
        if (t == null && asked.add(f)) loader.submit(() -> load(f, THUMB_W * 2, THUMB_H * 2));
        return t;
    }

    private void load(File f, int maxW, int maxH) {
        try {
            BufferedImage src = ImageIO.read(f);
            if (src == null) return;
            double s = Math.min(1.0, Math.min(maxW / (double) src.getWidth(), maxH / (double) src.getHeight()));
            int w = Math.max(1, (int) (src.getWidth() * s)), h = Math.max(1, (int) (src.getHeight() * s));
            BufferedImage dst = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
            var g = dst.createGraphics();
            g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(src, 0, 0, w, h, null);
            g.dispose();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(dst, "png", out);
            ready.put(f, NativeImage.read(new java.io.ByteArrayInputStream(out.toByteArray())));
        } catch (Exception e) {
            KusaiClient.LOG.warn("Could not load screenshot {}", f, e);
        }
    }

    private Object[] register(NativeImage img) {
        Identifier id = Identifier.of("kusai", "shots/" + UUID.randomUUID());
        client.getTextureManager().registerTexture(id, new NativeImageBackedTexture(id::toString, img));
        registered.add(id);
        return new Object[]{id, img.getWidth(), img.getHeight()};
    }

    private void openBig(int i) {
        if (i < 0 || i >= files.size()) return;
        open = i;
        confirmDelete = false;
        big = null;
        bigFile = files.get(i);
        File f = bigFile;
        loader.submit(() -> load(f, 1920, 1080));
    }

    // ---------------------------------------------------------------- drawing

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        try {
            if (open >= 0) renderViewer(ctx, mouseX, mouseY);
            else renderGrid(ctx, mouseX, mouseY);
        } catch (Throwable e) {
            KusaiClient.LOG.error("Screenshots screen failed", e);
            client.setScreen(parent);
        }
        if (message != null) ctx.drawCenteredTextWithShadow(textRenderer, message, width / 2, 34, 0xFFBBBBBB);
    }

    private void renderGrid(DrawContext ctx, int mx, int my) {
        ctx.fill(0, 0, width, height, 0xC0000000);
        ctx.drawText(textRenderer, "Screenshots  (" + files.size() + ")", 80, 19, 0xFFFFFFFF, true);
        int[][] hb = headerButtons();
        for (int i = 0; i < hb.length; i++) button(ctx, hb[i], HEADER[i], mx, my, i == 1);
        if (files.isEmpty()) {
            ctx.drawCenteredTextWithShadow(textRenderer, "No screenshots yet. Press F2 in game, or \"Take screenshot\".", width / 2, height / 2, 0xFF8C8C8C);
            return;
        }
        ctx.enableScissor(0, top() - 4, width, height);
        for (int i = 0; i < files.size(); i++) {
            int[] c = cell(i);
            if (c[1] + c[3] < top() - 4 || c[1] > height) continue;
            boolean hover = in(c, mx, my) && my >= top() - 4;
            ctx.fill(c[0] - 1, c[1] - 1, c[0] + c[2] + 1, c[1] + c[3] + 1, hover ? 0xFFFFFFFF : 0xFF2A2A2A);
            ctx.fill(c[0], c[1], c[0] + c[2], c[1] + c[3], 0xFF111111);
            Object[] t = thumb(files.get(i));
            if (t != null) drawFit(ctx, t, c[0], c[1], c[2], c[3]);
            else ctx.drawCenteredTextWithShadow(textRenderer, "…", c[0] + c[2] / 2, c[1] + c[3] / 2 - 4, 0xFF666666);
        }
        ctx.disableScissor();
    }

    private void renderViewer(DrawContext ctx, int mx, int my) {
        ctx.fill(0, 0, width, height, 0xF0000000);
        NativeImage img = bigFile == null ? null : ready.remove(bigFile);
        if (img != null) big = register(img);
        if (big != null) drawFit(ctx, big, 12, 12, width - 24, height - 50);
        else ctx.drawCenteredTextWithShadow(textRenderer, "Loading…", width / 2, height / 2, 0xFF8C8C8C);
        File f = files.get(open);
        ctx.drawCenteredTextWithShadow(textRenderer, f.getName() + "   " + (open + 1) + " / " + files.size(), width / 2, height - 40, 0xFFBBBBBB);
        int[][] vb = viewerButtons();
        String[] lab = viewerLabels();
        for (int i = 0; i < vb.length; i++) button(ctx, vb[i], lab[i], mx, my, i == 1 && confirmDelete);
    }

    private void drawFit(DrawContext ctx, Object[] t, int x, int y, int w, int h) {
        int iw = (int) t[1], ih = (int) t[2];
        double s = Math.min(w / (double) iw, h / (double) ih);
        int dw = (int) (iw * s), dh = (int) (ih * s);
        ctx.drawTexture(RenderPipelines.GUI_TEXTURED, (Identifier) t[0], x + (w - dw) / 2, y + (h - dh) / 2, 0, 0, dw, dh, iw, ih, iw, ih);
    }

    private void button(DrawContext ctx, int[] r, String label, int mx, int my, boolean light) {
        boolean hover = in(r, mx, my);
        KusaiDraw.box(ctx, r[0], r[1], r[2], r[3], light ? (hover ? 0xFFFFFFFF : 0xF0E0E0E0) : hover ? 0xF0303030 : 0xE01A1A1A);
        ctx.drawCenteredTextWithShadow(textRenderer, label, r[0] + r[2] / 2, r[1] + 5, light ? 0xFF000000 : 0xFFFFFFFF);
    }

    // ---------------------------------------------------------------- input

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        try {
            double x = click.x(), y = click.y();
            if (open >= 0) {
                int[][] vb = viewerButtons();
                if (in(vb[0], x, y)) { openBig((open - 1 + files.size()) % files.size()); return true; }
                if (in(vb[1], x, y)) { delete(); return true; }
                if (in(vb[2], x, y)) { openBig((open + 1) % files.size()); return true; }
                if (in(vb[3], x, y)) { open = -1; return true; }
                return true;
            }
            int[][] hb = headerButtons();
            if (in(hb[0], x, y)) { dir().mkdirs(); net.minecraft.util.Util.getOperatingSystem().open(dir()); return true; }
            if (in(hb[1], x, y)) { takeScreenshot(); return true; }
            if (in(hb[2], x, y)) { close(); return true; }
            if (y >= top() - 4) for (int i = 0; i < files.size(); i++) if (in(cell(i), x, y)) { openBig(i); return true; }
        } catch (Throwable e) {
            KusaiClient.LOG.error("Screenshots click failed", e);
        }
        return super.mouseClicked(click, doubled);
    }

    private void delete() {
        if (!confirmDelete) { confirmDelete = true; return; }
        File f = files.get(open);
        if (f.delete()) {
            files.remove(open);
            thumbs.remove(f);
            message = "Deleted " + f.getName();
            if (files.isEmpty()) open = -1; else openBig(Math.min(open, files.size() - 1));
        }
        confirmDelete = false;
    }

    /** Goes back to the menu and saves a screenshot of it a moment later (like pressing F2). */
    private void takeScreenshot() {
        Screen back = parent;
        client.setScreen(back);
        client.execute(() -> client.execute(() -> net.minecraft.client.util.ScreenshotRecorder.saveScreenshot(
                client.runDirectory, client.getFramebuffer(), text -> client.execute(() -> {
                    if (back instanceof KusaiTitleScreen ts) ts.showError(text.getString().replace("\\n", " "));
                    KusaiClient.LOG.info("{}", text.getString());
                }))));
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double h, double v) {
        if (open >= 0) { openBig(v > 0 ? (open - 1 + files.size()) % files.size() : (open + 1) % files.size()); return true; }
        int rows = (files.size() + cols() - 1) / cols();
        double max = Math.max(0, top() + rows * (THUMB_H + 8) - height + 10);
        scroll = Math.max(0, Math.min(max, scroll - v * 30));
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (open >= 0) {
            switch (input.key()) {
                case GLFW.GLFW_KEY_LEFT -> { openBig((open - 1 + files.size()) % files.size()); return true; }
                case GLFW.GLFW_KEY_RIGHT -> { openBig((open + 1) % files.size()); return true; }
                case GLFW.GLFW_KEY_ESCAPE -> { open = -1; return true; }
                default -> {}
            }
        }
        return super.keyPressed(input);
    }

    @Override
    public void close() { client.setScreen(parent); }

    @Override
    public void removed() {
        loader.shutdownNow();
        for (Identifier id : registered) client.getTextureManager().destroyTexture(id);
        registered.clear();
        ready.values().forEach(NativeImage::close);
        ready.clear();
    }
}
