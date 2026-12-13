package dev.kusai.launcher.ui;

import dev.kusai.launcher.core.Dirs;
import dev.kusai.launcher.core.Settings;

import javax.swing.*;
import java.awt.*;

public class SettingsPanel extends JPanel {
    private final JSlider ram;
    private final JLabel ramLabel = new JLabel();
    private final JTextField javaPath = new JTextField();
    private final JTextField jvmArgs = new JTextField();
    private final JCheckBox minimize = new JCheckBox(Ui.tr("Minimize the launcher while playing"));
    private final JTextField clientId = new JTextField();
    private final JPasswordField cfKey = new JPasswordField();

    public SettingsPanel(MainFrame frame) {
        super(new BorderLayout());
        JPanel page = Ui.page("Settings", null);
        add(page);
        Settings s = Settings.get();
        JPanel appearance = appearanceCard(frame, s);

        long totalMb = totalMemoryMb();
        int max = (int) Math.max(4096, Math.min(32768, totalMb - 1024));
        ram = new JSlider(1024, max, Math.min(s.ramMb, max));
        ram.setMajorTickSpacing(1024);
        ram.setSnapToTicks(false);
        ram.addChangeListener(e -> ramLabel.setText(String.format("%.1f GB", ram.getValue() / 1024.0)));
        ramLabel.setText(String.format("%.1f GB", ram.getValue() / 1024.0));
        JPanel ramRow = new JPanel(new BorderLayout(10, 0));
        ramRow.setOpaque(false);
        ramRow.add(ram);
        ramRow.add(ramLabel, BorderLayout.EAST);

        javaPath.setText(s.javaPath);
        javaPath.putClientProperty("JTextField.placeholderText", Ui.tr("Automatic (recommended): the right Java is downloaded for each version"));
        JButton browse = Ui.button("Browse…", null);
        browse.addActionListener(e -> {
            java.io.File f = Ui.openFile(this, "Choose Java", null);
            if (f != null) javaPath.setText(f.getAbsolutePath());
        });
        JPanel javaRow = new JPanel(new BorderLayout(8, 0));
        javaRow.setOpaque(false);
        javaRow.add(javaPath);
        javaRow.add(browse, BorderLayout.EAST);
        jvmArgs.setText(s.extraJvmArgs);
        minimize.setSelected(s.closeOnLaunch);

        JPanel game = Ui.card();
        game.setLayout(new BorderLayout(0, 8));
        game.add(Ui.heading("Game"), BorderLayout.NORTH);
        game.add(new Ui.Form()
                .add("Memory (RAM)", ramRow)
                .full(Ui.para("4 GB is plenty for most players. Give modpacks 6-8 GB. Too much RAM can cause stutters. Your computer has "
                        + String.format("%.0f GB", totalMb / 1024.0) + ".", 640))
                .add("Java", javaRow)
                .add("Extra JVM arguments", jvmArgs)
                .full(minimize), BorderLayout.CENTER);

        clientId.setText(s.microsoftClientId);
        clientId.putClientProperty("JTextField.placeholderText", Ui.tr("Application (client) ID, e.g. 00000000-0000-0000-0000-000000000000"));
        JButton azure = Ui.button("Open Azure portal", null);
        azure.addActionListener(e -> Ui.browse("https://portal.azure.com/#view/Microsoft_AAD_RegisteredApps/ApplicationsListBlade"));
        JButton review = Ui.button("Request Minecraft API access", null);
        review.addActionListener(e -> Ui.browse("https://aka.ms/mce-reviewappid"));
        JPanel msBtns = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        msBtns.setOpaque(false);
        msBtns.add(azure);
        msBtns.add(review);
        JPanel ms = Ui.card();
        ms.setLayout(new BorderLayout(0, 8));
        ms.add(Ui.heading("Microsoft login (premium accounts), one-time setup"), BorderLayout.NORTH);
        ms.add(new Ui.Form()
                .full(Ui.para("Every launcher needs its own Microsoft app ID to sign in premium accounts. It's free:<br>"
                        + "1. In the Azure portal, click <b>New registration</b>, name it (e.g. KusaiClient) and choose "
                        + "<b>Personal Microsoft accounts only</b>.<br>"
                        + "2. Open <b>Authentication</b>, turn on <b>Allow public client flows</b>, and save.<br>"
                        + "3. Copy the <b>Application (client) ID</b> and paste it below.<br>"
                        + "4. Submit it with <b>Request Minecraft API access</b>. Mojang must approve it before premium login works; it usually takes a few days. "
                        + "Cracked accounts work right away.", 640))
                .full(msBtns)
                .add("Client ID", clientId), BorderLayout.CENTER);

        cfKey.setText(s.curseforgeApiKey);
        JButton cfLink = Ui.button("Get a free key", null);
        cfLink.addActionListener(e -> Ui.browse("https://console.curseforge.com/"));
        JPanel cfRow = new JPanel(new BorderLayout(8, 0));
        cfRow.setOpaque(false);
        cfRow.add(cfKey);
        cfRow.add(cfLink, BorderLayout.EAST);
        JPanel cf = Ui.card();
        cf.setLayout(new BorderLayout(0, 8));
        cf.add(Ui.heading("CurseForge"), BorderLayout.NORTH);
        cf.add(new Ui.Form()
                .full(Ui.para("Modrinth works without setup. To also browse CurseForge, create a free API key at console.curseforge.com and paste it here.", 640))
                .add("API key", cfRow), BorderLayout.CENTER);

        JButton save = Ui.primary("Save settings", null);
        save.addActionListener(e -> {
            s.ramMb = ram.getValue();
            s.javaPath = javaPath.getText().trim();
            s.extraJvmArgs = jvmArgs.getText().trim();
            s.closeOnLaunch = minimize.isSelected();
            s.microsoftClientId = clientId.getText().trim();
            s.curseforgeApiKey = new String(cfKey.getPassword()).trim();
            s.save();
            Ui.info(this, "Settings saved.");
        });
        JButton data = Ui.button("Open data folder", "folder");
        data.addActionListener(e -> Ui.open(Dirs.ROOT.toFile()));
        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        bottom.setOpaque(false);
        bottom.add(data);
        bottom.add(save);

        JPanel col = new JPanel();
        col.setLayout(new BoxLayout(col, BoxLayout.Y_AXIS));
        col.setOpaque(false);
        for (JComponent c : new JComponent[]{appearance, game, ms, cf}) {
            c.setAlignmentX(LEFT_ALIGNMENT);
            col.add(c);
            col.add(Box.createVerticalStrut(14));
        }
        bottom.setAlignmentX(LEFT_ALIGNMENT);
        col.add(bottom);
        JPanel wrap = new JPanel(new BorderLayout());
        wrap.setOpaque(false);
        wrap.add(col, BorderLayout.NORTH);
        page.add(Ui.scroll(wrap), BorderLayout.CENTER);
    }

    private JPanel appearanceCard(MainFrame frame, Settings s) {
        JComboBox<dev.kusai.launcher.core.I18n.Language> lang = new JComboBox<>(dev.kusai.launcher.core.I18n.LANGUAGES.toArray(new dev.kusai.launcher.core.I18n.Language[0]));
        lang.setMaximumRowCount(14);
        lang.setRenderer(new DefaultListCellRenderer() {
            @Override public Component getListCellRendererComponent(JList<?> l, Object v, int i, boolean sel, boolean f) {
                super.getListCellRendererComponent(l, v, i, sel, f);
                if (v instanceof dev.kusai.launcher.core.I18n.Language lg) setFont(dev.kusai.launcher.core.I18n.fontFor(lg, 13f));
                return this;
            }
        });
        lang.setSelectedItem(dev.kusai.launcher.core.I18n.find(s.language));
        lang.addActionListener(e -> {
            var chosen = (dev.kusai.launcher.core.I18n.Language) lang.getSelectedItem();
            if (chosen == null || chosen.code().equals(s.language)) return;
            s.language = chosen.code();
            s.save();
            frame.restartUi();
        });

        String[] modeIds = {"aura", "image_aura", "image"};
        JComboBox<String> mode = new JComboBox<>(new String[]{Ui.tr("Animated aura"), Ui.tr("My picture + aura"), Ui.tr("My picture only")});
        mode.setSelectedIndex(Math.max(0, java.util.Arrays.asList(modeIds).indexOf(s.backgroundMode)));
        JLabel picName = Ui.muted(s.backgroundImage == null || s.backgroundImage.isBlank() ? "No picture chosen" : new java.io.File(s.backgroundImage).getName());
        JButton choose = Ui.button("Choose picture or GIF\u2026", "folder");
        JButton remove = Ui.button("Remove", "trash");
        JSlider dim = new JSlider(0, 90, s.backgroundDim);
        dim.addChangeListener(e -> { s.backgroundDim = dim.getValue(); frame.repaint(); if (!dim.getValueIsAdjusting()) s.save(); });
        mode.addActionListener(e -> {
            s.backgroundMode = modeIds[mode.getSelectedIndex()];
            if (!s.backgroundMode.equals("aura") && (s.backgroundImage == null || s.backgroundImage.isBlank())) choose.doClick();
            s.save();
            frame.repaint();
        });
        choose.addActionListener(e -> {
            java.io.File f = Ui.openFile(this, "Choose a background picture", Ui.picturesDir(), "png", "jpg", "jpeg", "gif");
            if (f == null) return;
            try {
                removeOldBackground(s.backgroundImage);
                java.nio.file.Path dest = dev.kusai.launcher.core.Dirs.ensure(dev.kusai.launcher.core.Dirs.ROOT.resolve("backgrounds")).resolve(System.currentTimeMillis() + "-" + f.getName());
                java.nio.file.Files.copy(f.toPath(), dest);
                s.backgroundImage = dest.toAbsolutePath().toString();
                if (s.backgroundMode.equals("aura")) { s.backgroundMode = "image_aura"; mode.setSelectedIndex(1); }
                s.save();
                picName.setText(f.getName());
                remove.setVisible(true);
                frame.repaint();
            } catch (Exception ex) {
                Ui.error(this, ex);
            }
        });
        remove.setVisible(s.backgroundImage != null && !s.backgroundImage.isBlank());
        remove.setToolTipText(Ui.tr("Remove"));
        remove.addActionListener(e -> {
            removeOldBackground(s.backgroundImage);
            s.backgroundImage = null;
            s.backgroundMode = "aura";
            mode.setSelectedIndex(0);
            s.save();
            picName.setText(Ui.tr("No picture chosen"));
            remove.setVisible(false);
            frame.repaint();
        });
        JPanel picButtons = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        picButtons.setOpaque(false);
        picButtons.add(choose);
        picButtons.add(remove);
        JPanel picRow = new JPanel(new BorderLayout(10, 0));
        picRow.setOpaque(false);
        picRow.add(picButtons, BorderLayout.WEST);
        picRow.add(picName, BorderLayout.CENTER);

        JCheckBox thunder = new JCheckBox(Ui.tr("Thunder sounds with the lightning"), Settings.get().thunderSound);
        thunder.setOpaque(false);
        thunder.addActionListener(e -> {
            Settings.get().thunderSound = thunder.isSelected();
            try { Settings.get().save(); } catch (Exception ignored) {}
        });

        JPanel card = Ui.card();
        card.setLayout(new BorderLayout(0, 8));
        card.add(Ui.heading("Appearance"), BorderLayout.NORTH);
        card.add(new Ui.Form()
                .add("Language", lang)
                .add("Background", mode)
                .add("Picture", picRow)
                .add("Darken picture", dim)
                .full(thunder), BorderLayout.CENTER);
        return card;
    }

    private static long totalMemoryMb() {
        try {
            var os = (com.sun.management.OperatingSystemMXBean) java.lang.management.ManagementFactory.getOperatingSystemMXBean();
            return os.getTotalMemorySize() / (1024 * 1024);
        } catch (Throwable t) {
            return 8192;
        }
    }

    /** Deletes a background KusaiClient copied earlier (never the player's own original file). */
    private static void removeOldBackground(String path) {
        if (path == null || path.isBlank()) return;
        try {
            java.nio.file.Path p = java.nio.file.Paths.get(path).toAbsolutePath().normalize();
            java.nio.file.Path dir = dev.kusai.launcher.core.Dirs.ROOT.resolve("backgrounds").toAbsolutePath().normalize();
            if (p.startsWith(dir)) java.nio.file.Files.deleteIfExists(p);
        } catch (Exception ignored) {}
    }
}
