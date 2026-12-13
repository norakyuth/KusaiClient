package dev.kusai.client.screen;

/**
 * The cinematic intro of the avatar: camera shots and body moves over time. Plain maths with no game or
 * Swing code, so the main menu (in game) and the launcher play exactly the same thing.
 *
 * Angles are radians in Minecraft's model space (x to the viewer's right, y down, the face looks at -z):
 * a negative arm pitch lifts the arm forwards and up. A positive camera yaw turns the face to the viewer's left.
 */
public final class Choreo {
    private Choreo() {}

    /** How long the intro lasts, in seconds. */
    public static final float LENGTH = 11f;
    /** When the lightning strikes during the side shot. */
    public static final float BOLT_AT = 4.0f;

    public static final class Pose {
        public float headYaw, headPitch;
        public float rArmP, rArmY, rArmR, lArmP, lArmY, lArmR;
        public float rLegP, rLegR, lLegP, lLegR;
        /** Whether the sword is in the hand. */
        public boolean sword;

        void clear() {
            headYaw = headPitch = rArmP = rArmY = rArmR = lArmP = lArmY = lArmR = rLegP = rLegR = lLegP = lLegR = 0;
            sword = false;
        }
    }

    public static final class Cam {
        /** Point of the view (fractions of its width and height) where {@link #focus} is placed. */
        public float x, y;
        /** One block, as a fraction of the view's height. */
        public float size;
        /** Height on the player, in blocks (0 = feet, 2 = top of the head), that sits at (x, y). */
        public float focus;
        /** Turn of the player. */
        public float yaw;
        /** Black over the view (0..1) and a white flash (0..1). */
        public float black, flash;

        public Cam set(float x, float y, float size, float focus, float yaw) {
            this.x = x; this.y = y; this.size = size; this.focus = focus; this.yaw = yaw;
            black = flash = 0;
            return this;
        }

        public Cam copy() {
            Cam c = new Cam().set(x, y, size, focus, yaw);
            c.black = black; c.flash = flash;
            return c;
        }
    }

    static float k(float s, float a, float b) {
        if (s <= a) return 0;
        if (s >= b) return 1;
        float x = (s - a) / (b - a);
        return x * x * (3 - 2 * x);
    }

    static float lerp(float a, float b, float t) { return a + (b - a) * t; }

    /**
     * Fills camera and pose for second {@code s} of the intro.
     * @param rest    where the player stands when the intro is over (the last shot glides into it)
     * @param sheathe put the sword away at the end (when nothing is held normally)
     * @param restArm the sword arm's normal pitch when holding something
     */
    public static void intro(float s, Cam rest, boolean sheathe, float restArm, Cam c, Pose p) {
        p.clear();
        float breathe = (float) Math.sin(s * 2.2) * 0.03f;
        p.rArmR = 0.06f + breathe;
        p.lArmR = -0.06f - breathe;
        c.black = 1 - k(s, 0f, 0.9f);
        c.flash = 0;

        if (s < 3.0f) {
            // 1. close up on the face, slowly pushing in; the head lifts to look at you
            float q = s / 3.0f;
            c.set(rest.x, 0.50f, lerp(1.45f, 1.70f, q), 1.74f, lerp(0.45f, 0.22f, q));
            c.black = 1 - k(s, 0f, 0.9f);
            p.headPitch = lerp(0.30f, -0.04f, k(s, 1.1f, 2.3f));
        } else if (s < 5.8f) {
            // 2. side view, chest up; lightning, then the head turns to the camera
            float q = (s - 3.0f) / 2.8f;
            c.set(rest.x, 0.50f, lerp(0.80f, 0.70f, q), 1.40f, lerp(1.45f, 1.30f, q));
            c.flash = 1 - k(s, 3.0f, 3.35f);
            float turn = k(s, 4.5f, 5.3f);
            p.headYaw = lerp(0, -0.95f, turn);
            p.headPitch = lerp(0.06f, -0.06f, turn);
        } else {
            // 3. three-quarter view: draw the sword from the back, slash, ready stance
            float q = Math.min(1, (s - 5.8f) / 3.0f);
            c.set(rest.x, 0.52f, lerp(0.50f, 0.56f, q), 1.15f, lerp(0.55f, 0.40f, q));
            c.flash = (1 - k(s, 5.8f, 6.1f)) * 0.6f;
            sword(s, p);
            if (s >= 8.8f) {
                // 4. pull back and settle where the player normally stands
                Cam from = new Cam().set(rest.x, 0.52f, 0.56f, 1.15f, 0.40f);
                float e = k(s, 8.8f, LENGTH - 0.3f);
                c.set(lerp(from.x, rest.x, e), lerp(from.y, rest.y, e), lerp(from.size, rest.size, e),
                        lerp(from.focus, rest.focus, e), lerp(from.yaw, rest.yaw, e));
                settle(s, p, sheathe, restArm);
            }
        }
    }

    private static void sword(float s, Pose p) {
        // reach over the shoulder for the sword
        float reach = k(s, 6.0f, 6.6f);
        p.rArmP = lerp(0, -2.95f, reach);
        p.rArmR = lerp(p.rArmR, -0.30f, reach);
        p.headYaw = lerp(0, -0.25f, reach);
        p.sword = s >= 6.45f;
        // fast slash down and across
        float slash = k(s, 7.0f, 7.3f);
        if (slash > 0) {
            p.rArmP = lerp(-2.95f, -0.25f, slash);
            p.rArmY = lerp(0, -0.75f, slash);
            p.rArmR = lerp(-0.30f, 0.05f, slash);
            p.headYaw = lerp(-0.25f, -0.05f, slash);
        }
        // ready stance
        float ready = k(s, 7.4f, 8.0f);
        if (ready > 0) {
            p.rArmP = lerp(-0.25f, -0.85f, ready);
            p.rArmY = lerp(-0.75f, -0.30f, ready);
            p.rArmR = lerp(0.05f, 0.10f, ready);
            p.lArmP = lerp(0, -0.35f, ready);
            p.lArmR = lerp(-0.06f, -0.28f, ready);
            p.rLegP = -0.30f * ready;
            p.lLegP = 0.25f * ready;
            p.headPitch = 0.08f * ready;
        }
        if (s > 8.0f) {
            float idle = (float) Math.sin((s - 8.0f) * 3.0) * 0.04f;
            p.rArmP += idle;
            p.lArmP -= idle;
        }
    }

    private static void settle(float s, Pose p, boolean sheathe, float restArm) {
        float e = k(s, 8.9f, 10.3f);
        if (sheathe) {
            // put the sword back over the shoulder, then let the arm hang
            float up = k(s, 8.9f, 9.5f), down = k(s, 9.7f, 10.4f);
            p.rArmP = lerp(lerp(p.rArmP, -2.95f, up), 0, down);
            p.rArmY = lerp(p.rArmY, 0, up);
            p.rArmR = lerp(lerp(p.rArmR, -0.30f, up), 0.06f, down);
            p.sword = s < 9.6f;
        } else {
            p.rArmP = lerp(p.rArmP, restArm, e);
            p.rArmY = lerp(p.rArmY, 0, e);
            p.rArmR = lerp(p.rArmR, 0.06f, e);
            p.sword = true;
        }
        p.lArmP = lerp(p.lArmP, 0, e);
        p.lArmR = lerp(p.lArmR, -0.06f, e);
        p.rLegP = lerp(p.rLegP, 0, e);
        p.lLegP = lerp(p.lLegP, 0, e);
        p.headPitch = lerp(p.headPitch, 0, e);
        p.headYaw = lerp(p.headYaw, 0, e);
    }
}
