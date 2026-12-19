package dev.kusai.launcher.ui;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.*;

/** Small vector icons drawn in code (no image files needed). */
public final class Icons {
    private Icons() {}

    public static Icon of(String kind, int size, Color color) {
        return new Icon() {
            public int getIconWidth() { return size; }
            public int getIconHeight() { return size; }
            public void paintIcon(Component c, Graphics g0, int x, int y) {
                Graphics2D g = (Graphics2D) g0.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.translate(x, y);
                g.scale(size / 24.0, size / 24.0);
                g.setColor(color);
                g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                switch (kind) {
                    case "play" -> g.fill(poly(7, 4, 20, 12, 7, 20));
                    case "versions" -> {
                        g.draw(poly(12, 3, 21, 8, 12, 13, 3, 8));
                        g.draw(new Path2D.Double() {{ moveTo(3, 12); lineTo(12, 17); lineTo(21, 12); }});
                        g.draw(new Path2D.Double() {{ moveTo(3, 16); lineTo(12, 21); lineTo(21, 16); }});
                    }
                    case "content" -> {
                        g.draw(new RoundRectangle2D.Double(3, 3, 8, 8, 2, 2));
                        g.draw(new RoundRectangle2D.Double(13, 3, 8, 8, 2, 2));
                        g.draw(new RoundRectangle2D.Double(3, 13, 8, 8, 2, 2));
                        g.draw(new Ellipse2D.Double(13, 13, 8, 8));
                    }
                    case "cosmetics" -> {
                        Path2D p = new Path2D.Double();
                        p.moveTo(6, 3); p.lineTo(18, 3); p.lineTo(20, 21); p.lineTo(12, 18); p.lineTo(4, 21); p.closePath();
                        g.draw(p);
                    }
                    case "accounts" -> {
                        g.draw(new Ellipse2D.Double(8, 3, 8, 8));
                        g.draw(new Arc2D.Double(4, 13, 16, 14, 0, 180, Arc2D.OPEN));
                    }
                    case "servers" -> {
                        g.draw(new RoundRectangle2D.Double(3, 4, 18, 7, 2, 2));
                        g.draw(new RoundRectangle2D.Double(3, 13, 18, 7, 2, 2));
                        g.fill(new Ellipse2D.Double(6, 6.5, 2, 2));
                        g.fill(new Ellipse2D.Double(6, 15.5, 2, 2));
                    }
                    case "settings" -> {
                        g.draw(new Ellipse2D.Double(8.5, 8.5, 7, 7));
                        for (int i = 0; i < 8; i++) {
                            double a = Math.PI / 4 * i;
                            g.draw(new Line2D.Double(12 + Math.cos(a) * 6.5, 12 + Math.sin(a) * 6.5, 12 + Math.cos(a) * 9.5, 12 + Math.sin(a) * 9.5));
                        }
                    }
                    case "folder" -> g.draw(poly(3, 6, 10, 6, 12, 8, 21, 8, 21, 19, 3, 19));
                    case "plus" -> { g.draw(new Line2D.Double(12, 5, 12, 19)); g.draw(new Line2D.Double(5, 12, 19, 12)); }
                    case "trash" -> {
                        g.draw(new Line2D.Double(4, 6, 20, 6));
                        g.draw(poly(6, 6, 7, 21, 17, 21, 18, 6));
                        g.draw(new Line2D.Double(10, 3, 14, 3));
                    }
                    case "download" -> {
                        g.draw(new Line2D.Double(12, 3, 12, 15));
                        g.draw(new Path2D.Double() {{ moveTo(7, 10); lineTo(12, 15); lineTo(17, 10); }});
                        g.draw(new Line2D.Double(4, 20, 20, 20));
                    }
                    case "packs" -> {
                        g.draw(new RoundRectangle2D.Double(4, 4, 16, 16, 3, 3));
                        g.draw(new Line2D.Double(4, 10, 20, 10));
                        g.draw(new Line2D.Double(12, 10, 12, 20));
                        g.fill(new Rectangle2D.Double(6.5, 12.5, 3, 3));
                        g.fill(new Rectangle2D.Double(14.5, 15, 3, 3));
                    }
                    case "kusaipacks" -> {
                        g.draw(new RoundRectangle2D.Double(3, 3, 18, 18, 4, 4));
                        g.fill(poly(13, 5, 7, 13, 11, 13, 10, 19, 17, 10, 13, 10, 14, 5));
                    }
                    case "news" -> {
                        g.draw(poly(3, 10, 8, 10, 18, 4, 18, 20, 8, 14, 3, 14));
                        g.draw(new Line2D.Double(8, 14, 10, 20));
                        g.draw(new Arc2D.Double(17, 8, 5, 8, -70, 140, Arc2D.OPEN));
                    }
                    case "lock" -> {
                        g.draw(new RoundRectangle2D.Double(5, 11, 14, 10, 3, 3));
                        g.draw(new Arc2D.Double(8, 4, 8, 12, 0, 180, Arc2D.OPEN));
                        g.draw(new Line2D.Double(8, 10, 8, 11));
                        g.draw(new Line2D.Double(16, 10, 16, 11));
                        g.fill(new Ellipse2D.Double(10.5, 14.5, 3, 3));
                    }
                    case "stop" -> g.fill(new RoundRectangle2D.Double(6, 6, 12, 12, 3, 3));
                    default -> g.fill(new Ellipse2D.Double(8, 8, 8, 8));
                }
                g.dispose();
            }
        };
    }

    private static Polygon poly(int... pts) {
        Polygon p = new Polygon();
        for (int i = 0; i + 1 < pts.length; i += 2) p.addPoint(pts[i], pts[i + 1]);
        return p;
    }
}
