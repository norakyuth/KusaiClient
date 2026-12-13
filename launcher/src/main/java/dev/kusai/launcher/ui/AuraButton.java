package dev.kusai.launcher.ui;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;

/** The PLAY button: solid white with a pulsing aura glow around it. */
public class AuraButton extends JButton {
    private static final int GLOW = 16;
    private boolean hover;

    public AuraButton(String text) {
        super(text);
        setOpaque(false);
        setContentAreaFilled(false);
        setBorderPainted(false);
        setFocusPainted(false);
        setFont(Theme.font(Font.BOLD, 20f));
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setPreferredSize(new Dimension(230 + GLOW * 2, 60 + GLOW * 2));
        setMinimumSize(getPreferredSize());
        addMouseListener(new MouseAdapter() {
            @Override public void mouseEntered(MouseEvent e) { hover = true; }
            @Override public void mouseExited(MouseEvent e) { hover = false; }
        });
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        int w = getWidth(), h = getHeight();
        float t = Aura.time();
        float pulse = 0.5f + 0.5f * (float) Math.sin(t * 2.2);
        boolean on = isEnabled();
        boolean pressed = getModel().isPressed();
        float inset = pressed ? GLOW + 2 : GLOW;
        float bx = inset, by = inset, bw = w - inset * 2, bh = h - inset * 2;
        float arc = bh;

        // aura glow
        if (on) {
            float strength = (hover ? 1.4f : 1f) * (0.6f + 0.4f * pulse);
            for (int i = GLOW; i > 0; i -= 2) {
                int a = (int) (strength * 26 * (1f - (float) i / GLOW));
                g.setColor(Theme.white(a));
                g.fill(new RoundRectangle2D.Float(bx - i, by - i, bw + i * 2, bh + i * 2, arc + i * 2, arc + i * 2));
            }
        }
        // body
        g.setColor(on ? Color.WHITE : new Color(0x3A3A3A));
        g.fill(new RoundRectangle2D.Float(bx, by, bw, bh, arc, arc));
        if (!on) {
            // moving shimmer while launching
            float sx = bx + (float) ((t * 0.8) % 1.0) * (bw + 80) - 80;
            Shape old = g.getClip();
            g.clip(new RoundRectangle2D.Float(bx, by, bw, bh, arc, arc));
            g.setPaint(new GradientPaint(sx, 0, Theme.white(0), sx + 40, 0, Theme.white(90), true));
            g.fillRect((int) sx, (int) by, 80, (int) bh);
            g.setClip(old);
        }
        // icon + text
        g.setFont(getFont());
        FontMetrics fm = g.getFontMetrics();
        String text = getText();
        int icon = on ? 18 : 0, gap = on ? 10 : 0;
        int total = icon + gap + fm.stringWidth(text);
        int x = (int) (bx + (bw - total) / 2), cy = (int) (by + bh / 2);
        Color fg = on ? Color.BLACK : Theme.TEXT;
        g.setColor(fg);
        if (on) {
            Polygon tri = new Polygon(new int[]{x + 2, x + 16, x + 2}, new int[]{cy - 8, cy, cy + 8}, 3);
            g.fill(tri);
        }
        g.drawString(text, x + icon + gap, cy - fm.getHeight() / 2 + fm.getAscent());
        g.dispose();
    }
}
