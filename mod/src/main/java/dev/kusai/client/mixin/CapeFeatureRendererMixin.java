package dev.kusai.client.mixin;

import dev.kusai.client.KusaiClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.equipment.EquipmentModel;
import net.minecraft.client.render.entity.feature.CapeFeatureRenderer;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Physics cape: instead of one flat board, the cape is drawn as a cloth of 10 x 16 small pieces. When you move the
 * top lifts while the heavier bottom droops back, and waves ripple down it all the time (gently when standing).
 * Works for every cape, animated ones included, because it only changes the shape, not the texture.
 */
@Mixin(CapeFeatureRenderer.class)
public abstract class CapeFeatureRendererMixin {
    @Shadow @Final private BipedEntityModel<PlayerEntityRenderState> model;

    @Shadow protected abstract boolean hasCustomModelForLayer(ItemStack stack, EquipmentModel.LayerType layerType);

    private static final int COLS = 10, ROWS = 16;

    @Inject(method = "render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;ILnet/minecraft/client/render/entity/state/PlayerEntityRenderState;FF)V",
            at = @At("HEAD"), cancellable = true)
    private void kusai$physicsCape(MatrixStack matrices, OrderedRenderCommandQueue queue, int light, PlayerEntityRenderState state, float limbAngle, float limbDistance, CallbackInfo ci) {
        if (KusaiClient.config == null || !KusaiClient.config.physicsCape) return;
        if (state.invisible || !state.capeVisible) return;
        SkinTextures skin = state.skinTextures;
        if (skin.cape() == null || hasCustomModelForLayer(state.equippedChestStack, EquipmentModel.LayerType.WINGS)) return;
        ci.cancel();

        matrices.push();
        if (hasCustomModelForLayer(state.equippedChestStack, EquipmentModel.LayerType.HUMANOID)) matrices.translate(0.0F, -0.053125F, 0.06875F);
        model.setAngles(state);
        model.getRootPart().applyTransform(matrices);
        model.body.applyTransform(matrices);
        ModelPart cape = model.body.getChild("cape");
        cape.applyTransform(matrices);

        // the shape of the cloth down its length (y down, -z away from the back)
        float speed = Math.min(1f, state.field_53537 / 60f);
        float time = state.age;
        float root = (float) Math.toRadians(6.0f + state.field_53537 / 2.0f + state.field_53536);
        float[] py = new float[ROWS + 1], pz = new float[ROWS + 1], ny = new float[ROWS + 1], nz = new float[ROWS + 1];
        float[] ang = new float[ROWS];
        for (int j = 0; j < ROWS; j++) {
            float k = (j + 0.5f) / ROWS;
            // the cape lifts at the top as you move; its weight lets the lower part droop back down
            float droop = -root * 0.38f * (float) Math.pow(k, 1.3);
            float wave = (float) Math.sin(time * (0.25f + 0.25f * speed) - j * 0.55f) * (0.045f + 0.15f * speed) * (0.3f + 0.7f * k);
            float flare = droop;
            ang[j] = flare + wave;
            py[j + 1] = py[j] + (float) Math.cos(ang[j]);
            pz[j + 1] = pz[j] - (float) Math.sin(ang[j]);
        }
        for (int j = 0; j <= ROWS; j++) {
            float a = j == 0 ? ang[0] : j == ROWS ? ang[ROWS - 1] : (ang[j - 1] + ang[j]) / 2;
            ny[j] = (float) -Math.sin(a);
            nz[j] = (float) -Math.cos(a);
        }
        // small ripples across the width
        float[][] rip = new float[COLS + 1][ROWS + 1];
        float amp = 0.25f + 0.6f * speed;
        for (int i = 0; i <= COLS; i++)
            for (int j = 0; j <= ROWS; j++)
                rip[i][j] = amp * (j / (float) ROWS) * (float) Math.sin(time * 0.35f - j * 0.55f + i * 0.45f);

        int lightF = light;
        queue.submitCustom(matrices, RenderLayers.entitySolid(skin.cape().texturePath()), (entry, vc) -> {
            for (int j = 0; j < ROWS; j++)
                for (int i = 0; i < COLS; i++) {
                    float x0 = -5 + i, x1 = x0 + 1;
                    // inner side (against the back): z = surface, texture u 22 -> 12
                    float[] yA = {pos(py, ny, rip, i, j, 0), pos(py, ny, rip, i + 1, j, 0), pos(py, ny, rip, i + 1, j + 1, 0), pos(py, ny, rip, i, j + 1, 0)};
                    float[] zA = {posZ(pz, nz, rip, i, j, 0), posZ(pz, nz, rip, i + 1, j, 0), posZ(pz, nz, rip, i + 1, j + 1, 0), posZ(pz, nz, rip, i, j + 1, 0)};
                    float[] xA = {x0, x1, x1, x0};
                    float[] uA = {22 - i, 21 - i, 21 - i, 22 - i}, vA = {1 + j, 1 + j, 2 + j, 2 + j};
                    quad(entry, vc, xA, yA, zA, uA, vA, 0, -ny[j], -nz[j], lightF);
                    // outer side (seen from behind): offset 1 pixel outward, texture u 1 -> 11
                    float[] yB = {pos(py, ny, rip, i + 1, j, 1), pos(py, ny, rip, i, j, 1), pos(py, ny, rip, i, j + 1, 1), pos(py, ny, rip, i + 1, j + 1, 1)};
                    float[] zB = {posZ(pz, nz, rip, i + 1, j, 1), posZ(pz, nz, rip, i, j, 1), posZ(pz, nz, rip, i, j + 1, 1), posZ(pz, nz, rip, i + 1, j + 1, 1)};
                    float[] xB = {x1, x0, x0, x1};
                    float[] uB = {2 + i, 1 + i, 1 + i, 2 + i};
                    quad(entry, vc, xB, yB, zB, uB, vA, 0, ny[j], nz[j], lightF);
                }
            for (int j = 0; j < ROWS; j++) {     // the thin left and right edges
                for (int side = 0; side < 2; side++) {
                    int i = side == 0 ? 0 : COLS;
                    float x = side == 0 ? -5 : 5;
                    float[] xs = {x, x, x, x};
                    float[] ys = {pos(py, ny, rip, i, j, 1), pos(py, ny, rip, i, j, 0), pos(py, ny, rip, i, j + 1, 0), pos(py, ny, rip, i, j + 1, 1)};
                    float[] zs = {posZ(pz, nz, rip, i, j, 1), posZ(pz, nz, rip, i, j, 0), posZ(pz, nz, rip, i, j + 1, 0), posZ(pz, nz, rip, i, j + 1, 1)};
                    float[] us = side == 0 ? new float[]{1, 0, 0, 1} : new float[]{11, 12, 12, 11};
                    float[] vs = {1 + j, 1 + j, 2 + j, 2 + j};
                    if (side == 1) { reverse(xs); reverse(ys); reverse(zs); reverse(us); reverse(vs); }
                    quad(entry, vc, xs, ys, zs, us, vs, side == 0 ? -1 : 1, 0, 0, lightF);
                }
            }
            for (int i = 0; i < COLS; i++) {     // the bottom edge
                int j = ROWS;
                float x0 = -5 + i, x1 = x0 + 1;
                float[] xs = {x1, x0, x0, x1};
                float[] ys = {pos(py, ny, rip, i + 1, j, 1), pos(py, ny, rip, i, j, 1), pos(py, ny, rip, i, j, 0), pos(py, ny, rip, i + 1, j, 0)};
                float[] zs = {posZ(pz, nz, rip, i + 1, j, 1), posZ(pz, nz, rip, i, j, 1), posZ(pz, nz, rip, i, j, 0), posZ(pz, nz, rip, i + 1, j, 0)};
                float[] us = {12 + i, 11 + i, 11 + i, 12 + i}, vs = {1, 1, 0, 0};
                quad(entry, vc, xs, ys, zs, us, vs, 0, 1, 0, lightF);
            }
        });
        matrices.pop();
    }

    private static float pos(float[] py, float[] ny, float[][] rip, int i, int j, int outer) {
        return py[j] + ny[j] * (rip[i][j] + outer);
    }

    private static float posZ(float[] pz, float[] nz, float[][] rip, int i, int j, int outer) {
        return pz[j] + nz[j] * (rip[i][j] + outer);
    }

    private static void reverse(float[] a) {
        for (int i = 0; i < a.length / 2; i++) { float t = a[i]; a[i] = a[a.length - 1 - i]; a[a.length - 1 - i] = t; }
    }

    private static void quad(MatrixStack.Entry entry, VertexConsumer vc, float[] x, float[] y, float[] z, float[] u, float[] v, float nx, float ny, float nz, int light) {
        for (int k = 0; k < 4; k++)
            vc.vertex(entry, x[k] / 16f, y[k] / 16f, z[k] / 16f).color(-1).texture(u[k] / 64f, v[k] / 32f)
                    .overlay(OverlayTexture.DEFAULT_UV).light(light).normal(entry, nx, ny, nz);
    }
}
