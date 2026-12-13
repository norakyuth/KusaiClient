package dev.kusai.launcher.ui;

import dev.kusai.launcher.content.ContentType;
import dev.kusai.launcher.content.Project;
import dev.kusai.launcher.content.ProjectDetails;
import dev.kusai.launcher.core.Http;
import dev.kusai.launcher.core.Instance;

import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.HyperlinkEvent;
import javax.swing.text.html.HTMLEditorKit;
import javax.swing.text.html.StyleSheet;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * The page you see after clicking a mod, pack or shader: what it does, its versions, pictures and changelog,
 * which Minecraft versions and loaders it supports, who made it, and one Install button for your profile.
 */
public class ProjectView extends JPanel {
    private final Runnable back;
    private final Supplier<Instance> profile;
    private final Consumer<Project> install;
    private final Map<String, ImageIcon> icons;
    private final Loader loader;

    /** Fetches a project's full page (runs off the UI thread). */
    public interface Loader { ProjectDetails load(Project p) throws Exception; }

    private final JLabel icon = new JLabel(), title = new JLabel(), meta = new JLabel();
    private final JEditorPane about = html(), versions = html(), changelog = html();
    private final JPanel gallery = new JPanel(new GridLayout(0, 2, 12, 12));
    private final CardLayout cards = new CardLayout();
    private final JPanel content = new JPanel(cards);
    private final JToggleButton[] tabButtons = new JToggleButton[4];
    private final JLabel range = new JLabel(), profileName = new JLabel(), profileInfo = new JLabel(), fits = new JLabel();
    private final JPanel loadersBox = new JPanel(new GridLayout(0, 3, 8, 6));
    private final JPanel creatorsBox = new JPanel(new GridLayout(0, 2, 10, 8));
    private final JButton installBtn = Ui.primary("Install", "download");
    private final JButton website = Ui.button("Open website", null);
    private Project project;
    private ProjectDetails details;
    private int loadId;

    public ProjectView(Runnable back, Supplier<Instance> profile, Consumer<Project> install, Map<String, ImageIcon> icons,
                       Loader loader) {
        super(new BorderLayout(14, 0));
        this.back = back;
        this.profile = profile;
        this.install = install;
        this.icons = icons;
        this.loader = loader;
        setOpaque(false);
        setBorder(new EmptyBorder(12, 0, 0, 0));
        add(left(), BorderLayout.CENTER);
        add(right(), BorderLayout.EAST);
    }

    // ------------------------------------------------------------------ layout

    private JComponent left() {
        JPanel p = Ui.card();
        p.setLayout(new BorderLayout(0, 10));

        JPanel head = new JPanel(new BorderLayout(12, 0));
        head.setOpaque(false);
        JButton backBtn = Ui.button("←", null);
        backBtn.setFont(Theme.font(Font.BOLD, 18f));
        backBtn.setToolTipText(Ui.tr("Back to the list"));
        backBtn.addActionListener(e -> back.run());
        JPanel west = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        west.setOpaque(false);
        west.add(backBtn);
        icon.setPreferredSize(new Dimension(48, 48));
        west.add(icon);
        title.setFont(Theme.font(Font.BOLD, 20f));
        title.setForeground(Theme.TEXT);
        meta.setForeground(Theme.MUTED);
        JPanel names = new JPanel(new GridLayout(2, 1));
        names.setOpaque(false);
        names.add(title);
        names.add(meta);
        head.add(west, BorderLayout.WEST);
        head.add(names, BorderLayout.CENTER);
        JSeparator line = new JSeparator();
        line.setForeground(Theme.BORDER);
        JPanel top = new JPanel(new BorderLayout(0, 10));
        top.setOpaque(false);
        top.add(head, BorderLayout.CENTER);
        top.add(line, BorderLayout.SOUTH);
        p.add(top, BorderLayout.NORTH);

        content.setOpaque(false);
        content.add(Ui.scroll(about), "0");
        content.add(Ui.scroll(versions), "1");
        gallery.setOpaque(false);
        JPanel galleryWrap = new JPanel(new BorderLayout());
        galleryWrap.setOpaque(false);
        galleryWrap.setBorder(new EmptyBorder(4, 4, 4, 4));
        galleryWrap.add(gallery, BorderLayout.NORTH);
        content.add(Ui.scroll(galleryWrap), "2");
        content.add(Ui.scroll(changelog), "3");
        p.add(content, BorderLayout.CENTER);

        JPanel bar = new JPanel(new FlowLayout(FlowLayout.CENTER, 4, 0));
        bar.setOpaque(false);
        String[] names2 = {"About", "Versions", "Gallery", "Changelog"};
        ButtonGroup g = new ButtonGroup();
        for (int i = 0; i < 4; i++) {
            int idx = i;
            JToggleButton b = new JToggleButton(Ui.tr(names2[i]));
            b.setFocusPainted(false);
            b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            b.putClientProperty("FlatLaf.style", "selectedBackground: #FFFFFF; selectedForeground: #000000; arc: 12");
            b.addActionListener(e -> showTab(idx));
            g.add(b);
            bar.add(b);
            tabButtons[i] = b;
        }
        p.add(bar, BorderLayout.SOUTH);
        return p;
    }

    private JComponent right() {
        JPanel p = new JPanel(new BorderLayout(0, 12));
        p.setOpaque(false);
        p.setPreferredSize(new Dimension(320, 0));

        JPanel col = new JPanel();
        col.setOpaque(false);
        col.setLayout(new BoxLayout(col, BoxLayout.Y_AXIS));

        JPanel hero = Ui.card();
        hero.setLayout(new BorderLayout());
        range.setFont(Theme.font(Font.BOLD, 30f));
        range.setForeground(Theme.TEXT);
        hero.add(Ui.muted("Minecraft versions"), BorderLayout.NORTH);
        hero.add(range, BorderLayout.CENTER);
        col.add(hero);

        col.add(section("PROFILE"));
        JPanel prof = Ui.card();
        prof.setLayout(new GridLayout(3, 1, 0, 2));
        profileName.setFont(Theme.font(Font.BOLD, 15f));
        profileName.setForeground(Theme.TEXT);
        profileInfo.setForeground(Theme.MUTED);
        prof.add(profileName);
        prof.add(profileInfo);
        prof.add(fits);
        col.add(prof);

        col.add(section("SUPPORTED LOADERS"));
        JPanel ld = Ui.card();
        ld.setLayout(new BorderLayout());
        loadersBox.setOpaque(false);
        ld.add(loadersBox);
        col.add(ld);

        col.add(section("CREATORS"));
        JPanel cr = Ui.card();
        cr.setLayout(new BorderLayout());
        creatorsBox.setOpaque(false);
        cr.add(creatorsBox, BorderLayout.NORTH);
        col.add(cr);
        for (Component c : col.getComponents()) ((JComponent) c).setAlignmentX(LEFT_ALIGNMENT);

        p.add(col, BorderLayout.NORTH);

        JPanel buttons = new JPanel(new BorderLayout(0, 8));
        buttons.setOpaque(false);
        installBtn.setFont(Theme.font(Font.BOLD, 15f));
        installBtn.setPreferredSize(new Dimension(0, 46));
        installBtn.addActionListener(e -> { if (project != null) install.accept(project); });
        website.addActionListener(e -> { if (project != null && project.pageUrl() != null) Ui.browse(project.pageUrl()); });
        buttons.add(website, BorderLayout.NORTH);
        buttons.add(installBtn, BorderLayout.SOUTH);
        p.add(buttons, BorderLayout.SOUTH);
        return p;
    }

    private static JComponent section(String text) {
        JLabel l = new JLabel(Ui.tr(text));
        l.setFont(Theme.font(Font.BOLD, 11f));
        l.setForeground(Theme.MUTED);
        l.setBorder(new EmptyBorder(14, 2, 6, 0));
        return l;
    }

    private void showTab(int i) {
        tabButtons[i].setSelected(true);
        cards.show(content, String.valueOf(i));
    }

    // ------------------------------------------------------------------ data

    /** Opens the page for one project. */
    public void show(Project p) {
        project = p;
        details = null;
        int id = ++loadId;
        ImageIcon ic = p.iconUrl() == null ? null : icons.get(p.iconUrl());
        icon.setIcon(ic != null ? ic : Icons.of("content", 48, Theme.BORDER));
        title.setText(p.title());
        meta.setText("⬇ " + downloads(p.downloads()) + "   •   " + p.author() + "   •   " + p.source());
        String loading = page("<p>" + esc(p.description()) + "</p><p style='color:#8C8C8C'>" + Ui.tr("Loading…") + "</p>");
        about.setText(loading);
        versions.setText(page(""));
        changelog.setText(page(""));
        gallery.removeAll();
        range.setText("…");
        loadersBox.removeAll();
        creatorsBox.removeAll();
        refreshProfile();
        showTab(0);
        Ui.async(this, () -> loader.load(p), d -> { if (id == loadId) fill(d); },
                () -> { if (id == loadId) about.setText(page("<p>" + esc(p.description()) + "</p><p>" + Ui.tr("Could not load the full page. Check your internet, or open the website.") + "</p>")); });
    }

    /** Shows install progress under the profile. */
    public void status(String text, boolean busy) {
        fits.setForeground(Theme.TEXT);
        fits.setText(text);
        installBtn.setEnabled(!busy);
        if (!busy) updateInstallButtonOnly();
    }

    private void updateInstallButtonOnly() {
        String keep = fits.getText();
        updateInstall();
        fits.setForeground(Theme.GOOD);
        fits.setText(keep);
    }

    /** Call when the selected profile changes. */
    public void refreshProfile() {
        Instance inst = profile.get();
        profileName.setText(inst == null ? Ui.tr("No profile") : inst.name);
        profileInfo.setText(inst == null ? "" : "Minecraft " + inst.mcVersion + " · " + (inst.fabric() ? "Fabric" : "Vanilla"));
        updateInstall();
    }

    private void fill(ProjectDetails d) {
        details = d;
        meta.setText("⬇ " + downloads(d.downloads()) + "   •   " + project.author() + "   •   " + loaderSummary(d.loaders()));
        String body = d.bodyHtml().isBlank() ? "<p>" + esc(project.description()) + "</p>" : d.bodyHtml();
        StringBuilder extra = new StringBuilder();
        if (d.sourceUrl() != null) extra.append("<a href='").append(d.sourceUrl()).append("'>").append(Ui.tr("Source code")).append("</a> &nbsp; ");
        if (d.issuesUrl() != null) extra.append("<a href='").append(d.issuesUrl()).append("'>").append(Ui.tr("Report a problem")).append("</a> &nbsp; ");
        if (d.license() != null && !d.license().isBlank()) extra.append("<span>").append(Ui.tr("License: ")).append(esc(d.license().replace("LicenseRef-", ""))).append("</span>");
        about.setText(page(body + (extra.length() > 0 ? "<hr><p>" + extra + "</p>" : "")));
        about.setCaretPosition(0);

        versions.setText(page(versionsTable(d)));
        versions.setCaretPosition(0);
        changelog.setText(page(changelogHtml(d)));
        changelog.setCaretPosition(0);

        List<String> gv = dev.kusai.launcher.content.McVersions.releasesSorted(d.gameVersions());
        range.setText(gv.isEmpty() ? "—" : gv.size() == 1 ? gv.get(0) : gv.get(0) + " – " + gv.get(gv.size() - 1));
        range.setToolTipText(String.join(", ", gv));
        range.setFont(Theme.font(Font.BOLD, range.getText().length() > 14 ? 24f : 30f));

        loadersBox.removeAll();
        for (String l : d.loaders()) {
            JLabel x = new JLabel("◆ " + nice(l));
            x.setForeground(Theme.TEXT);
            loadersBox.add(x);
        }
        if (d.loaders().isEmpty()) loadersBox.add(Ui.muted("—"));
        creatorsBox.removeAll();
        for (ProjectDetails.Member m : d.members()) creatorsBox.add(creator(m));
        if (d.members().isEmpty()) creatorsBox.add(Ui.muted(project.author()));

        gallery.removeAll();
        if (d.gallery().isEmpty()) gallery.add(Ui.muted("This project has no pictures."));
        for (ProjectDetails.Picture pic : d.gallery()) gallery.add(picture(pic));
        updateInstall();
        revalidate();
        repaint();
    }

    private void updateInstall() {
        Instance inst = profile.get();
        if (project == null || inst == null) { installBtn.setEnabled(false); fits.setText(" "); return; }
        if (project.type() == ContentType.MODPACK) {
            installBtn.setEnabled(true);
            installBtn.setText(Ui.tr("Install as new profile"));
            fits.setText(" ");
            return;
        }
        ProjectDetails.Version best = details == null ? null : bestFor(inst);
        if (details == null || details.versions().isEmpty()) {
            installBtn.setEnabled(true);
            installBtn.setText(Ui.tr("Install"));
            fits.setText(" ");
        } else if (best == null) {
            installBtn.setEnabled(false);
            installBtn.setText(Ui.tr("Not made for ") + inst.mcVersion);
            fits.setForeground(Theme.BAD);
            fits.setText("✖ " + Ui.tr("No version for this profile"));
        } else {
            installBtn.setEnabled(true);
            installBtn.setText(Ui.tr("Install ") + best.number());
            fits.setForeground(Theme.GOOD);
            fits.setText("✔ " + Ui.tr("Works with this profile"));
        }
    }

    private ProjectDetails.Version bestFor(Instance inst) {
        ProjectDetails.Version fallback = null;
        for (ProjectDetails.Version v : details.versions()) {
            if (!v.gameVersions().contains(inst.mcVersion)) continue;
            if (project.type() == ContentType.MOD && !v.loaders().isEmpty() && !v.loaders().contains("fabric")) continue;
            if ("release".equals(v.type())) return v;
            if (fallback == null) fallback = v;
        }
        return fallback;
    }

    private String versionsTable(ProjectDetails d) {
        if (d.versions().isEmpty()) return "<p>" + Ui.tr("No versions listed.") + "</p>";
        Instance inst = profile.get();
        StringBuilder b = new StringBuilder("<table width='100%' cellpadding='6' cellspacing='0'>");
        b.append("<tr><th align='left'>").append(Ui.tr("Version")).append("</th><th align='left'>").append(Ui.tr("Minecraft"))
                .append("</th><th align='left'>").append(Ui.tr("Loaders")).append("</th><th align='left'>").append(Ui.tr("Date")).append("</th></tr>");
        for (ProjectDetails.Version v : d.versions()) {
            boolean fit = inst != null && v.gameVersions().contains(inst.mcVersion)
                    && (project.type() != ContentType.MOD || v.loaders().isEmpty() || v.loaders().contains("fabric"));
            b.append("<tr").append(fit ? " bgcolor='#1E1E1E'" : "").append("><td><b>").append(esc(v.name().isBlank() ? v.number() : v.name())).append("</b>");
            if (!"release".equals(v.type())) b.append(" <font color='#8C8C8C'>(").append(esc(v.type())).append(")</font>");
            if (fit) b.append(" <font color='#FFFFFF'>✔</font>");
            b.append("</td><td>").append(esc(compact(v.gameVersions()))).append("</td><td>")
                    .append(esc(String.join(", ", v.loaders().stream().map(ProjectView::nice).toList())))
                    .append("</td><td>").append(esc(date(v.date()))).append("</td></tr>");
        }
        return b.append("</table>").toString();
    }

    private String changelogHtml(ProjectDetails d) {
        StringBuilder b = new StringBuilder();
        int n = 0;
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (ProjectDetails.Version v : d.versions()) {
            if (v.changelogHtml() == null || v.changelogHtml().isBlank() || !seen.add(v.changelogHtml())) continue;
            b.append("<h3>").append(esc(v.number().isBlank() ? v.name() : v.number())).append(" <font color='#8C8C8C' size='3'>")
                    .append(esc(date(v.date()))).append("</font></h3>").append(v.changelogHtml()).append("<hr>");
            if (++n >= 40) break;
        }
        return n == 0 ? "<p>" + Ui.tr("No changelog yet.") + "</p>" : b.toString();
    }

    private JComponent creator(ProjectDetails.Member m) {
        JPanel p = new JPanel(new BorderLayout(8, 0));
        p.setOpaque(false);
        JLabel av = new JLabel(Icons.of("accounts", 28, Theme.MUTED));
        av.setPreferredSize(new Dimension(28, 28));
        p.add(av, BorderLayout.WEST);
        JPanel t = new JPanel(new GridLayout(2, 1));
        t.setOpaque(false);
        JLabel n = new JLabel(m.name());
        n.setForeground(Theme.TEXT);
        n.setFont(Theme.font(Font.BOLD, 12f));
        JLabel r = new JLabel(m.role());
        r.setForeground(Theme.MUTED);
        r.setFont(Theme.font(Font.PLAIN, 11f));
        t.add(n);
        t.add(r);
        p.add(t, BorderLayout.CENTER);
        if (m.avatarUrl() != null) loadImage(m.avatarUrl(), 28, img -> av.setIcon(new ImageIcon(img)));
        return p;
    }

    private JComponent picture(ProjectDetails.Picture pic) {
        JLabel l = new JLabel(Ui.tr("Loading…"), SwingConstants.CENTER);
        l.setForeground(Theme.MUTED);
        l.setPreferredSize(new Dimension(360, 210));
        l.setVerticalTextPosition(SwingConstants.BOTTOM);
        l.setHorizontalTextPosition(SwingConstants.CENTER);
        l.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        l.setToolTipText(pic.title());
        l.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mouseClicked(java.awt.event.MouseEvent e) { Ui.browse(pic.url()); }
        });
        loadImage(pic.url(), 360, img -> { l.setText(pic.title() == null ? "" : pic.title()); l.setIcon(new ImageIcon(img)); });
        return l;
    }

    private static void loadImage(String url, int width, Consumer<Image> done) {
        Thread t = new Thread(() -> {
            try {
                BufferedImage img = ImageIO.read(new ByteArrayInputStream(Http.getBytes(url)));
                if (img == null) return;
                int w = Math.min(width, img.getWidth() * 4);
                int h = Math.max(1, img.getHeight() * w / img.getWidth());
                if (h > width * 0.6 && width > 100) { h = (int) (width * 0.6); w = Math.max(1, img.getWidth() * h / img.getHeight()); }
                Image scaled = img.getScaledInstance(w, h, Image.SCALE_SMOOTH);
                SwingUtilities.invokeLater(() -> done.accept(scaled));
            } catch (Exception ignored) {}
        }, "kusai-image");
        t.setDaemon(true);
        t.start();
    }

    // ------------------------------------------------------------------ helpers

    private static JEditorPane html() {
        JEditorPane p = new JEditorPane();
        p.setEditable(false);
        p.setOpaque(false);
        HTMLEditorKit kit = new HTMLEditorKit();
        StyleSheet css = new StyleSheet();
        String font = Theme.font(Font.PLAIN, 13f).getFamily();
        css.addRule("body { color: #D9D9D9; font-family: '" + font + "'; font-size: 13pt; margin: 6px 10px; }");
        css.addRule("h1, h2, h3, h4 { color: #FFFFFF; margin-top: 14px; margin-bottom: 4px; }");
        css.addRule("h1 { font-size: 20pt; } h2 { font-size: 17pt; } h3 { font-size: 15pt; } h4 { font-size: 13pt; }");
        css.addRule("a { color: #FFFFFF; text-decoration: underline; }");
        css.addRule("p { margin-top: 4px; margin-bottom: 8px; }");
        css.addRule("li { margin-bottom: 3px; }");
        css.addRule("code, pre { font-family: Monospaced; background: #1A1A1A; color: #EDEDED; }");
        css.addRule("th { color: #8C8C8C; border-bottom: 1px solid #333333; }");
        css.addRule("td { border-bottom: 1px solid #1F1F1F; }");
        css.addRule("blockquote { margin-left: 12px; color: #BDBDBD; }");
        kit.setStyleSheet(css);
        p.setEditorKit(kit);
        p.putClientProperty(JEditorPane.HONOR_DISPLAY_PROPERTIES, true);
        p.addHyperlinkListener(e -> { if (e.getEventType() == HyperlinkEvent.EventType.ACTIVATED && e.getURL() != null) Ui.browse(e.getURL().toString()); });
        return p;
    }

    private static String page(String body) {
        return "<html><body>" + body + "</body></html>";
    }

    private static String esc(String s) {
        return s == null ? "" : s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private static String nice(String l) {
        return switch (l.toLowerCase(Locale.ROOT)) {
            case "neoforge" -> "NeoForge";
            case "liteloader" -> "LiteLoader";
            case "modloader" -> "ModLoader";
            case "minecraft" -> "Vanilla";
            default -> l.isEmpty() ? l : Character.toUpperCase(l.charAt(0)) + l.substring(1);
        };
    }

    private static String loaderSummary(List<String> loaders) {
        if (loaders.isEmpty()) return "";
        String first = loaders.contains("fabric") ? "Fabric" : nice(loaders.get(0));
        return loaders.size() == 1 ? first : first + " +" + (loaders.size() - 1);
    }

    /** "1.21, 1.21.1, … 1.21.11" for long lists. */
    private static String compact(List<String> v) {
        if (v.size() <= 4) return String.join(", ", v);
        return v.get(0) + " – " + v.get(v.size() - 1) + " (" + v.size() + ")";
    }

    private static String date(String iso) {
        return iso == null || iso.length() < 10 ? "" : iso.substring(0, 10);
    }

    static String downloads(long n) {
        if (n >= 1_000_000) return String.format(Locale.ROOT, "%.1fM", n / 1e6);
        if (n >= 1_000) return String.format(Locale.ROOT, "%.1fK", n / 1e3);
        return String.valueOf(n);
    }
}
