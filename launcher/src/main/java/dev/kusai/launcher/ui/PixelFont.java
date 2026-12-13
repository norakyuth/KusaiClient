package dev.kusai.launcher.ui;

import java.util.Map;

/** A small blocky pixel font (original glyphs, 7 pixels tall) for the KUSAI logo. */
public final class PixelFont {
    private PixelFont() {}

    public static final int HEIGHT = 7;

    private static final Map<Character, String[]> GLYPHS = Map.ofEntries(
            Map.entry('K', new String[]{"X...X", "X..X.", "X.X..", "XX...", "X.X..", "X..X.", "X...X"}),
            Map.entry('U', new String[]{"X...X", "X...X", "X...X", "X...X", "X...X", "X...X", ".XXX."}),
            Map.entry('S', new String[]{".XXXX", "X....", "X....", ".XXX.", "....X", "....X", "XXXX."}),
            Map.entry('A', new String[]{".XXX.", "X...X", "X...X", "XXXXX", "X...X", "X...X", "X...X"}),
            Map.entry('I', new String[]{"XXX", ".X.", ".X.", ".X.", ".X.", ".X.", "XXX"}),
            Map.entry('C', new String[]{".XXX.", "X...X", "X....", "X....", "X....", "X...X", ".XXX."}),
            Map.entry('L', new String[]{"X....", "X....", "X....", "X....", "X....", "X....", "XXXXX"}),
            Map.entry('E', new String[]{"XXXXX", "X....", "X....", "XXXX.", "X....", "X....", "XXXXX"}),
            Map.entry('N', new String[]{"X...X", "XX..X", "X.X.X", "X..XX", "X...X", "X...X", "X...X"}),
            Map.entry('T', new String[]{"XXXXX", "..X..", "..X..", "..X..", "..X..", "..X..", "..X.."}),
            Map.entry(' ', new String[]{"...", "...", "...", "...", "...", "...", "..."}));

    public static String[] glyph(char c) {
        String[] g = GLYPHS.get(Character.toUpperCase(c));
        return g == null ? GLYPHS.get(' ') : g;
    }

    /** Text as a grid of on/off pixels, letters separated by {@code gap} empty columns. */
    public static boolean[][] render(String text, int gap) {
        int w = 0;
        for (int i = 0; i < text.length(); i++) w += glyph(text.charAt(i))[0].length() + (i > 0 ? gap : 0);
        boolean[][] grid = new boolean[HEIGHT][Math.max(1, w)];
        int x = 0;
        for (int i = 0; i < text.length(); i++) {
            String[] g = glyph(text.charAt(i));
            if (i > 0) x += gap;
            for (int r = 0; r < HEIGHT; r++)
                for (int c = 0; c < g[r].length(); c++)
                    if (g[r].charAt(c) == 'X') grid[r][x + c] = true;
            x += g[0].length();
        }
        return grid;
    }
}
