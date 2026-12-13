package dev.kusai.launcher.ui;

import java.awt.*;
import java.awt.geom.Path2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Crackling white and dark lightning bolts that strike at random moments. */
public class Lightning {
    private final Random rnd = new Random();
    private final float minGap, maxGap;
    private final float scale;
    private final List<Bolt> bolts = new ArrayList<>();
    private float nextStrike, strikeTime = -10;
    private Runnable onStrike;

    /** Called on the UI thread each time a new strike begins (e.g. to play thunder). */
    public Lightning onStrike(Runnable r) { this.onStrike = r; return this; }

    private record Bolt(Path2D path, List<Path2D> branches, boolean dark, float width) {}

    public Lightning(float minGap, float maxGap, float scale) {
        this.minGap = minGap;
        this.maxGap = maxGap;
        this.scale = scale;
        nextStrike = 0.3f + rnd.nextFloat();
    }

    /** 0..1: how bright the current flash is (use it to light up the letters). */
    public float flash(float t) {
        float age = t - strikeTime;
        if (age < 0 || age > 0.35f) return 0;
        float f = 1f - age / 0.35f;
        // a quick double flicker
        return age < 0.06f || (age > 0.1f && age < 0.16f) ? f : f * 0.35f;
    }

    public void update(float t, Rectangle area) {
        if (t >= nextStrike) {
            strikeTime = t;
            nextStrike = t + minGap + rnd.nextFloat() * (maxGap - minGap);
            bolts.clear();
            int n = 1 + rnd.nextInt(3);
            for (int i = 0; i < n; i++) bolts.add(makeBolt(area, i % 2 == 1));
            if (onStrike != null) onStrike.run();
        }
    }

    private Bolt makeBolt(Rectangle a, boolean dark) {
        // from above/side of the text down through it
        float x1 = a.x + rnd.nextFloat() * a.width, y1 = a.y - a.height * 0.25f;
        float x2 = a.x + rnd.nextFloat() * a.width, y2 = a.y + a.height * (0.8f + rnd.nextFloat() * 0.5f);
        if (rnd.nextBoolean()) { // sometimes a horizontal strike across the letters
            x1 = a.x - a.width * 0.05f; y1 = a.y + rnd.nextFloat() * a.height;
            x2 = a.x + a.width * 1.05f; y2 = a.y + rnd.nextFloat() * a.height;
        }
        float rough = Math.max(a.width, a.height) * 0.12f;
        Path2D main = jagged(x1, y1, x2, y2, rough, 6);
        List<Path2D> branches = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            float bx = x1 + (x2 - x1) * (0.3f + rnd.nextFloat() * 0.4f), by = y1 + (y2 - y1) * (0.3f + rnd.nextFloat() * 0.4f);
            float ex = bx + (rnd.nextFloat() - 0.5f) * a.width * 0.4f, ey = by + rnd.nextFloat() * a.height * 0.5f;
            branches.add(jagged(bx, by, ex, ey, rough * 0.5f, 4));
        }
        return new Bolt(main, branches, dark, (1.4f + rnd.nextFloat()) * scale);
    }

    private Path2D jagged(float x1, float y1, float x2, float y2, float rough, int depth) {
        List<float[]> pts = new ArrayList<>();
        pts.add(new float[]{x1, y1});
        pts.add(new float[]{x2, y2});
        for (int d = 0; d < depth; d++) {
            List<float[]> next = new ArrayList<>();
            for (int i = 0; i < pts.size() - 1; i++) {
                float[] p = pts.get(i), q = pts.get(i + 1);
                next.add(p);
                float mx = (p[0] + q[0]) / 2, my = (p[1] + q[1]) / 2;
                float dx = q[0] - p[0], dy = q[1] - p[1];
                float len = (float) Math.hypot(dx, dy);
                float off = (rnd.nextFloat() - 0.5f) * rough;
                if (len > 0) { mx += -dy / len * off; my += dx / len * off; }
                next.add(new float[]{mx, my});
            }
            next.add(pts.get(pts.size() - 1));
            pts = next;
            rough *= 0.55f;
        }
        Path2D path = new Path2D.Float();
        path.moveTo(pts.get(0)[0], pts.get(0)[1]);
        for (int i = 1; i < pts.size(); i++) path.lineTo(pts.get(i)[0], pts.get(i)[1]);
        return path;
    }

    /** Paint bolts; {@code darkOnly}/{@code whiteOnly} let callers layer them behind/in front of text. */
    public void paint(Graphics2D g, float t, boolean dark) {
        float f = flash(t);
        if (f <= 0) return;
        Stroke old = g.getStroke();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        for (Bolt b : bolts) {
            if (b.dark() != dark) continue;
            for (int layer = 0; layer < 3; layer++) {
                float w = b.width() * (layer == 0 ? 7f : layer == 1 ? 3f : 1f);
                Color c = dark
                        ? (layer < 2 ? Theme.white((int) (f * (layer == 0 ? 40 : 110))) : new Color(10, 10, 10, (int) (255 * Math.min(1, f * 1.5f))))
                        : Theme.white((int) (f * (layer == 0 ? 50 : layer == 1 ? 120 : 255)));
                g.setColor(c);
                g.setStroke(new BasicStroke(w, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.draw(b.path());
                g.setStroke(new BasicStroke(w * 0.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                for (Path2D br : b.branches()) g.draw(br);
            }
        }
        g.setStroke(old);
    }
}
