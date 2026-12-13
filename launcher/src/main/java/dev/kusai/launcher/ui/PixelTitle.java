package dev.kusai.launcher.ui;

import javax.swing.*;
import java.awt.*;
import java.util.Random;

/** Blocky 3D pixel lettering with stone shading and optional crackling lightning. */
public class PixelTitle extends JComponent {
    private final boolean[][] grid;
    private final int px, gap;
    private final Lightning lightning;
    private final float[][] noise;
    private final int margin;

    public PixelTitle(String text, int px, int gap, boolean withLightning) {
        this.grid = PixelFont.render(text, gap);
        this.px = px;
        this.gap = gap;
        this.lightning = withLightning ? new Lightning(1.2f, 4.0f, Math.max(0.6f, px / 6f)).onStrike(() -> Thunder.strike(0.5f + (float) Math.random() * 0.5f)) : null;
        this.margin = withLightning ? px * 3 : Math.max(2, px / 2);
        Random r = new Random(text.hashCode());
        noise = new float[grid.length][grid[0].length];
        for (float[] row : noise) for (int i = 0; i < row.length; i++) row[i] = r.nextFloat();
        int depth = depth();
        setPreferredSize(new Dimension(grid[0].length * px + depth + margin * 2, grid.length * px + depth + margin * 2));
        setMinimumSize(getPreferredSize());
        setMaximumSize(getPreferredSize());
        setOpaque(false);
    }

    private int depth() { return Math.max(2, px / 3); }

    private boolean on(int r, int c) {
        return r >= 0 && c >= 0 && r < grid.length && c < grid[0].length && grid[r][c];
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        float t = Aura.time();
        int ox = margin, oy = margin;
        int rows = grid.length, cols = grid[0].length;
        Rectangle area = new Rectangle(ox, oy, cols * px, rows * px);
        float flash = 0;
        if (lightning != null) {
            lightning.update(t, area);
            flash = lightning.flash(t);
            lightning.paint(g, t, true); // dark bolts behind the letters
        }
        int depth = depth();
        int outline = Math.max(1, px / 4);

        // black outline
        g.setColor(Color.BLACK);
        for (int r = 0; r < rows; r++) for (int c = 0; c < cols; c++)
            if (grid[r][c]) g.fillRect(ox + c * px - outline, oy + r * px - outline, px + outline * 2 + depth, px + outline * 2 + depth);
        // 3D extrusion (down-right)
        for (int d = depth; d >= 1; d--) {
            int shade = 34 + (depth - d) * 30 / depth;
            g.setColor(new Color(shade, shade, shade));
            for (int r = 0; r < rows; r++) for (int c = 0; c < cols; c++)
                if (grid[r][c]) g.fillRect(ox + c * px + d, oy + r * px + d, px, px);
        }
        // stone face: white at the top fading to grey, slight per-block texture, chiselled edges
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                if (!grid[r][c]) continue;
                int x = ox + c * px, y = oy + r * px;
                float v = 1f - (float) r / rows * 0.38f;           // vertical light
                v -= noise[r][c] * 0.07f;                          // block texture
                v = Math.min(1f, v + flash * 0.4f);
                int base = (int) (255 * Math.max(0.35f, v));
                g.setColor(new Color(base, base, base));
                g.fillRect(x, y, px, px);
                if (px >= 4) {
                    int e = Math.max(1, px / 6);
                    if (!on(r - 1, c)) { g.setColor(Color.WHITE); g.fillRect(x, y, px, e); }
                    if (!on(r, c - 1)) { g.setColor(new Color(255, 255, 255, 200)); g.fillRect(x, y, e, px); }
                    if (!on(r + 1, c)) { int s = Math.max(0, base - 70); g.setColor(new Color(s, s, s)); g.fillRect(x, y + px - e, px, e); }
                    if (!on(r, c + 1)) { int s = Math.max(0, base - 45); g.setColor(new Color(s, s, s)); g.fillRect(x + px - e, y, e, px); }
                    // inner speckle for a block-like texture
                    if (noise[r][c] > 0.72f && px >= 8) {
                        int s = Math.max(0, base - 28);
                        g.setColor(new Color(s, s, s));
                        g.fillRect(x + px / 3, y + px / 3, px / 4, px / 4);
                    }
                }
            }
        }
        if (lightning != null) lightning.paint(g, t, false); // white bolts in front
        g.dispose();
    }
}
