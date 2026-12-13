package dev.aurora.launcher.ui;

import dev.aurora.launcher.core.*;
import dev.aurora.launcher.cosmetics.CosmeticsManager;
import dev.aurora.launcher.game.GameLauncher;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.geom.Path2D;

public class PlayPanel extends JPanel {
    private final MainFrame frame;
    private final JComboBox<Instance> profileBox = new JComboBox<>();
    private final JComboBox<Account> accountBox = new JComboBox<>();
    private final JLabel avatar = new JLabel();
    private final JButton playButton = new JButton("PLAY");
    private final JProgressBar bar = new JProgressBar(0, 1000);
    private final JLabel status = new JLabel("Ready");
    private final JTextArea log = new JTextArea();
    private final JScrollPane logScroll;
    private final JLabel info = new JLabel();
    private boolean refreshing;
    private Process game;

    public PlayPanel(MainFrame frame) {
        super(new BorderLayout());
        this.frame = frame;
        setBackground(Theme.BG);

        Hero hero = new Hero();
        hero.setLayout(new BorderLayout());
        hero.setPreferredSize(new Dimension(0, 300));
        JPanel heroText = new JPanel(new GridLayout(0, 1));
        heroText.setOpaque(false);
        heroText.setBorder(new EmptyBorder(0, 36, 36, 0));
        JLabel t1 = new JLabel("AURORA CLIENT");
        t1.setFont(Theme.font(Font.BOLD, 44f));
        t1.setForeground(Color.WHITE);
        JLabel t2 = new JLabel("Smooth. Fast. Yours. HUD, zoom, capes and FPS boost built in.");
        t2.setFont(Theme.font(Font.PLAIN, 15f));
        t2.setForeground(new Color(255, 255, 255, 200));
        heroText.add(t1);
        heroText.add(t2);
        hero.add(heroText, BorderLayout.SOUTH);
        add(hero, BorderLayout.NORTH);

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
        launch.add(Ui.muted("Account"), c);
        c.gridy = 1;
        launch.add(accountBox, c);

        c.gridx = 2; c.gridy = 0;
        launch.add(Ui.muted("Version / profile"), c);
        c.gridy = 1;
        JPanel profRow = new JPanel(new BorderLayout(6, 0));
        profRow.setOpaque(false);
        profRow.add(profileBox, BorderLayout.CENTER);
        JButton change = Ui.button("Change", "versions");
        change.setToolTipText("Change the Minecraft version or make a new profile");
        change.addActionListener(e -> frame.show("versions"));
        profRow.add(change, BorderLayout.EAST);
        launch.add(profRow, c);

        playButton.setFont(Theme.font(Font.BOLD, 20f));
        playButton.setIcon(Icons.of("play", 20, Color.WHITE));
        playButton.setIconTextGap(10);
        playButton.setForeground(Color.WHITE);
        playButton.setBackground(Theme.ACCENT);
        playButton.putClientProperty("JButton.buttonType", "default");
        playButton.setPreferredSize(new Dimension(210, 60));
        playButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        playButton.addActionListener(e -> play());
        c.gridx = 3; c.gridy = 0; c.gridheight = 2; c.weightx = 0; c.fill = GridBagConstraints.NONE;
        launch.add(playButton, c);

        // Progress + log
        bar.setPreferredSize(new Dimension(0, 6));
        bar.setForeground(Theme.ACCENT);
        status.setForeground(Theme.MUTED);
        info.setForeground(Theme.MUTED);
        log.setEditable(false);
        log.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        log.setBackground(new Color(0x0B0D12));
        log.setForeground(new Color(0xB8BDCB));
        log.setBorder(new EmptyBorder(8, 10, 8, 10));
        logScroll = new JScrollPane(log);
        logScroll.setBorder(BorderFactory.createLineBorder(Theme.BORDER));
        logScroll.setVisible(false);
        JToggleButton showLog = new JToggleButton("Show game log");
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
    }

    private void updateInfo() {
        Instance i = (Instance) profileBox.getSelectedItem();
        if (i == null) { info.setText(""); return; }
        boolean full = i.fabric() && Settings.CLIENT_MC_VERSION.equals(i.mcVersion);
        String features = full ? "Aurora HUD, zoom, capes" + (i.performancePack ? " + FPS boost pack" : "")
                : i.fabric() ? (i.performancePack ? "FPS boost pack (Aurora HUD and capes need " + Settings.CLIENT_MC_VERSION + ")" : "Aurora HUD and capes need " + Settings.CLIENT_MC_VERSION)
                : "Vanilla: no mods (choose Fabric for the FPS boost pack)";
        info.setText("<html>Minecraft <b>" + i.mcVersion + "</b> • " + (i.fabric() ? "Fabric" : "Vanilla") + " • " + features + "</html>");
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
        playButton.setText("LAUNCHING…");
        log.setText("");
        Progress p = progress();
        Ui.async(this, () -> GameLauncher.launch(inst, acc, p), proc -> {
            game = proc;
            playButton.setText("PLAYING");
            status.setText("Minecraft is running. Press Right Shift in game for the Aurora menu.");
            bar.setValue(1000);
            if (Settings.get().closeOnLaunch) frame.setState(Frame.ICONIFIED);
            new Thread(() -> {
                try { proc.waitFor(); } catch (InterruptedException ignored) {}
                SwingUtilities.invokeLater(() -> {
                    playButton.setEnabled(true);
                    playButton.setText("PLAY");
                    int code = proc.exitValue();
                    status.setText(code == 0 ? "Game closed." : "Game closed with an error (code " + code + "). Open the game log for details.");
                    bar.setValue(0);
                    frame.setState(Frame.NORMAL);
                });
            }).start();
        }, () -> {
            launchFailed();
            status.setText("Launch failed.");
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

    private void launchFailed() {
        playButton.setEnabled(true);
        playButton.setText("PLAY");
    }

    /** Animated-looking banner painted with light ribbons. */
    private static class Hero extends JPanel {
        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth(), h = getHeight();
            g.setPaint(new GradientPaint(0, 0, new Color(0x160C3A), w, h, new Color(0x05242B)));
            g.fillRect(0, 0, w, h);
            Color[] cols = {new Color(124, 92, 255, 120), new Color(34, 211, 238, 100), new Color(52, 211, 153, 80), new Color(236, 72, 153, 60)};
            for (int i = 0; i < cols.length; i++) {
                g.setColor(cols[i]);
                g.setStroke(new BasicStroke(40 + i * 10, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                Path2D p = new Path2D.Float();
                p.moveTo(-50, h * (0.55 + i * 0.08));
                p.curveTo(w * 0.3, h * (0.05 + i * 0.12), w * 0.6, h * (0.9 - i * 0.1), w + 50, h * (0.25 + i * 0.1));
                g.draw(p);
            }
            java.util.Random r = new java.util.Random(11);
            for (int i = 0; i < 70; i++) {
                g.setColor(new Color(255, 255, 255, 60 + r.nextInt(150)));
                int s = 1 + r.nextInt(2);
                g.fillOval(r.nextInt(Math.max(1, w)), r.nextInt(Math.max(1, (int) (h * 0.6))), s, s);
            }
            g.setPaint(new GradientPaint(0, h * 0.5f, new Color(0, 0, 0, 0), 0, h, Theme.BG));
            g.fillRect(0, h / 2, w, h - h / 2 + 1);
            g.dispose();
        }
    }
}
