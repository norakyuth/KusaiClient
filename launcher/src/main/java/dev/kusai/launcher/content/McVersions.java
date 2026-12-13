package dev.kusai.launcher.content;

import java.util.ArrayList;
import java.util.List;

/** Puts Minecraft versions in order: a1.x &lt; b1.7.3 &lt; 1.8.9 &lt; 1.21.11 &lt; 26.4. */
public final class McVersions {
    private McVersions() {}

    /** True for full releases (and old alpha/beta), false for snapshots, pre-releases and release candidates. */
    public static boolean isRelease(String v) {
        return v != null && v.matches("(\\d+\\.\\d+(\\.\\d+)?|[ab]1\\.[\\d._]+)");
    }

    public static int compare(String a, String b) {
        int ra = rank(a), rb = rank(b);
        if (ra != rb) return Integer.compare(ra, rb);
        String[] x = strip(a).split("[._-]"), y = strip(b).split("[._-]");
        for (int i = 0; i < Math.max(x.length, y.length); i++) {
            int p = i < x.length ? num(x[i]) : 0, q = i < y.length ? num(y[i]) : 0;
            if (p != q) return Integer.compare(p, q);
        }
        return a.compareTo(b);
    }

    /** Releases only, oldest first. */
    public static List<String> releasesSorted(List<String> all) {
        List<String> out = new ArrayList<>();
        for (String v : all) if (isRelease(v) && !out.contains(v)) out.add(v);
        out.sort(McVersions::compare);
        return out;
    }

    private static int rank(String v) {
        if (v.startsWith("a") || v.startsWith("rd") || v.startsWith("c0") || v.startsWith("inf")) return 0;
        if (v.startsWith("b")) return 1;
        return 2;
    }

    private static String strip(String v) {
        return rank(v) < 2 ? v.replaceAll("^[a-z]+", "") : v;
    }

    private static int num(String s) {
        try { return Integer.parseInt(s.replaceAll("\\D", "")); } catch (Exception e) { return 0; }
    }
}
