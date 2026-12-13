package dev.kusai.launcher.content;

import org.commonmark.ext.autolink.AutolinkExtension;
import org.commonmark.ext.gfm.tables.TablesExtension;
import org.commonmark.parser.Parser;
import org.commonmark.renderer.html.HtmlRenderer;

import java.util.List;

/** Turns a mod page's Markdown into simple HTML that Swing can show. */
public final class Markdown {
    private static final List<org.commonmark.Extension> EXT = List.of(TablesExtension.create(), AutolinkExtension.create());
    private static final Parser PARSER = Parser.builder().extensions(EXT).build();
    private static final HtmlRenderer RENDER = HtmlRenderer.builder().extensions(EXT).build();

    private Markdown() {}

    public static String toHtml(String md) {
        if (md == null || md.isBlank()) return "";
        return cleanHtml(RENDER.render(PARSER.parse(md)));
    }

    /**
     * Swing's HTML view is old: drop pictures (they're on the Gallery tab), badges and tags it can't draw,
     * but keep their text.
     */
    public static String cleanHtml(String html) {
        if (html == null) return "";
        String s = html;
        s = s.replaceAll("(?is)<(script|style|iframe|video|svg)[^>]*>.*?</\\1>", "");
        s = s.replaceAll("(?is)<img[^>]*>", "");
        s = s.replaceAll("(?is)</?(picture|source|details|summary|center|span|font|div|section|article|figure|figcaption|kbd|sup|sub|del|s|ins|mark)\\b[^>]*>", " ");
        s = s.replaceAll("(?is)<hr[^>]*/?>", "<hr>");
        s = s.replaceAll("(?is)<br\\s*/>", "<br>");
        s = s.replaceAll("(?is)\\s(style|align|width|height|class|id|target|rel)=(\"[^\"]*\"|'[^']*'|\\S+)", "");
        // links that only wrapped a picture are now empty
        s = s.replaceAll("(?is)<a[^>]*>\\s*</a>", "");
        s = s.replaceAll("(?is)<p>\\s*</p>", "");
        s = s.replaceAll("(?is)(<p>\\s*(<br>\\s*)*</p>\\s*)+", "");
        return s.trim();
    }
}
