package dev.kusai.launcher.ui;

import dev.kusai.launcher.content.KusaiPacks;
import dev.kusai.launcher.core.Settings;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.io.File;
import java.util.Arrays;

/**
 * The owner page: after the password, the owner uploads resource packs that every KusaiClient player
 * can install from the Resource Packs page. Uploading needs the owner's GitHub token (saved only on
 * the owner's computer), because the packs are kept on the KusaiClient GitHub project.
 */
public final class OwnerDialog extends JDialog {
    private static boolean unlocked;   // stays open for the rest of this launcher session

    private final Runnable changed;
    private final JPasswordField token = new JPasswordField(28);
    private final DefaultListModel<KusaiPacks.Pack> packs = new DefaultListModel<>();
    private final JList<KusaiPacks.Pack> list = new JList<>(packs);
    private final JLabel status = new JLabel(" ");
    private final JProgressBar bar = new JProgressBar();

    public static void open(Component parent, Runnable changed) {
        if (!unlocked && !askPassword(parent)) return;
        unlocked = true;
        new OwnerDialog(SwingUtilities.getWindowAncestor(parent), changed).setVisible(true);
    }

    private static boolean askPassword(Component parent) {
        JPasswordField pw = new JPasswordField(18);
        JPanel p = new JPanel(new BorderLayout(0, 8));
        p.add(new JLabel(Ui.tr("Owner password:")), BorderLayout.NORTH);
        p.add(pw, BorderLayout.CENTER);
        pw.addAncestorListener(new javax.swing.event.AncestorListener() {
            public void ancestorAdded(javax.swing.event.AncestorEvent e) { SwingUtilities.invokeLater(pw::requestFocusInWindow); }
            public void ancestorRemoved(javax.swing.event.AncestorEvent e) {}
            public void ancestorMoved(javax.swing.event.AncestorEvent e) {}
        });
        while (true) {
            int r = JOptionPane.showConfirmDialog(SwingUtilities.getWindowAncestor(parent), p, Ui.tr("Owner page"),
                    JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE, Icons.of("lock", 28, Color.WHITE));
            if (r != JOptionPane.OK_OPTION) return false;
            char[] got = pw.getPassword();
            boolean ok = KusaiPacks.checkPassword(got);
            Arrays.fill(got, '\0');
            if (ok) return true;
            pw.setText("");
            JOptionPane.showMessageDialog(SwingUtilities.getWindowAncestor(parent), Ui.tr("Wrong password."), "KusaiClient", JOptionPane.ERROR_MESSAGE);
        }
    }

    private OwnerDialog(Window owner, Runnable changed) {
        super(owner, Ui.tr("Owner page"), ModalityType.APPLICATION_MODAL);
        this.changed = changed;
        setSize(720, 560);
        setLocationRelativeTo(owner);

        JPanel root = new JPanel(new BorderLayout(0, 14));
        root.setBorder(new EmptyBorder(20, 22, 18, 22));
        root.setBackground(Theme.BG);

        JPanel head = new JPanel(new GridLayout(0, 1, 0, 2));
        head.setOpaque(false);
        head.add(Ui.title("Owner page"));
        head.add(Ui.muted("Upload resource packs. Every KusaiClient player sees them under Resource Packs → Kusai packs."));
        root.add(head, BorderLayout.NORTH);

        JPanel center = new JPanel(new BorderLayout(0, 12));
        center.setOpaque(false);

        // GitHub token (one time)
        JPanel tok = Ui.card();
        tok.setLayout(new BorderLayout(0, 8));
        tok.add(Ui.heading("GitHub key"), BorderLayout.NORTH);
        JPanel tokRow = new JPanel(new BorderLayout(8, 0));
        tokRow.setOpaque(false);
        token.setText(Settings.get().ownerGithubToken);
        token.putClientProperty("JTextField.placeholderText", "github_pat_…");
        token.putClientProperty("JTextField.showRevealButton", true);
        JButton save = Ui.button("Save and check", null);
        save.addActionListener(e -> saveToken());
        JButton how = Ui.button("Get a key", null);
        how.addActionListener(e -> Ui.browse("https://github.com/settings/personal-access-tokens/new"));
        JPanel tb = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        tb.setOpaque(false);
        tb.add(save);
        tb.add(how);
        tokRow.add(token, BorderLayout.CENTER);
        tokRow.add(tb, BorderLayout.EAST);
        tok.add(tokRow, BorderLayout.CENTER);
        tok.add(Ui.para("Needed once, so the launcher can put packs on GitHub for you. On GitHub make a fine-grained token: "
                + "Repository access → only <b>" + KusaiPacks.REPO + "</b>, Permissions → <b>Contents: Read and write</b>. "
                + "It is saved only on this computer.", 500), BorderLayout.SOUTH);
        center.add(tok, BorderLayout.NORTH);

        // Published packs
        JPanel pub = Ui.card();
        pub.setLayout(new BorderLayout(0, 8));
        pub.add(Ui.heading("Published packs"), BorderLayout.NORTH);
        list.setCellRenderer((l, p, i, sel, focus) -> PacksPanel.row(Icons.of("packs", 30, Theme.TEXT), p.title(),
                p.fileName() + "   •   " + PacksPanel.mb(p.size()) + "   •   " + p.downloads() + " " + Ui.tr("downloads"), sel));
        list.setFixedCellHeight(62);
        list.setOpaque(false);
        pub.add(Ui.scroll(list), BorderLayout.CENTER);
        center.add(pub, BorderLayout.CENTER);
        root.add(center, BorderLayout.CENTER);

        JPanel south = new JPanel(new BorderLayout(0, 6));
        south.setOpaque(false);
        bar.setPreferredSize(new Dimension(0, 4));
        bar.setVisible(false);
        status.setForeground(Theme.MUTED);
        JPanel info = new JPanel(new BorderLayout(0, 4));
        info.setOpaque(false);
        info.add(bar, BorderLayout.NORTH);
        info.add(status, BorderLayout.CENTER);
        south.add(info, BorderLayout.NORTH);
        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        btns.setOpaque(false);
        JButton up = Ui.primary("Upload pack…", "plus");
        up.addActionListener(e -> upload());
        JButton del = Ui.button("Delete", "trash");
        del.addActionListener(e -> delete());
        JButton reload = Ui.button("Refresh", null);
        reload.addActionListener(e -> load());
        JButton lock = Ui.button("Lock", "lock");
        lock.addActionListener(e -> { unlocked = false; dispose(); });
        btns.add(lock);
        btns.add(reload);
        btns.add(del);
        btns.add(up);
        south.add(btns, BorderLayout.CENTER);
        root.add(south, BorderLayout.SOUTH);
        setContentPane(root);
        load();
    }

    private String key() {
        String t = new String(token.getPassword()).trim();
        if (t.isEmpty()) {
            Ui.info(this, "Paste your GitHub key first (press Get a key to make one).");
            return null;
        }
        return t;
    }

    private void busy(String text) {
        status.setText(text);
        bar.setIndeterminate(true);
        bar.setVisible(true);
    }

    private void idle(String text) {
        status.setText(text);
        bar.setIndeterminate(false);
        bar.setVisible(false);
    }

    private void saveToken() {
        String t = key();
        if (t == null) return;
        busy(Ui.tr("Checking the key…"));
        Ui.async(this, () -> { KusaiPacks.testToken(t); return true; }, ok -> {
            Settings.get().ownerGithubToken = t;
            Settings.get().save();
            idle("✔ " + Ui.tr("Key works and is saved."));
        }, () -> idle(" "));
    }

    private void load() {
        busy(Ui.tr("Loading…"));
        String t = new String(token.getPassword()).trim();
        Ui.async(this, () -> t.isEmpty() ? KusaiPacks.published() : KusaiPacks.published(t), l -> {
            packs.clear();
            l.forEach(packs::addElement);
            idle(l.isEmpty() ? Ui.tr("Nothing published yet. Press Upload pack.") : l.size() + " " + Ui.tr("packs published"));
        }, () -> idle(" "));
    }

    private void upload() {
        String t = key();
        if (t == null) return;
        File f = Ui.openFile(this, "Choose a resource pack (.zip) to publish", new File(System.getProperty("user.home"), "Downloads"), "zip");
        if (f == null) return;
        String suggested = f.getName().replaceAll("(?i)\\.zip$", "");
        String title = (String) JOptionPane.showInputDialog(this, Ui.tr("Name players will see:"), Ui.tr("Upload pack"),
                JOptionPane.PLAIN_MESSAGE, null, null, suggested);
        if (title == null) return;
        busy(Ui.tr("Uploading") + " " + f.getName() + " (" + PacksPanel.mb(f.length()) + ")…");
        Ui.async(this, () -> { KusaiPacks.upload(t, f.toPath(), title); return true; }, ok -> {
            saveIfNew(t);
            idle("✔ " + Ui.tr("Published:") + " " + title);
            load();
            changed.run();
        }, () -> idle(Ui.tr("Upload failed.")));
    }

    private void delete() {
        KusaiPacks.Pack p = list.getSelectedValue();
        if (p == null) { Ui.info(this, "Select a pack first."); return; }
        String t = key();
        if (t == null) return;
        if (JOptionPane.showConfirmDialog(this, Ui.tr("Remove") + " \"" + p.title() + "\" " + Ui.tr("for every player?"), Ui.tr("Owner page"),
                JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
        busy(Ui.tr("Deleting…"));
        Ui.async(this, () -> { KusaiPacks.delete(t, p); return true; }, ok -> {
            idle("✔ " + Ui.tr("Removed:") + " " + p.title());
            load();
            changed.run();
        }, () -> idle(" "));
    }

    private static void saveIfNew(String t) {
        if (!t.equals(Settings.get().ownerGithubToken)) {
            Settings.get().ownerGithubToken = t;
            Settings.get().save();
        }
    }
}
