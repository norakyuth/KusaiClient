package dev.kusai.launcher.ui;

import dev.kusai.launcher.content.KusaiPacks;
import dev.kusai.launcher.content.KusaiPacks.Kind;
import dev.kusai.launcher.core.*;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.nio.file.Files;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Mods, resource packs, data packs, shaders and modpacks the owner made for KusaiClient (published from the
 * owner website). Every player sees them; one click installs one.
 */
public class KusaiPacksPanel extends JPanel {
    private final MainFrame frame;
    private final JComboBox<Instance> target = new JComboBox<>();
    private final DefaultListModel<KusaiPacks.Pack> items = new DefaultListModel<>();
    private final JList<KusaiPacks.Pack> list = new JList<>(items);
    private final JLabel status = new JLabel(" ");
    private final JProgressBar bar = new JProgressBar(0, 1000);
    private final Map<Kind, JToggleButton> tabs = new EnumMap<>(Kind.class);
    private List<KusaiPacks.Pack> all = List.of();
    private Kind kind = Kind.MOD;
    private boolean refreshing;

    public KusaiPacksPanel(MainFrame frame) {
        super(new BorderLayout());
        this.frame = frame;
        JPanel page = Ui.page("Kusai Packs", "Mods, resource packs, data packs, shaders and modpacks made for KusaiClient. Pick one and press Install.");
        add(page);

        JPanel body = new JPanel(new BorderLayout(0, 12));
        body.setOpaque(false);

        JPanel top = new JPanel(new BorderLayout(0, 10));
        top.setOpaque(false);
        JPanel tabRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        tabRow.setOpaque(false);
        ButtonGroup g = new ButtonGroup();
        for (Kind k : Kind.values()) {
            JToggleButton b = new JToggleButton(Ui.tr(k.label), k == kind);
            b.setFocusPainted(false);
            b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            b.setFont(Theme.font(Font.BOLD, 13f));
            b.putClientProperty("JButton.buttonType", "roundRect");
            b.addActionListener(e -> { kind = k; showTab(); });
            g.add(b);
            tabs.put(k, b);
            tabRow.add(b);
        }
        top.add(tabRow, BorderLayout.NORTH);
        JPanel to = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        to.setOpaque(false);
        to.add(Ui.muted("Install to:"));
        to.add(target);
        target.addActionListener(e -> { if (!refreshing) list.repaint(); });
        top.add(to, BorderLayout.SOUTH);
        body.add(top, BorderLayout.NORTH);

        JPanel card = Ui.card();
        card.setLayout(new BorderLayout(0, 10));
        list.setCellRenderer((l, p, i, sel, focus) -> PacksPanel.row(Icons.of(icon(p.kind()), 30, Theme.TEXT), p.title(),
                (!p.mc().isBlank() ? "Minecraft " + p.mc() + "   •   " : "") + PacksPanel.mb(p.size())
                        + (p.added().isBlank() ? "" : "   •   " + p.added()) + (installed(p) ? "   •   " + Ui.tr("Installed") : ""), sel));
        list.setOpaque(false);
        list.setFixedCellHeight(62);
        list.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mouseClicked(java.awt.event.MouseEvent e) { if (e.getClickCount() == 2) install(); }
        });
        card.add(Ui.scroll(list), BorderLayout.CENTER);

        JPanel south = new JPanel(new BorderLayout(0, 6));
        south.setOpaque(false);
        bar.setPreferredSize(new Dimension(0, 4));
        status.setForeground(Theme.MUTED);
        JPanel info = new JPanel(new BorderLayout(0, 4));
        info.setOpaque(false);
        info.add(bar, BorderLayout.NORTH);
        info.add(status, BorderLayout.CENTER);
        south.add(info, BorderLayout.NORTH);
        JPanel btns = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        btns.setOpaque(false);
        JButton get = Ui.primary("Install", "download");
        get.addActionListener(e -> install());
        JButton reload = Ui.button("Refresh", null);
        reload.addActionListener(e -> load());
        JButton folder = Ui.button("Open folder", "folder");
        folder.addActionListener(e -> {
            Instance inst = (Instance) target.getSelectedItem();
            if (inst == null) return;
            String dir = switch (kind) { case MOD -> "mods"; case SHADER -> "shaderpacks"; case DATAPACK -> "datapacks"; case MODPACK -> ""; default -> "resourcepacks"; };
            Ui.open(inst.dir().resolve(dir).toFile());
        });
        btns.add(get);
        btns.add(reload);
        btns.add(folder);
        south.add(btns, BorderLayout.CENTER);
        card.add(south, BorderLayout.SOUTH);
        card.setBorder(new EmptyBorder(16, 16, 16, 16));
        body.add(card, BorderLayout.CENTER);
        page.add(body, BorderLayout.CENTER);
    }

    private static String icon(Kind k) {
        return switch (k) { case MOD -> "content"; case MODPACK -> "versions"; case SHADER -> "settings"; case DATAPACK -> "folder"; default -> "kusaipacks"; };
    }

    public void refresh() {
        refreshing = true;
        Instance keep = (Instance) target.getSelectedItem();
        target.removeAllItems();
        for (Instance i : Settings.get().instances) target.addItem(i);
        target.setSelectedItem(keep != null && Settings.get().instances.contains(keep) ? keep : Settings.get().instance());
        refreshing = false;
        load();
    }

    private void load() {
        status.setText(Ui.tr("Loading…"));
        Ui.async(this, KusaiPacks::published, l -> { all = l; showTab(); },
                () -> status.setText(Ui.tr("Could not load Kusai packs. Check your internet.")));
    }

    /** Show only the kind whose tab is picked; the tabs show how many of each there are. */
    private void showTab() {
        items.clear();
        for (KusaiPacks.Pack p : all) if (p.kind() == kind) items.addElement(p);
        for (Kind k : Kind.values()) {
            long n = all.stream().filter(p -> p.kind() == k).count();
            tabs.get(k).setText(Ui.tr(k.label) + (n > 0 ? "  " + n : ""));
        }
        status.setText(items.isEmpty() ? Ui.tr("Nothing here yet.") : items.size() + "  •  " + Ui.tr("double-click one to install it"));
    }

    private void install() {
        Instance inst = (Instance) target.getSelectedItem();
        KusaiPacks.Pack p = list.getSelectedValue();
        if (p == null) { Ui.info(this, "Select one first."); return; }
        if (inst == null) return;
        status.setText(Ui.tr("Downloading") + " " + p.title() + "…");
        bar.setIndeterminate(true);
        Progress prog = new Progress() {
            public void status(String s) { SwingUtilities.invokeLater(() -> status.setText(s)); }
            public void progress(double f) { SwingUtilities.invokeLater(() -> { bar.setIndeterminate(false); bar.setValue((int) (f * 1000)); }); }
            public void log(String l) {}
        };
        Ui.async(this, () -> KusaiPacks.install(p, inst, prog), msg -> {
            bar.setIndeterminate(false);
            bar.setValue(0);
            status.setText("✔ " + p.title() + " " + msg);
            if (p.kind() == Kind.MODPACK) {
                Ui.info(this, "\"" + p.title() + "\" " + msg + "\nIt is now selected on the Play screen.");
                refresh();
            }
            list.repaint();
        }, () -> { bar.setIndeterminate(false); bar.setValue(0); status.setText(Ui.tr("Install failed.")); });
    }

    private boolean installed(KusaiPacks.Pack p) {
        Instance inst = (Instance) target.getSelectedItem();
        if (inst == null || p.kind() == Kind.MODPACK) return false;
        return Files.exists(KusaiPacks.target(p, inst));
    }
}
