package dev.kusai.launcher.ui;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.net.URI;
import java.util.concurrent.Callable;
import java.util.function.Consumer;

/** Shared widgets and helpers. */
public final class Ui {
    private Ui() {}

    public static String tr(String s) { return dev.kusai.launcher.core.I18n.tr(s); }

    public static JPanel card() {
        JPanel p = new JPanel() {
            @Override protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(Theme.CARD);
                g.fillRoundRect(0, 0, getWidth(), getHeight(), 16, 16);
                g.setColor(Theme.BORDER);
                g.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 16, 16);
                g.dispose();
            }
        };
        p.setOpaque(false);
        p.setBorder(new EmptyBorder(16, 16, 16, 16));
        return p;
    }

    public static JLabel title(String text) {
        JLabel l = new JLabel(tr(text));
        l.setFont(Theme.font(Font.BOLD, 24f));
        l.setForeground(Theme.TEXT);
        return l;
    }

    public static JLabel heading(String text) {
        JLabel l = new JLabel(tr(text));
        l.setFont(Theme.font(Font.BOLD, 15f));
        l.setForeground(Theme.TEXT);
        return l;
    }

    public static JLabel muted(String text) {
        JLabel l = new JLabel(tr(text));
        l.setForeground(Theme.MUTED);
        return l;
    }

    /** Wrapped paragraph text (supports simple HTML). */
    public static JLabel para(String html, int width) {
        JLabel l = new JLabel(Ui.tr("<html><div style='width:") + width + "px'>" + tr(html) + "</div></html>");
        l.setForeground(Theme.MUTED);
        return l;
    }

    public static JButton button(String text, String icon) {
        JButton b = new JButton(tr(text), icon == null ? null : Icons.of(icon, 16, Theme.TEXT));
        b.setFocusPainted(false);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.setIconTextGap(8);
        return b;
    }

    public static JButton primary(String text, String icon) {
        JButton b = button(text, icon);
        b.setIcon(icon == null ? null : Icons.of(icon, 16, Color.BLACK));
        b.setBackground(Color.WHITE);
        b.setForeground(Color.BLACK);
        b.putClientProperty("FlatLaf.style", "background: #FFFFFF; foreground: #000000; hoverBackground: #DDDDDD; pressedBackground: #BBBBBB; borderColor: #FFFFFF; focusedBorderColor: #FFFFFF");
        b.setFont(b.getFont().deriveFont(Font.BOLD));
        return b;
    }

    public static JPanel page(String title, String subtitle) {
        JPanel page = new JPanel(new BorderLayout(0, 16));
        page.setOpaque(false);
        page.setBorder(new EmptyBorder(24, 28, 24, 28));
        JPanel head = new JPanel(new GridLayout(0, 1, 0, 2));
        head.setOpaque(false);
        head.add(title(title));
        if (subtitle != null) head.add(muted(subtitle));
        page.applyComponentOrientation(dev.kusai.launcher.core.I18n.orientation());
        page.add(head, BorderLayout.NORTH);
        return page;
    }

    public static ImageIcon icon(BufferedImage img) {
        return img == null ? null : new ImageIcon(img);
    }

    public static void error(Component parent, Throwable e) {
        String msg = e.getMessage() == null ? e.toString() : e.getMessage();
        JOptionPane.showMessageDialog(SwingUtilities.getWindowAncestor(parent), msg, "KusaiClient", JOptionPane.ERROR_MESSAGE);
    }

    public static void info(Component parent, String msg) {
        JOptionPane.showMessageDialog(SwingUtilities.getWindowAncestor(parent), tr(msg), "KusaiClient", JOptionPane.INFORMATION_MESSAGE);
    }

    /** Run work off the UI thread; deliver the result (or show the error) on the UI thread. */
    public static <T> void async(Component parent, Callable<T> work, Consumer<T> done) {
        async(parent, work, done, null);
    }

    public static <T> void async(Component parent, Callable<T> work, Consumer<T> done, Runnable failed) {
        new SwingWorker<T, Void>() {
            @Override protected T doInBackground() throws Exception { return work.call(); }
            @Override protected void done() {
                try {
                    T v = get();
                    if (done != null) done.accept(v);
                } catch (java.util.concurrent.ExecutionException e) {
                    if (failed != null) failed.run();
                    error(parent, e.getCause());
                } catch (Exception e) {
                    if (failed != null) failed.run();
                    error(parent, e);
                }
            }
        }.execute();
    }

    public static void open(File f) {
        try {
            f.mkdirs();
            Desktop.getDesktop().open(f);
        } catch (Exception e) {
            info(null, "Folder: " + f.getAbsolutePath());
        }
    }

    public static void browse(String url) {
        try {
            Desktop.getDesktop().browse(URI.create(url));
        } catch (Exception e) {
            info(null, "Open this link in your browser:\n" + url);
        }
    }

    public static File choosePng(Component parent, String title) {
        JFileChooser fc = new JFileChooser();
        fc.setDialogTitle(tr(title));
        fc.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter("Images (PNG, JPG)", "png", "jpg", "jpeg"));
        return fc.showOpenDialog(SwingUtilities.getWindowAncestor(parent)) == JFileChooser.APPROVE_OPTION ? fc.getSelectedFile() : null;
    }

    public static JScrollPane scroll(Component c) {
        JScrollPane s = new JScrollPane(c);
        s.setBorder(BorderFactory.createEmptyBorder());
        s.getViewport().setOpaque(false);
        s.setOpaque(false);
        s.getVerticalScrollBar().setUnitIncrement(16);
        if (c instanceof JList<?>) s.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        return s;
    }

    /** Simple label + field form rows. */
    public static class Form extends JPanel {
        private final GridBagConstraints c = new GridBagConstraints();
        private int row;

        public Form() {
            super(new GridBagLayout());
            setOpaque(false);
            c.insets = new Insets(5, 0, 5, 10);
            c.anchor = GridBagConstraints.WEST;
        }

        public Form add(String label, Component field) {
            c.gridy = row++;
            c.gridx = 0; c.weightx = 0; c.fill = GridBagConstraints.NONE;
            JLabel l = new JLabel(tr(label));
            l.setForeground(Theme.MUTED);
            super.add(l, c);
            c.gridx = 1; c.weightx = 1; c.fill = GridBagConstraints.HORIZONTAL;
            super.add(field, c);
            return this;
        }

        public Form full(Component comp) {
            c.gridy = row++;
            c.gridx = 0; c.gridwidth = 2; c.weightx = 1; c.fill = GridBagConstraints.HORIZONTAL;
            super.add(comp, c);
            c.gridwidth = 1;
            return this;
        }

        public Form filler() {
            c.gridy = row++;
            c.gridx = 0; c.weighty = 1; c.gridwidth = 2;
            super.add(Box.createGlue(), c);
            c.weighty = 0; c.gridwidth = 1;
            return this;
        }
    }
}
