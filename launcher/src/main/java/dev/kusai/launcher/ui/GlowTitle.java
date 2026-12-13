package dev.kusai.launcher.ui;

import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;

/** Big white text with a soft, breathing aura glow around it. */
public class GlowTitle extends JComponent {
    private final String text;
    private final Font font;
    private BufferedImage glow;
    private static final int PAD = 40;

    public GlowTitle(String text, float size) {
        this.text = text;
        this.font = Theme.font(Font.BOLD, size);
        FontMetrics fm = getFontMetrics(font);
        setPreferredSize(new Dimension(fm.stringWidth(text) + PAD * 2, fm.getHeight() + PAD));
        setOpaque(false);
    }

    private BufferedImage glow(FontMetrics fm) {
        if (glow != null) return glow;
        int w = fm.stringWidth(text) + PAD * 2, h = fm.getHeight() + PAD * 2;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setFont(font);
        g.setColor(Color.WHITE);
        g.drawString(text, PAD, PAD + fm.getAscent());
        g.dispose();
        // blur by shrinking and growing twice
        for (int pass = 0; pass < 2; pass++) {
            BufferedImage small = new BufferedImage(Math.max(1, w / 6), Math.max(1, h / 6), BufferedImage.TYPE_INT_ARGB);
            Graphics2D s = small.createGraphics();
            s.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            s.drawImage(img, 0, 0, small.getWidth(), small.getHeight(), null);
            s.dispose();
            BufferedImage big = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
            Graphics2D bg = big.createGraphics();
            bg.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            bg.drawImage(small, 0, 0, w, h, null);
            bg.dispose();
            img = big;
        }
        return glow = img;
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setFont(font);
        FontMetrics fm = g.getFontMetrics();
        float t = Aura.time();
        float pulse = 0.55f + 0.45f * (float) Math.sin(t * 1.3);
        int y = (getHeight() - fm.getHeight()) / 2;
        BufferedImage gl = glow(fm);
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.55f + 0.45f * pulse));
        g.drawImage(gl, 0, y - PAD, null);
        g.drawImage(gl, 0, y - PAD, null);
        g.setComposite(AlphaComposite.SrcOver);
        g.setColor(Color.WHITE);
        g.drawString(text, PAD, y + fm.getAscent());
        g.dispose();
    }
}
