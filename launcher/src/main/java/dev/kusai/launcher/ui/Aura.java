package dev.kusai.launcher.ui;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.util.Random;

/**
 * The animated black & white aura behind the whole launcher: drifting glow clouds,
 * flowing light ribbons and sparks rising upward. Pauses while Minecraft is running.
 */
public class Aura extends JPanel {
    private static final long START = System.nanoTime();
    private static volatile boolean paused;
    private static float frozenTime;

    private final Timer timer;
    private final Spark[] sparks = new Spark[70];
    private final Random rnd = new Random(42);
    private BufferedImage glowBuf, vignette;
    private long lastFrame = System.nanoTime();

    private static final class Spark {
        float x, y, speed, size, drift, phase, life;
    }

    public Aura(LayoutManager layout) {
        super(layout);
        setOpaque(true);
        setBackground(Theme.BG);
        for (int i = 0; i < sparks.length; i++) {
            sparks[i] = new Spark();
            respawn(sparks[i], true);
        }
        timer = new Timer(33, e -> { if (!paused && isShowing()) repaint(); });
        timer.start();
    }

    /** Seconds since start; animated components use this so everything moves together. */
    public static float time() {
        return paused ? frozenTime : (System.nanoTime() - START) / 1e9f;
    }

    /** Stop animating (e.g. while the game runs) so the launcher uses no CPU/GPU. */
    public static boolean isPaused() { return paused; }

    public static void setPaused(boolean p) {
        if (p && !paused) frozenTime = time();
        paused = p;
    }

    private void respawn(Spark s, boolean anywhere) {
        s.x = rnd.nextFloat();
        s.y = anywhere ? rnd.nextFloat() : 1.02f + rnd.nextFloat() * 0.1f;
        s.speed = 0.02f + rnd.nextFloat() * 0.06f;
        s.size = 1f + rnd.nextFloat() * 2.4f;
        s.drift = 0.004f + rnd.nextFloat() * 0.012f;
        s.phase = rnd.nextFloat() * 6.28f;
        s.life = 0.4f + rnd.nextFloat() * 0.6f;
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        int w = getWidth(), h = getHeight();
        float t = time();
        long now = System.nanoTime();
        float dt = paused ? 0 : Math.min(0.1f, (now - lastFrame) / 1e9f);
        lastFrame = now;

        g.setColor(Theme.BG);
        g.fillRect(0, 0, w, h);

        // 0) Optional custom background picture / animated GIF
        dev.kusai.launcher.core.Settings st = dev.kusai.launcher.core.Settings.get();
        boolean picture = !"aura".equals(st.backgroundMode) && drawBackground(g, st.backgroundImage, w, h);
        if (picture) {
            g.setColor(new Color(0, 0, 0, Math.max(0, Math.min(230, st.backgroundDim * 255 / 100))));
            g.fillRect(0, 0, w, h);
        }
        if (picture && "image".equals(st.backgroundMode)) {
            if (vignette == null || vignette.getWidth() != w || vignette.getHeight() != h) vignette = makeVignette(w, h);
            g.drawImage(vignette, 0, 0, null);
            g.dispose();
            return;
        }

        // 1) Glow clouds, drawn small and scaled up: the scaling gives a free soft blur.
        int bw = Math.max(1, w / 8), bh = Math.max(1, h / 8);
        if (glowBuf == null || glowBuf.getWidth() != bw || glowBuf.getHeight() != bh)
            glowBuf = new BufferedImage(bw, bh, BufferedImage.TYPE_INT_ARGB);
        Graphics2D b = glowBuf.createGraphics();
        b.setComposite(AlphaComposite.Clear);
        b.fillRect(0, 0, bw, bh);
        b.setComposite(AlphaComposite.SrcOver);
        b.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        float m = Math.min(bw, bh);
        // main aura: a breathing core behind the title area
        float pulse = 0.5f + 0.5f * (float) Math.sin(t * 1.3);
        blob(b, bw * 0.40f + (float) Math.sin(t * 0.4) * bw * 0.04f, bh * 0.30f, m * (0.55f + 0.08f * pulse), 70 + (int) (50 * pulse));
        // drifting clouds
        for (int i = 0; i < 5; i++) {
            float sp = 0.10f + i * 0.035f;
            float cx = bw * (0.5f + 0.42f * (float) Math.sin(t * sp + i * 1.7));
            float cy = bh * (0.55f + 0.32f * (float) Math.cos(t * sp * 1.3 + i * 2.3));
            float r = m * (0.32f + 0.10f * (float) Math.sin(t * 0.5 + i));
            blob(b, cx, cy, r, 32 + i * 6);
        }
        // flames of aura rising from the bottom
        for (int i = 0; i < 7; i++) {
            float x = bw * (i + 0.5f) / 7f + (float) Math.sin(t * 0.8 + i) * bw * 0.03f;
            float rise = (float) ((t * 0.12 + i * 0.37) % 1.0);
            blob(b, x, bh * (1.05f - rise * 0.55f), m * 0.20f, (int) (55 * (1 - rise)));
        }
        b.dispose();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(glowBuf, 0, 0, w, h, null);

        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        // 2) Flowing light ribbons
        for (int k = 0; k < 4; k++) {
            Path2D p = new Path2D.Float();
            float base = h * (0.22f + k * 0.07f);
            for (int x = 0; x <= w; x += 12) {
                float y = base + (float) (Math.sin(x * 0.006 + t * (0.6 + k * 0.15) + k) * h * 0.05
                        + Math.sin(x * 0.013 - t * 0.9 + k * 2) * h * 0.015);
                if (x == 0) p.moveTo(x, y); else p.lineTo(x, y);
            }
            g.setStroke(new BasicStroke(k == 0 ? 1.6f : 1f));
            g.setColor(Theme.white(k == 0 ? 60 : 26));
            g.draw(p);
        }

        // 3) Rising sparks
        for (Spark s : sparks) {
            s.y -= s.speed * dt;
            s.x += (float) Math.sin(t * 1.5 + s.phase) * s.drift * dt;
            if (s.y < -0.05f) respawn(s, false);
            float fade = Math.min(1f, (1.05f - s.y) * 3f) * Math.min(1f, s.y * 4f + 0.2f);
            int a = (int) (200 * s.life * Math.max(0, fade) * (0.6 + 0.4 * Math.sin(t * 3 + s.phase)));
            if (a <= 0) continue;
            float px = s.x * w, py = s.y * h;
            g.setColor(Theme.white(a / 5));
            g.fill(new java.awt.geom.Ellipse2D.Float(px - s.size * 2, py - s.size * 2, s.size * 4, s.size * 4));
            g.setColor(Theme.white(a));
            g.fill(new java.awt.geom.Ellipse2D.Float(px - s.size / 2, py - s.size / 2, s.size, s.size));
        }

        // 4) Vignette to keep edges dark
        if (vignette == null || vignette.getWidth() != w || vignette.getHeight() != h) vignette = makeVignette(w, h);
        g.drawImage(vignette, 0, 0, null);
        g.dispose();
    }

    // ---- custom background ----
    private String bgPath;
    private Image bgImage;       // animated GIFs are drawn as-is so they keep moving
    private BufferedImage bgScaled;
    private boolean bgAnimated;

    private VideoBackground.Player video;
    private BufferedImage gifScratch;
    private boolean bgScaledMono;
    private java.awt.image.BufferedImage lastVideoFrame, lastVideoGray;

    /** The picture in black and white, so the background matches KusaiClient's two colours. */
    static BufferedImage gray(BufferedImage src) {
        BufferedImage out = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_BYTE_GRAY);
        Graphics2D g = out.createGraphics();
        g.drawImage(src, 0, 0, null);
        g.dispose();
        return out;
    }

    /** Draws the current picture of a video background, covering the window. */
    private boolean drawVideo(Graphics2D g, int w, int h) {
        java.awt.image.BufferedImage img = video.frame(null);
        if (img == null) { g.setColor(Color.BLACK); g.fillRect(0, 0, w, h); return true; }
        if (dev.kusai.launcher.core.Settings.get().backgroundMono) {
            if (img != lastVideoFrame) { lastVideoFrame = img; lastVideoGray = gray(img); }
            img = lastVideoGray;
        }
        double scale = Math.max((double) w / img.getWidth(), (double) h / img.getHeight());
        int dw = (int) Math.ceil(img.getWidth() * scale), dh = (int) Math.ceil(img.getHeight() * scale);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(img, (w - dw) / 2, (h - dh) / 2, dw, dh, null);
        return true;
    }

    private boolean drawBackground(Graphics2D g, String path, int w, int h) {
        if (path == null || path.isBlank()) return false;
        if (!path.equals(bgPath)) {
            bgPath = path;
            bgScaled = null;
            bgImage = null;
            video = null;
            try {
                java.io.File f = new java.io.File(path);
                if (f.isDirectory()) {
                    java.util.Properties vp = VideoBackground.info(f.toPath());
                    if (vp != null) video = new VideoBackground.Player(f.toPath(), vp);
                    return video != null && drawVideo(g, w, h);
                }
                if (!f.isFile()) return false;
                bgAnimated = path.toLowerCase().endsWith(".gif");
                bgImage = bgAnimated ? Toolkit.getDefaultToolkit().createImage(path) : javax.imageio.ImageIO.read(f);
            } catch (Exception e) {
                bgImage = null;
            }
        }
        if (video != null) return drawVideo(g, w, h);
        if (bgImage == null) return false;
        int iw = bgImage.getWidth(this), ih = bgImage.getHeight(this);
        if (iw <= 0 || ih <= 0) return false;
        double scale = Math.max((double) w / iw, (double) h / ih); // cover the whole window
        int dw = (int) Math.ceil(iw * scale), dh = (int) Math.ceil(ih * scale);
        int x = (w - dw) / 2, y = (h - dh) / 2;
        boolean mono = dev.kusai.launcher.core.Settings.get().backgroundMono;
        if (bgAnimated) {
            if (!mono) {
                g.drawImage(bgImage, x, y, dw, dh, this);
            } else {
                // draw the GIF frame small, turn it grey, then stretch it (cheap enough every frame)
                int sw = Math.max(1, w / 2), sh = Math.max(1, h / 2);
                if (gifScratch == null || gifScratch.getWidth() != sw || gifScratch.getHeight() != sh)
                    gifScratch = new BufferedImage(sw, sh, BufferedImage.TYPE_INT_RGB);
                Graphics2D s = gifScratch.createGraphics();
                s.drawImage(bgImage, x / 2, y / 2, (dw + 1) / 2, (dh + 1) / 2, this);
                s.dispose();
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                g.drawImage(gray(gifScratch), 0, 0, w, h, null);
            }
        } else {
            if (bgScaled == null || bgScaled.getWidth() != w || bgScaled.getHeight() != h || bgScaledMono != mono) {
                bgScaledMono = mono;
                bgScaled = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
                Graphics2D s = bgScaled.createGraphics();
                s.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                s.drawImage(bgImage, x, y, dw, dh, null);
                s.dispose();
                if (mono) bgScaled = gray(bgScaled);
            }
            g.drawImage(bgScaled, 0, 0, null);
        }
        return true;
    }

    @Override
    public boolean imageUpdate(Image img, int flags, int x, int y, int w, int h) {
        if (paused) return true; // keep the GIF loaded but don't redraw while playing
        return super.imageUpdate(img, flags, x, y, w, h);
    }

    private static void blob(Graphics2D g, float cx, float cy, float r, int alpha) {
        if (r <= 0 || alpha <= 0) return;
        g.setPaint(new RadialGradientPaint(cx, cy, r, new float[]{0f, 0.45f, 1f},
                new Color[]{Theme.white(alpha), Theme.white(alpha / 3), Theme.white(0)}));
        g.fill(new java.awt.geom.Ellipse2D.Float(cx - r, cy - r, r * 2, r * 2));
    }

    private static BufferedImage makeVignette(int w, int h) {
        BufferedImage v = new BufferedImage(Math.max(1, w), Math.max(1, h), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = v.createGraphics();
        float r = (float) Math.hypot(w, h) * 0.62f;
        g.setPaint(new RadialGradientPaint(w * 0.5f, h * 0.45f, Math.max(1, r), new float[]{0.45f, 1f},
                new Color[]{new Color(0, 0, 0, 0), new Color(0, 0, 0, 220)}));
        g.fillRect(0, 0, w, h);
        g.dispose();
        return v;
    }
}
