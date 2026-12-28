package dev.kusai.client.screen;

import dev.kusai.client.KusaiClient;
import dev.kusai.client.cosmetics.Cosmetics;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.DefaultSkinHelper;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.List;

/**
 * Your player, standing on the main menu: wears your skin and cape, holds the tool you pick and plays
 * the animation you pick. Drawn with Minecraft's own player renderer, so items, armour and cape look real.
 */
public final class Avatar {
    /** Marks our render state so {@code PlayerEntityModelMixin} knows to apply the custom poses. */
    public static final int ID = -0x4B55A1;

    public enum Anim {
        IDLE("Idle"), WAVE("Wave"), MINE("Mining"), WALK("Walk"), RUN("Run"), DANCE("Dance"), VICTORY("Victory"),
        SPIN("Spin"), SNEAK("Sneak"), SWORD("Sword fight"), BOW("Aim bow"), BLOCK("Shield block"),
        SPYGLASS("Spyglass"), HORN("Goat horn"), LOOK("Look around");
        public final String label;
        Anim(String label) { this.label = label; }

        public static Anim of(String id) {
            for (Anim a : values()) if (a.name().equalsIgnoreCase(id)) return a;
            return IDLE;
        }
    }

    /** Things the avatar can hold (item ids, "" = empty hand). */
    public static final List<String> TOOLS = List.of("", "diamond_sword", "netherite_sword", "iron_sword", "golden_sword", "wooden_sword",
            "mace", "trident", "netherite_pickaxe", "diamond_pickaxe", "iron_pickaxe", "netherite_axe", "diamond_axe",
            "diamond_shovel", "diamond_hoe", "bow", "crossbow", "shield", "fishing_rod", "totem_of_undying", "torch",
            "lantern", "spyglass", "goat_horn", "flint_and_steel", "compass", "clock", "ender_pearl", "golden_apple",
            "enchanted_golden_apple", "blaze_rod", "nether_star", "diamond", "emerald", "stick");

    public static final List<String> ARMOR = List.of("none", "leather", "chainmail", "iron", "golden", "diamond", "netherite", "elytra");

    private final PlayerEntityRenderState state = new PlayerEntityRenderState();
    private final long start = System.currentTimeMillis();
    private String mainId, offId, armorId;
    private Anim animForItems;
    /** Extra turn from dragging with the mouse (degrees). */
    public float dragYaw;

    /** The intro pose being played right now (read by the model mixin), or null. */
    static Choreo.Pose intro;
    private final Choreo.Pose introPose = new Choreo.Pose();
    private static final String INTRO_SWORD = "netherite_sword";

    /** Draws the avatar inside the box, looking at the mouse (old box layout, used by the wardrobe). */
    public void draw(DrawContext ctx, int x1, int y1, int x2, int y2, float mouseX, float mouseY) {
        int bw = x2 - x1, bh = y2 - y1;
        Choreo.Cam cam = new Choreo.Cam().set(0.5f, 0.5f, 1f / 2.35f, 0.9f + 0.0625f, 0);
        render(ctx, x1, y1, bw, bh, cam, -1, mouseX, mouseY);
    }

    /**
     * Draws the player with a camera. The view is the rectangle (vx, vy, vw, vh); the camera's x, y and size
     * are fractions of it. {@code introTime} is the second of the intro, or -1 when it is not playing.
     */
    public void render(DrawContext ctx, int vx, int vy, int vw, int vh, Choreo.Cam cam, float introTime, float mouseX, float mouseY) {
        MinecraftClient client = MinecraftClient.getInstance();
        var cfg = KusaiClient.config;
        boolean inIntro = introTime >= 0;
        Anim anim = inIntro ? Anim.IDLE : Anim.of(cfg.avatarAnimation);
        float t = (System.currentTimeMillis() - start) / 50f; // ticks
        String userMain = cfg.avatarMainHand == null ? "" : cfg.avatarMainHand;
        boolean sheathe = userMain.isEmpty();
        if (inIntro) {
            Choreo.Cam rest = cam.copy();
            Choreo.intro(introTime, rest, sheathe, -0.31f, cam, introPose);
            prepare(client, anim, introPose.sword ? (sheathe ? INTRO_SWORD : userMain) : "", "");
        } else {
            prepare(client, anim, null, null);
        }

        state.skinTextures = skin(client);
        state.age = t;
        state.limbSwingAnimationProgress = 0;
        state.limbSwingAmplitude = 0;
        state.handSwingProgress = 0;
        state.isInSneakingPose = false;
        state.sneaking = false;
        state.isUsingItem = false;
        state.itemUseTime = 0;
        state.field_53536 = 4 + MathHelper.sin(t * 0.08f) * 2; // cape gently moving
        state.field_53537 = 4 + MathHelper.sin(t * 0.05f) * 3;
        state.field_53538 = MathHelper.sin(t * 0.04f) * 3;

        // keep the model inside the renderer's depth range (about +-1000 pixels) on close-ups
        float scale = (float) client.getWindow().getScaleFactor();
        float size = Math.min(cam.size * vh, 2000f / Math.max(1f, scale));
        float sx = vx + cam.x * vw, sy = vy + cam.y * vh;
        float lookX = (float) Math.atan((sx - mouseX) / 40f), lookY = (float) Math.atan((sy - mouseY) / 40f);
        float bodyTurn = 0;
        if (!inIntro) {
            switch (anim) {
                case WALK -> { state.limbSwingAnimationProgress = t * 0.55f; state.limbSwingAmplitude = 0.7f; state.field_53537 = 25; }
                case RUN -> { state.limbSwingAnimationProgress = t * 0.9f; state.limbSwingAmplitude = 1.1f; state.field_53537 = 60; state.field_53536 = 12; }
                case MINE -> state.handSwingProgress = (t % 7f) / 7f;
                case SWORD -> {
                    float c = t % 24f;
                    state.handSwingProgress = c < 7 ? c / 7f : 0;
                    bodyTurn = MathHelper.sin(t * 0.13f) * 12;
                }
                case SNEAK -> { boolean down = (int) (t / 12) % 2 == 0; state.isInSneakingPose = down; state.sneaking = down; }
                case SPIN -> bodyTurn = (t * 4f) % 360f;
                case BOW, SPYGLASS, HORN, BLOCK -> { state.isUsingItem = true; state.itemUseTime = t % 40f; }
                case LOOK -> { lookX = MathHelper.sin(t * 0.04f) * 1.1f; lookY = MathHelper.sin(t * 0.027f) * 0.35f; }
                case IDLE -> {
                    // every 10 s: a quick sword swing; in between, a slow look to the side
                    float c = t % 200f;
                    if (c < 8f) state.handSwingProgress = c / 8f;
                    float look = MathHelper.clamp((c - 90f) / 15f, 0, 1) * MathHelper.clamp((150f - c) / 15f, 0, 1);
                    lookX = MathHelper.lerp(look, lookX, -0.9f);
                }
                default -> {}
            }
        } else {
            lookX = lookY = 0;
            state.field_53537 = introTime > 6.9f && introTime < 7.6f ? 40 : 8; // the cape flies up on the slash
        }

        float yawDeg = (float) Math.toDegrees(cam.yaw);
        state.bodyYaw = 180f + yawDeg + lookX * 8f + bodyTurn + dragYaw;
        state.relativeHeadYaw = anim == Anim.SPIN ? 0 : lookX * 17f;
        state.pitch = -lookY * 20f;

        Quaternionf rot = new Quaternionf().rotateZ((float) Math.PI);
        // place the focus height of the player on (sx, sy); the view is centred on its own middle
        float tx = (sx - (vx + vw / 2f)) / size;
        float ty = (sy - (vy + vh / 2f)) / size + cam.focus;
        intro = inIntro ? introPose : null;
        try {
            ctx.addEntity(state, size, new Vector3f(tx, ty, 0), rot, new Quaternionf(), vx, vy, vx + vw, vy + vh);
        } finally {
            if (!inIntro) intro = null;
        }
    }

    /** Sets up items, armour and the fixed parts of the state when the choice changes. */
    private void prepare(MinecraftClient client, Anim anim, String mainOverride, String offOverride) {
        var cfg = KusaiClient.config;
        String main = mainOverride != null ? mainOverride : cfg.avatarMainHand == null ? "" : cfg.avatarMainHand;
        String off = offOverride != null ? offOverride : cfg.avatarOffHand == null ? "" : cfg.avatarOffHand;
        // some animations need a certain item
        switch (anim) {
            case BOW -> main = "bow";
            case SPYGLASS -> main = "spyglass";
            case HORN -> main = "goat_horn";
            case BLOCK -> off = "shield";
            default -> {}
        }
        // These mods look up the holder in the world to draw held items; the menu player isn't in a world,
        // so items in its hands would crash the game. Show empty hands instead.
        if (HAND_ITEM_BREAKERS.stream().anyMatch(net.fabricmc.loader.api.FabricLoader.getInstance()::isModLoaded)) {
            main = "";
            off = "";
        }
        if (main.equals(mainId) && off.equals(offId) && cfg.avatarArmor.equals(armorId) && anim == animForItems && state.entityType != null) return;
        mainId = main;
        offId = off;
        armorId = cfg.avatarArmor;
        animForItems = anim;

        state.entityType = EntityType.PLAYER;
        state.width = 0.6f;
        state.height = 1.8f;
        state.standingEyeHeight = 1.62f;
        state.light = 0xF000F0;
        state.id = ID;
        state.outlineColor = 0;
        state.shadowPieces.clear();
        state.capeVisible = true;

        ItemStack mainStack = stack(main), offStack = stack(off);
        state.rightHandItem = mainStack;
        state.leftHandItem = offStack;
        var models = client.getItemModelManager();
        models.clearAndUpdate(state.rightHandItemState, mainStack, ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, null, null, 0);
        models.clearAndUpdate(state.leftHandItemState, offStack, ItemDisplayContext.THIRD_PERSON_LEFT_HAND, null, null, 0);
        state.rightArmPose = mainStack.isEmpty() ? BipedEntityModel.ArmPose.EMPTY : BipedEntityModel.ArmPose.ITEM;
        state.leftArmPose = offStack.isEmpty() ? BipedEntityModel.ArmPose.EMPTY : BipedEntityModel.ArmPose.ITEM;
        state.activeHand = net.minecraft.util.Hand.MAIN_HAND;
        switch (anim) {
            case BOW -> state.rightArmPose = BipedEntityModel.ArmPose.BOW_AND_ARROW;
            case SPYGLASS -> state.rightArmPose = BipedEntityModel.ArmPose.SPYGLASS;
            case HORN -> state.rightArmPose = BipedEntityModel.ArmPose.TOOT_HORN;
            case BLOCK -> { state.leftArmPose = BipedEntityModel.ArmPose.BLOCK; state.activeHand = net.minecraft.util.Hand.OFF_HAND; }
            default -> {}
        }

        String a = cfg.avatarArmor;
        state.equippedHeadStack = ItemStack.EMPTY;
        state.equippedChestStack = ItemStack.EMPTY;
        state.equippedLegsStack = ItemStack.EMPTY;
        state.equippedFeetStack = ItemStack.EMPTY;
        if ("elytra".equals(a)) {
            state.equippedChestStack = new ItemStack(Items.ELYTRA);
        } else if (!"none".equals(a)) {
            state.equippedHeadStack = stack(a + "_helmet");
            state.equippedChestStack = stack(a + "_chestplate");
            state.equippedLegsStack = stack(a + "_leggings");
            state.equippedFeetStack = stack(a + "_boots");
        }
    }

    private static final java.util.List<String> HAND_ITEM_BREAKERS = java.util.List.of("shieldstatus");

    /** False when another mod crashes while a shield is drawn on a menu (ShieldStatus needs a world): draw an icon instead. */
    public static boolean shieldItemSafe() {
        return HAND_ITEM_BREAKERS.stream().noneMatch(net.fabricmc.loader.api.FabricLoader.getInstance()::isModLoaded);
    }

    public static ItemStack stack(String id) {
        if (id == null || id.isEmpty()) return ItemStack.EMPTY;
        var item = Registries.ITEM.get(Identifier.ofVanilla(id));
        return item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item);
    }

    /** Your real skin (premium accounts), or the launcher's custom skin, plus the KusaiClient cape. */
    public static SkinTextures skin(MinecraftClient client) {
        SkinTextures base;
        try {
            base = client.getSkinProvider().supplySkinTextures(client.getGameProfile(), false).get();
        } catch (Exception e) {
            var uuid = client.getSession().getUuidOrNull();
            base = uuid == null ? DefaultSkinHelper.getSteve() : DefaultSkinHelper.getSkinTextures(uuid);
        }
        return Cosmetics.apply(base);
    }

    /** Extra poses the normal player model doesn't have. Called after Minecraft has posed the model. */
    public static void pose(PlayerEntityModel m, PlayerEntityRenderState s) {
        Choreo.Pose p = intro;
        if (p != null) {
            m.head.yaw = p.headYaw;
            m.head.pitch = p.headPitch;
            m.head.roll = 0;
            m.rightArm.pitch = p.rArmP; m.rightArm.yaw = p.rArmY; m.rightArm.roll = p.rArmR;
            m.leftArm.pitch = p.lArmP; m.leftArm.yaw = p.lArmY; m.leftArm.roll = p.lArmR;
            m.rightLeg.pitch = p.rLegP; m.rightLeg.roll = p.rLegR;
            m.leftLeg.pitch = p.lLegP; m.leftLeg.roll = p.lLegR;
            return;
        }
        Anim anim = Anim.of(KusaiClient.config.avatarAnimation);
        float t = s.age;
        float pi = (float) Math.PI;
        switch (anim) {
            case IDLE -> {
                // slow breathing
                m.body.pitch += MathHelper.sin(t * 0.06f) * 0.02f;
                m.head.pitch += MathHelper.sin(t * 0.06f) * 0.03f;
            }
            case WAVE -> {
                m.leftArm.pitch = -pi * 0.92f;
                m.leftArm.roll = -0.35f + MathHelper.sin(t * 0.35f) * 0.45f;
                m.leftArm.yaw = 0;
                m.head.roll = MathHelper.sin(t * 0.175f) * 0.06f;
            }
            case DANCE -> {
                float beat = t * 0.32f;
                float sw = MathHelper.sin(beat);
                m.rightArm.pitch = -pi * 0.5f + sw * 1.1f;
                m.leftArm.pitch = -pi * 0.5f - sw * 1.1f;
                m.rightArm.roll = 0.3f;
                m.leftArm.roll = -0.3f;
                m.body.yaw = sw * 0.25f;
                m.head.roll = MathHelper.cos(beat) * 0.15f;
                m.rightLeg.pitch = Math.max(0, sw) * -0.6f;
                m.leftLeg.pitch = Math.max(0, -sw) * -0.6f;
                float bob = Math.abs(MathHelper.cos(beat)) * 1.2f;
                m.head.originY -= bob; m.body.originY -= bob; m.rightArm.originY -= bob; m.leftArm.originY -= bob;
            }
            case VICTORY -> {
                float pump = Math.abs(MathHelper.sin(t * 0.25f));
                m.rightArm.pitch = -pi * (0.82f + pump * 0.12f);
                m.leftArm.pitch = -pi * (0.82f + pump * 0.12f);
                m.rightArm.roll = 0.35f;
                m.leftArm.roll = -0.35f;
                m.head.pitch = -0.25f;
            }
            case SWORD -> {
                m.rightLeg.pitch = -0.25f;
                m.leftLeg.pitch = 0.25f;
                m.leftArm.pitch = -0.3f;
                m.leftArm.roll = -0.25f;
            }
            default -> {}
        }
    }
}
