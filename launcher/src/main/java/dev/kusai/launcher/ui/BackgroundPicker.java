package dev.kusai.launcher.ui;

import dev.kusai.launcher.core.Dirs;
import dev.kusai.launcher.core.Settings;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import javax.swing.*;
import java.awt.geom.Area;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.Iterator;
import java.util.Properties;
import java.util.stream.Stream;

/**
 * Settings → Background: shows the chosen picture or video with its details (size, resolution, type, length),
 * lets you pick a new one with a preview first, or remove it.
 */
public class BackgroundPicker extends JPanel {
    private final Runnable changed;
    private final DropBox thumb = new DropBox();
    private final JCheckBox mono = new JCheckBox(Ui.tr("Black & white"), Settings.get().backgroundMono);
    private final JLabel name = new JLabel(), details = new JLabel();
    private final JButton choose = Ui.button("Choose picture or video…", "folder");
    private final JButton remove = Ui.button("Remove", "trash");

    /** What a file is, for showing to the player. */
    public record Facts(BufferedImage preview, String name, String type, int width, int height, long bytes, double seconds) {
        String text() {
            StringBuilder b = new StringBuilder();
            b.append(type);
            if (width > 0) b.append("  •  ").append(width).append(" × ").append(height);
            if (seconds > 0) b.append("  •  ").append(time(seconds));
            if (bytes > 0) b.append("  •  ").append(size(bytes));
            return b.toString();
        }
    }

    public BackgroundPicker(Runnable changed) {
        super(new BorderLayout(14, 0));
        this.changed = changed;
        setOpaque(false);
        thumb.setPreferredSize(new Dimension(176, 99));
        add(thumb, BorderLayout.WEST);

        name.setForeground(Theme.TEXT);
        name.setFont(Theme.font(Font.BOLD, 13f));
        details.setForeground(Theme.MUTED);
        JLabel hint = Ui.muted("Drag a file onto the box, or choose one  •  PNG, JPG, GIF, MP4/MOV up to 2 min");
        hint.setFont(Theme.font(Font.PLAIN, 11f));
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        buttons.setOpaque(false);
        buttons.add(choose);
        buttons.add(remove);
        mono.setOpaque(false);
        mono.setFont(Theme.font(Font.PLAIN, 12f));
        mono.setToolTipText(Ui.tr("Shows your picture or video in black and white, like the rest of KusaiClient"));
        mono.addActionListener(e -> {
            Settings.get().backgroundMono = mono.isSelected();
            save();
            refresh();
            changed.run();
        });
        buttons.add(mono);
        JPanel text = new JPanel(new GridLayout(4, 1, 0, 2));
        text.setOpaque(false);
        text.add(name);
        text.add(details);
        text.add(hint);
        text.add(buttons);
        add(text, BorderLayout.CENTER);

        choose.addActionListener(e -> choose());
        enableDrop();
        remove.addActionListener(e -> {
            Settings s = Settings.get();
            delete(s.backgroundImage);
            s.backgroundImage = null;
            s.backgroundMode = "aura";
            save();
            refresh();
            changed.run();
        });
        refresh();
    }

    /** Opens the file picker, as if the button were pressed. */
    public void openChooser() { choose(); }

    public void refresh() {
        String path = Settings.get().backgroundImage;
        boolean has = path != null && !path.isBlank() && new File(path).exists();
        remove.setVisible(has);
        if (!has) {
            thumb.picture = null;
            thumb.setText("");
            name.setText(Ui.tr("No picture chosen"));
            details.setText(Ui.tr("The animated aura is used"));
            return;
        }
        thumb.picture = null;
        thumb.setText(Ui.tr("Loading…"));
        Ui.async(this, () -> factsOfSaved(new File(path)), f -> {
            thumb.setText("");
            thumb.picture = f.preview() == null ? null : cover(look(f.preview()), 176, 99);
            thumb.repaint();
            name.setText(f.name());
            details.setText(f.text());
        }, () -> { thumb.setText("?"); name.setText(new File(path).getName()); details.setText(""); });
    }

    private static final java.util.Set<String> TYPES = java.util.Set.of("png", "jpg", "jpeg", "gif", "mp4", "mov", "m4v");

    private void choose() {
        File f = Ui.openFile(this, "Choose a background picture or video", Ui.picturesDir(), TYPES.stream().sorted().toArray(String[]::new));
        if (f == null) return;
        take(f);
    }

    private static boolean supported(File f) {
        String n = f.getName();
        int i = n.lastIndexOf('.');
        return f.isFile() && i > 0 && TYPES.contains(n.substring(i + 1).toLowerCase(java.util.Locale.ROOT));
    }

    /** Lets you drop a picture or video from File Explorer straight onto the box. */
    private void enableDrop() {
        TransferHandler h = new TransferHandler() {
            @Override public boolean canImport(TransferSupport t) {
                boolean ok = t.isDataFlavorSupported(java.awt.datatransfer.DataFlavor.javaFileListFlavor);
                if (ok && t.isDrop()) t.setDropAction(COPY);
                return ok;
            }

            @Override public boolean importData(TransferSupport t) {
                try {
                    @SuppressWarnings("unchecked")
                    java.util.List<File> files = (java.util.List<File>) t.getTransferable().getTransferData(java.awt.datatransfer.DataFlavor.javaFileListFlavor);
                    File f = files.stream().filter(BackgroundPicker::supported).findFirst().orElse(null);
                    if (f == null) {
                        SwingUtilities.invokeLater(() -> Ui.info(BackgroundPicker.this, "Drop a PNG, JPG or GIF picture, or an MP4 or MOV video."));
                        return false;
                    }
                    SwingUtilities.invokeLater(() -> take(f)); // after the drop finishes
                    return true;
                } catch (Exception e) {
                    return false;
                }
            }
        };
        setTransferHandler(h);
        thumb.setTransferHandler(h);
        thumb.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        thumb.setToolTipText(Ui.tr("Click to choose, or drag a picture or video here"));
        thumb.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mouseClicked(java.awt.event.MouseEvent e) { choose(); }
            @Override public void mouseEntered(java.awt.event.MouseEvent e) { thumb.hover = true; thumb.repaint(); }
            @Override public void mouseExited(java.awt.event.MouseEvent e) { thumb.hover = false; thumb.repaint(); }
        });
    }

    private void take(File f) {
        Window owner = SwingUtilities.getWindowAncestor(this);
        JDialog wait = waitDialog(owner, Ui.tr("Reading ") + f.getName() + "…");
        Ui.async(this, () -> factsOfFile(f), facts -> {
            wait.dispose();
            if (facts.seconds() > VideoBackground.MAX_SECONDS + 0.5) {
                Ui.info(this, Ui.tr("This video is ") + time(facts.seconds()) + Ui.tr(" long. Videos can be up to 2 minutes — please cut it shorter and try again."));
                return;
            }
            if (!confirm(facts)) return;
            use(f, facts);
        }, wait::dispose);
        wait.setVisible(true);
    }

    /** A big preview with the details, and "Use it" / "Cancel". */
    /** A black and white KusaiClient window with a big preview, the details, and "Use it" / "Cancel". */
    private boolean confirm(Facts f) {
        Window owner = SwingUtilities.getWindowAncestor(this);
        JDialog d = new JDialog(owner, Ui.tr("Background preview"), Dialog.ModalityType.APPLICATION_MODAL);
        boolean[] ok = {false};
        JPanel p = new JPanel(new BorderLayout(0, 14));
        p.setBackground(Color.BLACK);
        p.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(new Color(255, 255, 255, 60)), new EmptyBorder(18, 18, 18, 18)));
        JLabel head = new JLabel(Ui.tr("Use this as your background?"));
        head.setFont(Theme.font(Font.BOLD, 16f));
        head.setForeground(Color.WHITE);
        p.add(head, BorderLayout.NORTH);
        crop = null;
        CropView cropper = null;
        boolean still = f.preview() != null && f.seconds() <= 0 && !f.name().toLowerCase().endsWith(".gif");
        if (still) {
            cropper = new CropView(look(f.preview()));
            JPanel mid = new JPanel(new BorderLayout(0, 8));
            mid.setOpaque(false);
            mid.add(cropper, BorderLayout.CENTER);
            JPanel tools = new JPanel(new BorderLayout(10, 0));
            tools.setOpaque(false);
            JLabel hint = new JLabel(Ui.tr("Drag to move • scroll to zoom • the frame is what you will see"));
            hint.setFont(Theme.font(Font.PLAIN, 12f));
            hint.setForeground(Theme.MUTED);
            JSlider zoom = new JSlider(100, 400, 100);
            zoom.setOpaque(false);
            zoom.setPreferredSize(new Dimension(150, 20));
            CropView cv = cropper;
            zoom.addChangeListener(e -> cv.setZoom(zoom.getValue() / 100.0));
            cropper.onZoom = z -> zoom.setValue((int) Math.round(z * 100));
            JButton whole = Ui.button("Whole picture", null);
            whole.addActionListener(e -> { cv.reset(); zoom.setValue(100); });
            JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
            right.setOpaque(false);
            JLabel zl = new JLabel(Ui.tr("Zoom"));
            zl.setForeground(Theme.MUTED);
            right.add(zl);
            right.add(zoom);
            right.add(whole);
            tools.add(hint, BorderLayout.CENTER);
            tools.add(right, BorderLayout.EAST);
            mid.add(tools, BorderLayout.SOUTH);
            p.add(mid, BorderLayout.CENTER);
            head.setText(Ui.tr("Crop your background"));
        } else {
            JLabel big = new JLabel();
            big.setHorizontalAlignment(SwingConstants.CENTER);
            if (f.preview() != null) big.setIcon(new ImageIcon(fit(look(f.preview()), 560, 315)));
            big.setOpaque(true);
            big.setBackground(new Color(0x0A0A0A));
            big.setBorder(BorderFactory.createLineBorder(new Color(255, 255, 255, 40)));
            big.setPreferredSize(new Dimension(560, 315));
            p.add(big, BorderLayout.CENTER);
        }
        JPanel bottom = new JPanel(new BorderLayout(0, 14));
        bottom.setOpaque(false);
        JPanel info = new JPanel(new GridLayout(0, 2, 16, 5));
        info.setOpaque(false);
        row(info, "Name", f.name());
        row(info, "Type", f.type());
        if (f.width() > 0) row(info, "Resolution", f.width() + " × " + f.height() + "  (" + quality(f.width(), f.height()) + ")");
        if (f.seconds() > 0) row(info, "Length", time(f.seconds()));
        row(info, "File size", size(f.bytes()));
        bottom.add(info, BorderLayout.CENTER);
        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        btns.setOpaque(false);
        JButton cancel = Ui.button("Cancel", null);
        JButton use = Ui.primary("Use as background", null);
        cancel.addActionListener(e -> d.dispose());
        CropView finalCropper = cropper;
        use.addActionListener(e -> { ok[0] = true; if (finalCropper != null) crop = finalCropper.rect(); d.dispose(); });
        btns.add(cancel);
        btns.add(use);
        bottom.add(btns, BorderLayout.SOUTH);
        p.add(bottom, BorderLayout.SOUTH);
        d.setContentPane(p);
        d.getRootPane().setDefaultButton(use);
        d.pack();
        d.setLocationRelativeTo(owner);
        d.setVisible(true);
        return ok[0];
    }

    /** The part of the picture to keep (x, y, w, h as fractions), set by the crop window; null = all. */
    private double[] crop;

    /**
     * The picture with a 16:9 frame on it, like the launcher window. Drag the frame to move it,
     * scroll (or the slider) to zoom in. Outside the frame is darkened.
     */
    static final class CropView extends JComponent {
        private final BufferedImage img;
        private double zoom = 1, cx = 0.5, cy = 0.5; // frame centre, as fractions of the picture
        private Point last;
        java.util.function.DoubleConsumer onZoom = z -> {};
        private static final double ASPECT = 16 / 9.0;

        CropView(BufferedImage img) {
            this.img = img;
            setPreferredSize(new Dimension(600, 340));
            setCursor(Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR));
            java.awt.event.MouseAdapter m = new java.awt.event.MouseAdapter() {
                @Override public void mousePressed(java.awt.event.MouseEvent e) { last = e.getPoint(); }
                @Override public void mouseDragged(java.awt.event.MouseEvent e) {
                    if (last == null) return;
                    Rectangle r = imageRect();
                    cx += (e.getX() - last.x) / (double) r.width;
                    cy += (e.getY() - last.y) / (double) r.height;
                    last = e.getPoint();
                    clamp();
                    repaint();
                }
                @Override public void mouseWheelMoved(java.awt.event.MouseWheelEvent e) {
                    setZoom(zoom * (e.getWheelRotation() < 0 ? 1.1 : 1 / 1.1));
                    onZoom.accept(zoom);
                }
            };
            addMouseListener(m);
            addMouseMotionListener(m);
            addMouseWheelListener(m);
        }

        void setZoom(double z) { zoom = Math.max(1, Math.min(4, z)); clamp(); repaint(); }
        void reset() { zoom = 1; cx = cy = 0.5; repaint(); }

        /** The biggest 16:9 frame that fits the picture, divided by the zoom (fractions of the picture). */
        private double[] frameSize() {
            double iw = img.getWidth(), ih = img.getHeight();
            double fw = iw, fh = iw / ASPECT;
            if (fh > ih) { fh = ih; fw = ih * ASPECT; }
            return new double[]{fw / iw / zoom, fh / ih / zoom};
        }

        private void clamp() {
            double[] s = frameSize();
            cx = Math.max(s[0] / 2, Math.min(1 - s[0] / 2, cx));
            cy = Math.max(s[1] / 2, Math.min(1 - s[1] / 2, cy));
        }

        double[] rect() {
            double[] s = frameSize();
            return new double[]{cx - s[0] / 2, cy - s[1] / 2, s[0], s[1]};
        }

        private Rectangle imageRect() {
            double sc = Math.min(getWidth() / (double) img.getWidth(), getHeight() / (double) img.getHeight());
            int w = (int) (img.getWidth() * sc), h = (int) (img.getHeight() * sc);
            return new Rectangle((getWidth() - w) / 2, (getHeight() - h) / 2, w, h);
        }

        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.setColor(new Color(0x0A0A0A));
            g.fillRect(0, 0, getWidth(), getHeight());
            Rectangle r = imageRect();
            g.drawImage(img, r.x, r.y, r.width, r.height, null);
            double[] c = rect();
            int fx = r.x + (int) Math.round(c[0] * r.width), fy = r.y + (int) Math.round(c[1] * r.height);
            int fw = (int) Math.round(c[2] * r.width), fh = (int) Math.round(c[3] * r.height);
            // darken outside the frame
            Area outside = new Area(r);
            outside.subtract(new Area(new Rectangle(fx, fy, fw, fh)));
            g.setColor(new Color(0, 0, 0, 170));
            g.fill(outside);
            // frame with thirds and corner handles
            g.setColor(new Color(255, 255, 255, 60));
            for (int i = 1; i < 3; i++) {
                g.drawLine(fx + fw * i / 3, fy, fx + fw * i / 3, fy + fh);
                g.drawLine(fx, fy + fh * i / 3, fx + fw, fy + fh * i / 3);
            }
            g.setColor(Color.WHITE);
            g.setStroke(new BasicStroke(1.5f));
            g.drawRect(fx, fy, fw, fh);
            g.setStroke(new BasicStroke(3f));
            int k = 12;
            int[][] corners = {{fx, fy, 1, 1}, {fx + fw, fy, -1, 1}, {fx, fy + fh, 1, -1}, {fx + fw, fy + fh, -1, -1}};
            for (int[] q : corners) {
                g.drawLine(q[0], q[1], q[0] + k * q[2], q[1]);
                g.drawLine(q[0], q[1], q[0], q[1] + k * q[3]);
            }
            g.dispose();
        }
    }

    /** Previews follow the Black & white switch. */
    private static BufferedImage look(BufferedImage img) {
        return Settings.get().backgroundMono ? Aura.gray(img) : img;
    }

    private static void row(JPanel p, String k, String v) {
        JLabel a = new JLabel(Ui.tr(k));
        a.setFont(Theme.font(Font.PLAIN, 13f));
        a.setForeground(Theme.MUTED);
        JLabel b = new JLabel(v);
        b.setFont(Theme.font(Font.BOLD, 13f));
        b.setForeground(Color.WHITE);
        p.add(a);
        p.add(b);
    }

    /** The picture box: shows the chosen picture, or a drop area with an upload arrow when empty. */
    private static final class DropBox extends JLabel {
        BufferedImage picture;
        boolean hover;

        DropBox() {
            super("", SwingConstants.CENTER);
            setForeground(Theme.MUTED);
            setFont(Theme.font(Font.PLAIN, 12f));
        }

        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            int w = getWidth(), h = getHeight();
            g.setColor(hover ? new Color(0x1A1A1A) : new Color(0x0C0C0C));
            g.fillRoundRect(0, 0, w - 1, h - 1, 12, 12);
            if (picture != null) {
                Shape clip = g.getClip();
                g.clip(new java.awt.geom.RoundRectangle2D.Float(0, 0, w - 1, h - 1, 12, 12));
                g.drawImage(picture, 0, 0, w, h, null);
                g.setClip(clip);
                g.setColor(hover ? Color.WHITE : new Color(255, 255, 255, 60));
                g.drawRoundRect(0, 0, w - 1, h - 1, 12, 12);
            } else {
                g.setColor(hover ? Color.WHITE : new Color(255, 255, 255, 110));
                g.setStroke(new BasicStroke(1.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 1f, new float[]{5f, 4f}, 0f));
                g.drawRoundRect(1, 1, w - 3, h - 3, 12, 12);
                if (getText().isEmpty()) {
                    // upload arrow into a tray
                    int cx = w / 2, top = h / 2 - 30;
                    g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                    g.drawLine(cx, top + 4, cx, top + 20);
                    g.drawLine(cx - 6, top + 10, cx, top + 4);
                    g.drawLine(cx + 6, top + 10, cx, top + 4);
                    g.drawPolyline(new int[]{cx - 12, cx - 12, cx + 12, cx + 12}, new int[]{top + 16, top + 24, top + 24, top + 16}, 4);
                    g.setFont(Theme.font(Font.BOLD, 12f));
                    g.setColor(Color.WHITE);
                    String a = Ui.tr("Drop picture or video");
                    g.drawString(a, cx - g.getFontMetrics().stringWidth(a) / 2, top + 44);
                    g.setFont(Theme.font(Font.PLAIN, 11f));
                    g.setColor(Theme.MUTED);
                    String b = Ui.tr("or click to choose");
                    g.drawString(b, cx - g.getFontMetrics().stringWidth(b) / 2, top + 59);
                }
            }
            g.dispose();
            super.paintComponent(g0);
        }
    }


    private void use(File f, Facts facts) {
        Settings s = Settings.get();
        Path dir = Dirs.ensure(Dirs.ROOT.resolve("backgrounds"));
        String id = System.currentTimeMillis() + "-" + f.getName().replaceAll("[^A-Za-z0-9._-]", "_");
        if (!VideoBackground.isVideo(f)) {
            try {
                double[] c = crop;
                Path dest;
                BufferedImage full = c == null ? null : javax.imageio.ImageIO.read(f);
                if (full != null && !(c[0] <= 0.001 && c[1] <= 0.001 && c[2] >= 0.999 && c[3] >= 0.999)) {
                    int x = (int) Math.round(c[0] * full.getWidth()), y = (int) Math.round(c[1] * full.getHeight());
                    int w = Math.max(1, Math.min(full.getWidth() - x, (int) Math.round(c[2] * full.getWidth())));
                    int h = Math.max(1, Math.min(full.getHeight() - y, (int) Math.round(c[3] * full.getHeight())));
                    BufferedImage part = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
                    Graphics2D g = part.createGraphics();
                    g.drawImage(full, -x, -y, null);
                    g.dispose();
                    dest = dir.resolve(id.replaceAll("\\.[^.]*$", "") + "-crop.png");
                    javax.imageio.ImageIO.write(part, "png", dest.toFile());
                } else {
                    dest = dir.resolve(id);
                    Files.copy(f.toPath(), dest);
                }
                swap(dest);
            } catch (Exception ex) { Ui.error(this, ex); }
            return;
        }
        // Videos are turned into small pictures once, with a progress bar.
        Window owner = SwingUtilities.getWindowAncestor(this);
        JDialog d = new JDialog(owner, Ui.tr("Preparing video"), Dialog.ModalityType.APPLICATION_MODAL);
        JProgressBar bar = new JProgressBar(0, 1000);
        JLabel l = new JLabel(Ui.tr("Getting your video ready… this happens only once."));
        JPanel p = new JPanel(new BorderLayout(0, 10));
        p.setBorder(new EmptyBorder(16, 18, 16, 18));
        p.add(l, BorderLayout.NORTH);
        p.add(bar, BorderLayout.CENTER);
        d.setContentPane(p);
        d.setSize(420, 120);
        d.setLocationRelativeTo(owner);
        d.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        Path dest = dir.resolve(id + ".video");
        VideoBackground.Info info = new VideoBackground.Info(facts.seconds(), facts.width(), facts.height());
        Ui.async(this, () -> {
            try {
                VideoBackground.convert(f, dest, info, x -> SwingUtilities.invokeLater(() -> bar.setValue((int) (x * 1000))));
            } catch (Exception e) {
                delete(dest.toString());
                throw e;
            }
            return dest;
        }, done -> { d.dispose(); swap(done); }, d::dispose);
        d.setVisible(true);
    }

    private void swap(Path newPath) {
        Settings s = Settings.get();
        delete(s.backgroundImage);
        s.backgroundImage = newPath.toAbsolutePath().toString();
        if ("aura".equals(s.backgroundMode)) s.backgroundMode = "image_aura";
        save();
        refresh();
        changed.run();
    }

    private static void save() {
        try { Settings.get().save(); } catch (Exception ignored) {}
    }

    private static JDialog waitDialog(Window owner, String text) {
        JDialog d = new JDialog(owner, "KusaiClient", Dialog.ModalityType.APPLICATION_MODAL);
        JLabel l = new JLabel(text);
        l.setBorder(new EmptyBorder(18, 22, 18, 22));
        d.setContentPane(l);
        d.pack();
        d.setLocationRelativeTo(owner);
        return d;
    }

    // ------------------------------------------------------------------ facts

    static Facts factsOfFile(File f) throws Exception {
        if (VideoBackground.isVideo(f)) {
            VideoBackground.Info i = VideoBackground.probe(f);
            BufferedImage first = i.seconds() > VideoBackground.MAX_SECONDS + 0.5 ? null : VideoBackground.firstFrame(f);
            int w = i.width() > 0 ? i.width() : first == null ? 0 : first.getWidth();
            int h = i.height() > 0 ? i.height() : first == null ? 0 : first.getHeight();
            return new Facts(first, f.getName(), ext(f) + " video", w, h, f.length(), i.seconds());
        }
        int[] wh = imageSize(f);
        BufferedImage img = ImageIO.read(f);
        if (img == null) throw new java.io.IOException("This picture can't be opened. Use PNG, JPG or GIF.");
        String type = ext(f).equals("GIF") ? "GIF animation" : ext(f) + " picture";
        return new Facts(img, f.getName(), type, wh[0] > 0 ? wh[0] : img.getWidth(), wh[1] > 0 ? wh[1] : img.getHeight(), f.length(), 0);
    }

    /** Facts about the copy KusaiClient keeps (a picture file or a converted video folder). */
    static Facts factsOfSaved(File f) throws Exception {
        if (f.isDirectory()) {
            Properties p = VideoBackground.info(f.toPath());
            if (p == null) throw new java.io.IOException("Not a video");
            BufferedImage first = ImageIO.read(f.toPath().resolve("00000.jpg").toFile());
            String src = p.getProperty("source", f.getName());
            return new Facts(first, src, ext(new File(src)) + " video", Integer.parseInt(p.getProperty("width", "0")),
                    Integer.parseInt(p.getProperty("height", "0")), Long.parseLong(p.getProperty("bytes", "0")),
                    Double.parseDouble(p.getProperty("seconds", "0")));
        }
        Facts x = factsOfFile(f);
        return new Facts(x.preview(), f.getName().replaceFirst("^\\d+-", ""), x.type(), x.width(), x.height(), x.bytes(), 0);
    }

    private static int[] imageSize(File f) {
        try (ImageInputStream in = ImageIO.createImageInputStream(f)) {
            Iterator<ImageReader> it = ImageIO.getImageReaders(in);
            if (it.hasNext()) {
                ImageReader r = it.next();
                r.setInput(in);
                int[] wh = {r.getWidth(0), r.getHeight(0)};
                r.dispose();
                return wh;
            }
        } catch (Exception ignored) {}
        return new int[]{0, 0};
    }

    private static String ext(File f) {
        String n = f.getName();
        int i = n.lastIndexOf('.');
        String e = i < 0 ? "" : n.substring(i + 1).toUpperCase();
        return e.equals("JPEG") ? "JPG" : e;
    }

    static String size(long b) {
        if (b >= 1024L * 1024) return String.format("%.1f MB", b / 1024.0 / 1024);
        if (b >= 1024) return String.format("%.0f KB", b / 1024.0);
        return b + " B";
    }

    static String time(double s) {
        int t = (int) Math.round(s);
        return t / 60 + ":" + String.format("%02d", t % 60);
    }

    private static String quality(int w, int h) {
        int m = Math.min(w, h);
        if (m >= 2160) return "4K";
        if (m >= 1440) return "2K";
        if (m >= 1080) return "Full HD";
        if (m >= 720) return "HD";
        return Ui.tr("small — may look blurry");
    }

    private static Image fit(BufferedImage img, int w, int h) {
        double s = Math.min((double) w / img.getWidth(), (double) h / img.getHeight());
        return img.getScaledInstance(Math.max(1, (int) (img.getWidth() * s)), Math.max(1, (int) (img.getHeight() * s)), Image.SCALE_SMOOTH);
    }

    private static BufferedImage cover(BufferedImage img, int w, int h) {
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        double s = Math.max((double) w / img.getWidth(), (double) h / img.getHeight());
        int dw = (int) Math.ceil(img.getWidth() * s), dh = (int) Math.ceil(img.getHeight() * s);
        g.drawImage(img, (w - dw) / 2, (h - dh) / 2, dw, dh, null);
        g.dispose();
        return out;
    }

    /** Deletes a background KusaiClient copied earlier (never the player's own original file). */
    static void delete(String path) {
        if (path == null || path.isBlank()) return;
        try {
            Path p = Path.of(path).toAbsolutePath().normalize();
            Path dir = Dirs.ROOT.resolve("backgrounds").toAbsolutePath().normalize();
            if (!p.startsWith(dir) || p.equals(dir)) return;
            if (Files.isDirectory(p)) {
                try (Stream<Path> w = Files.walk(p)) { w.sorted(Comparator.reverseOrder()).forEach(x -> x.toFile().delete()); }
            } else Files.deleteIfExists(p);
        } catch (Exception ignored) {}
    }
}
