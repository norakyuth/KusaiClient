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
        return openFile(parent, title, picturesDir(), "png", "jpg", "jpeg");
    }

    /** The computer's own Open dialog (File Explorer on Windows), for one file. Extensions limit what it shows. */
    public static File openFile(Component parent, String title, File startDir, String... extensions) {
        File[] f = openFiles(parent, title, startDir, false, extensions);
        return f.length == 0 ? null : f[0];
    }

    /** The computer's own Open dialog, for one or more files. Returns an empty array when cancelled. */
    public static File[] openFiles(Component parent, String title, File startDir, boolean multiple, String... extensions) {
        if (OS_WINDOWS) {
            File[] modern = windowsExplorerDialog(parent, title, startDir, multiple, extensions);
            if (modern != null) return modern;
        }
        Window w = parent == null ? null : (parent instanceof Window win ? win : SwingUtilities.getWindowAncestor(parent));
        FileDialog d = w instanceof Dialog dlg ? new FileDialog(dlg, tr(title), FileDialog.LOAD) : new FileDialog((Frame) (w instanceof Frame fr ? fr : null), tr(title), FileDialog.LOAD);
        d.setMultipleMode(multiple);
        if (startDir != null && startDir.isDirectory()) d.setDirectory(startDir.getAbsolutePath());
        if (extensions.length > 0) {
            java.util.Set<String> ok = new java.util.HashSet<>();
            StringBuilder pattern = new StringBuilder();
            for (String e : extensions) {
                ok.add(e.toLowerCase(java.util.Locale.ROOT));
                if (pattern.length() > 0) pattern.append(';');
                pattern.append("*.").append(e);
            }
            d.setFilenameFilter((dir, name) -> {
                int dot = name.lastIndexOf('.');
                return dot > 0 && ok.contains(name.substring(dot + 1).toLowerCase(java.util.Locale.ROOT));
            });
            if (OS_WINDOWS) d.setFile(pattern.toString()); // Windows uses this as the file-type filter
        }
        d.setVisible(true);
        File[] files = d.getFiles();
        return files == null ? new File[0] : files;
    }

    /**
     * The real Windows 10/11 File Explorer "Open" window (with Quick access, This PC, big thumbnails and the
     * preview pane). Java's own dialog is the old Windows 95 style one, so this asks Windows for it through
     * PowerShell. Returns null if that isn't possible, so the caller falls back to Java's dialog.
     */
    private static File[] windowsExplorerDialog(Component parent, String title, File startDir, boolean multiple, String... extensions) {
        String script = String.join("\n",
                "$ErrorActionPreference = 'Stop'",
                "Add-Type -AssemblyName System.Windows.Forms",
                "[Console]::OutputEncoding = [Text.Encoding]::UTF8",
                "[Windows.Forms.Application]::EnableVisualStyles()",
                "$d = New-Object Windows.Forms.OpenFileDialog",
                "$d.Title = $env:KUSAI_TITLE",
                "$d.Filter = $env:KUSAI_FILTER",
                "if ($env:KUSAI_DIR) { $d.InitialDirectory = $env:KUSAI_DIR }",
                "$d.Multiselect = ($env:KUSAI_MULTI -eq '1')",
                "$d.AutoUpgradeEnabled = $true",
                "$o = New-Object Windows.Forms.Form",
                "$o.TopMost = $true; $o.ShowInTaskbar = $false; $o.Opacity = 0; $o.StartPosition = 'CenterScreen'",
                "$o.Show(); $o.Activate()",
                "$r = $d.ShowDialog($o)",
                "$o.Close()",
                "if ($r -eq [Windows.Forms.DialogResult]::OK) { foreach ($f in $d.FileNames) { [Console]::Out.WriteLine($f) } }",
                "exit 0");
        StringBuilder filter = new StringBuilder();
        if (extensions.length > 0) {
            StringBuilder pat = new StringBuilder();
            for (String e : extensions) { if (pat.length() > 0) pat.append(';'); pat.append("*.").append(e); }
            filter.append(tr("Supported files")).append(" (").append(pat).append(")|").append(pat).append('|');
        }
        filter.append(tr("All files")).append(" (*.*)|*.*");
        try {
            String encoded = java.util.Base64.getEncoder().encodeToString(script.getBytes(java.nio.charset.StandardCharsets.UTF_16LE));
            ProcessBuilder pb = new ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive", "-STA",
                    "-ExecutionPolicy", "Bypass", "-WindowStyle", "Hidden", "-EncodedCommand", encoded);
            pb.environment().put("KUSAI_TITLE", tr(title));
            pb.environment().put("KUSAI_FILTER", filter.toString());
            pb.environment().put("KUSAI_DIR", startDir != null && startDir.isDirectory() ? startDir.getAbsolutePath() : "");
            pb.environment().put("KUSAI_MULTI", multiple ? "1" : "0");
            pb.redirectErrorStream(false);
            Process proc = pb.start();
            proc.getOutputStream().close();
            // Keep the launcher drawing itself while the Windows dialog is open, but block clicks on it.
            Window owner = parent == null ? null : (parent instanceof Window win ? win : SwingUtilities.getWindowAncestor(parent));
            java.util.concurrent.atomic.AtomicReference<String> out = new java.util.concurrent.atomic.AtomicReference<>("");
            java.util.concurrent.atomic.AtomicInteger code = new java.util.concurrent.atomic.AtomicInteger(-1);
            Runnable wait = () -> {
                try {
                    out.set(new String(proc.getInputStream().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8));
                    proc.getErrorStream().readAllBytes();
                    code.set(proc.waitFor());
                } catch (Exception ignored) {}
            };
            if (SwingUtilities.isEventDispatchThread()) {
                SecondaryLoop loop = Toolkit.getDefaultToolkit().getSystemEventQueue().createSecondaryLoop();
                if (owner != null) owner.setEnabled(false);
                Thread t = new Thread(() -> { wait.run(); loop.exit(); }, "kusai-file-dialog");
                t.setDaemon(true);
                t.start();
                loop.enter();
                if (owner != null) { owner.setEnabled(true); owner.toFront(); }
            } else {
                wait.run();
            }
            if (code.get() != 0) return null;
            java.util.List<File> files = new java.util.ArrayList<>();
            for (String line : out.get().split("\\R")) {
                line = line.strip();
                if (line.startsWith("\uFEFF")) line = line.substring(1);
                if (!line.isEmpty()) files.add(new File(line));
            }
            return files.toArray(new File[0]);
        } catch (Exception e) {
            return null;
        }
    }

    private static final boolean OS_WINDOWS = System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT).contains("win");

    /** The user's Pictures folder, or their home folder. */
    public static File picturesDir() {
        File pics = new File(System.getProperty("user.home"), "Pictures");
        return pics.isDirectory() ? pics : new File(System.getProperty("user.home"));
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
