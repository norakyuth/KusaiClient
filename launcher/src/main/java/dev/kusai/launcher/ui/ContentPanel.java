package dev.kusai.launcher.ui;

import dev.kusai.launcher.content.*;
import dev.kusai.launcher.core.*;

import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.nio.file.*;
import java.util.*;
import java.util.List;
import java.util.concurrent.*;
import java.util.stream.Stream;

/** Browse and install mods, resource packs, shaders and modpacks; manage what's installed. */
public class ContentPanel extends JPanel {
    private final MainFrame frame;
    private final JComboBox<ContentSource> source = new JComboBox<>(new ContentSource[]{Modrinth.INSTANCE, CurseForge.INSTANCE});
    private final JComboBox<ContentType> type = new JComboBox<>(ContentType.values());
    private final JTextField query = new JTextField();
    private final JComboBox<Instance> target = new JComboBox<>();
    private final DefaultListModel<Project> results = new DefaultListModel<>();
    private final JList<Project> resultList = new JList<>(results);
    private final JLabel resultStatus = new JLabel(Ui.tr(" "));
    private final JProgressBar bar = new JProgressBar(0, 1000);
    private final Map<String, ImageIcon> icons = new ConcurrentHashMap<>();
    private final ExecutorService iconPool = Executors.newFixedThreadPool(4, r -> { Thread t = new Thread(r); t.setDaemon(true); return t; });
    private int offset;
    private boolean refreshing;
    private int searchId;
    /** Searches by itself a moment after you stop typing. */
    private final javax.swing.Timer typing = new javax.swing.Timer(350, e -> search(true));
    private final CardLayout browseCards = new CardLayout();
    private final JPanel browse = new JPanel(browseCards);
    private ProjectView view;

    // Installed tab
    private final JComboBox<ContentType> installedType = new JComboBox<>(new ContentType[]{ContentType.MOD, ContentType.RESOURCEPACK, ContentType.SHADER});
    private final DefaultListModel<Path> installed = new DefaultListModel<>();
    private final JList<Path> installedList = new JList<>(installed);

    public ContentPanel(MainFrame frame) {
        super(new BorderLayout());
        this.frame = frame;
        JPanel page = Ui.page("Mods & Packs", "Search Modrinth or CurseForge and install mods, resource packs, shaders and modpacks in one click, or add your own resource packs.");
        add(page);

        JTabbedPane tabs = new JTabbedPane();
        tabs.putClientProperty("JTabbedPane.tabType", "card");
        view = new ProjectView(() -> browseCards.show(browse, "list"), () -> (Instance) target.getSelectedItem(), this::install, icons,
                pr -> ("CurseForge".equals(pr.source()) ? CurseForge.INSTANCE : Modrinth.INSTANCE).details(pr));
        browse.setOpaque(false);
        browse.add(browseTab(), "list");
        browse.add(view, "view");
        tabs.addTab(Ui.tr("Browse"), browse);
        tabs.addTab(Ui.tr("Installed"), installedTab());
        PacksPanel myPacks = new PacksPanel(frame);
        tabs.addTab(Ui.tr("Resource Packs"), myPacks);
        tabs.addChangeListener(e -> {
            if (tabs.getSelectedIndex() == 1) loadInstalled();
            if (tabs.getSelectedIndex() == 2) myPacks.refresh();
        });
        page.add(tabs, BorderLayout.CENTER);
    }

    private JPanel browseTab() {
        JPanel p = new JPanel(new BorderLayout(0, 10));
        p.setOpaque(false);
        p.setBorder(new EmptyBorder(12, 0, 0, 0));

        JPanel top = new JPanel(new GridBagLayout());
        top.setOpaque(false);
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(0, 0, 0, 8);
        c.fill = GridBagConstraints.HORIZONTAL;
        query.putClientProperty("JTextField.placeholderText", Ui.tr("Type to find mods… (empty = most popular)"));
        typing.setRepeats(false);
        query.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            public void insertUpdate(javax.swing.event.DocumentEvent e) { typing.restart(); }
            public void removeUpdate(javax.swing.event.DocumentEvent e) { typing.restart(); }
            public void changedUpdate(javax.swing.event.DocumentEvent e) {}
        });
        query.putClientProperty("JTextField.showClearButton", true);
        query.addActionListener(e -> { typing.stop(); search(true); });
        query.setColumns(18);
        query.setMinimumSize(new Dimension(160, query.getPreferredSize().height));
        JButton go = Ui.primary("Search", null);
        go.addActionListener(e -> search(true));
        c.gridx = 0; top.add(source, c);
        c.gridx = 1; top.add(type, c);
        c.gridx = 2; c.weightx = 1; top.add(query, c);
        c.gridx = 3; c.weightx = 0; top.add(go, c);
        c.gridx = 4; top.add(Ui.muted("Install to:"), c);
        c.gridx = 5; c.insets = new Insets(0, 0, 0, 0); top.add(target, c);
        source.addActionListener(e -> search(true));
        type.addActionListener(e -> search(true));
        target.addActionListener(e -> { if (!refreshing) { search(true); view.refreshProfile(); } });
        p.add(top, BorderLayout.NORTH);

        resultList.setCellRenderer(new ProjectRenderer());
        resultList.setFixedCellHeight(76);
        resultList.setOpaque(false);
        resultList.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                int i = resultList.locationToIndex(e.getPoint());
                if (i < 0 || !resultList.getCellBounds(i, i).contains(e.getPoint())) return;
                openProject(results.get(i));
            }
        });
        p.add(Ui.scroll(resultList), BorderLayout.CENTER);

        JPanel bottom = new JPanel(new BorderLayout(10, 6));
        bottom.setOpaque(false);
        JButton more = Ui.button("Load more", null);
        more.addActionListener(e -> search(false));
        JButton page = Ui.button("Open page", null);
        page.addActionListener(e -> { Project pr = resultList.getSelectedValue(); if (pr != null && pr.pageUrl() != null) Ui.browse(pr.pageUrl()); });
        JButton inst = Ui.primary("Install", "download");
        inst.addActionListener(e -> install(resultList.getSelectedValue()));
        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        btns.setOpaque(false);
        btns.add(more);
        btns.add(page);
        btns.add(inst);
        resultStatus.setForeground(Theme.MUTED);
        bar.setPreferredSize(new Dimension(0, 4));
        bottom.add(bar, BorderLayout.NORTH);
        bottom.add(resultStatus, BorderLayout.CENTER);
        bottom.add(btns, BorderLayout.EAST);
        p.add(bottom, BorderLayout.SOUTH);
        return p;
    }

    private JPanel installedTab() {
        JPanel p = new JPanel(new BorderLayout(0, 10));
        p.setOpaque(false);
        p.setBorder(new EmptyBorder(12, 0, 0, 0));
        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        top.setOpaque(false);
        top.add(Ui.muted("Show"));
        top.add(installedType);
        top.add(Ui.muted("in the profile selected under Browse → Install to"));
        installedType.addActionListener(e -> loadInstalled());
        p.add(top, BorderLayout.NORTH);

        installedList.setCellRenderer((list, path, idx, sel, focus) -> {
            String n = path.getFileName().toString();
            boolean disabled = n.endsWith(".disabled");
            JLabel l = new JLabel((disabled ? "○  " : "●  ") + n.replace(".disabled", "") + (disabled ? "   (disabled)" : ""));
            l.setBorder(new EmptyBorder(8, 12, 8, 12));
            l.setOpaque(true);
            l.setBackground(sel ? Theme.SELECT_SOLID : Theme.CARD_SOLID);
            l.setForeground(disabled ? Theme.MUTED : Theme.TEXT);
            return l;
        });
        p.add(Ui.scroll(installedList), BorderLayout.CENTER);

        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        btns.setOpaque(false);
        JButton toggle = Ui.button("Enable / Disable", null);
        toggle.addActionListener(e -> toggleSelected());
        JButton del = Ui.button("Delete", "trash");
        del.addActionListener(e -> deleteSelected());
        JButton add = Ui.button("Add file…", "plus");
        add.addActionListener(e -> addFile());
        JButton folder = Ui.button("Open folder", "folder");
        folder.addActionListener(e -> { Path d = installedDir(); if (d != null) Ui.open(d.toFile()); });
        btns.add(toggle);
        btns.add(del);
        btns.add(add);
        btns.add(folder);
        p.add(btns, BorderLayout.SOUTH);
        return p;
    }

    public void refresh() {
        refreshing = true;
        Instance keep = (Instance) target.getSelectedItem();
        target.removeAllItems();
        for (Instance i : Settings.get().instances) target.addItem(i);
        target.setSelectedItem(keep != null && Settings.get().instances.contains(keep) ? keep : Settings.get().instance());
        refreshing = false;
        if (results.isEmpty()) search(true);
    }

    private void openProject(Project pr) {
        resultList.setSelectedValue(pr, false);
        view.show(pr);
        browseCards.show(browse, "view");
    }

    private void search(boolean reset) {
        if (refreshing) return;
        typing.stop();
        int id = ++searchId;
        if (reset) { offset = 0; results.clear(); browseCards.show(browse, "list"); }
        ContentSource src = (ContentSource) source.getSelectedItem();
        ContentType t = (ContentType) type.getSelectedItem();
        Instance inst = (Instance) target.getSelectedItem();
        String q = query.getText().trim();
        resultStatus.setText(Ui.tr("Searching ") + src.name() + "…");
        int off = offset;
        Ui.async(this, () -> src.search(t, q, inst, off), list -> {
            if (id != searchId) return; // you kept typing; a newer search is on its way
            for (Project pr : list) {
                results.addElement(pr);
                loadIcon(pr);
            }
            offset += list.size();
            resultStatus.setText(results.isEmpty() ? Ui.tr("Nothing found for this version. Try another search or version.")
                    : results.size() + " results from " + src.name() + " for Minecraft " + (inst == null ? "" : inst.mcVersion)
                    + (t == ContentType.MODPACK ? " • a modpack becomes a new profile" : "") + " • click one to see its page");
        }, () -> { if (id == searchId) resultStatus.setText(Ui.tr(" ")); });
    }

    private void loadIcon(Project p) {
        if (p.iconUrl() == null || icons.containsKey(p.iconUrl())) return;
        iconPool.submit(() -> {
            try {
                BufferedImage img = ImageIO.read(new ByteArrayInputStream(Http.getBytes(p.iconUrl())));
                if (img == null) return;
                Image scaled = img.getScaledInstance(48, 48, Image.SCALE_SMOOTH);
                icons.put(p.iconUrl(), new ImageIcon(scaled));
                SwingUtilities.invokeLater(resultList::repaint);
            } catch (Exception ignored) {}
        });
    }

    private void install(Project pr) {
        Instance inst = (Instance) target.getSelectedItem();
        if (pr == null) { Ui.info(this, "Select something to install first."); return; }
        if (inst == null) return;
        ContentSource src = "CurseForge".equals(pr.source()) ? CurseForge.INSTANCE : Modrinth.INSTANCE;
        Progress p = new Progress() {
            public void status(String s) { SwingUtilities.invokeLater(() -> { resultStatus.setText(s); view.status(s, true); }); }
            public void progress(double f) { SwingUtilities.invokeLater(() -> bar.setValue((int) (f * 1000))); }
            public void log(String l) {}
        };
        resultStatus.setText(Ui.tr("Installing ") + pr.title() + "…");
        view.status(Ui.tr("Installing ") + pr.title() + "…", true);
        Ui.async(this, () -> src.install(pr, inst, p), created -> {
            bar.setValue(0);
            if (created != null) {
                resultStatus.setText(Ui.tr("Modpack installed as a new profile: ") + created.name);
                view.status("✔ " + created.name, false);
                Ui.info(this, "\"" + created.name + "\" was added as a new profile (Minecraft " + created.mcVersion + ").\nIt is now selected on the Play screen.");
                refresh();
            } else {
                resultStatus.setText(Ui.tr("✔ Installed ") + pr.title() + " into " + inst.name);
                view.status("✔ " + Ui.tr("Installed into ") + inst.name, false);
            }
        }, () -> { bar.setValue(0); resultStatus.setText(Ui.tr("Install failed.")); view.status(Ui.tr("Install failed."), false); });
    }

    // ---- Installed tab ----

    private Path installedDir() {
        Instance inst = (Instance) target.getSelectedItem();
        ContentType t = (ContentType) installedType.getSelectedItem();
        return inst == null || t == null ? null : inst.dir().resolve(t.folder);
    }

    private void loadInstalled() {
        installed.clear();
        Path d = installedDir();
        if (d == null || !Files.isDirectory(d)) return;
        try (Stream<Path> s = Files.list(d)) {
            s.filter(f -> !f.getFileName().toString().startsWith(".")).sorted(Comparator.comparing(f -> f.getFileName().toString().toLowerCase()))
                    .forEach(installed::addElement);
        } catch (Exception e) {
            Ui.error(this, e);
        }
    }

    private void toggleSelected() {
        Path f = installedList.getSelectedValue();
        if (f == null) return;
        try {
            String n = f.getFileName().toString();
            Files.move(f, f.resolveSibling(n.endsWith(".disabled") ? n.substring(0, n.length() - 9) : n + ".disabled"));
        } catch (Exception e) { Ui.error(this, e); }
        loadInstalled();
    }

    private void deleteSelected() {
        Path f = installedList.getSelectedValue();
        if (f == null) return;
        if (JOptionPane.showConfirmDialog(this, Ui.tr("Delete ") + f.getFileName() + "?", "Delete", JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
        try {
            if (Files.isDirectory(f)) {
                try (Stream<Path> w = Files.walk(f)) { w.sorted(Comparator.reverseOrder()).forEach(x -> x.toFile().delete()); }
            } else Files.delete(f);
            Instance inst = (Instance) target.getSelectedItem();
            if (inst != null) inst.autoMods.values().remove(f.getFileName().toString());
            Settings.get().save();
        } catch (Exception e) { Ui.error(this, e); }
        loadInstalled();
    }

    private void addFile() {
        Path d = installedDir();
        if (d == null) return;
        File[] chosen = Ui.openFiles(this, "Add files", null, true);
        if (chosen.length == 0) return;
        try {
            Files.createDirectories(d);
            for (File f : chosen) Files.copy(f.toPath(), d.resolve(f.getName()), StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception e) { Ui.error(this, e); }
        loadInstalled();
    }

    private class ProjectRenderer extends JPanel implements ListCellRenderer<Project> {
        private final JLabel icon = new JLabel(), title = new JLabel(), meta = new JLabel(), desc = new JLabel();
        private boolean selected;

        ProjectRenderer() {
            super(new BorderLayout(12, 0));
            setOpaque(false);
            setBorder(new EmptyBorder(10, 12, 10, 12));
            icon.setPreferredSize(new Dimension(48, 48));
            icon.setVerticalAlignment(SwingConstants.TOP);
            title.setFont(Theme.font(Font.BOLD, 14f));
            title.setForeground(Theme.TEXT);
            meta.setForeground(Theme.MUTED);
            desc.setForeground(Theme.LOG_TEXT);
            JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
            top.setOpaque(false);
            top.add(title);
            top.add(meta);
            JPanel text = new JPanel(new GridLayout(2, 1));
            text.setOpaque(false);
            text.add(top);
            text.add(desc);
            add(icon, BorderLayout.WEST);
            add(text, BorderLayout.CENTER);
        }

        public Component getListCellRendererComponent(JList<? extends Project> l, Project p, int idx, boolean sel, boolean focus) {
            selected = sel;
            ImageIcon ic = p.iconUrl() == null ? null : icons.get(p.iconUrl());
            icon.setIcon(ic != null ? ic : Icons.of("content", 48, Theme.BORDER));
            title.setText(p.title());
            meta.setText(Ui.tr("by ") + p.author() + "  •  " + downloads(p.downloads()) + " downloads");
            String d = p.description().length() > 140 ? p.description().substring(0, 137) + "…" : p.description();
            desc.setText(d);
            return this;
        }

        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(Theme.CARD);
            g.fillRoundRect(0, 3, getWidth(), getHeight() - 6, 14, 14);
            if (selected) g.setColor(Theme.SELECT);
            g.fillRoundRect(0, 3, getWidth(), getHeight() - 6, 14, 14);
            g.dispose();
        }
    }

    private static String downloads(long n) {
        if (n >= 1_000_000) return String.format("%.1fM", n / 1e6);
        if (n >= 1_000) return String.format("%.1fK", n / 1e3);
        return String.valueOf(n);
    }
}
