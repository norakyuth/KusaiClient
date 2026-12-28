package dev.kusai.launcher.ui;

import dev.kusai.launcher.auth.MicrosoftAuth;
import dev.kusai.launcher.core.*;
import dev.kusai.launcher.cosmetics.CapeLibrary;
import dev.kusai.launcher.cosmetics.CosmeticsManager;

import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.*;
import java.util.stream.Stream;

/** Free capes, skins and the launcher profile picture. */
public class CosmeticsPanel extends JPanel {
    private final MainFrame frame;
    private final JPanel capeGrid = new JPanel(new WrapLayout(FlowLayout.LEFT, 10, 10));
    private final JPanel shieldGrid = new JPanel(new WrapLayout(FlowLayout.LEFT, 10, 10));
    private final AvatarView skinPreview = new AvatarView(250, 300);
    private final JComboBox<AvatarView.Anim> animBox = new JComboBox<>(AvatarView.Anim.values());
    private final JLabel avatarPreview = new JLabel();
    private final JLabel accountName = new JLabel();
    private final JComboBox<String> model = new JComboBox<>(new String[]{Ui.tr("Classic (wide arms)"), Ui.tr("Slim (thin arms)")});
    private boolean refreshing;

    public CosmeticsPanel(MainFrame frame) {
        super(new BorderLayout());
        this.frame = frame;
        JPanel page = Ui.page("Capes & Skins", "Free capes and custom skins. Capes show on your own screen in Kusai (Minecraft " + Settings.CLIENT_MC_VERSION + ").");
        add(page);

        JPanel capes = Ui.card();
        capes.setLayout(new BorderLayout(0, 10));
        JPanel capeHead = new JPanel(new BorderLayout());
        capeHead.setOpaque(false);
        JButton upload = Ui.button("Upload your own cape…", "plus");
        upload.addActionListener(e -> uploadCape());
        capeHead.add(upload, BorderLayout.EAST);
        capes.add(capeHead, BorderLayout.NORTH);
        capeGrid.setOpaque(false);
        shieldGrid.setOpaque(false);
        CardLayout cards = new CardLayout();
        JPanel lists = new JPanel(cards);
        lists.setOpaque(false);
        lists.add(Ui.scroll(capeGrid), "capes");
        lists.add(Ui.scroll(shieldGrid), "shields");
        capes.add(lists, BorderLayout.CENTER);
        // Capes | Shields: the same picture tiles for both
        JPanel tabs = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        tabs.setOpaque(false);
        ButtonGroup group = new ButtonGroup();
        for (String[] t : new String[][]{{"Capes", "capes"}, {"Shields", "shields"}}) {
            JToggleButton tb = new JToggleButton(Ui.tr(t[0]));
            tb.setFont(tb.getFont().deriveFont(Font.BOLD, 15f));
            tb.setFocusPainted(false);
            tb.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            tb.setSelected(t[1].equals("capes"));
            tb.addActionListener(e -> { cards.show(lists, t[1]); upload.setVisible(t[1].equals("capes")); });
            group.add(tb);
            tabs.add(tb);
        }
        capeHead.add(tabs, BorderLayout.WEST);

        JPanel skin = Ui.card();
        skin.setLayout(new BorderLayout(0, 10));
        skin.setPreferredSize(new Dimension(330, 0));
        skin.add(Ui.heading("Skin & avatar"), BorderLayout.NORTH);
        JPanel previews = new JPanel(new FlowLayout(FlowLayout.CENTER, 16, 0));
        previews.setOpaque(false);
        previews.add(skinPreview);
        avatarPreview.setPreferredSize(new Dimension(96, 96));
        avatarPreview.setVerticalAlignment(SwingConstants.TOP);
        skinPreview.setToolTipText(Ui.tr("Drag to turn your player"));
        animBox.setSelectedItem(AvatarView.Anim.of(Settings.get().avatarAnim));
        skinPreview.setAnim((AvatarView.Anim) animBox.getSelectedItem());
        animBox.addActionListener(e -> {
            AvatarView.Anim an = (AvatarView.Anim) animBox.getSelectedItem();
            skinPreview.setAnim(an);
            Settings.get().avatarAnim = an.name().toLowerCase();
            Settings.get().save();
        });
        accountName.setFont(Theme.font(Font.BOLD, 15f));
        accountName.setForeground(Theme.TEXT);
        accountName.setHorizontalAlignment(SwingConstants.CENTER);

        JButton changeSkin = Ui.primary("Change skin…", null);
        changeSkin.addActionListener(e -> changeSkin());
        JButton resetSkin = Ui.button("Use default / account skin", null);
        resetSkin.addActionListener(e -> {
            Account a = Settings.get().account();
            if (a == null) return;
            a.localSkin = null;
            Settings.get().save();
            refresh();
        });
        JButton pic = Ui.button("Change profile picture…", null);
        pic.addActionListener(e -> changePicture());
        JButton removePic = Ui.button("Remove profile picture", null);
        removePic.addActionListener(e -> {
            Account a = Settings.get().account();
            if (a == null) return;
            a.avatarImage = null;
            Settings.get().save();
            refresh();
        });
        model.addActionListener(e -> {
            if (refreshing) return;
            Account a = Settings.get().account();
            if (a == null) return;
            a.skinModel = model.getSelectedIndex() == 1 ? "slim" : "classic";
            Settings.get().save();
            refresh();
        });

        JPanel col = new JPanel(new GridLayout(0, 1, 0, 8));
        col.setOpaque(false);
        col.add(accountName);
        col.add(model);
        JPanel animRow = new JPanel(new BorderLayout(8, 0));
        animRow.setOpaque(false);
        animRow.add(Ui.muted("Animation"), BorderLayout.WEST);
        animRow.add(animBox, BorderLayout.CENTER);
        JButton intro = Ui.button("Intro", null);
        intro.setToolTipText(Ui.tr("Play the cinematic intro"));
        intro.addActionListener(e -> skinPreview.playIntro());
        animRow.add(intro, BorderLayout.EAST);
        col.add(animRow);
        col.add(changeSkin);
        col.add(resetSkin);
        col.add(pic);
        col.add(removePic);
        JPanel skinBody = new JPanel();
        skinBody.setLayout(new BoxLayout(skinBody, BoxLayout.Y_AXIS));
        skinBody.setOpaque(false);
        JLabel note = Ui.para("Premium: you can upload the skin to your real Minecraft account, so everyone sees it. "
                + "Cracked: the skin shows on your own screen in Kusai.", 215);
        for (JComponent comp : new JComponent[]{previews, (JComponent) Box.createVerticalStrut(14), col, (JComponent) Box.createVerticalStrut(14), note}) {
            comp.setAlignmentX(LEFT_ALIGNMENT);
            skinBody.add(comp);
        }
        previews.setMaximumSize(new Dimension(Integer.MAX_VALUE, previews.getPreferredSize().height));
        col.setMaximumSize(new Dimension(Integer.MAX_VALUE, col.getPreferredSize().height));
        JPanel skinWrap = new JPanel(new BorderLayout());
        skinWrap.setOpaque(false);
        skinWrap.add(skinBody, BorderLayout.NORTH);
        skin.add(skinWrap, BorderLayout.CENTER);

        JPanel body = new JPanel(new BorderLayout(16, 0));
        body.setOpaque(false);
        body.add(capes, BorderLayout.CENTER);
        body.add(skin, BorderLayout.EAST);
        page.add(body, BorderLayout.CENTER);
    }

    public void refresh() {
        refreshing = true;
        CosmeticsManager.syncFromGame();
        buildCapes();
        buildShields();
        Account a = Settings.get().account();
        accountName.setText(a == null ? Ui.tr("No account yet") : a.username);
        model.setSelectedIndex(a != null && "slim".equals(a.skinModel) ? 1 : 0);
        model.setEnabled(a != null);
        refreshing = false;
        Ui.async(this, () -> {
            BufferedImage av = CosmeticsManager.avatar(a, 96);
            BufferedImage sk = a == null ? null : CosmeticsManager.skinImage(a);
            return new Object[]{av, sk, CosmeticsManager.selectedCapeImage(), CosmeticsManager.selectedCapeAnim()};
        }, o -> {
            avatarPreview.setIcon(new ImageIcon((BufferedImage) o[0]));
            skinPreview.setLook((BufferedImage) o[1], a != null && "slim".equals(a.skinModel), (BufferedImage) o[2]);
            skinPreview.setCapeAnimation((CosmeticsManager.CapeAnim) o[3]);
        });
    }

    private final java.util.List<Timer> tileTimers = new java.util.ArrayList<>();

    private void buildCapes() {
        tileTimers.forEach(Timer::stop);
        tileTimers.clear();
        capeGrid.removeAll();
        String sel = Settings.get().selectedCape;
        capeGrid.add(tile("none", "No cape", null, "none".equals(sel)));
        for (CapeLibrary.Cape c : CapeLibrary.CAPES.values()) {
            JComponent tile = tile(c.id(), c.name(), CapeLibrary.preview(c, 60), c.id().equals(sel));
            if (c.animated() && tile instanceof AbstractButton b) { // play the animation in the tile
                BufferedImage[] f = new BufferedImage[c.frames()];
                for (int i = 0; i < f.length; i++) f[i] = CapeLibrary.preview(c, 60, i / (double) f.length);
                int[] k = {0};
                Timer tm = new Timer(c.frameMs(), e -> { if (b.isShowing()) b.setIcon(new ImageIcon(f[k[0]++ % f.length])); });
                tm.start();
                tileTimers.add(tm);
            }
            capeGrid.add(tile);
        }
        if (Files.isDirectory(Dirs.capes())) {
            try (Stream<Path> s = Files.list(Dirs.capes())) {
                int n = 1;
                for (Path p : s.filter(f -> f.toString().endsWith(".png")).sorted().toList()) {
                    BufferedImage img = ImageIO.read(p.toFile());
                    if (img == null) continue;
                    String id = "custom:" + p.toAbsolutePath();
                    capeGrid.add(tile(id, "My cape " + n++, CapeLibrary.previewCustom(img, 60), id.equals(sel)));
                }
            } catch (Exception ignored) {}
        }
        capeGrid.revalidate();
        capeGrid.repaint();
    }

    private JComponent tile(String id, String name, BufferedImage img, boolean selected) {
        return tile(name, img, selected, () -> {
            CosmeticsManager.forgetGamePick("cape");
            Settings.get().selectedCape = id;
            Settings.get().save();
            refresh();
        });
    }

    /** A picture tile with the whole name under it (two lines when it is long). */
    private JComponent tile(String name, BufferedImage img, boolean selected, Runnable pick) {
        JToggleButton b = new JToggleButton("", img == null ? Icons.of("stop", 40, Theme.BORDER) : new ImageIcon(img));
        b.setText(twoLines(name, b.getFontMetrics(b.getFont()), 98));
        b.setToolTipText(name);
        b.setSelected(selected);
        b.setVerticalTextPosition(SwingConstants.BOTTOM);
        b.setHorizontalTextPosition(SwingConstants.CENTER);
        b.setPreferredSize(new Dimension(112, 164));
        b.setFocusPainted(false);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        if (selected) b.setBorder(BorderFactory.createLineBorder(Color.WHITE, 2, true));
        b.addActionListener(e -> pick.run());
        return b;
    }

    /** The whole name, centred, broken between words onto a second line when it is too wide. */
    private static String twoLines(String name, FontMetrics fm, int width) {
        java.util.function.Function<String, String> esc = t -> t.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
        if (fm.stringWidth(name) <= width) return "<html><center>" + esc.apply(name) + "</center></html>";
        String[] words = name.split(" ");
        StringBuilder a = new StringBuilder();
        int i = 0;
        while (i < words.length && (a.length() == 0 || fm.stringWidth(a + " " + words[i]) <= width)) {
            if (a.length() > 0) a.append(' ');
            a.append(words[i++]);
        }
        String rest = String.join(" ", java.util.Arrays.copyOfRange(words, i, words.length));
        return "<html><center>" + esc.apply(a.toString()) + (rest.isEmpty() ? "" : "<br>" + esc.apply(rest)) + "</center></html>";
    }

    private final java.util.List<Timer> shieldTimers = new java.util.ArrayList<>();

    /** Shield styles from the owner website; the pick goes to the game at the next start. */
    private void buildShields() {
        shieldTimers.forEach(Timer::stop);
        shieldTimers.clear();
        shieldGrid.removeAll();
        String sel = Settings.get().selectedShield == null ? "none" : Settings.get().selectedShield;
        Runnable none = () -> { CosmeticsManager.forgetGamePick("shield"); Settings.get().selectedShield = "none"; Settings.get().save(); buildShields(); };
        shieldGrid.add(tile("Normal shield", dev.kusai.launcher.cosmetics.OwnerShields.plainShield(54, 100), "none".equals(sel), none));
        var list = dev.kusai.launcher.cosmetics.OwnerShields.list();
        for (var sh : list) {
            JComponent t = tile(sh.name(), null, sh.id().equals(sel), () -> {
                CosmeticsManager.forgetGamePick("shield");
                Settings.get().selectedShield = sh.id();
                Settings.get().save();
                buildShields();
            });
            shieldGrid.add(t);
            if (t instanceof AbstractButton b) {
                b.setIcon(new ImageIcon(new BufferedImage(54, 100, BufferedImage.TYPE_INT_ARGB)));
                Ui.async(this, () -> dev.kusai.launcher.cosmetics.OwnerShields.preview(sh, 54, 100), p -> {
                    if (p == null || p.frames().length == 0) return;
                    b.setIcon(new ImageIcon(p.frames()[0]));
                    if (p.frames().length > 1) {      // play the animation in the tile
                        int[] k = {0};
                        Timer tm = new Timer(p.ms(), e -> { if (b.isShowing()) b.setIcon(new ImageIcon(p.frames()[k[0]++ % p.frames().length])); });
                        tm.start();
                        shieldTimers.add(tm);
                    }
                });
            }
        }
        if (list.isEmpty()) {
            JLabel empty = Ui.muted("No shield styles yet. They appear here when the owner adds them.");
            shieldGrid.add(empty);
        }
        shieldGrid.revalidate();
        shieldGrid.repaint();
    }

    private void uploadCape() {
        File f = Ui.choosePng(this, "Choose a cape image (Minecraft cape layout, e.g. 64x32)");
        if (f == null) return;
        try {
            Path p = CosmeticsManager.importCape(f.toPath());
            CosmeticsManager.forgetGamePick("cape");
            Settings.get().selectedCape = "custom:" + p.toAbsolutePath();
            Settings.get().save();
            refresh();
        } catch (Exception e) {
            Ui.error(this, e);
        }
    }

    private void changeSkin() {
        Account a = Settings.get().account();
        if (a == null) { Ui.info(this, "Add an account first."); frame.show("accounts"); return; }
        File f = Ui.choosePng(this, "Choose a skin (64x64 PNG)");
        if (f == null) return;
        try {
            Path stored = CosmeticsManager.importSkin(a, f.toPath());
            boolean slim = model.getSelectedIndex() == 1;
            if (a.premium()) {
                Object[] opts = {"Upload to my Minecraft account", "Only in Kusai", "Cancel"};
                int r = JOptionPane.showOptionDialog(this, Ui.tr("Upload this skin to your real Minecraft account?\nEveryone on every server will see it."),
                        "Change skin", JOptionPane.DEFAULT_OPTION, JOptionPane.QUESTION_MESSAGE, null, opts, opts[0]);
                if (r == 2 || r < 0) return;
                if (r == 0) {
                    byte[] png = Files.readAllBytes(stored);
                    Ui.async(this, () -> {
                        MicrosoftAuth.refresh(MicrosoftAuth.clientId(), a, s -> {});
                        MicrosoftAuth.uploadSkin(a, png, slim);
                        return true;
                    }, ok -> {
                        a.localSkin = null;
                        Settings.get().save();
                        Ui.info(this, "Skin uploaded. It can take a minute to show everywhere.");
                        refresh();
                    });
                    return;
                }
            }
            a.localSkin = stored.toAbsolutePath().toString();
            a.skinModel = slim ? "slim" : "classic";
            Settings.get().save();
            refresh();
        } catch (Exception e) {
            Ui.error(this, e);
        }
    }

    private void changePicture() {
        Account a = Settings.get().account();
        if (a == null) { Ui.info(this, "Add an account first."); return; }
        File f = Ui.choosePng(this, "Choose a profile picture");
        if (f == null) return;
        try {
            Path dest = Dirs.ensure(Dirs.ROOT.resolve("avatars")).resolve(Instance.safeName(a.username) + "-" + System.currentTimeMillis() + ".png");
            BufferedImage img = ImageIO.read(f);
            if (img == null) throw new Exception("That file is not an image.");
            ImageIO.write(img, "png", dest.toFile());
            a.avatarImage = dest.toAbsolutePath().toString();
            Settings.get().save();
            refresh();
        } catch (Exception e) {
            Ui.error(this, e);
        }
    }

    /** Draws the front of a Minecraft skin as a flat figure. */
    static final class SkinRender {
        static BufferedImage front(BufferedImage skin, boolean slim, int s) {
            boolean modern = skin.getHeight() == 64;
            int arm = slim ? 3 : 4;
            BufferedImage out = new BufferedImage((8 + 2 * arm) * s, 32 * s, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = out.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
            int ox = arm * s;
            part(g, skin, 8, 8, 8, 8, ox, 0, s, false);            // head
            part(g, skin, 40, 8, 8, 8, ox, 0, s, false);           // hat
            part(g, skin, 20, 20, 8, 12, ox, 8 * s, s, false);     // body
            part(g, skin, 44, 20, arm, 12, 0, 8 * s, s, false);    // right arm (viewer's left)
            part(g, skin, 4, 20, 4, 12, ox, 20 * s, s, false);     // right leg
            if (modern) {
                part(g, skin, 36, 52, arm, 12, ox + 8 * s, 8 * s, s, false);
                part(g, skin, 20, 52, 4, 12, ox + 4 * s, 20 * s, s, false);
                part(g, skin, 20, 36, 8, 12, ox, 8 * s, s, false);  // jacket
                part(g, skin, 44, 36, arm, 12, 0, 8 * s, s, false);
                part(g, skin, 52, 52, arm, 12, ox + 8 * s, 8 * s, s, false);
                part(g, skin, 4, 36, 4, 12, ox, 20 * s, s, false);
                part(g, skin, 4, 52, 4, 12, ox + 4 * s, 20 * s, s, false);
            } else {
                part(g, skin, 44, 20, arm, 12, ox + 8 * s, 8 * s, s, true);
                part(g, skin, 4, 20, 4, 12, ox + 4 * s, 20 * s, s, true);
            }
            g.dispose();
            return out;
        }

        private static void part(Graphics2D g, BufferedImage skin, int u, int v, int w, int h, int x, int y, int s, boolean mirror) {
            if (u + w > skin.getWidth() || v + h > skin.getHeight()) return;
            if (mirror) g.drawImage(skin, x + w * s, y, x, y + h * s, u, v, u + w, v + h, null);
            else g.drawImage(skin, x, y, x + w * s, y + h * s, u, v, u + w, v + h, null);
        }
    }

    /** FlowLayout that wraps its rows inside a scroll pane. */
    static class WrapLayout extends FlowLayout {
        WrapLayout(int align, int h, int v) { super(align, h, v); }

        @Override public Dimension preferredLayoutSize(Container target) { return size(target); }
        @Override public Dimension minimumLayoutSize(Container target) { return size(target); }

        private Dimension size(Container target) {
            synchronized (target.getTreeLock()) {
                int width = target.getWidth();
                Container sp = SwingUtilities.getAncestorOfClass(JScrollPane.class, target);
                if (sp != null) width = ((JScrollPane) sp).getViewport().getWidth();
                if (width <= 0) width = 600;
                Insets in = target.getInsets();
                int max = width - in.left - in.right - getHgap() * 2;
                int rowW = 0, rowH = 0, total = in.top + in.bottom + getVgap();
                for (Component c : target.getComponents()) {
                    if (!c.isVisible()) continue;
                    Dimension d = c.getPreferredSize();
                    if (rowW + d.width > max && rowW > 0) {
                        total += rowH + getVgap();
                        rowW = 0;
                        rowH = 0;
                    }
                    rowW += d.width + getHgap();
                    rowH = Math.max(rowH, d.height);
                }
                total += rowH + getVgap();
                return new Dimension(width, total);
            }
        }
    }
}
