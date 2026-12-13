package dev.kusai.launcher.ui;

import dev.kusai.launcher.auth.MicrosoftAuth;
import dev.kusai.launcher.core.Account;
import dev.kusai.launcher.core.Settings;
import dev.kusai.launcher.cosmetics.CosmeticsManager;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.datatransfer.StringSelection;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class AccountsPanel extends JPanel {
    private final MainFrame frame;
    private final DefaultListModel<Account> model = new DefaultListModel<>();
    private final JList<Account> list = new JList<>(model);
    private final Map<Account, ImageIcon> avatars = new ConcurrentHashMap<>();

    public AccountsPanel(MainFrame frame) {
        super(new BorderLayout());
        this.frame = frame;
        JPanel page = Ui.page("Accounts", "Use a premium (Microsoft) account, a cracked (offline) account, or both.");
        add(page);

        list.setCellRenderer(new Renderer());
        list.setFixedCellHeight(72);
        list.setOpaque(false);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        actions.setOpaque(false);
        JButton premium = Ui.primary("Add premium account", "plus");
        premium.addActionListener(e -> addPremium());
        JButton cracked = Ui.button("Add cracked account", "plus");
        cracked.addActionListener(e -> addCracked());
        JButton use = Ui.button("Use this account", null);
        use.addActionListener(e -> {
            int i = list.getSelectedIndex();
            if (i < 0) return;
            Settings.get().selectedAccount = i;
            Settings.get().save();
            list.repaint();
        });
        JButton remove = Ui.button("Remove", "trash");
        remove.addActionListener(e -> remove());
        actions.add(premium);
        actions.add(cracked);
        actions.add(use);
        actions.add(remove);

        JPanel help = Ui.card();
        help.setLayout(new BorderLayout());
        help.add(Ui.para("<b style='color:#FFFFFF'>Premium</b> is your bought Minecraft account: play on any server, including Hypixel and other online-mode servers. "
                + "<br><br><b style='color:#FFFFFF'>Cracked</b> needs only a username: singleplayer, LAN, and servers that allow cracked players "
                + "(\"online-mode=false\"), like the servers you make in My Servers with \"Allow cracked accounts\" on.", 640));

        JPanel body = new JPanel(new BorderLayout(0, 12));
        body.setOpaque(false);
        body.add(actions, BorderLayout.NORTH);
        body.add(Ui.scroll(list), BorderLayout.CENTER);
        body.add(help, BorderLayout.SOUTH);
        page.add(body, BorderLayout.CENTER);
    }

    public void refresh() {
        model.clear();
        avatars.clear();
        for (Account a : Settings.get().accounts) {
            model.addElement(a);
            Ui.async(this, () -> CosmeticsManager.avatar(a, 44), img -> { avatars.put(a, new ImageIcon(img)); list.repaint(); });
        }
    }

    private void addAccount(Account a) {
        Settings s = Settings.get();
        s.accounts.removeIf(x -> x.type == a.type && x.username.equalsIgnoreCase(a.username));
        s.accounts.add(a);
        s.selectedAccount = s.accounts.size() - 1;
        s.save();
        refresh();
        list.setSelectedIndex(s.selectedAccount);
    }

    private void addCracked() {
        String name = JOptionPane.showInputDialog(this, Ui.tr("Username (3-16 letters, numbers or _):"), "Add cracked account", JOptionPane.PLAIN_MESSAGE);
        if (name == null) return;
        name = name.trim();
        if (!name.matches("[A-Za-z0-9_]{3,16}")) {
            Ui.info(this, "Usernames must be 3-16 characters: letters, numbers and _ only.");
            return;
        }
        addAccount(Account.offline(name));
    }

    private void addPremium() {
        String clientId = MicrosoftAuth.clientId();
        if (clientId.isBlank()) {
            int r = JOptionPane.showConfirmDialog(this, Ui.tr("Premium login needs a one-time setup: a free Microsoft app ID.\nOpen Settings to set it up now?"),
                    "Premium login", JOptionPane.YES_NO_OPTION);
            if (r == JOptionPane.YES_OPTION) frame.show("settings");
            return;
        }
        JDialog dlg = new JDialog(SwingUtilities.getWindowAncestor(this), Ui.tr("Sign in with Microsoft"), Dialog.ModalityType.APPLICATION_MODAL);
        JPanel p = new JPanel(new BorderLayout(0, 14));
        p.setBorder(new EmptyBorder(22, 26, 22, 26));
        JLabel msg = new JLabel(Ui.tr("Getting a sign-in code…"));
        JLabel code = new JLabel(Ui.tr(" "));
        code.setFont(Theme.font(Font.BOLD, 34f));
        code.setForeground(Color.WHITE);
        code.setHorizontalAlignment(SwingConstants.CENTER);
        JLabel status = Ui.muted(" ");
        JButton copyOpen = Ui.primary("Copy code & open browser", null);
        copyOpen.setEnabled(false);
        JButton cancel = Ui.button("Cancel", null);
        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        btns.add(cancel);
        btns.add(copyOpen);
        p.add(msg, BorderLayout.NORTH);
        p.add(code, BorderLayout.CENTER);
        JPanel south = new JPanel(new BorderLayout(0, 10));
        south.add(status, BorderLayout.NORTH);
        south.add(btns, BorderLayout.SOUTH);
        p.add(south, BorderLayout.SOUTH);
        dlg.setContentPane(p);
        dlg.setSize(460, 260);
        dlg.setLocationRelativeTo(this);

        Thread worker = new Thread(() -> {
            try {
                MicrosoftAuth.DeviceCode dc = MicrosoftAuth.startDeviceCode(clientId);
                SwingUtilities.invokeLater(() -> {
                    msg.setText(Ui.tr("<html>Go to <b>") + dc.verificationUri() + "</b> and enter this code:</html>");
                    code.setText(dc.userCode());
                    status.setText(Ui.tr("Waiting for you to sign in…"));
                    copyOpen.setEnabled(true);
                    Runnable go = () -> {
                        Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(dc.userCode()), null);
                        Ui.browse(dc.verificationUri());
                    };
                    copyOpen.setText(Ui.tr("Open sign-in page again"));
                    copyOpen.addActionListener(e -> go.run());
                    // Like other clients: copy the code and open the Microsoft page straight away.
                    go.run();
                    status.setText(Ui.tr("Code copied. Paste it in the browser, then sign in with your Microsoft account."));
                });
                Account a = MicrosoftAuth.pollAndLogin(clientId, dc, s -> SwingUtilities.invokeLater(() -> status.setText(s)));
                SwingUtilities.invokeLater(() -> {
                    dlg.dispose();
                    addAccount(a);
                    Ui.info(this, "Signed in as " + a.username + ".");
                });
            } catch (Exception ex) {
                SwingUtilities.invokeLater(() -> {
                    if (!dlg.isVisible()) return;
                    dlg.dispose();
                    Ui.error(this, ex);
                });
            }
        }, "ms-login");
        worker.setDaemon(true);
        cancel.addActionListener(e -> { worker.interrupt(); dlg.dispose(); });
        worker.start();
        dlg.setVisible(true);
    }

    private void remove() {
        Account a = list.getSelectedValue();
        if (a == null) return;
        if (JOptionPane.showConfirmDialog(this, Ui.tr("Remove ") + a.username + "?", "Remove account", JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
        Settings s = Settings.get();
        Account active = s.account();
        s.accounts.remove(a);
        s.selectedAccount = active == null || active == a ? (s.accounts.isEmpty() ? -1 : 0) : s.accounts.indexOf(active);
        s.save();
        refresh();
    }

    private class Renderer extends JPanel implements ListCellRenderer<Account> {
        private final JLabel icon = new JLabel(), name = new JLabel(), sub = new JLabel();
        private boolean selected;

        Renderer() {
            super(new BorderLayout(14, 0));
            setOpaque(false);
            setBorder(new EmptyBorder(12, 14, 12, 14));
            name.setFont(Theme.font(Font.BOLD, 15f));
            name.setForeground(Theme.TEXT);
            sub.setForeground(Theme.MUTED);
            JPanel t = new JPanel(new GridLayout(2, 1));
            t.setOpaque(false);
            t.add(name);
            t.add(sub);
            add(icon, BorderLayout.WEST);
            add(t, BorderLayout.CENTER);
        }

        public Component getListCellRendererComponent(JList<? extends Account> l, Account a, int idx, boolean sel, boolean focus) {
            selected = sel;
            icon.setIcon(avatars.get(a));
            icon.setPreferredSize(new Dimension(44, 44));
            boolean active = idx == Settings.get().selectedAccount;
            name.setText(a.username + (active ? "   ✔ " + Ui.tr("in use") : ""));
            sub.setText(Ui.tr(a.premium() ? "Premium • Microsoft account" : "Cracked • offline account"));
            sub.setForeground(a.premium() ? Color.WHITE : Theme.MUTED);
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
}
