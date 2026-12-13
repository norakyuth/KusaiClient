package dev.aurora.launcher.ui;

import java.awt.*;

public final class Theme {
    private Theme() {}

    public static final Color BG = new Color(0x0F1117);
    public static final Color SIDEBAR = new Color(0x0A0C11);
    public static final Color CARD = new Color(0x171A23);
    public static final Color CARD_HOVER = new Color(0x1F2330);
    public static final Color BORDER = new Color(0x262A36);
    public static final Color ACCENT = new Color(0x7C5CFF);
    public static final Color ACCENT_2 = new Color(0x22D3EE);
    public static final Color TEXT = new Color(0xE8EAF0);
    public static final Color MUTED = new Color(0x8A90A2);
    public static final Color GOOD = new Color(0x34D399);
    public static final Color BAD = new Color(0xF87171);

    public static Font font(int style, float size) {
        return new Font(Font.SANS_SERIF, style, 12).deriveFont(style, size);
    }

    public static String hex(Color c) {
        return String.format("#%06X", c.getRGB() & 0xFFFFFF);
    }
}
