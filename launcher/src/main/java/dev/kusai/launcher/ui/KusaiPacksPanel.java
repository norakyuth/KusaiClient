package dev.kusai.launcher.ui;

import dev.kusai.launcher.content.KusaiPacks;
import dev.kusai.launcher.core.*;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.nio.file.Files;
import java.nio.file.Path;

/** Packs the owner made for KusaiClient (published from the owner website). One click installs one. */
public class KusaiPacksPanel extends JPanel {
    private final JComboBox<Instance> target = new JComboBox<>();
    private final DefaultListModel<KusaiPacks.Pack> packs = new DefaultListModel<>();
    private final JList<KusaiPacks.Pack> list = new JList<>(packs);
    private final JLabel status = new JLabel(" ");
    private boolean refreshing;

    public KusaiPacksPanel(MainFrame frame) {
        super(new BorderLayout());
        JPanel page = Ui.page("Kusai Packs", "Resource packs made for KusaiClient. Pick one and press Install.");
        add(page);

        JPanel body = new JPanel(new BorderLayout(0, 12));
        body.setOpaque(false);
        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        top.setOpaque(false);
        top.add(Ui.muted("Install to:"));
        top.add(target);
        target.addActionListener(e -> { if (!refreshing) list.repaint(); });
        body.add(top, BorderLayout.NORTH);

        JPanel card = Ui.card();
        card.setLayout(new BorderLayout(0, 10));
        list.setCellRenderer((l, p, i, sel, focus) -> PacksPanel.row(Icons.of("kusaipacks", 30, Theme.TEXT), p.title(),
                PacksPanel.mb(p.size()) + (p.added().isBlank() ? "" : "   •   " + p.added()) + (installed(p) ? "   •   " + Ui.tr("Installed") : ""), sel));
        list.setOpaque(false);
        list.setFixedCellHeight(62);
        list.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mouseClicked(java.awt.event.MouseEvent e) { if (e.getClickCount() == 2) install(); }
        });
        card.add(Ui.scroll(list), BorderLayout.CENTER);

        JPanel south = new JPanel(new BorderLayout(0, 6));
        south.setOpaque(false);
        status.setForeground(Theme.MUTED);
        south.add(status, BorderLayout.NORTH);
        JPanel btns = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        btns.setOpaque(false);
        JButton get = Ui.primary("Install", "download");
        get.addActionListener(e -> install());
        JButton reload = Ui.button("Refresh", null);
        reload.addActionListener(e -> load());
        btns.add(get);
        btns.add(reload);
        south.add(btns, BorderLayout.CENTER);
        card.add(south, BorderLayout.SOUTH);
        card.setBorder(new EmptyBorder(16, 16, 16, 16));
        body.add(card, BorderLayout.CENTER);
        page.add(body, BorderLayout.CENTER);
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
        Ui.async(this, KusaiPacks::published, l -> {
            packs.clear();
            l.forEach(packs::addElement);
            status.setText(l.isEmpty() ? Ui.tr("No Kusai packs yet.") : l.size() + " " + Ui.tr("packs") + "  •  " + Ui.tr("double-click one to install it"));
        }, () -> status.setText(Ui.tr("Could not load Kusai packs. Check your internet.")));
    }

    private void install() {
        Instance inst = (Instance) target.getSelectedItem();
        KusaiPacks.Pack p = list.getSelectedValue();
        if (p == null) { Ui.info(this, "Select a pack first."); return; }
        if (inst == null) return;
        status.setText(Ui.tr("Downloading") + " " + p.title() + "…");
        Ui.async(this, () -> KusaiPacks.install(p, inst), path -> {
            status.setText("✔ " + p.title() + " " + Ui.tr("is installed and turned on in") + " " + inst.name);
            list.repaint();
        }, () -> status.setText(Ui.tr("Download failed.")));
    }

    private boolean installed(KusaiPacks.Pack p) {
        Instance inst = (Instance) target.getSelectedItem();
        if (inst == null) return false;
        Path f = inst.dir().resolve("resourcepacks").resolve(p.fileName());
        return Files.exists(f);
    }
}
