package dev.kusai.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.CloudRenderMode;
import net.minecraft.client.option.GameOptions;
import net.minecraft.particle.ParticlesMode;

/** Game settings that trade a little looks for a lot of frames. */
public final class FpsBoost {
    private FpsBoost() {}

    public static final int UNLIMITED = GameOptions.MAX_FPS_LIMIT; // 260 means "Unlimited" in Minecraft

    private static GameOptions o() {
        return MinecraftClient.getInstance().options;
    }

    public static boolean unlimited() {
        return o().getMaxFps().getValue() >= UNLIMITED && !o().getEnableVsync().getValue();
    }

    public static void setUnlimited(boolean on) {
        o().getMaxFps().setValue(on ? UNLIMITED : 144);
        if (on) o().getEnableVsync().setValue(false);
        save();
    }

    /** FPS Boost mode: the switch everything at once. Remembers the old settings to put them back. */
    public static void setBoost(boolean on) {
        KusaiConfig c = KusaiClient.config;
        GameOptions o = o();
        if (on == c.fpsBoost) return;
        if (on) {
            c.saved = new KusaiConfig.SavedOptions();
            c.saved.clouds = o.getCloudRenderMode().getValue().name();
            c.saved.particles = o.getParticles().getValue().name();
            c.saved.shadows = o.getEntityShadows().getValue();
            c.saved.biomeBlend = o.getBiomeBlendRadius().getValue();
            c.saved.ao = o.getAo().getValue();
            c.saved.simulation = o.getSimulationDistance().getValue();
            c.saved.entityDistance = o.getEntityDistanceScaling().getValue();
            c.saved.view = o.getViewDistance().getValue();

            o.getCloudRenderMode().setValue(CloudRenderMode.OFF);
            o.getParticles().setValue(ParticlesMode.MINIMAL);
            o.getEntityShadows().setValue(false);
            o.getBiomeBlendRadius().setValue(0);
            o.getAo().setValue(false);
            o.getSimulationDistance().setValue(Math.min(o.getSimulationDistance().getValue(), 6));
            o.getEntityDistanceScaling().setValue(Math.min(o.getEntityDistanceScaling().getValue(), 0.75));
            o.getViewDistance().setValue(Math.min(o.getViewDistance().getValue(), 8));
            setUnlimited(true);
        } else if (c.saved != null) {
            KusaiConfig.SavedOptions s = c.saved;
            try { o.getCloudRenderMode().setValue(CloudRenderMode.valueOf(s.clouds)); } catch (Exception ignored) {}
            try { o.getParticles().setValue(ParticlesMode.valueOf(s.particles)); } catch (Exception ignored) {}
            o.getEntityShadows().setValue(s.shadows);
            o.getBiomeBlendRadius().setValue(s.biomeBlend);
            o.getAo().setValue(s.ao);
            o.getSimulationDistance().setValue(s.simulation);
            o.getEntityDistanceScaling().setValue(s.entityDistance);
            o.getViewDistance().setValue(s.view);
            c.saved = null;
        }
        c.fpsBoost = on;
        c.save();
        save();
    }

    public static void save() {
        o().write();
    }
}
