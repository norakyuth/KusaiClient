package dev.kusai.launcher.ui;

import java.awt.*;

/** Black & white theme. Translucent colours are only used where a component paints itself. */
public final class Theme {
    private Theme() {}

    public static final Color BG = new Color(0x000000);
    public static final Color SIDEBAR = new Color(0, 0, 0, 165);
    public static final Color CARD = new Color(12, 12, 12, 200);       // see-through glass
    public static final Color CARD_SOLID = new Color(0x0E0E0E);
    public static final Color CARD_HOVER = new Color(255, 255, 255, 18);
    public static final Color SELECT = new Color(255, 255, 255, 34);
    public static final Color SELECT_SOLID = new Color(0x262626);
    public static final Color BORDER = new Color(255, 255, 255, 30);
    public static final Color ACCENT = new Color(0xFFFFFF);
    public static final Color ACCENT_2 = new Color(0xBDBDBD);
    public static final Color TEXT = new Color(0xF2F2F2);
    public static final Color MUTED = new Color(0x8C8C8C);
    public static final Color GOOD = new Color(0xE6E6E6);
    public static final Color BAD = new Color(0xFF5C5C);
    public static final Color LOG_BG = new Color(0x050505);
    public static final Color LOG_TEXT = new Color(0xBDBDBD);

    public static Font font(int style, float size) {
        return new Font(dev.kusai.launcher.core.I18n.fontFamily(), style, 12).deriveFont(style, size);
    }

    public static String hex(Color c) {
        return String.format("#%06X", c.getRGB() & 0xFFFFFF);
    }

    public static Color white(int alpha) {
        return new Color(255, 255, 255, Math.max(0, Math.min(255, alpha)));
    }
}
