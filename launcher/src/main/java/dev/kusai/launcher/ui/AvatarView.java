package dev.kusai.launcher.ui;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

/**
 * An animated 3D player drawn from the skin texture (and cape), with no game needed.
 * Each box face is a textured parallelogram; faces are culled and sorted back to front.
 * Drag to turn it; a click runs {@link #onClick}.
 */
public class AvatarView extends JComponent {

    public enum Anim {
        IDLE("Idle"), WAVE("Wave"), WALK("Walk"), RUN("Run"), DANCE("Dance"), VICTORY("Victory"), LOOK("Look around");
        public final String label;
        Anim(String label) { this.label = label; }
        public static Anim of(String id) {
            for (Anim a : values()) if (a.name().equalsIgnoreCase(id)) return a;
            return IDLE;
        }
        @Override public String toString() { return Ui.tr(label); }
    }

    private BufferedImage skin;
    private BufferedImage cape;
    private boolean slim;
    private Anim anim = Anim.IDLE;
    private Runnable onClick;
    private String hint = "Click to customise";

    private final Timer timer;
    private final long start = System.nanoTime();
    private double dragYaw = 0;
    private double headYawNow = 0, headPitchNow = 0;
    private boolean hover;
    private int pressX, lastX;
    private boolean dragged;

    public AvatarView(int w, int h) {
        setPreferredSize(new Dimension(w, h));
        setOpaque(false);
        timer = new Timer(33, e -> { if (isShowing()) repaint(); });
        MouseAdapter m = new MouseAdapter() {
            @Override public void mouseEntered(MouseEvent e) { hover = true; }
            @Override public void mouseExited(MouseEvent e) { hover = false; }
            @Override public void mousePressed(MouseEvent e) { pressX = lastX = e.getX(); dragged = false; }
            @Override public void mouseDragged(MouseEvent e) {
                if (Math.abs(e.getX() - pressX) > 4) dragged = true;
                dragYaw += (e.getX() - lastX) * 0.02;
                lastX = e.getX();
            }
            @Override public void mouseReleased(MouseEvent e) {
                if (!dragged && onClick != null && SwingUtilities.isLeftMouseButton(e) && contains(e.getPoint())) onClick.run();
            }
        };
        addMouseListener(m);
        addMouseMotionListener(m);
    }

    public void setOnClick(Runnable r, String tooltip) {
        onClick = r;
        if (tooltip != null) { hint = tooltip; setToolTipText(Ui.tr(tooltip)); }
        setCursor(Cursor.getPredefinedCursor(r == null ? Cursor.DEFAULT_CURSOR : Cursor.HAND_CURSOR));
    }

    public void setAnim(Anim a) { anim = a == null ? Anim.IDLE : a; }
    public Anim anim() { return anim; }

    private BufferedImage[] capeFrames;
    private int capeFrameMs;

    /** Makes the cape play these frames (an animated cape); null for a still cape. Call after setLook. */
    public void setCapeAnimation(dev.kusai.launcher.cosmetics.CosmeticsManager.CapeAnim a) {
        if (a == null) { capeFrames = null; return; }
        capeFrames = new BufferedImage[a.frames().length];
        for (int i = 0; i < capeFrames.length; i++) capeFrames[i] = argb(a.frames()[i]);
        capeFrameMs = Math.max(16, a.frameMs());
    }

    /** Skin may be null (then the plain black-and-white default is used). Cape may be null. */
    public void setLook(BufferedImage skin, boolean slim, BufferedImage cape) {
        this.skin = argb(skin == null ? dev.kusai.launcher.cosmetics.CosmeticsManager.defaultSkin() : skin);
        this.slim = slim;
        this.cape = cape == null ? null : argb(cape);
        subs.clear();
        masks.clear();
        repaint();
    }

    private static BufferedImage argb(BufferedImage src) {
        BufferedImage out = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.drawImage(src, 0, 0, null);
        g.dispose();
        return out;
    }

    @Override public void addNotify() { super.addNotify(); timer.start(); }
    @Override public void removeNotify() { timer.stop(); super.removeNotify(); }

    // ---------------------------------------------------------------- pose

    /** Rotation of one part: pitch (about x, negative = forward/up) then roll (about z). */
    private static final class Rot { double pitch, roll, yaw; }

    private final Rot head = new Rot(), body = new Rot(), rArm = new Rot(), lArm = new Rot(), rLeg = new Rot(), lLeg = new Rot();
    private double bob, capeSwing, figureYaw, lean;

    private void pose(double t) {
        for (Rot r : new Rot[]{head, body, rArm, lArm, rLeg, lLeg}) { r.pitch = r.roll = r.yaw = 0; }
        bob = 0; lean = 0;
        double breathe = Math.sin(t * 2.0);
        rArm.roll = 0.06 + breathe * 0.03;
        lArm.roll = -0.06 - breathe * 0.03;
        rArm.pitch = Math.sin(t * 1.3) * 0.05;
        lArm.pitch = -Math.sin(t * 1.3) * 0.05;
        capeSwing = 0.10 + Math.sin(t * 1.7) * 0.04;
        figureYaw = -0.45 + Math.sin(t * 0.45) * 0.18;

        switch (anim) {
            case IDLE -> {
                // A friendly wave every few seconds.
                double cycle = t % 9.0;
                if (cycle > 6.5) wave(t, Math.min(1, Math.min(cycle - 6.5, 9.0 - cycle) * 3));
            }
            case WAVE -> wave(t, 1);
            case WALK, RUN -> {
                boolean run = anim == Anim.RUN;
                double sp = run ? 11 : 6.5, amp = run ? 0.95 : 0.5;
                double s = Math.sin(t * sp);
                rLeg.pitch = s * amp;
                lLeg.pitch = -s * amp;
                rArm.pitch = -s * amp * 0.9;
                lArm.pitch = s * amp * 0.9;
                bob = Math.abs(Math.cos(t * sp)) * (run ? 1.6 : 0.8);
                capeSwing = (run ? 0.75 : 0.35) + Math.sin(t * sp * 2) * 0.06;
                figureYaw = -0.7;
                if (run) lean = 0.18;
            }
            case DANCE -> {
                double s = Math.sin(t * 7);
                rArm.pitch = -2.7 + Math.max(0, s) * 1.2;
                lArm.pitch = -2.7 + Math.max(0, -s) * 1.2;
                rArm.roll = -0.4; lArm.roll = 0.4;
                body.roll = s * 0.12;
                rLeg.roll = 0.08 + Math.max(0, s) * 0.25;
                lLeg.roll = -0.08 - Math.max(0, -s) * 0.25;
                bob = Math.abs(Math.sin(t * 7)) * 1.4;
                head.roll = s * 0.15;
                figureYaw = Math.sin(t * 1.4) * 0.6;
            }
            case VICTORY -> {
                double s = Math.abs(Math.sin(t * 5));
                rArm.pitch = -2.9 - s * 0.25; lArm.pitch = -2.9 - s * 0.25;
                rArm.roll = -0.5 - s * 0.15; lArm.roll = 0.5 + s * 0.15;
                bob = s * 1.8;
                head.pitch = -0.35;
                figureYaw = -0.2;
            }
            case LOOK -> {
                head.yaw = Math.sin(t * 0.9) * 0.9;
                head.pitch = Math.sin(t * 0.6) * 0.3;
                figureYaw = -0.3;
            }
        }
        figureYaw += dragYaw;
    }

    /** Plays the cinematic intro (once, e.g. when the page first shows). */
    public void playIntro() { introStart = System.nanoTime(); }

    private float introTime() {
        if (introStart < 0) return -1;
        float s = (System.nanoTime() - introStart) / 1e9f;
        if (s >= Choreo.LENGTH) { introStart = -1; return -1; }
        return s;
    }

    private void applyIntro() {
        for (Rot r : new Rot[]{head, body, rArm, lArm, rLeg, lLeg}) { r.pitch = r.roll = r.yaw = 0; }
        bob = 0; lean = 0; figureYaw = 0;
        head.yaw = ip.headYaw; head.pitch = ip.headPitch;
        rArm.pitch = ip.rArmP; rArm.yaw = ip.rArmY; rArm.roll = ip.rArmR;
        lArm.pitch = ip.lArmP; lArm.yaw = ip.lArmY; lArm.roll = ip.lArmR;
        rLeg.pitch = ip.rLegP; rLeg.roll = ip.rLegR;
        lLeg.pitch = ip.lLegP; lLeg.roll = ip.lLegR;
        capeSwing = 0.12;
        sword = ip.sword;
    }

    private void wave(double t, double k) {
        rArm.pitch = lerp(rArm.pitch, -2.75, k);
        rArm.roll = lerp(rArm.roll, -0.45 - Math.sin(t * 11) * 0.35, k);
        head.roll = lerp(0, 0.08, k);
    }

    private static double lerp(double a, double b, double k) { return a + (b - a) * k; }

    // ---------------------------------------------------------------- geometry

    private record Face(BufferedImage tex, double[] p0, double[] p1, double[] p2, double depth, double shade) {}

    private double camPitch = 0.12;
    private final Choreo.Cam cam = new Choreo.Cam();
    private final Choreo.Pose ip = new Choreo.Pose();
    private long introStart = -1;
    private boolean sword;
    private double scale, ox, oy;
    private final List<Face> faces = new ArrayList<>();

    /** Transform from part space to screen: rot part, add pivot, rotate whole figure, camera. */
    private double[] xf(double x, double y, double z, Rot r, double px, double py, double pz, Rot parent) {
        // part rotation: yaw, pitch, roll
        double[] p = rotate(x, y, z, r);
        p[0] += px; p[1] += py; p[2] += pz;
        if (parent != null) p = rotate(p[0], p[1], p[2], parent);
        // the body leans forward from the hips
        if (lean != 0) {
            double yy = p[1] - 12, zz = p[2];
            double c = Math.cos(-lean), s = Math.sin(-lean);
            p[1] = yy * c - zz * s + 12;
            p[2] = yy * s + zz * c;
        }
        p[1] -= bob;
        // figure yaw
        double fy = figureYaw + cam.yaw;
        double c = Math.cos(fy), s = Math.sin(fy);
        double nx = p[0] * c + p[2] * s, nz = -p[0] * s + p[2] * c;
        // camera pitch (look a little down onto it), around the focus point
        double rel = p[1] - (24 - 16 * cam.focus);
        double cp = Math.cos(camPitch), sp = Math.sin(camPitch);
        double ny = rel * cp - nz * sp, nz2 = rel * sp + nz * cp;
        return new double[]{ox + nx * scale, oy + ny * scale, nz2};
    }

    private static double[] rotate(double x, double y, double z, Rot r) {
        // Minecraft order: pitch first, then yaw, then roll
        if (r.pitch != 0) {
            double c = Math.cos(r.pitch), s = Math.sin(r.pitch);
            double ny = y * c - z * s, nz = y * s + z * c;
            y = ny; z = nz;
        }
        if (r.yaw != 0) {
            double c = Math.cos(r.yaw), s = Math.sin(r.yaw);
            double nx = x * c + z * s, nz = -x * s + z * c;
            x = nx; z = nz;
        }
        if (r.roll != 0) {
            double c = Math.cos(r.roll), s = Math.sin(r.roll);
            double nx = x * c - y * s, ny = x * s + y * c;
            x = nx; y = ny;
        }
        return new double[]{x, y, z};
    }

    /**
     * Adds the six faces of a Minecraft box. (x0,y0,z0) and size are in part space; (u,v) is the
     * box's corner in the texture; inflate grows it (for the outer skin layer).
     */
    private void box(BufferedImage img, double k, int u, int v, double x0, double y0, double z0, int w, int h, int d,
                     double inflate, Rot r, double px, double py, double pz, Rot parent, boolean capeBox) {
        if (img == null) return;
        double X0 = x0 - inflate, Y0 = y0 - inflate, Z0 = z0 - inflate;
        double X1 = x0 + w + inflate, Y1 = y0 + h + inflate, Z1 = z0 + d + inflate;
        double[][] c = new double[8][];
        for (int i = 0; i < 8; i++) {
            c[i] = xf((i & 1) == 0 ? X0 : X1, (i & 2) == 0 ? Y0 : Y1, (i & 4) == 0 ? Z0 : Z1, r, px, py, pz, parent);
        }
        // corner index: bit0 x, bit1 y, bit2 z
        int front = capeBox ? 0 : 1, back = capeBox ? 1 : 0;
        int[][] uvFront = {{u + d, v + d, w, h}, {u + 2 * d + w, v + d, w, h}};
        face(img, k, uvFront[front == 1 ? 0 : 1], c[0], c[1], c[2], 1.0);            // front  z0
        face(img, k, uvFront[back == 0 ? 1 : 0], c[5], c[4], c[7], 0.78);           // back   z1
        face(img, k, new int[]{u, v + d, d, h}, c[4], c[0], c[6], 0.84);             // right  x0
        face(img, k, new int[]{u + d + w, v + d, d, h}, c[1], c[5], c[3], 0.84);     // left   x1
        face(img, k, new int[]{u + d, v, w, d}, c[4], c[5], c[0], 1.08);             // top    y0
        face(img, k, new int[]{u + d + w, v, w, d}, c[2], c[3], c[6], 0.65);         // bottom y1
    }

    private final java.util.Map<Long, BufferedImage> subs = new java.util.HashMap<>();

    private void face(BufferedImage img, double k, int[] uv, double[] p0, double[] p1, double[] p2, double shade) {
        double ax = p1[0] - p0[0], ay = p1[1] - p0[1], bx = p2[0] - p0[0], by = p2[1] - p0[1];
        if (ax * by - ay * bx <= 0.01) return; // facing away
        int tx = (int) Math.round(uv[0] * k), ty = (int) Math.round(uv[1] * k);
        int tw = Math.max(1, (int) Math.round(uv[2] * k)), th = Math.max(1, (int) Math.round(uv[3] * k));
        if (tx + tw > img.getWidth() || ty + th > img.getHeight()) return;
        long key = ((long) System.identityHashCode(img) << 32) ^ ((long) tx << 24) ^ ((long) ty << 12) ^ ((long) tw << 6) ^ th;
        BufferedImage sub = subs.computeIfAbsent(key, kk -> img.getSubimage(tx, ty, tw, th));
        double depth = (p1[2] + p2[2]) / 2;
        faces.add(new Face(sub, p0, p1, p2, depth, shade));
    }

    // ---------------------------------------------------------------- paint

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        try {
            int w = getWidth(), h = getHeight();
            double t = (System.nanoTime() - start) / 1e9;
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            // soft white glow behind, brighter on hover
            float glow = hover && onClick != null ? 0.22f : 0.12f;
            float rad = Math.min(w, h) * 0.55f;
            g.setPaint(new RadialGradientPaint(new Point.Float(w / 2f, h * 0.46f), rad,
                    new float[]{0f, 1f}, new Color[]{new Color(1f, 1f, 1f, glow), new Color(1f, 1f, 1f, 0f)}));
            g.fill(new Ellipse2D.Float(w / 2f - rad, h * 0.46f - rad, rad * 2, rad * 2));

            if (skin == null) setLook(null, false, null);
            float rs = (float) Math.min(0.37, w * 0.86 / 1.25 / h);
            Choreo.Cam rest = new Choreo.Cam().set(0.5f, 0.47f, rs, 1.0f, 0f);
            float s = introTime();
            if (s >= 0) {
                Choreo.intro(s, rest, true, -0.31f, cam, ip);
                applyIntro();
            } else {
                cam.set(rest.x, rest.y, rest.size, rest.focus, rest.yaw);
                sword = false;
                pose(t);
                followMouse();
            }

            scale = cam.size * h / 16.0;
            ox = cam.x * w;
            oy = cam.y * h;

            // ground shadow
            double fy = oy + (24 - (24 - 16 * cam.focus)) * scale * Math.cos(camPitch) + 1;
            g.setPaint(new RadialGradientPaint(new Point.Float((float) ox, (float) fy), (float) (7 * scale),
                    new float[]{0f, 1f}, new Color[]{new Color(0, 0, 0, 150), new Color(0, 0, 0, 0)}));
            g.fill(new Ellipse2D.Double(ox - 7 * scale, fy - 2.2 * scale, 14 * scale, 4.4 * scale));

            build();
            draw(g);

            if (s >= 0 && cam.flash > 0) {
                g.setColor(new Color(1f, 1f, 1f, Math.min(1f, cam.flash * 0.6f)));
                g.fillRect(0, 0, w, h);
            }
            if (hover && onClick != null) {
                g.setFont(Theme.font(Font.BOLD, 11f));
                String label = Ui.tr(hint);
                FontMetrics fm = g.getFontMetrics();
                int sw = fm.stringWidth(label) + 18, sh = 22;
                int sx = (w - sw) / 2, sy = h - sh - 2;
                g.setColor(new Color(0, 0, 0, 200));
                g.fillRoundRect(sx, sy, sw, sh, sh, sh);
                g.setColor(new Color(255, 255, 255, 120));
                g.drawRoundRect(sx, sy, sw - 1, sh - 1, sh, sh);
                g.setColor(Color.WHITE);
                g.drawString(label, sx + 9, sy + (sh + fm.getAscent() - fm.getDescent()) / 2);
            }
        } catch (Exception ignored) {
        } finally {
            g.dispose();
        }
    }

    private void followMouse() {
        if (anim == Anim.LOOK || anim == Anim.DANCE || anim == Anim.VICTORY) return;
        double ty = 0, tp = 0;
        try {
            PointerInfo pi = MouseInfo.getPointerInfo();
            if (pi != null && isShowing()) {
                Point m = pi.getLocation();
                Point me = getLocationOnScreen();
                double dx = m.x - (me.x + getWidth() / 2.0);
                double dy = m.y - (me.y + getHeight() * 0.25);
                ty = Math.max(-0.8, Math.min(0.8, dx / 500.0)) - figureYaw * 0.6;
                tp = Math.max(-0.45, Math.min(0.45, dy / 600.0));
                ty = Math.max(-0.9, Math.min(0.9, ty));
            }
        } catch (Exception ignored) {}
        headYawNow += (ty - headYawNow) * 0.15;
        headPitchNow += (tp - headPitchNow) * 0.15;
        // turning the head towards the mouse; x grows to the viewer's right, a negative yaw looks there
        head.yaw += -headYawNow;
        head.pitch += headPitchNow;
    }

    private void build() {
        faces.clear();
        BufferedImage s = skin;
        double k = s.getWidth() / 64.0;
        boolean legacy = s.getHeight() * 2 == s.getWidth();
        int aw = slim ? 3 : 4;

        // cape first so it sorts behind
        if (capeFrames != null) cape = capeFrames[(int) ((System.currentTimeMillis() / capeFrameMs) % capeFrames.length)];
        if (cape != null) {
            double ck = cape.getWidth() / 64.0;
            Rot cr = new Rot();
            cr.pitch = capeSwing;
            box(cape, ck, 0, 0, -5, 0, 0, 10, 16, 1, 0, cr, 0, 0, 2.1, body, true);
        }

        // head (pivot at the neck)
        box(s, k, 0, 0, -4, -8, -4, 8, 8, 8, 0, head, 0, 0, 0, body, false);
        box(s, k, 32, 0, -4, -8, -4, 8, 8, 8, 0.5, head, 0, 0, 0, body, false);
        // body
        Rot none = new Rot();
        box(s, k, 16, 16, -4, 0, -2, 8, 12, 4, 0, none, 0, 0, 0, body, false);
        if (!legacy) box(s, k, 16, 32, -4, 0, -2, 8, 12, 4, 0.25, none, 0, 0, 0, body, false);
        // arms (pivot at the shoulders)
        box(s, k, 40, 16, -aw + 1, -2, -2, aw, 12, 4, 0, rArm, -5, 2, 0, body, false);
        if (!legacy) box(s, k, 40, 32, -aw + 1, -2, -2, aw, 12, 4, 0.25, rArm, -5, 2, 0, body, false);
        if (sword) swordFaces(aw);
        if (legacy) box(s, k, 40, 16, -1, -2, -2, aw, 12, 4, 0, lArm, 5, 2, 0, body, false);
        else {
            box(s, k, 32, 48, -1, -2, -2, aw, 12, 4, 0, lArm, 5, 2, 0, body, false);
            box(s, k, 48, 48, -1, -2, -2, aw, 12, 4, 0.25, lArm, 5, 2, 0, body, false);
        }
        // legs (pivot at the hips)
        box(s, k, 0, 16, -2, 0, -2, 4, 12, 4, 0, rLeg, -1.9, 12, 0, null, false);
        if (!legacy) box(s, k, 0, 32, -2, 0, -2, 4, 12, 4, 0.25, rLeg, -1.9, 12, 0, null, false);
        if (legacy) box(s, k, 0, 16, -2, 0, -2, 4, 12, 4, 0, lLeg, 1.9, 12, 0, null, false);
        else {
            box(s, k, 16, 48, -2, 0, -2, 4, 12, 4, 0, lLeg, 1.9, 12, 0, null, false);
            box(s, k, 0, 48, -2, 0, -2, 4, 12, 4, 0.25, lLeg, 1.9, 12, 0, null, false);
        }
    }

    private static BufferedImage swordTex;

    /** An original pixel sword, white blade with a dark grip, in the 16x16 item style. */
    private static BufferedImage swordTexture() {
        if (swordTex != null) return swordTex;
        BufferedImage img = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        // blade along the diagonal from the guard (5,10) to the tip (15,0)
        for (int i = 0; i < 10; i++) {
            int x = 5 + i, y = 10 - i;
            img.setRGB(x, y, 0xFFF4F4F4);
            if (x + 1 < 16) img.setRGB(x + 1, y, 0xFFBDBDBD);
            if (y - 1 >= 0 && i > 0) img.setRGB(x, y - 1, 0xFF8C8C8C);
        }
        img.setRGB(15, 0, 0xFFFFFFFF);
        // guard
        int[][] guard = {{2, 9}, {3, 10}, {4, 11}, {5, 12}, {6, 13}, {3, 9}, {6, 12}};
        for (int[] q : guard) img.setRGB(q[0], q[1], 0xFF3A3A3A);
        // grip and pommel
        img.setRGB(3, 12, 0xFF222222); img.setRGB(2, 13, 0xFF222222); img.setRGB(1, 14, 0xFF555555); img.setRGB(0, 15, 0xFF777777);
        img.setRGB(4, 11, 0xFF2A2A2A);
        return swordTex = img;
    }

    /** The sword held in the right hand: a flat sprite in the arm's y-z plane, blade pointing forwards. */
    private void swordFaces(int aw) {
        BufferedImage tex = swordTexture();
        // grip in the fist; the blade points forwards and a little outwards so its flat side shows
        double gx = -aw / 2.0 + 1, gy = 9.5, gz = 0.5;
        double fx = -0.55, fz = -0.835; // forwards (unit length in x-z)
        double ox = gx - 1.5 * fx, oy = gy - 13.5, oz = gz - 1.5 * fz; // sprite top-left
        double[] a = xf(ox, oy, oz, rArm, -5, 2, 0, body);
        double[] b = xf(ox + 16 * fx, oy, oz + 16 * fz, rArm, -5, 2, 0, body);
        double[] c = xf(ox, oy + 16, oz, rArm, -5, 2, 0, body);
        double[] d = xf(ox + 16 * fx, oy + 16, oz + 16 * fz, rArm, -5, 2, 0, body);
        double depth = (b[2] + c[2]) / 2 - 0.5;
        faces.add(new Face(tex, a, b, c, depth, 1.0));
        faces.add(new Face(mirror(tex), b, a, d, depth, 0.85));
    }

    private static BufferedImage swordMirror;

    private static BufferedImage mirror(BufferedImage t) {
        if (swordMirror != null) return swordMirror;
        BufferedImage m = new BufferedImage(t.getWidth(), t.getHeight(), BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < t.getHeight(); y++) for (int x = 0; x < t.getWidth(); x++) m.setRGB(t.getWidth() - 1 - x, y, t.getRGB(x, y));
        return swordMirror = m;
    }

    private void draw(Graphics2D g) {
        faces.sort((a, b) -> Double.compare(b.depth, a.depth));
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
        AffineTransform base = g.getTransform();
        for (Face f : faces) {
            double ax = f.p1[0] - f.p0[0], ay = f.p1[1] - f.p0[1];
            double bx = f.p2[0] - f.p0[0], by = f.p2[1] - f.p0[1];
            double la = Math.hypot(ax, ay), lb = Math.hypot(bx, by);
            if (la < 0.01 || lb < 0.01) continue;
            // grow each face by about half a pixel so no gaps show between faces
            double ga = 0.45 / la, gb = 0.45 / lb;
            double x0 = f.p0[0] - ax * ga - bx * gb, y0 = f.p0[1] - ay * ga - by * gb;
            ax *= 1 + 2 * ga; ay *= 1 + 2 * ga; bx *= 1 + 2 * gb; by *= 1 + 2 * gb;
            int tw = f.tex.getWidth(), th = f.tex.getHeight();
            AffineTransform at = new AffineTransform(ax / tw, ay / tw, bx / th, by / th, x0, y0);
            g.setTransform(base);
            g.transform(at);
            g.drawImage(f.tex, 0, 0, null);
            if (f.shade != 1.0) {
                g.setComposite(AlphaComposite.SrcAtop);
                // darken sides a little for a 3D look (only over the face's own pixels)
                float a = (float) Math.max(0, Math.min(1, f.shade < 1 ? 1 - f.shade : 0));
                if (a > 0) {
                    g.setColor(new Color(0f, 0f, 0f, a));
                    g.fill(shadeMask(f.tex));
                }
                g.setComposite(AlphaComposite.SrcOver);
            }
        }
        g.setTransform(base);
    }

    /** Shape covering the opaque texels of a face, so shading never darkens see-through overlay pixels. */
    private final java.util.Map<BufferedImage, Shape> masks = new java.util.WeakHashMap<>();

    private Shape shadeMask(BufferedImage tex) {
        return masks.computeIfAbsent(tex, t -> {
            java.awt.geom.Area area = new java.awt.geom.Area();
            for (int y = 0; y < t.getHeight(); y++) {
                int run = -1;
                for (int x = 0; x <= t.getWidth(); x++) {
                    boolean solid = x < t.getWidth() && (t.getRGB(x, y) >>> 24) > 16;
                    if (solid && run < 0) run = x;
                    if (!solid && run >= 0) { area.add(new java.awt.geom.Area(new Rectangle(run, y, x - run, 1))); run = -1; }
                }
            }
            return area;
        });
    }
}
