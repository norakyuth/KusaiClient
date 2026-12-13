package dev.kusai.client.screen;

import dev.kusai.client.KusaiClient;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.SharedConstants;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

/** Your account and game profile: who you are playing as, and how to switch. */
public class ProfileScreen extends Screen {
    private final Screen parent;
    private boolean confirmQuit;

    public ProfileScreen(Screen parent) {
        super(Text.literal("Profile"));
        this.parent = parent;
    }

    private int[] box() {
        int w = Math.min(300, width - 40), h = 190;
        return new int[]{(width - w) / 2, (height - h) / 2, w, h};
    }

    private int[] button(int i) {
        int[] b = box();
        return new int[]{b[0] + 12, b[1] + b[3] - 28 - (2 - i) * 22, b[2] - 24, 18};
    }

    private static final String[] LABELS = {"Change avatar, skin & cape", "Switch account or profile", "Back"};

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        KusaiDraw.auraFill(ctx, 0, 0, width, height, 0);
        int[] b = box();
        KusaiDraw.box(ctx, b[0], b[1], b[2], b[3], 0xF00C0C0C);
        KusaiDraw.outline(ctx, b[0], b[1], b[2], b[3], 0x40FFFFFF);
        PlayerSkinDrawer.draw(ctx, Avatar.skin(client), b[0] + 12, b[1] + 12, 32);
        String name = client.getSession().getUsername();
        ctx.drawText(textRenderer, name, b[0] + 52, b[1] + 14, 0xFFFFFFFF, true);
        String token = client.getSession().getAccessToken();
        boolean premium = token != null && token.length() > 40; // offline accounts get a short dummy token
        ctx.drawText(textRenderer, premium ? "Premium account (Microsoft)" : "Offline account", b[0] + 52, b[1] + 28, 0xFF8C8C8C, false);

        int y = b[1] + 56;
        String[][] rows = {
                {"Minecraft", SharedConstants.getGameVersion().name() + "  •  Fabric"},
                {"KusaiClient", FabricLoader.getInstance().getModContainer("kusai").map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse("")},
                {"Mods loaded", String.valueOf(FabricLoader.getInstance().getAllMods().stream().filter(m -> !m.getMetadata().getId().startsWith("fabric")
                        && !m.getMetadata().getId().equals("java") && !m.getMetadata().getId().equals("minecraft")).count())},
                {"Memory", (Runtime.getRuntime().maxMemory() / (1024 * 1024)) + " MB"},
        };
        for (String[] r : rows) {
            ctx.drawText(textRenderer, r[0], b[0] + 12, y, 0xFF8C8C8C, false);
            ctx.drawText(textRenderer, r[1], b[0] + b[2] - 12 - textRenderer.getWidth(r[1]), y, 0xFFFFFFFF, false);
            y += 12;
        }

        for (int i = 0; i < 3; i++) {
            int[] r = button(i);
            boolean hover = mouseX >= r[0] && mouseX < r[0] + r[2] && mouseY >= r[1] && mouseY < r[1] + r[3];
            String label = i == 1 && confirmQuit ? "Close the game and open the launcher?" : LABELS[i];
            KusaiDraw.box(ctx, r[0], r[1], r[2], r[3], i == 1 && confirmQuit ? 0xF0FFFFFF : hover ? 0xF0303030 : 0xE01A1A1A);
            ctx.drawCenteredTextWithShadow(textRenderer, label, r[0] + r[2] / 2, r[1] + 5, i == 1 && confirmQuit ? 0xFF000000 : 0xFFFFFFFF);
        }
        if (confirmQuit) ctx.drawCenteredTextWithShadow(textRenderer, "Accounts and profiles are changed in the KusaiClient launcher.", width / 2, b[1] + b[3] + 8, 0xFFBBBBBB);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        for (int i = 0; i < 3; i++) {
            int[] r = button(i);
            if (click.x() >= r[0] && click.x() < r[0] + r[2] && click.y() >= r[1] && click.y() < r[1] + r[3]) {
                try {
                    switch (i) {
                        case 0 -> client.setScreen(new WardrobeScreen(this));
                        case 1 -> { if (confirmQuit) client.scheduleStop(); else confirmQuit = true; }
                        default -> close();
                    }
                } catch (Throwable e) {
                    KusaiClient.LOG.error("Profile screen click failed", e);
                }
                return true;
            }
        }
        confirmQuit = false;
        return super.mouseClicked(click, doubled);
    }

    @Override
    public void close() {
        client.setScreen(parent);
    }
}
