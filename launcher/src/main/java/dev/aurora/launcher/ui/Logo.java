package dev.aurora.launcher.ui;

import java.awt.*;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;

/** The Aurora mark: a rounded square with two light ribbons. */
public final class Logo {
    private Logo() {}

    public static BufferedImage image(int size) {
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setPaint(new GradientPaint(0, 0, Theme.ACCENT, size, size, Theme.ACCENT_2));
        g.fillRoundRect(0, 0, size, size, size / 3, size / 3);
        g.setColor(new Color(255, 255, 255, 230));
        g.setStroke(new BasicStroke(size / 9f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        Path2D a = new Path2D.Float();
        a.moveTo(size * 0.22, size * 0.72);
        a.curveTo(size * 0.38, size * 0.2, size * 0.62, size * 0.2, size * 0.78, size * 0.72);
        g.draw(a);
        g.setColor(new Color(255, 255, 255, 140));
        Path2D b = new Path2D.Float();
        b.moveTo(size * 0.34, size * 0.72);
        b.curveTo(size * 0.44, size * 0.45, size * 0.56, size * 0.45, size * 0.66, size * 0.72);
        g.draw(b);
        g.dispose();
        return img;
    }
}
