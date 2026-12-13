package dev.aurora.launcher.cosmetics;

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
    public record Cape(String id, String name, Color edge, Painter painter) {}

    public static final Map<String, Cape> CAPES = new LinkedHashMap<>();

    static {
        add("aurora", "Aurora", new Color(0x3B1F7A), (g, w, h) -> {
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
        CAPES.put(id, new Cape(id, name, edge, p));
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

    /** Full cape texture (cape + elytra areas) in Minecraft's 64x32 layout, at 4x resolution. */
    public static BufferedImage texture(Cape cape) {
        BufferedImage img = new BufferedImage(64 * S, 32 * S, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        panel(g, cape, 1, 1, 10, 16);                 // outside (seen from behind)
        Graphics2D inner = (Graphics2D) g.create();
        panel(inner, cape, 12, 1, 10, 16);            // inside
        inner.setColor(new Color(0, 0, 0, 90));
        inner.fillRect(12 * S, S, 10 * S, 16 * S);
        inner.dispose();
        g.setColor(cape.edge());
        g.fillRect(S, 0, 20 * S, S);                  // top + bottom
        g.fillRect(0, S, S, 16 * S);                  // left side
        g.fillRect(11 * S, S, S, 16 * S);             // right side
        panel(g, cape, 22, 0, 24, 22);                // elytra wings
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

    private static void panel(Graphics2D g, Cape cape, int x, int y, int w, int h) {
        Graphics2D c = (Graphics2D) g.create(x * S, y * S, w * S, h * S);
        c.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        cape.painter().paint(c, w * S, h * S);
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
