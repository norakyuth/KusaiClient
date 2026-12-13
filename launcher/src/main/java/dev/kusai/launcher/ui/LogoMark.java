package dev.kusai.launcher.ui;

import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;

/** The logo tile with a soft glow and occasional lightning crackle (sidebar). */
public class LogoMark extends JComponent {
    private final BufferedImage logo;
    private final int size, pad;
    private final Lightning lightning = new Lightning(2.5f, 6f, 0.7f);

    public LogoMark(int size) {
        this.size = size;
        this.pad = size / 3;
        this.logo = Logo.image(size);
        Dimension d = new Dimension(size + pad * 2, size + pad * 2);
        setPreferredSize(d);
        setMinimumSize(d);
        setMaximumSize(d);
        setOpaque(false);
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        float t = Aura.time();
        Rectangle area = new Rectangle(pad, pad, size, size);
        lightning.update(t, area);
        float pulse = 0.5f + 0.5f * (float) Math.sin(t * 1.3);
        float glow = 0.5f * pulse + lightning.flash(t);
        for (int i = pad; i > 0; i -= 2) {
            g.setColor(Theme.white((int) (glow * 30 * (1f - (float) i / pad))));
            g.fillRoundRect(pad - i, pad - i, size + i * 2, size + i * 2, size / 4 + i * 2, size / 4 + i * 2);
        }
        lightning.paint(g, t, true);
        g.drawImage(logo, pad, pad, null);
        lightning.paint(g, t, false);
        g.dispose();
    }
}
