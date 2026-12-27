package dev.kusai.launcher.ui;

import dev.kusai.launcher.core.*;
import dev.kusai.launcher.cosmetics.CosmeticsManager;
import dev.kusai.launcher.game.GameLauncher;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.geom.Path2D;

public class PlayPanel extends JPanel {
    private final MainFrame frame;
    private final JComboBox<Instance> profileBox = new JComboBox<>();
    private final JComboBox<Account> accountBox = new JComboBox<>();
    private final JLabel avatar = new JLabel();
    private final AvatarView avatar3d = new AvatarView(230, 250);
    private final JButton playButton = new AuraButton(Ui.tr("PLAY"));
    private final JProgressBar bar = new JProgressBar(0, 1000);
    private final JLabel status = new JLabel(Ui.tr("Ready"));
    private final JTextArea log = new JTextArea();
    private final JScrollPane logScroll;
    private final JLabel info = new JLabel();
    private boolean refreshing;
    private Process game;

    public PlayPanel(MainFrame frame) {
        super(new BorderLayout());
        this.frame = frame;
        setOpaque(false);

        JPanel hero = new JPanel();
        hero.setOpaque(false);
        hero.setLayout(new BoxLayout(hero, BoxLayout.Y_AXIS));
        hero.setBorder(new EmptyBorder(46, 0, 20, 0));
        JLabel tag = new JLabel(Ui.tr("MINECRAFT CLIENT"));
        tag.setFont(Theme.font(Font.BOLD, 11f).deriveFont(java.util.Map.of(java.awt.font.TextAttribute.TRACKING, 0.35f)));
        tag.setForeground(Theme.MUTED);
        tag.setBorder(new EmptyBorder(0, 42, 0, 0));
        JPanel t1 = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        t1.setOpaque(false);
        t1.setBorder(new EmptyBorder(0, 4, 0, 0));
        PixelTitle big = new PixelTitle("KUSAI", 9, 1, true);
        t1.add(big);
        JPanel clientCol = new JPanel();
        clientCol.setOpaque(false);
        clientCol.setLayout(new BoxLayout(clientCol, BoxLayout.Y_AXIS));
        clientCol.add(Box.createVerticalStrut(9 * 3 + 9 * 7 - 4 * 7 - 2));
        clientCol.add(new PixelTitle("CLIENT", 4, 1, false));
        t1.add(clientCol);
        t1.setMaximumSize(new Dimension(Integer.MAX_VALUE, big.getPreferredSize().height));
        JLabel t2 = new JLabel(Ui.tr("Smooth. Fast. Yours.  HUD, zoom, capes and FPS boost built in."));
        t2.setFont(Theme.font(Font.PLAIN, 15f));
        t2.setForeground(new Color(255, 255, 255, 190));
        t2.setBorder(new EmptyBorder(0, 40, 0, 0));
        for (JComponent comp : new JComponent[]{tag, t1, t2}) {
            comp.setAlignmentX(LEFT_ALIGNMENT);
            hero.add(comp);
        }
        JPanel heroRow = new JPanel(new BorderLayout());
        heroRow.setOpaque(false);
        heroRow.add(hero, BorderLayout.CENTER);
                avatar3d.setOnClick(() -> frame.show("cosmetics"), "Click to customise");
        if (Settings.get().launcherIntro) avatar3d.playIntro();
        JPanel avWrap = new JPanel(new BorderLayout());
        avWrap.setOpaque(false);
        avWrap.setBorder(new EmptyBorder(12, 0, 0, 36));
        avWrap.add(avatar3d);
        heroRow.add(avWrap, BorderLayout.EAST);
        add(heroRow, BorderLayout.NORTH);

        // Launch bar
        JPanel launch = Ui.card();
        launch.setLayout(new GridBagLayout());
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(0, 6, 0, 6);
        c.fill = GridBagConstraints.HORIZONTAL;

        avatar.setPreferredSize(new Dimension(48, 48));
        c.gridx = 0; c.gridheight = 2;
        launch.add(avatar, c);
        c.gridheight = 1;
        c.gridx = 1; c.gridy = 0; c.weightx = 1;
        launch.add(Ui.muted("Player name"), c);
        c.gridy = 1;
        accountBox.setRenderer(new DefaultListCellRenderer() {
            @Override public Component getListCellRendererComponent(JList<?> l, Object v, int i, boolean sel, boolean f) {
                if (v instanceof dev.kusai.launcher.core.Account a) {
                    String kind = Ui.tr(a.premium() ? "Premium" : "Cracked");
                    String grey = sel && i >= 0 ? "#555555" : "#8A8A8A";
                    v = "<html><b>" + a.username + "</b>&nbsp;&nbsp;<span style='color:" + grey + "'>" + kind + "</span></html>";
                }
                return super.getListCellRendererComponent(l, v, i, sel, f);
            }
        });
        launch.add(accountBox, c);

        c.gridx = 2; c.gridy = 0;
        launch.add(Ui.muted("Version / profile"), c);
        c.gridy = 1;
        JPanel profRow = new JPanel(new BorderLayout(6, 0));
        profRow.setOpaque(false);
        profRow.add(profileBox, BorderLayout.CENTER);
        JButton change = Ui.button("Change", "versions");
        change.setToolTipText(Ui.tr("Change the Minecraft version or make a new profile"));
        change.addActionListener(e -> frame.show("versions"));
        profRow.add(change, BorderLayout.EAST);
        launch.add(profRow, c);

        playButton.addActionListener(e -> play());
        c.gridx = 3; c.gridy = 0; c.gridheight = 2; c.weightx = 0; c.fill = GridBagConstraints.NONE;
        launch.add(playButton, c);

        // Progress + log
        bar.setPreferredSize(new Dimension(0, 6));
        bar.setForeground(Color.WHITE);
        status.setForeground(Theme.MUTED);
        info.setForeground(Theme.MUTED);
        log.setEditable(false);
        log.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        log.setBackground(Theme.LOG_BG);
        log.setForeground(Theme.LOG_TEXT);
        log.setBorder(new EmptyBorder(8, 10, 8, 10));
        logScroll = new JScrollPane(log);
        logScroll.setBorder(BorderFactory.createLineBorder(Theme.BORDER));
        logScroll.setVisible(false);
        JToggleButton showLog = new JToggleButton(Ui.tr("Show game log"));
        showLog.addActionListener(e -> { logScroll.setVisible(showLog.isSelected()); revalidate(); });
        JButton folder = Ui.button("Open profile folder", "folder");
        folder.addActionListener(e -> { Instance i = (Instance) profileBox.getSelectedItem(); if (i != null) Ui.open(i.dir().toFile()); });

        JPanel statusRow = new JPanel(new BorderLayout(10, 0));
        statusRow.setOpaque(false);
        statusRow.add(status, BorderLayout.CENTER);
        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        btns.setOpaque(false);
        btns.add(folder);
        btns.add(showLog);
        statusRow.add(btns, BorderLayout.EAST);

        JPanel bottom = new JPanel();
        bottom.setLayout(new BoxLayout(bottom, BoxLayout.Y_AXIS));
        bottom.setOpaque(false);
        bottom.setBorder(new EmptyBorder(20, 28, 20, 28));
        for (JComponent comp : new JComponent[]{launch, (JComponent) Box.createVerticalStrut(10), info, (JComponent) Box.createVerticalStrut(12), bar, (JComponent) Box.createVerticalStrut(8), statusRow}) {
            comp.setAlignmentX(LEFT_ALIGNMENT);
            bottom.add(comp);
        }
        JPanel center = new JPanel(new BorderLayout());
        center.setOpaque(false);
        center.add(bottom, BorderLayout.NORTH);
        JPanel logWrap = new JPanel(new BorderLayout());
        logWrap.setOpaque(false);
        logWrap.setBorder(new EmptyBorder(0, 28, 20, 28));
        logWrap.add(logScroll);
        center.add(logWrap, BorderLayout.CENTER);
        add(center, BorderLayout.CENTER);

        profileBox.addActionListener(e -> {
            if (refreshing) return;
            Instance i = (Instance) profileBox.getSelectedItem();
            if (i != null) { Settings.get().selectedInstance = i.name; Settings.get().save(); }
            updateInfo();
        });
        accountBox.addActionListener(e -> {
            if (refreshing) return;
            Settings.get().selectedAccount = accountBox.getSelectedIndex();
            Settings.get().save();
            updateAvatar();
        });
        refresh();
    }

    public void refresh() {
        refreshing = true;
        Settings s = Settings.get();
        profileBox.removeAllItems();
        for (Instance i : s.instances) profileBox.addItem(i);
        profileBox.setSelectedItem(s.instance());
        accountBox.removeAllItems();
        for (Account a : s.accounts) accountBox.addItem(a);
        if (s.account() != null) accountBox.setSelectedItem(s.account());
        refreshing = false;
        updateAvatar();
        updateInfo();
    }

    private void updateAvatar() {
        Account a = (Account) accountBox.getSelectedItem();
        Ui.async(this, () -> CosmeticsManager.avatar(a, 48), img -> avatar.setIcon(new ImageIcon(img)));
        avatar3d.setAnim(AvatarView.Anim.of(Settings.get().avatarAnim));
        Ui.async(this, () -> new Object[]{a == null ? null : CosmeticsManager.skinImage(a), CosmeticsManager.selectedCapeImage(), CosmeticsManager.selectedCapeAnim()},
                o -> {
                    avatar3d.setLook((java.awt.image.BufferedImage) o[0], a != null && "slim".equals(a.skinModel), (java.awt.image.BufferedImage) o[1]);
                    avatar3d.setCapeAnimation((CosmeticsManager.CapeAnim) o[2]);
                });
    }

    private void updateInfo() {
        Instance i = (Instance) profileBox.getSelectedItem();
        if (i == null) { info.setText(Ui.tr("")); return; }
        boolean full = i.fabric() && Settings.CLIENT_MC_VERSION.equals(i.mcVersion);
        String need = "<font color='#FF8080'>KusaiClient main menu, HUD and capes only work on Fabric " + Settings.CLIENT_MC_VERSION
                + " — pick the \"Kusai " + Settings.CLIENT_MC_VERSION + "\" profile</font>";
        String features = full ? "KusaiClient main menu, mods menu (Right Shift), HUD, zoom, capes" + (i.performancePack ? " + FPS boost pack" : "")
                : i.fabric() ? (i.performancePack ? "FPS boost pack<br>" : "") + need
                : "Vanilla, no mods<br>" + need;
        info.setText(Ui.tr("<html>Minecraft <b>") + i.mcVersion + "</b> • " + (i.fabric() ? "Fabric" : "Vanilla") + " • " + features + "</html>");
    }

    private void play() {
        if (game != null && game.isAlive()) return;
        Instance inst = (Instance) profileBox.getSelectedItem();
        Account acc = (Account) accountBox.getSelectedItem();
        if (acc == null) {
            Ui.info(this, "Add an account first. A premium (Microsoft) or cracked (username only) account both work.");
            frame.show("accounts");
            return;
        }
        if (inst == null) return;
        playButton.setEnabled(false);
        playButton.setText(Ui.tr("LAUNCHING…"));
        log.setText(Ui.tr(""));
        Progress p = progress();
        long started = System.currentTimeMillis();
        Ui.async(this, () -> GameLauncher.launch(inst, acc, p), proc -> {
            game = proc;
            Aura.setPaused(true); // no launcher animation while you play: all power goes to the game
            playButton.setText(Ui.tr("PLAYING"));
            status.setText(Ui.tr("Minecraft is running. Press Right Shift in game for the Kusai menu."));
            bar.setValue(1000);
            if (Settings.get().closeOnLaunch) frame.setState(Frame.ICONIFIED);
            new Thread(() -> {
                try { proc.waitFor(); } catch (InterruptedException ignored) {}
                SwingUtilities.invokeLater(() -> {
                    playButton.setEnabled(true);
                    playButton.setText(Ui.tr("PLAY"));
                    int code = proc.exitValue();
                    status.setText(code == 0 ? Ui.tr("Game closed.") : Ui.tr("Game closed with an error (code ") + code + "). Open the game log for details.");
                    bar.setValue(0);
                    frame.setState(Frame.NORMAL);
                    Aura.setPaused(false);
                    if (code != 0) explainCrash(inst, started);
                });
            }).start();
        }, () -> {
            launchFailed();
            status.setText(Ui.tr("Launch failed."));
        });
    }

    /** Tells the player why Minecraft closed, and offers to turn off the mod that caused it. */
    private void explainCrash(Instance inst, long started) {
        String output = log.getText();
        Ui.async(this, () -> java.util.Optional.ofNullable(dev.kusai.launcher.game.CrashCheck.explain(inst.dir(), started, output)), found -> {
            if (found.isEmpty()) return;
            var r = found.get();
            java.util.List<String> options = new java.util.ArrayList<>();
            String off = r.modFile() != null ? Ui.tr("Turn off this mod") : null;
            String open = r.report() != null ? Ui.tr("Open crash report") : null;
            if (off != null) options.add(off);
            if (open != null) options.add(open);
            options.add(Ui.tr("Open mods folder"));
            options.add(Ui.tr("Close"));
            JTextArea msg = new JTextArea(Ui.tr(r.message()));
            msg.setEditable(false);
            msg.setLineWrap(true);
            msg.setWrapStyleWord(true);
            msg.setOpaque(false);
            msg.setColumns(42);
            int pick = JOptionPane.showOptionDialog(frame, msg, Ui.tr("Minecraft closed because of a problem"),
                    JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE, null, options.toArray(), options.get(0));
            String chosen = pick >= 0 ? options.get(pick) : null;
            try {
                if (chosen == null) return;
                if (chosen.equals(off)) {
                    dev.kusai.launcher.game.CrashCheck.disable(r.modFile());
                    inst.autoMods.values().remove(r.modName());
                    Settings.get().save();
                    status.setText(Ui.tr("Turned off ") + r.modName() + Ui.tr(". Press PLAY to try again."));
                } else if (chosen.equals(open)) {
                    Ui.open(r.report().toFile());
                } else if (chosen.equals(Ui.tr("Open mods folder"))) {
                    Ui.open(java.nio.file.Files.createDirectories(inst.dir().resolve("mods")).toFile());
                }
            } catch (Exception e) {
                Ui.error(this, e);
            }
        });
    }

    private Progress progress() {
        return new Progress() {
            public void status(String t) { SwingUtilities.invokeLater(() -> status.setText(t)); }
            public void progress(double f) { SwingUtilities.invokeLater(() -> bar.setValue((int) (f * 1000))); }
            public void log(String line) {
                SwingUtilities.invokeLater(() -> {
                    log.append(line + "\n");
                    if (log.getLineCount() > 4000) {
                        try { log.replaceRange("", 0, log.getLineEndOffset(500)); } catch (Exception ignored) {}
                    }
                    log.setCaretPosition(log.getDocument().getLength());
                });
            }
        };
    }

    public boolean isGameRunning() {
        return game != null && game.isAlive();
    }

    private void launchFailed() {
        playButton.setEnabled(true);
        playButton.setText(Ui.tr("PLAY"));
    }
}
