package dev.kusai.launcher.cosmetics;

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;

/** Free capes, drawn in code as HD (256x128) Minecraft cape textures. */
public final class CapeLibrary {
    private CapeLibrary() {}

    private static final int S = 4; // HD scale: 64x32 layout * 4

    public interface Painter { void paint(Graphics2D g, int w, int h); }
    /** Draws one moment of an animated cape; t goes from 0 to 1 and loops. */
    public interface AnimPainter { void paint(Graphics2D g, int w, int h, double t); }
    /** anim is null for a still cape. Animated capes have frames pictures shown frameMs apart. */
    /** textures: ready-made full cape textures (one per frame) for capes uploaded in the Minecraft cape layout, else null. */
    public record Cape(String id, String name, Color edge, Painter painter, AnimPainter anim, int frames, int frameMs, int scale,
                       BufferedImage[] textures) {
        public boolean animated() { return anim != null; }
    }
    /** Animated capes are drawn bigger (64x32 layout * 8) so the logo stays sharp. */
    private static final int ANIM_S = 8;

    public static final Map<String, Cape> CAPES = new LinkedHashMap<>();

    static {
        addAnimated("kusai_storm", "Kusai Storm ⚡", new Color(0x0A0A0A), 40, 50, 12,
                (g, w, h, t) -> StormCape.paint(g, w, h, t, StormCape.WHITE));
        addAnimated("kusai_aura", "Kusai Aura ⚡", new Color(0x101010), 40, 50, CapeLibrary::kusaiAura);
        add("kusai", "Kusai", new Color(0x3B1F7A), (g, w, h) -> {
            g.setPaint(new GradientPaint(0, 0, new Color(0x2A1066), 0, h, new Color(0x0B6E78)));
            g.fillRect(0, 0, w, h);
            for (int i = 0; i < 3; i++) {
                g.setColor(new Color(120 + i * 40, 255 - i * 30, 200, 110));
                g.setStroke(new BasicStroke(w / 10f));
                Path2D p = new Path2D.Float();
                p.moveTo(0, h * (0.3 + i * 0.18));
                p.curveTo(w * 0.3, h * (0.15 + i * 0.18), w * 0.7, h * (0.45 + i * 0.18), w, h * (0.28 + i * 0.18));
                g.draw(p);
            }
            star(g, w * 0.5, h * 0.82, w * 0.16, Color.WHITE);
        });
        add("ember", "Ember", new Color(0x5A0E0E), (g, w, h) -> {
            g.setPaint(new GradientPaint(0, 0, new Color(0x2B0505), 0, h, new Color(0xD8410F)));
            g.fillRect(0, 0, w, h);
            g.setColor(new Color(0xFFB020));
            Path2D f = new Path2D.Float();
            f.moveTo(w * 0.5, h * 0.25);
            f.curveTo(w * 0.85, h * 0.5, w * 0.8, h * 0.85, w * 0.5, h * 0.9);
            f.curveTo(w * 0.2, h * 0.85, w * 0.15, h * 0.55, w * 0.38, h * 0.45);
            f.curveTo(w * 0.4, h * 0.6, w * 0.48, h * 0.55, w * 0.5, h * 0.25);
            g.fill(f);
            g.setColor(new Color(0xFFF2A8));
            g.fill(new Ellipse2D.Double(w * 0.4, h * 0.65, w * 0.2, h * 0.18));
        });
        add("ocean", "Ocean", new Color(0x0B2A55), (g, w, h) -> {
            g.setPaint(new GradientPaint(0, 0, new Color(0x5FD3F3), 0, h, new Color(0x0A2A6B)));
            g.fillRect(0, 0, w, h);
            g.setStroke(new BasicStroke(w / 16f));
            for (int i = 0; i < 4; i++) {
                g.setColor(new Color(255, 255, 255, 140 - i * 25));
                Path2D p = new Path2D.Float();
                double y = h * (0.35 + i * 0.15);
                p.moveTo(0, y);
                for (int k = 0; k < 4; k++) p.quadTo(w * (k * 0.25 + 0.125), y - h * 0.05, w * (k + 1) * 0.25, y);
                g.draw(p);
            }
        });
        add("forest", "Forest", new Color(0x123B1A), (g, w, h) -> {
            g.setPaint(new GradientPaint(0, 0, new Color(0x9BE39B), 0, h, new Color(0x1B5E20)));
            g.fillRect(0, 0, w, h);
            g.setColor(new Color(0x0E3B12));
            for (int i = 0; i < 3; i++) {
                double cx = w * (0.2 + i * 0.3), base = h * 0.92, top = h * (0.35 + (i % 2) * 0.12);
                g.fill(new Polygon(new int[]{(int) (cx - w * 0.17), (int) cx, (int) (cx + w * 0.17)}, new int[]{(int) base, (int) top, (int) base}, 3));
            }
        });
        add("galaxy", "Galaxy", new Color(0x0A0A24), (g, w, h) -> {
            g.setPaint(new RadialGradientPaint(new Point2D.Double(w * 0.5, h * 0.45), w, new float[]{0f, 1f}, new Color[]{new Color(0x5B2A9E), new Color(0x05051A)}));
            g.fillRect(0, 0, w, h);
            Random r = new Random(7);
            for (int i = 0; i < 40; i++) {
                int sz = 1 + r.nextInt(3);
                g.setColor(new Color(255, 255, 255, 120 + r.nextInt(135)));
                g.fillRect(r.nextInt(w), r.nextInt(h), sz, sz);
            }
            star(g, w * 0.5, h * 0.45, w * 0.2, new Color(0xFFE9A8));
        });
        add("sakura", "Sakura", new Color(0x7A2E4E), (g, w, h) -> {
            g.setPaint(new GradientPaint(0, 0, new Color(0xFFE3EE), 0, h, new Color(0xF27AA8)));
            g.fillRect(0, 0, w, h);
            Random r = new Random(3);
            for (int i = 0; i < 7; i++) flower(g, r.nextDouble() * w, r.nextDouble() * h, w * (0.08 + r.nextDouble() * 0.06));
        });
        add("gold", "Royal Gold", new Color(0x5C4200), (g, w, h) -> {
            g.setPaint(new GradientPaint(0, 0, new Color(0xFFE27A), w, h, new Color(0xA8741A)));
            g.fillRect(0, 0, w, h);
            g.setColor(new Color(0x6A1B9A));
            Polygon d = new Polygon();
            d.addPoint(w / 2, (int) (h * 0.3)); d.addPoint((int) (w * 0.8), h / 2);
            d.addPoint(w / 2, (int) (h * 0.7)); d.addPoint((int) (w * 0.2), h / 2);
            g.fill(d);
            g.setColor(new Color(0xFFF6D0));
            g.setStroke(new BasicStroke(w / 30f));
            g.drawRect(w / 12, h / 24, w - w / 6, h - h / 12);
        });
        add("midnight", "Midnight", new Color(0x050510), (g, w, h) -> {
            g.setPaint(new GradientPaint(0, 0, new Color(0x1A1F4A), 0, h, new Color(0x020208)));
            g.fillRect(0, 0, w, h);
            Area moon = new Area(new Ellipse2D.Double(w * 0.22, h * 0.25, w * 0.56, w * 0.56));
            moon.subtract(new Area(new Ellipse2D.Double(w * 0.38, h * 0.2, w * 0.56, w * 0.56)));
            g.setColor(new Color(0xF5F0C8));
            g.fill(moon);
        });
        add("prism", "Prism", new Color(0x222222), (g, w, h) -> {
            Color[] c = {new Color(0xFF4D4D), new Color(0xFF9F1C), new Color(0xFFE14D), new Color(0x4DD86A), new Color(0x3FA7FF), new Color(0x8E5BFF)};
            for (int i = 0; i < c.length; i++) {
                g.setColor(c[i]);
                g.fillRect(0, h * i / c.length, w, h / c.length + 1);
            }
        });
        add("frost", "Frost", new Color(0x2C4A66), (g, w, h) -> {
            g.setPaint(new GradientPaint(0, 0, new Color(0xFFFFFF), 0, h, new Color(0x8EC9F0)));
            g.fillRect(0, 0, w, h);
            g.setColor(new Color(0x3A7BB8));
            g.setStroke(new BasicStroke(w / 28f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            double cx = w * 0.5, cy = h * 0.5, r = w * 0.32;
            for (int i = 0; i < 6; i++) {
                double a = Math.PI / 3 * i;
                g.draw(new Line2D.Double(cx, cy, cx + Math.cos(a) * r, cy + Math.sin(a) * r));
                double bx = cx + Math.cos(a) * r * 0.6, by = cy + Math.sin(a) * r * 0.6;
                g.draw(new Line2D.Double(bx, by, bx + Math.cos(a + 0.6) * r * 0.3, by + Math.sin(a + 0.6) * r * 0.3));
                g.draw(new Line2D.Double(bx, by, bx + Math.cos(a - 0.6) * r * 0.3, by + Math.sin(a - 0.6) * r * 0.3));
            }
        });
    }

    private static void add(String id, String name, Color edge, Painter p) {
        CAPES.put(id, new Cape(id, name, edge, p, null, 0, 0, S, null));
    }

    private static void addAnimated(String id, String name, Color edge, int frames, int ms, AnimPainter a) {
        addAnimated(id, name, edge, frames, ms, ANIM_S, a);
    }

    private static void addAnimated(String id, String name, Color edge, int frames, int ms, int scale, AnimPainter a) {
        CAPES.put(id, new Cape(id, name, edge, (g, w, h) -> a.paint(g, w, h, 0.3), a, frames, ms, scale, null));
    }

    // ---------------------------------------------------------------- capes the owner uploads

    /** Every cape that comes with the launcher, before the owner hides any. */
    private static java.util.List<Cape> builtIn;

    public static void setOwnerCapes(java.util.List<Cape> owner) { setOwnerCapes(owner, java.util.Set.of()); }

    /**
     * Shows the owner's capes first, then the built-in capes except those the owner deleted (hidden ids) on the
     * owner website. A hidden built-in cape comes back when the owner restores it.
     */
    public static synchronized void setOwnerCapes(java.util.List<Cape> owner, java.util.Set<String> hidden) {
        if (builtIn == null) builtIn = CAPES.values().stream().filter(c -> !c.id().startsWith(OwnerCapes.PREFIX)).toList();
        CAPES.keySet().stream().filter(k -> k.startsWith(OwnerCapes.PREFIX)).forEach(FRAMES::remove);
        CAPES.clear();
        for (Cape c : owner) CAPES.put(c.id(), c);
        for (Cape c : builtIn) if (!hidden.contains(c.id())) CAPES.put(c.id(), c);
    }

    /**
     * A cape from uploaded pictures (several = animation). layout: the pictures are full Minecraft cape textures
     * (64x32 layout); otherwise each picture fills the back of the cape (and the elytra).
     */
    static Cape uploaded(String id, String name, Color edge, BufferedImage[] pics, int frameMs, boolean layout) {
        int n = pics.length;
        AnimPainter anim = n > 1 ? (g, w, h, t) -> drawPic(g, w, h, pick(pics, t), layout) : null;
        Painter still = (g, w, h) -> drawPic(g, w, h, pics[0], layout);
        if (layout) return new Cape(id, name, edge, still, anim, n, frameMs, pics[0].getWidth() / 64, pics);
        // pictures: drawn onto the cape; keep the animation strip a size every graphics card can load
        int scale = n > 1 ? Math.max(2, Math.min(ANIM_S, 8192 / (32 * n))) : S;
        return new Cape(id, name, edge, still, anim, n, frameMs, scale, null);
    }

    private static BufferedImage pick(BufferedImage[] pics, double t) {
        return pics[Math.floorMod((int) Math.floor(t * pics.length + 1e-6), pics.length)];
    }

    private static void drawPic(Graphics2D g, int w, int h, BufferedImage img, boolean layout) {
        Graphics2D c = (Graphics2D) g.create();
        boolean pixel = img.getWidth() <= 128;
        c.setRenderingHint(RenderingHints.KEY_INTERPOLATION, pixel ? RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR
                : RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        if (layout) { // show the outside of the cape texture
            int s = Math.max(1, img.getWidth() / 64);
            c.drawImage(img, 0, 0, w, h, s, s, 11 * s, 17 * s, null);
        } else { // fill the area, cutting off what sticks out, like a phone wallpaper
            double k = Math.max(w / (double) img.getWidth(), h / (double) img.getHeight());
            int dw = (int) Math.ceil(img.getWidth() * k), dh = (int) Math.ceil(img.getHeight() * k);
            c.drawImage(img, (w - dw) / 2, (h - dh) / 2, dw, dh, null);
        }
        c.dispose();
    }

    // ---------------------------------------------------------------- Kusai Aura (animated)

    private static final Map<Integer, BufferedImage> LOGOS = new java.util.concurrent.ConcurrentHashMap<>();

    /** The Kusai K logo in a black-and-white aura, with rising sparks, a shine and lightning strikes. */
    private static void kusaiAura(Graphics2D g, int w, int h, double t) {
        double ph = Math.PI * 2 * t;
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        // background breathes darker and lighter, and its light point drifts up and down
        int top = (int) (22 + 10 * Math.sin(ph));
        g.setPaint(new GradientPaint(0, (float) (h * (0.1 * Math.sin(ph))), new Color(top, top, top), 0, h, new Color(0x020202)));
        g.fillRect(0, 0, w, h);

        // drifting fog rising up the cape
        Random fog = new Random(5);
        for (int i = 0; i < 6; i++) {
            double fx = fog.nextDouble() * w, start = fog.nextDouble();
            double p = (start + t) % 1.0;
            double fy = h * (1.15 - p * 1.3) , fr = w * (0.35 + fog.nextDouble() * 0.3);
            int fa = (int) (40 * Math.sin(Math.PI * p));
            fx += Math.sin(ph + i * 1.3) * w * 0.12;
            g.setPaint(new RadialGradientPaint(new Point2D.Double(fx, fy), (float) fr, new float[]{0f, 1f},
                    new Color[]{new Color(255, 255, 255, Math.max(0, fa)), new Color(255, 255, 255, 0)}));
            g.fill(new Ellipse2D.Double(fx - fr, fy - fr, fr * 2, fr * 2));
        }

        // energy lines scrolling down
        for (int i = 0; i < 5; i++) {
            double y = ((i / 5.0 + t) % 1.0) * h;
            g.setColor(new Color(255, 255, 255, 14));
            g.fillRect(0, (int) y, w, Math.max(1, h / 90));
        }

        // lightning timing: one big strike, then a smaller flicker
        double strike = Math.max(0, 1 - Math.abs(t - 0.55) / 0.045);
        double flicker = Math.max(0, 1 - Math.abs(t - 0.64) / 0.025) * 0.55;
        double flash = Math.max(strike, flicker);
        float pulse = (float) (0.5 + 0.5 * Math.sin(ph));
        double cx = w / 2.0, cy = h * 0.38;

        // soft light rays turning slowly behind the logo
        Graphics2D rays = (Graphics2D) g.create();
        rays.translate(cx, cy);
        rays.rotate(ph / 6);
        for (int i = 0; i < 12; i++) {
            rays.rotate(Math.PI / 6);
            Path2D ray = new Path2D.Double();
            ray.moveTo(0, 0); ray.lineTo(-w * 0.07, -h); ray.lineTo(w * 0.07, -h); ray.closePath();
            rays.setPaint(new GradientPaint(0, 0, new Color(255, 255, 255, (int) (28 + 20 * pulse)), 0, (float) (-h * 0.55), new Color(255, 255, 255, 0)));
            rays.fill(ray);
        }
        rays.dispose();

        // breathing aura glow
        float r = (float) (w * (0.55 + 0.10 * pulse + 0.30 * flash));
        int a = (int) Math.min(255, 110 + 70 * pulse + 75 * flash);
        g.setPaint(new RadialGradientPaint(new Point2D.Double(cx, cy), r, new float[]{0f, 0.35f, 1f},
                new Color[]{new Color(255, 255, 255, a), new Color(255, 255, 255, a / 3), new Color(255, 255, 255, 0)}));
        g.fill(new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2));

        // lightning bolt, behind the logo
        if (flash > 0) {
            Random br = new Random(t < 0.6 ? 7 : 19);
            g.setColor(new Color(255, 255, 255, (int) (70 * flash)));
            g.fillRect(0, 0, w, h);
            Path2D bolt = new Path2D.Double(), branch = new Path2D.Double();
            double bx = w * (0.3 + br.nextDouble() * 0.4), by = 0;
            bolt.moveTo(bx, by);
            int step = 0;
            while (by < h) {
                by += h * (0.05 + br.nextDouble() * 0.05);
                bx = Math.max(w * 0.08, Math.min(w * 0.92, bx + (br.nextDouble() - 0.5) * w * 0.4));
                bolt.lineTo(bx, by);
                if (++step == 3) { // a side branch
                    branch.moveTo(bx, by);
                    double qx = bx, qy = by;
                    for (int k = 0; k < 3; k++) { qx += (bx < cx ? -1 : 1) * w * 0.08; qy += h * 0.05; branch.lineTo(qx, qy); }
                }
            }
            for (Path2D p : new Path2D[]{bolt, branch}) {
                float wide = p == bolt ? 1f : 0.55f;
                g.setStroke(new BasicStroke(w / 7f * wide, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.setColor(new Color(255, 255, 255, (int) (55 * flash)));
                g.draw(p);
                g.setStroke(new BasicStroke(w / 18f * wide, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.setColor(new Color(255, 255, 255, (int) (120 * flash)));
                g.draw(p);
                g.setStroke(new BasicStroke(Math.max(1.5f, w / 45f) * wide, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.setColor(new Color(255, 255, 255, (int) (255 * flash)));
                g.draw(p);
            }
        }

        // smooth aura flames rising from the bottom
        for (int layer = 0; layer < 3; layer++) {
            Path2D f = new Path2D.Double();
            f.moveTo(0, h);
            int n = 48;
            for (int i = 0; i <= n; i++) {
                double x = w * i / (double) n, u = i / (double) n;
                double wave = Math.sin(u * Math.PI * (5 + layer) - ph * (2 + layer)) * 0.5 + 0.5;
                double y = h * (0.86 - layer * 0.06) - h * (0.05 + 0.03 * layer) * Math.pow(wave, 2.2);
                f.lineTo(x, y);
            }
            f.lineTo(w, h);
            f.closePath();
            g.setPaint(new GradientPaint(0, (float) (h * 0.66), new Color(255, 255, 255, 0), 0, h, new Color(255, 255, 255, 45 + layer * 30)));
            g.fill(f);
        }

        // rising pixel sparks; each makes whole trips per loop so nothing jumps
        Random rnd = new Random(42);
        int px = Math.max(1, w / 36);
        for (int i = 0; i < 26; i++) {
            double x = rnd.nextDouble() * w, start = rnd.nextDouble();
            int speed = 1 + rnd.nextInt(2);
            double p = (start + t * speed) % 1.0;
            double y = h * (1.02 - p * 1.08);
            int size = px * (1 + rnd.nextInt(2));
            int al = (int) (235 * Math.sin(Math.PI * p));
            x += Math.sin(ph * speed + i) * w * 0.035;
            g.setColor(new Color(255, 255, 255, Math.max(0, al)));
            g.fillRect((int) x, (int) y, size, size);
        }

        // the K logo, floating gently, with a dark outline glow so it stands out
        int size = (int) (w * 0.86);
        BufferedImage logo = LOGOS.computeIfAbsent(size, k -> dev.kusai.launcher.ui.Logo.image(k, false));
        int lx = (int) (cx - size / 2.0), ly = (int) (cy - size / 2.0);
        // the K moves: breathes, sways, and jolts bigger with a shake when the lightning hits
        Graphics2D kg = (Graphics2D) g.create();
        double scale = 1 + 0.045 * Math.sin(ph) + 0.14 * flash;
        Random shake = new Random(Math.round(t * 1000));
        double jx = flash > 0.2 ? (shake.nextDouble() - 0.5) * w * 0.05 * flash : 0;
        double jy = flash > 0.2 ? (shake.nextDouble() - 0.5) * w * 0.05 * flash : 0;
        kg.translate(cx + jx, cy + jy + Math.sin(ph) * h * 0.015);
        kg.rotate(Math.sin(ph) * 0.05);
        kg.scale(scale, scale);
        kg.translate(-size / 2.0, -size / 2.0);
        kg.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        // dark shadow under the K so it pops off the glow
        kg.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.55f));
        kg.drawImage(silhouette(logo, Color.BLACK), (int) (w * 0.02), (int) (w * 0.03), null);
        kg.setComposite(AlphaComposite.SrcOver);
        kg.drawImage(logo, 0, 0, null);

        // a shine sweeping across the K (only on the logo's own pixels)
        BufferedImage shine = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D sh = shine.createGraphics();
        sh.drawImage(logo, 0, 0, null);
        sh.setComposite(AlphaComposite.SrcIn);
        double sx = ((t * 1.25) % 1.25 - 0.25) * size * 1.8 - size * 0.4;
        Path2D band = new Path2D.Double();
        band.moveTo(sx, size); band.lineTo(sx + size * 0.16, size);
        band.lineTo(sx + size * 0.46, 0); band.lineTo(sx + size * 0.30, 0);
        band.closePath();
        sh.setColor(new Color(255, 255, 255, 0));
        sh.fillRect(0, 0, size, size);
        sh.setColor(new Color(255, 255, 255, 190));
        sh.fill(band);
        sh.dispose();
        kg.drawImage(shine, 0, 0, null);

        // the bolt behind the K charges up and glows on its own beat
        Path2D kb = new Path2D.Double();
        kb.moveTo(size * 0.70, size * 0.04); kb.lineTo(size * 0.50, size * 0.50); kb.lineTo(size * 0.66, size * 0.50);
        kb.lineTo(size * 0.48, size * 0.97); kb.lineTo(size * 0.90, size * 0.40); kb.lineTo(size * 0.72, size * 0.40);
        kb.lineTo(size * 0.88, size * 0.04); kb.closePath();
        float charge = (float) (0.5 + 0.5 * Math.sin(ph * 2 - 1));
        Graphics2D bg2 = (Graphics2D) kg.create();
        bg2.setClip(new java.awt.geom.Area(kb));
        java.awt.geom.Area notK = new java.awt.geom.Area(kb);
        bg2.setColor(new Color(255, 255, 255, (int) (40 + 120 * charge)));
        bg2.fill(notK);
        double run = ((t * 2) % 1.0) * size * 1.2 - size * 0.1; // a spark running down the bolt
        bg2.setPaint(new GradientPaint(0, (float) (run - size * 0.12), new Color(255, 255, 255, 0), 0, (float) run, new Color(255, 255, 255, 230), true));
        bg2.fillRect(0, (int) (run - size * 0.12), size, (int) (size * 0.12));
        bg2.dispose();
        kg.drawImage(logoK(size), 0, 0, null); // redraw the K on top so the bolt stays behind it

        // light running down the K's pixel rows
        BufferedImage rows = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D rg = rows.createGraphics();
        rg.drawImage(logoK(size), 0, 0, null);
        rg.setComposite(AlphaComposite.SrcIn);
        rg.setColor(new Color(255, 255, 255, 0));
        rg.fillRect(0, 0, size, size);
        double wave = (t % 1.0) * size * 1.3 - size * 0.15;
        rg.setPaint(new GradientPaint(0, (float) (wave - size * 0.15), new Color(255, 255, 255, 0), 0, (float) wave, new Color(255, 255, 255, 150), true));
        rg.fillRect(0, (int) (wave - size * 0.15), size, (int) (size * 0.15));
        rg.dispose();
        kg.drawImage(rows, 0, 0, null);
        if (flash > 0) { // the strike charges the K white
            kg.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) (0.65 * flash)));
            kg.drawImage(silhouette(logo, Color.WHITE), 0, 0, null);
        }
        kg.dispose();
    }

    /** The logo with its bolt cut away: just the K. */
    private static BufferedImage logoK(int size) {
        return LOGOS.computeIfAbsent(-size, k -> {
            BufferedImage full = dev.kusai.launcher.ui.Logo.image(size, false);
            BufferedImage out = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
            for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) {
                int c = full.getRGB(x, y), r = (c >> 16) & 255, gg = (c >> 8) & 255, b = c & 255;
                boolean boltGray = Math.abs(r - 0x9A) < 6 && Math.abs(gg - 0x9A) < 6 && Math.abs(b - 0x9A) < 6;
                boolean boltGlow = ((c >>> 24) < 120); // the bolt's soft outline
                if (!boltGray && !boltGlow) out.setRGB(x, y, c);
            }
            return out;
        });
    }

    private static BufferedImage silhouette(BufferedImage src, Color c) {
        BufferedImage out = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.drawImage(src, 0, 0, null);
        g.setComposite(AlphaComposite.SrcIn);
        g.setColor(c);
        g.fillRect(0, 0, out.getWidth(), out.getHeight());
        g.dispose();
        return out;
    }

    private static void star(Graphics2D g, double cx, double cy, double r, Color c) {
        Path2D p = new Path2D.Double();
        for (int i = 0; i < 10; i++) {
            double rr = i % 2 == 0 ? r : r * 0.42, a = -Math.PI / 2 + i * Math.PI / 5;
            if (i == 0) p.moveTo(cx + Math.cos(a) * rr, cy + Math.sin(a) * rr);
            else p.lineTo(cx + Math.cos(a) * rr, cy + Math.sin(a) * rr);
        }
        p.closePath();
        g.setColor(c);
        g.fill(p);
    }

    private static void flower(Graphics2D g, double cx, double cy, double r) {
        g.setColor(new Color(255, 255, 255, 220));
        for (int i = 0; i < 5; i++) {
            double a = i * Math.PI * 2 / 5;
            g.fill(new Ellipse2D.Double(cx + Math.cos(a) * r * 0.6 - r * 0.45, cy + Math.sin(a) * r * 0.6 - r * 0.45, r * 0.9, r * 0.9));
        }
        g.setColor(new Color(0xFFD54F));
        g.fill(new Ellipse2D.Double(cx - r * 0.3, cy - r * 0.3, r * 0.6, r * 0.6));
    }

    /** Full cape texture (cape + elytra areas) in Minecraft's 64x32 layout; the first frame of an animated cape. */
    public static BufferedImage texture(Cape cape) {
        if (cape.textures() != null) return cape.textures()[0];
        return cape.animated() ? frames(cape)[0] : frame(cape, S, -1);
    }

    private static final Map<String, BufferedImage[]> FRAMES = new java.util.concurrent.ConcurrentHashMap<>();

    /** Every frame of an animated cape, as full cape textures. */
    public static BufferedImage[] frames(Cape cape) {
        if (cape.textures() != null) return cape.textures();
        return FRAMES.computeIfAbsent(cape.id(), k -> {
            BufferedImage[] out = new BufferedImage[cape.frames()];
            for (int i = 0; i < out.length; i++) out[i] = frame(cape, cape.scale(), i / (double) out.length);
            return out;
        });
    }

    /** All frames stacked top to bottom in one picture: what the game reads (see cape_anim.txt). */
    public static BufferedImage strip(Cape cape) {
        BufferedImage[] f = frames(cape);
        BufferedImage img = new BufferedImage(f[0].getWidth(), f[0].getHeight() * f.length, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        for (int i = 0; i < f.length; i++) g.drawImage(f[i], 0, i * f[0].getHeight(), null);
        g.dispose();
        return img;
    }

    private static BufferedImage frame(Cape cape, int s, double t) {
        BufferedImage img = new BufferedImage(64 * s, 32 * s, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        panel(g, cape, s, t, 1, 1, 10, 16);           // outside (seen from behind)
        Graphics2D inner = (Graphics2D) g.create();
        panel(inner, cape, s, t, 12, 1, 10, 16);      // inside
        inner.setColor(new Color(0, 0, 0, 90));
        inner.fillRect(12 * s, s, 10 * s, 16 * s);
        inner.dispose();
        g.setColor(cape.edge());
        g.fillRect(s, 0, 20 * s, s);                  // top + bottom
        g.fillRect(0, s, s, 16 * s);                  // left side
        g.fillRect(11 * s, s, s, 16 * s);             // right side
        panel(g, cape, s, t, 22, 0, 24, 22);          // elytra wings
        g.dispose();
        return img;
    }

    /** The outside of an animated cape at moment t, for the animated tile in Capes &amp; Skins. */
    public static BufferedImage preview(Cape cape, int width, double t) {
        if (!cape.animated()) return preview(cape, width);
        int height = width * 16 / 10;
        BufferedImage img = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        cape.anim().paint(g, width, height, t);
        g.dispose();
        return img;
    }

    /** The outside of the cape, for previews. */
    public static BufferedImage preview(Cape cape, int width) {
        int height = width * 16 / 10;
        BufferedImage img = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        cape.painter().paint(g, width, height);
        g.dispose();
        return img;
    }

    private static void panel(Graphics2D g, Cape cape, int s, double t, int x, int y, int w, int h) {
        Graphics2D c = (Graphics2D) g.create(x * s, y * s, w * s, h * s);
        c.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        if (cape.animated() && t >= 0) cape.anim().paint(c, w * s, h * s, t);
        else cape.painter().paint(c, w * s, h * s);
        c.dispose();
    }

    /** Preview of a custom cape image: crops the outside panel from a 64x32-layout texture. */
    public static BufferedImage previewCustom(BufferedImage tex, int width) {
        int sx = tex.getWidth() / 64;
        if (sx < 1) return tex;
        BufferedImage front = tex.getSubimage(sx, sx, 10 * sx, 16 * sx);
        BufferedImage out = new BufferedImage(width, width * 16 / 10, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        g.drawImage(front, 0, 0, out.getWidth(), out.getHeight(), null);
        g.dispose();
        return out;
    }
}
