package dev.kusai.launcher.cosmetics;

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.util.Random;

/**
 * "Kusai Storm": the Kusai K inside a crackling ring of electricity, storm clouds, branching strikes and
 * charged sparks. Everything is drawn as light, then given a soft glow (bloom).
 * t goes 0..1 and every motion repeats a whole number of times, so the loop has no jump.
 */
final class StormCape {
    private StormCape() {}

    /** deep: background; glow: the light colour; core: the hottest centre of the light. */
    record Palette(Color deep, Color glow, Color core) {}

    /** KusaiClient style: black and white light. */
    static final Palette WHITE = new Palette(new Color(0x0A0A0A), new Color(0xA8A8A8), new Color(0xFFFFFF));

    private static final String[] K = {"XX...XX", "XX..XX.", "XX.XX..", "XXXX...", "XXXX...", "XX.XX..", "XX..XX.", "XX...XX"};

    static void paint(Graphics2D target, int w, int h, double t, Palette pal) {
        double ph = Math.PI * 2 * t;
        int frame = (int) Math.round(t * 40) % 40;      // crackle changes every frame, and the loop repeats exactly
        double cx = w / 2.0, cy = h * 0.40, u = w / 100.0;
        // the big strikes: three per loop
        double strike = 0;
        for (double at : new double[]{0.12, 0.47, 0.80}) strike = Math.max(strike, Math.max(0, 1 - Math.abs(t - at) / 0.03));

        BufferedImage light = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = light.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        clouds(g, w, h, u, t, ph, strike, pal);
        ringArcs(g, cx, cy, u, frame, ph, pal);
        crawlers(g, w, h, cx, cy, u, t, frame, pal);
        strikes(g, w, h, cx, cy, u, t, pal);
        fire(g, w, h, u, t, ph, pal);
        groundArcs(g, w, h, u, frame, ph, pal);
        sparks(g, w, h, cx, cy, u, t, ph, strike, pal);
        if (!CapeLibrary.noLogo()) theK(g, cx, cy, u, ph, strike, frame, pal);
        g.dispose();

        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D o = out.createGraphics();
        o.setPaint(new GradientPaint(0, 0, pal.deep(), 0, h, Color.BLACK));
        o.fillRect(0, 0, w, h);
        float c = (float) (0.08 + 0.05 * Math.sin(ph * 2) + 0.25 * strike);
        o.setPaint(new RadialGradientPaint(new Point2D.Double(cx, cy), (float) (w * 0.8), new float[]{0f, 1f},
                new Color[]{withAlpha(pal.glow(), (int) (255 * Math.min(1, c))), withAlpha(pal.glow(), 0)}));
        o.fillRect(0, 0, w, h);
        o.dispose();
        add(out, blur(light, Math.max(2, w / 20)), 1.1f);
        add(out, blur(light, Math.max(1, w / 60)), 0.9f);
        add(out, light, 1f);
        target.drawImage(out, 0, 0, null);
    }

    /** Dark storm clouds rolling across the top, lit from inside by the strikes. */
    private static void clouds(Graphics2D g, int w, int h, double u, double t, double ph, double strike, Palette pal) {
        Random r = new Random(9);
        for (int i = 0; i < 9; i++) {
            double x = ((r.nextDouble() + t * (r.nextBoolean() ? 1 : -1)) % 1.0 + 1) % 1.0 * w * 1.4 - w * 0.2;
            double y = h * (0.02 + r.nextDouble() * 0.14), rx = w * (0.22 + r.nextDouble() * 0.2), ry = rx * 0.5;
            int a = (int) (16 + 10 * Math.sin(ph + i) + 60 * strike * r.nextDouble());
            g.setPaint(new RadialGradientPaint(new Point2D.Double(x, y), (float) rx, new float[]{0f, 1f},
                    new Color[]{withAlpha(pal.glow(), a), withAlpha(pal.glow(), 0)}));
            g.fill(new Ellipse2D.Double(x - rx, y - ry, rx * 2, ry * 2));
        }
    }

    /** A crackling ring of electricity around the K. */
    private static void ringArcs(Graphics2D g, double cx, double cy, double u, int frame, double ph, Palette pal) {
        Random r = new Random(500 + frame);
        double rad = u * 29;
        int n = 36;
        Path2D ring = new Path2D.Double();
        for (int i = 0; i <= n; i++) {
            double a = Math.PI * 2 * i / n, rr = rad + (r.nextDouble() - 0.5) * u * 3.5;
            double x = cx + Math.cos(a) * rr, y = cy + Math.sin(a) * rr;
            if (i == 0) ring.moveTo(x, y); else ring.lineTo(x, y);
        }
        double f = 0.55 + 0.45 * Math.sin(ph * 4);
        stroke(g, ring, u * 0.55, f, pal);
        // short arcs jumping off the ring
        for (int i = 0; i < 5; i++) {
            double a = r.nextDouble() * Math.PI * 2;
            bolt(g, cx + Math.cos(a) * rad, cy + Math.sin(a) * rad, cx + Math.cos(a) * (rad + u * (6 + r.nextDouble() * 10)),
                    cy + Math.sin(a) * (rad + u * (6 + r.nextDouble() * 10)), u * 4, r, u * 0.5, 0.5 + r.nextDouble() * 0.5, pal);
        }
    }

    /** Arcs crawling out from the K toward the edges of the cape. */
    private static void crawlers(Graphics2D g, int w, int h, double cx, double cy, double u, double t, int frame, Palette pal) {
        for (int i = 0; i < 6; i++) {
            double life = (t * 5 + i / 6.0) % 1.0;      // each crawler grows out, then fades
            if (life > 0.5) continue;
            Random r = new Random(900 + i * 31 + (int) Math.floor(t * 5 + i / 6.0) * 7);
            double a = r.nextDouble() * Math.PI * 2;
            double len = u * (30 + r.nextDouble() * 40) * Math.min(1, life * 4);
            double fade = life < 0.25 ? 1 : 1 - (life - 0.25) / 0.25;
            Random jitter = new Random(1200 + frame * 7 + i);
            bolt(g, cx + Math.cos(a) * u * 29, cy + Math.sin(a) * u * 29, cx + Math.cos(a) * (u * 29 + len), cy + Math.sin(a) * (u * 29 + len),
                    u * 7, jitter, u * 0.6, fade, pal);
        }
    }

    /** The big branching strikes: from the clouds down into the K, then splitting down to the bottom. */
    private static void strikes(Graphics2D g, int w, int h, double cx, double cy, double u, double t, Palette pal) {
        double[] times = {0.12, 0.47, 0.80};
        for (int s = 0; s < times.length; s++) {
            double f = Math.max(0, 1 - Math.abs(t - times[s]) / 0.03);
            if (f <= 0) continue;
            Random r = new Random(77 + s * 1000);
            double sx = w * (0.15 + r.nextDouble() * 0.7);
            g.setColor(withAlpha(pal.core(), (int) (12 * f)));
            g.fillRect(0, 0, w, h);
            bolt(g, sx, -u * 2, cx, cy - u * 18, w * 0.25, r, u * 1.1, f, pal);
            for (int b = 0; b < 3; b++) { // splits below the K
                double ex = w * (0.1 + 0.4 * b + (r.nextDouble() - 0.5) * 0.15);
                bolt(g, cx + (b - 1) * u * 8, cy + u * 18, ex, h * (0.85 + r.nextDouble() * 0.15), w * 0.22, r, u * (b == 1 ? 0.9 : 0.6), f, pal);
            }
            for (int b = 0; b < 3; b++) { // little side branches off the top bolt
                double by = h * (0.05 + r.nextDouble() * 0.15), bx = sx + (cx - sx) * (by / (cy - u * 18));
                bolt(g, bx, by, bx + (r.nextBoolean() ? 1 : -1) * w * (0.15 + r.nextDouble() * 0.15), by + h * 0.08, u * 6, r, u * 0.5, f * 0.8, pal);
            }
        }
    }

    /** White fire: see-through tongues with bright wispy edges, swaying and flickering up from the bottom. */
    private static void fire(Graphics2D g, int w, int h, double u, double t, double ph, Palette pal) {
        int tongues = 12;
        for (int pass = 1; pass <= 2; pass++) {
            Random rnd = new Random(11);
            for (int i = 0; i < tongues; i++) {
                double bx = w * (i + 0.5) / tongues + (rnd.nextDouble() - 0.5) * u * 4;
                int speed = 1 + rnd.nextInt(2);
                double phase = rnd.nextDouble() * Math.PI * 2;
                double height = h * (0.14 + rnd.nextDouble() * 0.16) * (0.8 + 0.2 * Math.sin(ph * speed * 2 + phase));
                double width = u * (5 + rnd.nextDouble() * 4), sway = u * (3 + rnd.nextDouble() * 3);
                double wf = pass == 1 ? 1.0 : 0.4, hf = pass == 1 ? 1.0 : 0.65;
                int n = 14;
                double[] lx = new double[n + 1], rx = new double[n + 1], yy = new double[n + 1];
                for (int s = 0; s <= n; s++) {
                    double k = s / (double) n;
                    double x = bx + Math.sin(Math.PI * 2 * (k * 1.3 - t * speed) + phase) * sway * k;
                    double half = width * wf * Math.pow(1 - k, 0.8) * (0.85 + 0.15 * Math.sin(ph * 3 + k * 9 + i));
                    lx[s] = x - half; rx[s] = x + half; yy[s] = h + u * 2 - k * height * hf;
                }
                Path2D body = new Path2D.Double(), le = new Path2D.Double(), re = new Path2D.Double(), mid = new Path2D.Double();
                body.moveTo(lx[0], yy[0]); le.moveTo(lx[0], yy[0]); re.moveTo(rx[0], yy[0]); mid.moveTo((lx[0] + rx[0]) / 2, yy[0]);
                for (int s = 1; s <= n; s++) { body.lineTo(lx[s], yy[s]); le.lineTo(lx[s], yy[s]); re.lineTo(rx[s], yy[s]); mid.lineTo((lx[s] + rx[s]) / 2, yy[s]); }
                for (int s = n; s >= 0; s--) body.lineTo(rx[s], yy[s]);
                body.closePath();
                g.setStroke(new BasicStroke((float) Math.max(0.8, u * 0.7), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                if (pass == 1) {
                    g.setPaint(new GradientPaint(0, (float) (h - height), withAlpha(pal.glow(), 0), 0, h, withAlpha(pal.glow(), 70)));
                    g.fill(body);
                    g.setPaint(new GradientPaint(0, (float) (h - height), withAlpha(pal.core(), 0), 0, h, withAlpha(pal.core(), 200)));
                    g.draw(le);
                    g.draw(re);
                } else {
                    g.setPaint(new GradientPaint(0, (float) (h - height * hf), withAlpha(pal.core(), 0), 0, h, withAlpha(pal.core(), 170)));
                    g.draw(mid);
                }
            }
        }
        // embers breaking off the flames and rising
        Random wr = new Random(23);
        for (int i = 0; i < 7; i++) {
            double x = wr.nextDouble() * w, p = (wr.nextDouble() + t * (1 + wr.nextInt(2))) % 1.0;
            double y = h * (0.98 - p * 0.38), sz = u * (2.6 - p * 1.8);
            g.setColor(withAlpha(pal.core(), (int) (210 * Math.sin(Math.PI * p))));
            g.fill(new Ellipse2D.Double(x + Math.sin(ph + i) * u * 3 - sz / 2, y - sz, sz, sz * 2));
        }
    }

    /** Small arcs dancing along the bottom edge, like the cape is charged. */
    private static void groundArcs(Graphics2D g, int w, int h, double u, int frame, double ph, Palette pal) {
        Random r = new Random(3000 + frame);
        g.setPaint(new GradientPaint(0, (float) (h * 0.80), withAlpha(pal.glow(), 0), 0, h, withAlpha(pal.glow(), (int) (28 + 16 * Math.sin(ph * 3)))));
        g.fillRect(0, (int) (h * 0.8), w, h);
        for (int i = 0; i < 6; i++) {
            double x1 = r.nextDouble() * w, x2 = x1 + (r.nextDouble() - 0.5) * w * 0.5;
            double y1 = h - u * (1 + r.nextDouble() * 4), y2 = h - u * (8 + r.nextDouble() * 20);
            bolt(g, x1, y1, x2, y2, u * 6, r, u * 0.45, 0.3 + r.nextDouble() * 0.5, pal);
        }
    }

    /** Sparks rising all the time, plus a burst out of the K at each strike. */
    private static void sparks(Graphics2D g, int w, int h, double cx, double cy, double u, double t, double ph, double strike, Palette pal) {
        Random r = new Random(77);
        for (int i = 0; i < 34; i++) {
            double x0 = r.nextDouble() * w, p0 = r.nextDouble();
            int speed = 1 + r.nextInt(2);
            double p = (p0 + t * speed) % 1.0;
            double x = x0 + Math.sin(ph * speed + i) * u * 4;
            double y = h * (1.0 - p * 1.0);
            double b = Math.sin(Math.PI * p) * (0.5 + 0.5 * Math.sin(ph * 4 + i * 2.1));
            double s = Math.max(1, u * (0.7 + r.nextDouble()));
            g.setColor(withAlpha(pal.core(), (int) (255 * Math.max(0, b))));
            g.fill(new Rectangle2D.Double(x - s / 2, y - s / 2, s, s));
        }
        if (strike > 0) {
            Random br = new Random(4242);
            for (int i = 0; i < 24; i++) {
                double a = br.nextDouble() * Math.PI * 2, d = u * (14 + (1 - strike) * 40 * (0.5 + br.nextDouble()));
                double s = Math.max(1, u * 1.2);
                g.setColor(withAlpha(pal.core(), (int) (255 * strike)));
                g.fill(new Rectangle2D.Double(cx + Math.cos(a) * d - s / 2, cy + Math.sin(a) * d - s / 2, s, s));
            }
        }
    }

    /** The Kusai K as glowing light: light runs down its rows, it pulses, and jolts when lightning hits. */
    private static void theK(Graphics2D g, double cx, double cy, double u, double ph, double strike, int frame, Palette pal) {
        double px = u * 4.2;
        double scale = 1 + 0.04 * Math.sin(ph * 2) + 0.15 * strike;
        Random shake = new Random(frame * 13L);
        double jx = strike > 0.2 ? (shake.nextDouble() - 0.5) * u * 4 * strike : 0, jy = strike > 0.2 ? (shake.nextDouble() - 0.5) * u * 4 * strike : 0;
        Graphics2D k = (Graphics2D) g.create();
        k.translate(cx + jx, cy + jy);
        k.scale(scale, scale);
        k.translate(-cx, -cy);
        double x0 = cx - 3.5 * px, y0 = cy - 4 * px;
        for (int r = 0; r < K.length; r++) for (int c = 0; c < 7; c++) {
            if (K[r].charAt(c) != 'X') continue;
            double rowLight = Math.max(0, Math.cos(Math.PI * 2 * (r / 8.0) - ph * 2));
            float b = (float) Math.min(1, 0.55 + 0.45 * Math.pow(rowLight, 2) + strike);
            k.setColor(mix(pal.glow(), pal.core(), b));
            k.fill(new Rectangle2D.Double(x0 + c * px, y0 + r * px, px * 0.88, px * 0.88));
        }
        k.dispose();
    }

    private static void stroke(Graphics2D g, Shape p, double width, double fade, Palette pal) {
        g.setStroke(new BasicStroke((float) (width * 3), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(withAlpha(pal.glow(), (int) (100 * fade)));
        g.draw(p);
        g.setStroke(new BasicStroke((float) Math.max(0.7, width), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(withAlpha(pal.core(), (int) (255 * fade)));
        g.draw(p);
    }

    private static void bolt(Graphics2D g, double x1, double y1, double x2, double y2, double rough, Random r, double width, double fade, Palette pal) {
        int n = 10;
        Path2D p = new Path2D.Double();
        p.moveTo(x1, y1);
        double dx = x2 - x1, dy = y2 - y1, len = Math.max(1e-6, Math.hypot(dx, dy));
        for (int i = 1; i < n; i++) {
            double k = i / (double) n, off = (r.nextDouble() - 0.5) * rough;
            p.lineTo(x1 + dx * k - dy / len * off, y1 + dy * k + dx / len * off);
        }
        p.lineTo(x2, y2);
        stroke(g, p, width, fade, pal);
    }

    // ---------------------------------------------------------------- glow helpers

    /** A soft blur: shrink the picture and blow it back up with smoothing (twice). */
    private static BufferedImage blur(BufferedImage src, int amount) {
        int w = src.getWidth(), h = src.getHeight();
        int sw = Math.max(1, w / amount), sh = Math.max(1, h / amount);
        BufferedImage small = scale(scale(src, Math.max(1, sw * 2), Math.max(1, sh * 2)), sw, sh);
        return scale(scale(small, Math.max(1, sw * 2), Math.max(1, sh * 2)), w, h);
    }

    private static BufferedImage scale(BufferedImage src, int w, int h) {
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.drawImage(src, 0, 0, w, h, null);
        g.dispose();
        return out;
    }

    /** Adds light on top (like real glowing light: colours add up toward white). */
    private static void add(BufferedImage dst, BufferedImage light, float strength) {
        int w = dst.getWidth(), h = dst.getHeight();
        int[] d = dst.getRGB(0, 0, w, h, null, 0, w), l = light.getRGB(0, 0, w, h, null, 0, w);
        for (int i = 0; i < d.length; i++) {
            int a = l[i] >>> 24;
            if (a == 0) continue;
            float k = a / 255f * strength;
            int r = Math.min(255, ((d[i] >> 16) & 255) + (int) (((l[i] >> 16) & 255) * k));
            int gg = Math.min(255, ((d[i] >> 8) & 255) + (int) (((l[i] >> 8) & 255) * k));
            int b = Math.min(255, (d[i] & 255) + (int) ((l[i] & 255) * k));
            d[i] = 0xFF000000 | (r << 16) | (gg << 8) | b;
        }
        dst.setRGB(0, 0, w, h, d, 0, w);
    }

    private static Color withAlpha(Color c, int a) {
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), Math.max(0, Math.min(255, a)));
    }

    private static Color mix(Color a, Color b, float k) {
        k = Math.max(0, Math.min(1, k));
        return new Color((int) (a.getRed() + (b.getRed() - a.getRed()) * k), (int) (a.getGreen() + (b.getGreen() - a.getGreen()) * k),
                (int) (a.getBlue() + (b.getBlue() - a.getBlue()) * k));
    }
}
