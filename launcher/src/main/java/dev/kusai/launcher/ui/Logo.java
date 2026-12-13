package dev.kusai.launcher.ui;

import java.awt.*;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;

/** The Kusai mark: a "K" on a gradient rounded square. */
public final class Logo {
    private Logo() {}

    public static BufferedImage image(int size) {
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setPaint(new GradientPaint(0, 0, Theme.ACCENT, size, size, Theme.ACCENT_2));
        g.fillRoundRect(0, 0, size, size, size / 3, size / 3);
        // Stylized "K"
        g.setColor(Color.WHITE);
        g.setStroke(new BasicStroke(size / 7.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new java.awt.geom.Line2D.Float(size * 0.33f, size * 0.24f, size * 0.33f, size * 0.76f));
        Path2D k = new Path2D.Float();
        k.moveTo(size * 0.70, size * 0.24);
        k.lineTo(size * 0.40, size * 0.52);
        k.lineTo(size * 0.72, size * 0.76);
        g.draw(k);
        g.dispose();
        return img;
    }
}
