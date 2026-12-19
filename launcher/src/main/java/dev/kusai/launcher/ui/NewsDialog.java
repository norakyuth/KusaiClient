package dev.kusai.launcher.ui;

import dev.kusai.launcher.Main;
import dev.kusai.launcher.core.News;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

/** The popup players see when they open the launcher: the owner's announcement and/or "New update available". */
public final class NewsDialog extends JDialog {

    /** Check GitHub in the background a moment after the launcher opens, and show the popup if there is news. */
    public static void checkLater(JFrame frame) {
        Timer t = new Timer(2500, e -> new SwingWorker<News.Result, Void>() {
            @Override protected News.Result doInBackground() { return News.check(); }
            @Override protected void done() {
                try {
                    News.Result r = get();
                    if (r != null && !r.isEmpty() && frame.isShowing()) new NewsDialog(frame, r).setVisible(true);
                } catch (Exception ignored) {}
            }
        }.execute());
        t.setRepeats(false);
        t.start();
    }

    private NewsDialog(JFrame owner, News.Result r) {
        super(owner, Ui.tr("KusaiClient news"), ModalityType.APPLICATION_MODAL);
        JPanel root = new JPanel(new BorderLayout(0, 16));
        root.setBackground(Theme.BG);
        root.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(Theme.white(60)), new EmptyBorder(22, 24, 18, 24)));

        JPanel body = new JPanel();
        body.setOpaque(false);
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));

        if (r.updateVersion() != null) {
            JPanel up = Ui.card();
            up.setLayout(new BorderLayout(14, 0));
            up.add(new JLabel(Icons.of("download", 30, Color.WHITE)), BorderLayout.WEST);
            JPanel txt = new JPanel(new GridLayout(0, 1, 0, 2));
            txt.setOpaque(false);
            JLabel h = new JLabel(Ui.tr("New update available!"));
            h.setFont(Theme.font(Font.BOLD, 17f));
            h.setForeground(Color.WHITE);
            txt.add(h);
            boolean sameNumber = r.updateVersion().equalsIgnoreCase("v" + Main.VERSION);
            txt.add(Ui.muted(sameNumber ? Ui.tr("A newer build of KusaiClient") + " " + r.updateVersion() + " " + Ui.tr("is ready to download.")
                    : "KusaiClient " + r.updateVersion() + " " + Ui.tr("is out. You have") + " v" + Main.VERSION + "."));
            up.add(txt, BorderLayout.CENTER);
            up.setAlignmentX(LEFT_ALIGNMENT);
            body.add(up);
        }

        if (r.announcement() != null) {
            if (r.updateVersion() != null) body.add(Box.createVerticalStrut(14));
            JPanel ann = new JPanel(new BorderLayout(0, 8));
            ann.setOpaque(false);
            JPanel head = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
            head.setOpaque(false);
            head.add(new JLabel(Icons.of("news", 22, Color.WHITE)));
            JLabel t = new JLabel(r.announcement().title());
            t.setFont(Theme.font(Font.BOLD, 20f));
            t.setForeground(Color.WHITE);
            head.add(t);
            ann.add(head, BorderLayout.NORTH);
            String safe = r.announcement().message().replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\n", "<br>");
            JLabel msg = new JLabel("<html><div style='width:420px'>" + safe + "</div></html>");
            msg.setForeground(Theme.TEXT);
            msg.setFont(Theme.font(Font.PLAIN, 14f));
            ann.add(msg, BorderLayout.CENTER);
            if (!r.announcement().date().isBlank()) ann.add(Ui.muted(r.announcement().date()), BorderLayout.SOUTH);
            ann.setAlignmentX(LEFT_ALIGNMENT);
            body.add(ann);
        }
        root.add(body, BorderLayout.CENTER);

        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        btns.setOpaque(false);
        JButton close = Ui.button(r.updateVersion() != null ? "Later" : "OK", null);
        close.addActionListener(e -> dispose());
        btns.add(close);
        if (r.updateVersion() != null) {
            JButton dl = Ui.primary("Download update", "download");
            dl.addActionListener(e -> { Ui.browse(News.SITE); dispose(); });
            btns.add(dl);
            getRootPane().setDefaultButton(dl);
        } else getRootPane().setDefaultButton(close);
        root.add(btns, BorderLayout.SOUTH);

        setContentPane(root);
        setUndecorated(true);
        pack();
        setSize(Math.max(getWidth(), 520), getHeight());
        setLocationRelativeTo(owner);
        News.markSeen(r.announcement()); // each announcement is shown once; the update reminder until you update
        getRootPane().registerKeyboardAction(e -> dispose(), KeyStroke.getKeyStroke("ESCAPE"), JComponent.WHEN_IN_FOCUSED_WINDOW);
    }
}
