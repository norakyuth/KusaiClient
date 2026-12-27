package dev.kusai.launcher.ui;

import java.awt.*;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;

/** The Kusai mark: a chiselled pixel "K" with a lightning bolt on a black tile. */
public final class Logo {
    private Logo() {}

    public static BufferedImage image(int size) {
        return image(size, true);
    }

    /** tile=false draws only the K and the bolt, on a see-through background (for the animated cape). */
    public static BufferedImage image(int size, boolean tile) {
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        int arc = Math.max(4, size / 4);
        if (tile) {
            g.setPaint(new GradientPaint(0, 0, new Color(0x2A2A2A), 0, size, new Color(0x050505)));
            g.fillRoundRect(0, 0, size, size, arc, arc);
            g.setColor(new Color(255, 255, 255, 70));
            g.setStroke(new BasicStroke(Math.max(1f, size / 40f)));
            g.drawRoundRect(0, 0, size - 1, size - 1, arc, arc);
        }

        // lightning bolt behind the K
        Path2D bolt = new Path2D.Float();
        bolt.moveTo(size * 0.70, size * 0.04);
        bolt.lineTo(size * 0.50, size * 0.50);
        bolt.lineTo(size * 0.66, size * 0.50);
        bolt.lineTo(size * 0.48, size * 0.97);
        bolt.lineTo(size * 0.90, size * 0.40);
        bolt.lineTo(size * 0.72, size * 0.40);
        bolt.lineTo(size * 0.88, size * 0.04);
        bolt.closePath();
        g.setColor(new Color(255, 255, 255, 60));
        g.setStroke(new BasicStroke(size / 12f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(bolt);
        g.setColor(new Color(0x9A9A9A));
        g.fill(bolt);

        // chunky pixel K, 7x8 grid
        String[] rows = {"XX...XX", "XX..XX.", "XX.XX..", "XXXX...", "XXXX...", "XX.XX..", "XX..XX.", "XX...XX"};
        int gw = 7, gh = rows.length;
        int px = Math.max(1, (int) (size * 0.66 / gh));
        int depth = Math.max(1, px / 3), outline = Math.max(1, px / 3);
        int ox = (size - gw * px - depth) / 2, oy = (size - gh * px - depth) / 2;
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
        g.setColor(Color.BLACK);
        for (int r = 0; r < gh; r++) for (int c = 0; c < gw; c++)
            if (rows[r].charAt(c) == 'X') g.fillRect(ox + c * px - outline, oy + r * px - outline, px + outline * 2 + depth, px + outline * 2 + depth);
        g.setColor(new Color(0x404040));
        for (int r = 0; r < gh; r++) for (int c = 0; c < gw; c++)
            if (rows[r].charAt(c) == 'X') g.fillRect(ox + c * px + depth, oy + r * px + depth, px, px);
        for (int r = 0; r < gh; r++) for (int c = 0; c < gw; c++) {
            if (rows[r].charAt(c) != 'X') continue;
            int v = 255 - r * 10;
            g.setColor(new Color(v, v, v));
            g.fillRect(ox + c * px, oy + r * px, px, px);
            if (px >= 3 && (r == 0 || rows[r - 1].charAt(c) != 'X')) { g.setColor(Color.WHITE); g.fillRect(ox + c * px, oy + r * px, px, Math.max(1, px / 4)); }
        }
        g.dispose();
        return img;
    }
}
