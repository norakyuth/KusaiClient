package dev.kusai.launcher.ui;

import dev.kusai.launcher.core.*;
import dev.kusai.launcher.game.VersionManifest;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.nio.file.Files;
import java.util.List;

/** Choose a Minecraft version: each profile is one version with its own mods, packs and worlds. */
public class ProfilesPanel extends JPanel {
    private final MainFrame frame;
    private final DefaultListModel<Instance> model = new DefaultListModel<>();
    private final JList<Instance> list = new JList<>(model);

    private final JTextField name = new JTextField();
    private final JComboBox<VersionManifest.Entry> version = new JComboBox<>();
    private final JCheckBox snapshots = new JCheckBox(Ui.tr("Snapshots"));
    private final JCheckBox old = new JCheckBox(Ui.tr("Old beta/alpha"));
    private final JComboBox<String> loader = new JComboBox<>(new String[]{Ui.tr("Fabric (mods + FPS boost)"), Ui.tr("Vanilla (no mods)")});
    private final JSpinner ram = new JSpinner(new SpinnerNumberModel(0, 0, 65536, 512));
    private final JCheckBox perf = new JCheckBox(Ui.tr("FPS boost pack (Sodium, Lithium, FerriteCore, Entity Culling, ImmediatelyFast)"));
    private final JLabel hint = new JLabel();
    private List<VersionManifest.Entry> allVersions = List.of();
    private Instance editing;

    public ProfilesPanel(MainFrame frame) {
        super(new BorderLayout());
        this.frame = frame;
        JPanel page = Ui.page("Versions", "Pick any Minecraft version. Each profile keeps its own mods, packs, worlds and settings.");
        add(page);

        list.setCellRenderer(new ProfileRenderer());
        list.setOpaque(false);
        list.setFixedCellHeight(58);
        list.addListSelectionListener(e -> { if (!e.getValueIsAdjusting()) edit(list.getSelectedValue()); });
        JPanel left = new JPanel(new BorderLayout(0, 10));
        left.setOpaque(false);
        left.setPreferredSize(new Dimension(300, 0));
        left.add(Ui.scroll(list), BorderLayout.CENTER);
        JButton add = Ui.primary("New profile", "plus");
        add.addActionListener(e -> newProfile());
        left.add(add, BorderLayout.SOUTH);

        JPanel editor = Ui.card();
        editor.setLayout(new BorderLayout(0, 12));
        editor.add(Ui.heading("Profile settings"), BorderLayout.NORTH);
        JPanel vRow = new JPanel(new BorderLayout(8, 0));
        vRow.setOpaque(false);
        vRow.add(version, BorderLayout.CENTER);
        JPanel filters = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        filters.setOpaque(false);
        filters.add(snapshots);
        filters.add(old);
        vRow.add(filters, BorderLayout.EAST);
        snapshots.setSelected(Settings.get().showSnapshots);
        snapshots.addActionListener(e -> fillVersions(selectedVersionId()));
        old.addActionListener(e -> fillVersions(selectedVersionId()));
        version.addActionListener(e -> updateHint());
        loader.addActionListener(e -> updateHint());
        ram.setToolTipText(Ui.tr("0 = use the default from Settings"));
        hint.setForeground(Theme.MUTED);

        Ui.Form form = new Ui.Form();
        form.add("Name", name)
            .add("Minecraft version", vRow)
            .add("Mod loader", loader)
            .add("RAM (MB, 0 = default)", ram)
            .full(perf)
            .full(hint)
            .filler();
        editor.add(form, BorderLayout.CENTER);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);
        JButton del = Ui.button("Delete", "trash");
        del.addActionListener(e -> delete());
        JButton folder = Ui.button("Open folder", "folder");
        folder.addActionListener(e -> { if (editing != null) Ui.open(editing.dir().toFile()); });
        JButton save = Ui.button("Save", null);
        save.addActionListener(e -> save(false));
        JButton playThis = Ui.primary("Save & Play", "play");
        playThis.addActionListener(e -> save(true));
        actions.add(del);
        actions.add(folder);
        actions.add(save);
        actions.add(playThis);
        editor.add(actions, BorderLayout.SOUTH);

        JPanel body = new JPanel(new BorderLayout(16, 0));
        body.setOpaque(false);
        body.add(left, BorderLayout.WEST);
        body.add(editor, BorderLayout.CENTER);
        page.add(body, BorderLayout.CENTER);

        Ui.async(this, VersionManifest::all, all -> {
            allVersions = all;
            fillVersions(editing == null ? null : editing.mcVersion);
        });
    }

    public void refresh() {
        Instance keep = editing;
        model.clear();
        for (Instance i : Settings.get().instances) model.addElement(i);
        Instance sel = keep != null && Settings.get().instances.contains(keep) ? keep : Settings.get().instance();
        list.setSelectedValue(sel, true);
    }

    private String selectedVersionId() {
        VersionManifest.Entry e = (VersionManifest.Entry) version.getSelectedItem();
        return e == null ? null : e.id();
    }

    private void fillVersions(String select) {
        version.removeAllItems();
        VersionManifest.Entry chosen = null;
        for (VersionManifest.Entry e : allVersions) {
            boolean show = e.type().equals("release") || (snapshots.isSelected() && e.type().equals("snapshot"))
                    || (old.isSelected() && e.type().startsWith("old_")) || e.id().equals(select);
            if (!show) continue;
            version.addItem(e);
            if (e.id().equals(select)) chosen = e;
        }
        if (chosen != null) version.setSelectedItem(chosen);
        updateHint();
    }

    private void edit(Instance i) {
        editing = i;
        if (i == null) return;
        name.setText(i.name);
        loader.setSelectedIndex(i.fabric() ? 0 : 1);
        ram.setValue(i.ramMb);
        perf.setSelected(i.performancePack);
        fillVersions(i.mcVersion);
    }

    private void updateHint() {
        String v = selectedVersionId();
        boolean fabric = loader.getSelectedIndex() == 0;
        perf.setEnabled(fabric);
        if (v == null) { hint.setText(Ui.tr("")); return; }
        String text;
        if (fabric && v.equals(Settings.CLIENT_MC_VERSION)) text = "✔ Full KusaiClient: HUD, zoom, fullbright, capes and FPS boost.";
        else if (fabric) text = "FPS boost and mods work. The Kusai HUD and capes are built for " + Settings.CLIENT_MC_VERSION + ". Older versions may not have Fabric.";
        else text = "Plain Minecraft with no mods. Choose Fabric for mods, shaders and the FPS boost.";
        hint.setText(Ui.tr("<html><div style='width:420px'>") + text + "</div></html>");
    }

    private void newProfile() {
        Instance i = new Instance();
        String base = "New profile";
        String n = base;
        for (int k = 2; Settings.get().findInstance(n) != null; k++) n = base + " " + k;
        i.name = n;
        i.mcVersion = Settings.CLIENT_MC_VERSION;
        Settings.get().instances.add(i);
        Settings.get().save();
        model.addElement(i);
        list.setSelectedValue(i, true);
        name.requestFocus();
        name.selectAll();
    }

    private void save(boolean thenPlay) {
        if (editing == null) return;
        String newName = name.getText().trim();
        if (newName.isEmpty()) { Ui.info(this, "Give the profile a name."); return; }
        Instance other = Settings.get().findInstance(newName);
        if (other != null && other != editing) { Ui.info(this, "Another profile already has that name."); return; }
        if (!newName.equals(editing.name)) {
            try {
                var oldDir = editing.dir();
                String oldName = editing.name;
                editing.name = newName;
                if (Files.exists(oldDir) && !Files.exists(editing.dir())) Files.move(oldDir, editing.dir());
                if (oldName.equals(Settings.get().selectedInstance)) Settings.get().selectedInstance = newName;
            } catch (Exception ex) {
                Ui.error(this, ex);
            }
        }
        String v = selectedVersionId();
        if (v != null) editing.mcVersion = v;
        boolean fabric = loader.getSelectedIndex() == 0;
        if (!editing.loader.equals(fabric ? "fabric" : "vanilla")) editing.loaderVersion = null;
        editing.loader = fabric ? "fabric" : "vanilla";
        editing.ramMb = (Integer) ram.getValue();
        editing.performancePack = perf.isSelected();
        Settings.get().showSnapshots = snapshots.isSelected();
        if (thenPlay) Settings.get().selectedInstance = editing.name;
        Settings.get().save();
        list.repaint();
        if (thenPlay) frame.show("play");
    }

    private void delete() {
        if (editing == null) return;
        if (Settings.get().instances.size() <= 1) { Ui.info(this, "You need at least one profile."); return; }
        int r = JOptionPane.showConfirmDialog(this, Ui.tr("Delete the profile \"") + editing.name + "\"?\nIts folder (worlds, mods, packs) stays on disk; use Open folder to remove it.",
                "Delete profile", JOptionPane.OK_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE);
        if (r != JOptionPane.OK_OPTION) return;
        Settings.get().instances.remove(editing);
        if (editing.name.equals(Settings.get().selectedInstance)) Settings.get().selectedInstance = Settings.get().instances.get(0).name;
        Settings.get().save();
        editing = null;
        refresh();
    }

    private static class ProfileRenderer extends JPanel implements ListCellRenderer<Instance> {
        private final JLabel title = new JLabel(), sub = new JLabel();
        private boolean selected;

        ProfileRenderer() {
            super(new GridLayout(2, 1));
            setOpaque(false);
            setBorder(new EmptyBorder(8, 14, 8, 14));
            title.setFont(Theme.font(Font.BOLD, 14f));
            sub.setForeground(Theme.MUTED);
            add(title);
            add(sub);
        }

        public Component getListCellRendererComponent(JList<? extends Instance> l, Instance v, int idx, boolean sel, boolean focus) {
            selected = sel;
            title.setText(v.name + (v.name.equals(Settings.get().selectedInstance) ? "  • " + Ui.tr("active") : ""));
            title.setForeground(Theme.TEXT);
            sub.setText(Ui.tr("Minecraft ") + v.mcVersion + "  •  " + (v.fabric() ? "Fabric" : "Vanilla"));
            return this;
        }

        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(Theme.CARD);
            g.fillRoundRect(0, 2, getWidth(), getHeight() - 4, 12, 12);
            if (selected) g.setColor(Theme.SELECT);
            g.fillRoundRect(0, 2, getWidth(), getHeight() - 4, 12, 12);
            if (selected) {
                g.setColor(Color.WHITE);
                g.fillRoundRect(0, 2, 4, getHeight() - 4, 4, 4);
            }
            g.dispose();
        }
    }
}
