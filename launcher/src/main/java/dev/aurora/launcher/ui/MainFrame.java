package dev.aurora.launcher.ui;

import dev.aurora.launcher.Main;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.LinkedHashMap;
import java.util.Map;

public class MainFrame extends JFrame {
    private final CardLayout cards = new CardLayout();
    private final JPanel content = new JPanel(cards);
    private final Map<String, JToggleButton> nav = new LinkedHashMap<>();
    private final ButtonGroup navGroup = new ButtonGroup();

    final PlayPanel play;
    final ProfilesPanel profiles;
    final ContentPanel contentPanel;
    final CosmeticsPanel cosmetics;
    final AccountsPanel accounts;
    final ServersPanel servers;
    final SettingsPanel settings;

    public MainFrame() {
        super("Aurora Client");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1180, 740);
        setMinimumSize(new Dimension(980, 640));
        setLocationRelativeTo(null);
        setIconImage(Logo.image(64));

        play = new PlayPanel(this);
        profiles = new ProfilesPanel(this);
        contentPanel = new ContentPanel(this);
        cosmetics = new CosmeticsPanel(this);
        accounts = new AccountsPanel(this);
        servers = new ServersPanel(this);
        settings = new SettingsPanel(this);

        JPanel side = new JPanel();
        side.setLayout(new BoxLayout(side, BoxLayout.Y_AXIS));
        side.setBackground(Theme.SIDEBAR);
        side.setBorder(new EmptyBorder(20, 14, 16, 14));
        side.setPreferredSize(new Dimension(210, 0));

        JLabel logo = new JLabel("AURORA", new ImageIcon(Logo.image(30)), SwingConstants.LEFT);
        logo.setFont(Theme.font(Font.BOLD, 20f));
        logo.setForeground(Theme.TEXT);
        logo.setIconTextGap(10);
        logo.setAlignmentX(LEFT_ALIGNMENT);
        side.add(logo);
        JLabel sub = new JLabel("CLIENT  •  v" + Main.VERSION);
        sub.setForeground(Theme.MUTED);
        sub.setFont(Theme.font(Font.BOLD, 10f));
        sub.setBorder(new EmptyBorder(2, 41, 22, 0));
        sub.setAlignmentX(LEFT_ALIGNMENT);
        side.add(sub);

        addPage(side, "play", "Play", "play", play);
        addPage(side, "versions", "Versions", "versions", profiles);
        addPage(side, "content", "Mods & Packs", "content", contentPanel);
        addPage(side, "cosmetics", "Capes & Skins", "cosmetics", cosmetics);
        addPage(side, "servers", "My Servers", "servers", servers);
        side.add(Box.createVerticalGlue());
        addPage(side, "accounts", "Accounts", "accounts", accounts);
        addPage(side, "settings", "Settings", "settings", settings);

        content.setBackground(Theme.BG);
        JPanel root = new JPanel(new BorderLayout());
        root.add(side, BorderLayout.WEST);
        root.add(content, BorderLayout.CENTER);
        setContentPane(root);
        show("play");
    }

    private void addPage(JPanel side, String id, String label, String icon, JComponent page) {
        content.add(page, id);
        JToggleButton b = new JToggleButton(label, Icons.of(icon, 18, Theme.MUTED));
        b.setSelectedIcon(Icons.of(icon, 18, Color.WHITE));
        b.setHorizontalAlignment(SwingConstants.LEFT);
        b.setIconTextGap(12);
        b.setFont(Theme.font(Font.BOLD, 13.5f));
        b.setFocusPainted(false);
        b.setBorder(new EmptyBorder(10, 12, 10, 12));
        b.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
        b.setAlignmentX(LEFT_ALIGNMENT);
        b.putClientProperty("JButton.buttonType", "borderless");
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.addActionListener(e -> show(id));
        navGroup.add(b);
        nav.put(id, b);
        side.add(b);
        side.add(Box.createVerticalStrut(4));
    }

    public void show(String id) {
        cards.show(content, id);
        JToggleButton b = nav.get(id);
        if (b != null) b.setSelected(true);
        nav.forEach((k, v) -> v.setForeground(k.equals(id) ? Color.WHITE : Theme.MUTED));
        switch (id) {
            case "play" -> play.refresh();
            case "versions" -> profiles.refresh();
            case "content" -> contentPanel.refresh();
            case "cosmetics" -> cosmetics.refresh();
            case "accounts" -> accounts.refresh();
            case "servers" -> servers.refresh();
            default -> {}
        }
    }
}
