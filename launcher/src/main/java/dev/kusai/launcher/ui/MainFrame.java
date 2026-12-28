package dev.kusai.launcher.ui;

import dev.kusai.launcher.Main;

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
    final KusaiPacksPanel kusaiPacks;
    final CosmeticsPanel cosmetics;
    final AccountsPanel accounts;
    final ServersPanel servers;
    final SettingsPanel settings;

    public MainFrame() {
        super("KusaiClient");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1180, 740);
        setMinimumSize(new Dimension(980, 640));
        setLocationRelativeTo(null);
        setIconImage(Logo.image(64));

        play = new PlayPanel(this);
        profiles = new ProfilesPanel(this);
        contentPanel = new ContentPanel(this);
        kusaiPacks = new KusaiPacksPanel(this);
        cosmetics = new CosmeticsPanel(this);
        // capes the owner publishes on the owner website show in Capes & Skins
        dev.kusai.launcher.cosmetics.OwnerCapes.start(cosmetics::refresh);
        dev.kusai.launcher.cosmetics.OwnerShields.start(cosmetics::refresh);
        accounts = new AccountsPanel(this);
        servers = new ServersPanel(this);
        settings = new SettingsPanel(this);

        JPanel side = new JPanel() {
            @Override protected void paintComponent(Graphics g) {
                g.setColor(Theme.SIDEBAR);
                g.fillRect(0, 0, getWidth(), getHeight());
                g.setColor(Theme.BORDER);
                g.drawLine(getWidth() - 1, 0, getWidth() - 1, getHeight());
            }
        };
        side.setOpaque(false);
        side.setLayout(new BoxLayout(side, BoxLayout.Y_AXIS));
        side.setBorder(new EmptyBorder(20, 14, 16, 14));
        side.setPreferredSize(new Dimension(210, 0));

        JPanel logo = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        logo.setOpaque(false);
        logo.add(new LogoMark(34));
        JPanel word = new JPanel();
        word.setOpaque(false);
        word.setLayout(new BoxLayout(word, BoxLayout.Y_AXIS));
        word.add(Box.createVerticalStrut(13));
        word.add(new PixelTitle("KUSAI", 4, 1, false));
        logo.add(word);
        logo.setAlignmentX(LEFT_ALIGNMENT);
        logo.setMaximumSize(new Dimension(Integer.MAX_VALUE, logo.getPreferredSize().height));
        side.add(logo);
        Timer logoAnim = new Timer(40, e -> logo.repaint());
        logoAnim.start();
        side.add(Box.createVerticalStrut(22));

        addPage(side, "play", "Play", "play", play);
        addPage(side, "versions", "Versions", "versions", profiles);
        addPage(side, "content", "Mods & Packs", "content", contentPanel);
        addPage(side, "cosmetics", "Capes & Skins", "cosmetics", cosmetics);
        addPage(side, "servers", "My Servers", "servers", servers);
        addPage(side, "kusaipacks", "Kusai Packs", "kusaipacks", kusaiPacks);
        side.add(Box.createVerticalGlue());
        addPage(side, "accounts", "Accounts", "accounts", accounts);
        addPage(side, "settings", "Settings", "settings", settings);
        JLabel sub = new JLabel(Ui.tr("CLIENT  •  v") + Main.VERSION);
        sub.setForeground(Theme.MUTED);
        sub.setFont(Theme.font(Font.BOLD, 10f));
        sub.setBorder(new EmptyBorder(10, 14, 0, 0));
        sub.setAlignmentX(LEFT_ALIGNMENT);
        side.add(sub);

        content.setOpaque(false);
        JPanel root = new Aura(new BorderLayout());
        root.add(side, BorderLayout.WEST);
        root.add(content, BorderLayout.CENTER);
        setContentPane(root);
        root.applyComponentOrientation(dev.kusai.launcher.core.I18n.orientation());
        show("play");
    }

    private void addPage(JPanel side, String id, String label, String icon, JComponent page) {
        page.setOpaque(false);
        content.add(page, id);
        JToggleButton b = new JToggleButton(Ui.tr(label), Icons.of(icon, 18, Theme.MUTED));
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

    /** Rebuild the window, e.g. after the language changes. */
    public void restartUi() {
        if (play.isGameRunning() || dev.kusai.launcher.server.ServerManager.anyRunning()) {
            Ui.info(this, "The new language will be used the next time you open KusaiClient.");
            return;
        }
        dev.kusai.launcher.core.I18n.load(dev.kusai.launcher.core.Settings.get().language);
        UIManager.put("defaultFont", new javax.swing.plaf.FontUIResource(dev.kusai.launcher.core.I18n.fontFamily(), Font.PLAIN, 13));
        com.formdev.flatlaf.FlatLaf.updateUI();
        MainFrame fresh = new MainFrame();
        fresh.setBounds(getBounds());
        fresh.setExtendedState(getExtendedState());
        fresh.setVisible(true);
        fresh.show("settings");
        dispose();
    }

    public void show(String id) {
        cards.show(content, id);
        JToggleButton b = nav.get(id);
        if (b != null) b.setSelected(true);
        nav.forEach((k, v) -> v.setForeground(k.equals(id) ? Color.WHITE : Theme.MUTED));
        repaint();
        switch (id) {
            case "play" -> play.refresh();
            case "versions" -> profiles.refresh();
            case "content" -> contentPanel.refresh();
            case "kusaipacks" -> kusaiPacks.refresh();
            case "cosmetics" -> cosmetics.refresh();
            case "accounts" -> accounts.refresh();
            case "servers" -> servers.refresh();
            default -> {}
        }
    }
}
