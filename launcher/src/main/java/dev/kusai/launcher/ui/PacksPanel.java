package dev.kusai.launcher.ui;

import dev.kusai.launcher.content.KusaiPacks;
import dev.kusai.launcher.core.*;

import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.datatransfer.DataFlavor;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.List;

/** Your own resource packs (from your computer) and the packs the owner made for KusaiClient. */
public class PacksPanel extends JPanel {
    private final MainFrame frame;
    private final JComboBox<Instance> target = new JComboBox<>();
    private final DefaultListModel<Path> mine = new DefaultListModel<>();
    private final JList<Path> mineList = new JList<>(mine);
    private final DefaultListModel<KusaiPacks.Pack> kusai = new DefaultListModel<>();
    private final JList<KusaiPacks.Pack> kusaiList = new JList<>(kusai);
    private final JLabel status = new JLabel(" ");
    private final JLabel kusaiStatus = new JLabel(" ");
    private final Map<Path, Icon> icons = new HashMap<>();
    private final Map<Path, String> descs = new HashMap<>();
    private boolean refreshing;

    public PacksPanel(MainFrame frame) {
        super(new BorderLayout());
        this.frame = frame;
        JPanel page = Ui.page("Resource Packs", "Add your own resource packs from your computer, or get the packs made for KusaiClient.");
        add(page);

        JPanel body = new JPanel(new BorderLayout(0, 12));
        body.setOpaque(false);

        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        left.setOpaque(false);
        left.add(Ui.muted("Profile:"));
        left.add(target);
        target.addActionListener(e -> { if (!refreshing) loadMine(); });
        JButton owner = Ui.button("Owner", "lock");
        owner.setToolTipText(Ui.tr("Owner page: publish packs for every player (needs the password)"));
        owner.addActionListener(e -> OwnerDialog.open(this, this::loadKusai));
        top.add(left, BorderLayout.WEST);
        top.add(owner, BorderLayout.EAST);
        body.add(top, BorderLayout.NORTH);

        JPanel cols = new JPanel(new GridLayout(1, 2, 14, 0));
        cols.setOpaque(false);
        cols.add(mineCard());
        cols.add(kusaiCard());
        body.add(cols, BorderLayout.CENTER);
        page.add(body, BorderLayout.CENTER);

        // Drop .zip files or pack folders anywhere on the page.
        setTransferHandler(new TransferHandler() {
            @Override public boolean canImport(TransferSupport s) { return s.isDataFlavorSupported(DataFlavor.javaFileListFlavor); }
            @SuppressWarnings("unchecked")
            @Override public boolean importData(TransferSupport s) {
                try {
                    List<File> files = (List<File>) s.getTransferable().getTransferData(DataFlavor.javaFileListFlavor);
                    addFiles(files.toArray(new File[0]));
                    return true;
                } catch (Exception e) {
                    return false;
                }
            }
        });
        mineList.setTransferHandler(getTransferHandler());
    }

    private JPanel mineCard() {
        JPanel card = Ui.card();
        card.setLayout(new BorderLayout(0, 10));
        JPanel head = new JPanel(new GridLayout(0, 1, 0, 2));
        head.setOpaque(false);
        head.add(Ui.heading("My packs"));
        head.add(Ui.muted("Your own .zip packs. Drag them here or press Add my pack."));
        card.add(head, BorderLayout.NORTH);

        mineList.setCellRenderer((list, p, i, sel, focus) -> row(icons.get(p), name(p),
                descs.getOrDefault(p, "") + (enabled(p) ? "   •   " + Ui.tr("ON") : ""), sel));
        mineList.setOpaque(false);
        mineList.setFixedCellHeight(62);
        card.add(Ui.scroll(mineList), BorderLayout.CENTER);

        JPanel south = new JPanel(new BorderLayout(0, 6));
        south.setOpaque(false);
        status.setForeground(Theme.MUTED);
        south.add(status, BorderLayout.NORTH);
        JPanel btns = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        btns.setOpaque(false);
        JButton add = Ui.primary("Add my pack…", "plus");
        add.addActionListener(e -> addFiles(Ui.openFiles(this, "Choose resource packs (.zip)", downloadsDir(), true, "zip")));
        JButton on = Ui.button("Turn on", null);
        on.addActionListener(e -> {
            Instance inst = inst();
            Path p = mineList.getSelectedValue();
            if (inst == null || p == null) { Ui.info(this, "Select a pack first."); return; }
            KusaiPacks.enable(inst, p.getFileName().toString());
            loadMine();
            status.setText(Ui.tr("✔ It will be used the next time you play."));
        });
        JButton del = Ui.button("", "trash");
        del.setToolTipText(Ui.tr("Delete"));
        del.addActionListener(e -> deleteSelected());
        JButton folder = Ui.button("", "folder");
        folder.setToolTipText(Ui.tr("Open folder"));
        folder.addActionListener(e -> { Instance inst = inst(); if (inst != null) Ui.open(KusaiPacks.folder(inst).toFile()); });
        btns.add(add);
        btns.add(on);
        btns.add(del);
        btns.add(folder);
        south.add(btns, BorderLayout.CENTER);
        card.add(south, BorderLayout.SOUTH);
        return card;
    }

    private JPanel kusaiCard() {
        JPanel card = Ui.card();
        card.setLayout(new BorderLayout(0, 10));
        JPanel head = new JPanel(new GridLayout(0, 1, 0, 2));
        head.setOpaque(false);
        head.add(Ui.heading("Kusai packs"));
        head.add(Ui.muted("Packs made for KusaiClient by the owner."));
        card.add(head, BorderLayout.NORTH);

        kusaiList.setCellRenderer((list, p, i, sel, focus) -> row(Icons.of("packs", 30, Theme.TEXT), p.title(),
                mb(p.size()) + "   •   " + p.downloads() + " " + Ui.tr("downloads") + (installedHere(p) ? "   •   " + Ui.tr("Installed") : ""), sel));
        kusaiList.setOpaque(false);
        kusaiList.setFixedCellHeight(62);
        kusaiList.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mouseClicked(java.awt.event.MouseEvent e) { if (e.getClickCount() == 2) installKusai(); }
        });
        card.add(Ui.scroll(kusaiList), BorderLayout.CENTER);

        JPanel south = new JPanel(new BorderLayout(0, 6));
        south.setOpaque(false);
        kusaiStatus.setForeground(Theme.MUTED);
        south.add(kusaiStatus, BorderLayout.NORTH);
        JPanel btns = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        btns.setOpaque(false);
        JButton get = Ui.primary("Install", "download");
        get.addActionListener(e -> installKusai());
        JButton reload = Ui.button("Refresh", null);
        reload.addActionListener(e -> loadKusai());
        btns.add(get);
        btns.add(reload);
        south.add(btns, BorderLayout.CENTER);
        card.add(south, BorderLayout.SOUTH);
        return card;
    }

    static JComponent row(Icon icon, String title, String sub, boolean sel) {
        JPanel r = new JPanel(new BorderLayout(12, 0));
        r.setOpaque(true);
        r.setBackground(sel ? Theme.SELECT_SOLID : Theme.CARD_SOLID);
        r.setBorder(new EmptyBorder(8, 10, 8, 10));
        JLabel ic = new JLabel(icon);
        ic.setPreferredSize(new Dimension(40, 40));
        ic.setHorizontalAlignment(SwingConstants.CENTER);
        r.add(ic, BorderLayout.WEST);
        JPanel text = new JPanel(new GridLayout(2, 1));
        text.setOpaque(false);
        JLabel t = new JLabel(title);
        t.setFont(Theme.font(Font.BOLD, 13.5f));
        t.setForeground(Theme.TEXT);
        JLabel s = new JLabel(sub);
        s.setForeground(Theme.MUTED);
        text.add(t);
        text.add(s);
        r.add(text, BorderLayout.CENTER);
        return r;
    }

    public void refresh() {
        refreshing = true;
        Instance keep = inst();
        target.removeAllItems();
        for (Instance i : Settings.get().instances) target.addItem(i);
        target.setSelectedItem(keep != null && Settings.get().instances.contains(keep) ? keep : Settings.get().instance());
        refreshing = false;
        loadMine();
        loadKusai();
    }

    private Instance inst() { return (Instance) target.getSelectedItem(); }

    private void loadMine() {
        Instance inst = inst();
        mine.clear();
        if (inst == null) return;
        Ui.async(this, () -> {
            List<Path> list = KusaiPacks.installed(inst);
            for (Path p : list) {
                descs.put(p, KusaiPacks.description(p));
                icons.put(p, packIcon(KusaiPacks.icon(p)));
            }
            return list;
        }, list -> {
            mine.clear();
            list.forEach(mine::addElement);
            status.setText(list.isEmpty() ? Ui.tr("No packs in this profile yet.") : list.size() + " " + Ui.tr("packs in") + " " + inst.name);
            kusaiList.repaint();
        });
    }

    void loadKusai() {
        kusaiStatus.setText(Ui.tr("Loading…"));
        Ui.async(this, KusaiPacks::published, list -> {
            kusai.clear();
            list.forEach(kusai::addElement);
            kusaiStatus.setText(list.isEmpty() ? Ui.tr("No Kusai packs yet.") : list.size() + " " + Ui.tr("packs") + "  •  " + Ui.tr("double-click one to install it"));
        }, () -> kusaiStatus.setText(Ui.tr("Could not load Kusai packs. Check your internet.")));
    }

    private void addFiles(File[] files) {
        Instance inst = inst();
        if (inst == null || files == null || files.length == 0) return;
        status.setText(Ui.tr("Adding…"));
        Ui.async(this, () -> {
            List<String> added = new ArrayList<>();
            List<String> bad = new ArrayList<>();
            for (File f : files) {
                try {
                    Path p = KusaiPacks.addOwn(inst, f.toPath());
                    KusaiPacks.enable(inst, p.getFileName().toString());
                    added.add(p.getFileName().toString());
                } catch (Exception e) {
                    bad.add(f.getName());
                }
            }
            return new List[]{added, bad};
        }, res -> {
            List<?> added = res[0], bad = res[1];
            loadMine();
            if (!bad.isEmpty())
                Ui.info(this, Ui.tr("These are not Minecraft resource packs (no pack.mcmeta inside):") + "\n" + String.join("\n", bad.stream().map(Object::toString).toList()));
            if (!added.isEmpty()) status.setText("✔ " + Ui.tr("Added and turned on:") + " " + String.join(", ", added.stream().map(Object::toString).toList()));
        });
    }

    private void deleteSelected() {
        Path p = mineList.getSelectedValue();
        if (p == null) { Ui.info(this, "Select a pack first."); return; }
        if (JOptionPane.showConfirmDialog(this, Ui.tr("Delete") + " \"" + name(p) + "\"?", "KusaiClient", JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
        Ui.async(this, () -> { KusaiPacks.remove(p); return true; }, ok -> loadMine());
    }

    private void installKusai() {
        Instance inst = inst();
        KusaiPacks.Pack p = kusaiList.getSelectedValue();
        if (p == null) { Ui.info(this, "Select a pack first."); return; }
        if (inst == null) return;
        kusaiStatus.setText(Ui.tr("Downloading") + " " + p.title() + "…");
        Ui.async(this, () -> KusaiPacks.install(p, inst), path -> {
            kusaiStatus.setText("✔ " + p.title() + " " + Ui.tr("is installed and turned on in") + " " + inst.name);
            loadMine();
        }, () -> kusaiStatus.setText(Ui.tr("Download failed.")));
    }

    private boolean installedHere(KusaiPacks.Pack p) {
        for (int i = 0; i < mine.size(); i++) if (mine.get(i).getFileName().toString().equalsIgnoreCase(p.fileName())) return true;
        return false;
    }

    private boolean enabled(Path p) {
        Instance inst = inst();
        if (inst == null) return false;
        try {
            Path opts = inst.dir().resolve("options.txt");
            if (!Files.exists(opts)) return false;
            for (String l : Files.readAllLines(opts))
                if (l.startsWith("resourcePacks:") && l.contains("\"file/" + p.getFileName() + "\"")) return true;
        } catch (Exception ignored) {}
        return false;
    }

    private static String name(Path p) {
        return p.getFileName().toString().replaceAll("(?i)\\.zip$", "");
    }

    static String mb(long bytes) {
        return bytes < 1024 * 1024 ? Math.max(1, bytes / 1024) + " KB" : String.format(Locale.ROOT, "%.1f MB", bytes / 1048576.0);
    }

    private static Icon packIcon(byte[] png) {
        try {
            if (png != null) {
                BufferedImage img = ImageIO.read(new ByteArrayInputStream(png));
                if (img != null) {
                    BufferedImage out = new BufferedImage(40, 40, BufferedImage.TYPE_INT_ARGB);
                    Graphics2D g = out.createGraphics();
                    g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
                    g.setClip(new java.awt.geom.RoundRectangle2D.Double(0, 0, 40, 40, 8, 8));
                    g.drawImage(img, 0, 0, 40, 40, null);
                    g.dispose();
                    return new ImageIcon(out);
                }
            }
        } catch (Exception ignored) {}
        return Icons.of("packs", 30, Theme.MUTED);
    }

    private static File downloadsDir() {
        File d = new File(System.getProperty("user.home"), "Downloads");
        return d.isDirectory() ? d : new File(System.getProperty("user.home"));
    }
}
