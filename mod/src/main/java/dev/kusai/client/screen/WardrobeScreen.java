package dev.kusai.client.screen;

import dev.kusai.client.KusaiClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

/**
 * Click the avatar on the main menu to get here: pick its animation, what it holds in each hand,
 * its armour, and turn your cape on or off. Drag the avatar to spin it.
 */
public class WardrobeScreen extends Screen {
    private final Screen parent;
    private final Avatar avatar = new Avatar();
    private Tab tab = Tab.ANIMATION;
    private final List<Cell> cells = new ArrayList<>();
    private boolean dragging;
    private double lastDragX;
    private int scroll;

    public enum Tab {
        ANIMATION("Animation", "play"), MAIN("Main hand", "sword"), OFF("Off hand", "shield"), ARMOR("Armour", "armor"), CAPE("Cape", "hanger"), SHIELD("Shield", "shield"), SKIN("Options", "gear");
        final String label, icon;
        Tab(String label, String icon) { this.label = label; this.icon = icon; }
    }

    private record Cell(int x, int y, int w, int h, String label, ItemStack item, boolean selected, Runnable action) {
        boolean hit(double mx, double my) { return mx >= x && mx < x + w && my >= y && my < y + h; }
    }

    public WardrobeScreen(Screen parent) {
        super(Text.literal("Avatar"));
        this.parent = parent;
    }

    /** Opens straight on one tab, e.g. the Cape or Shield list. */
    public WardrobeScreen(Screen parent, Tab start) {
        this(parent);
        this.tab = start;
    }

    private int panelX() { return width / 2 - 10; }

    private void build() {
        cells.clear();
        var cfg = KusaiClient.config;
        int px = panelX(), pw = width - px - 16;
        int top = contentTop() - scroll;
        switch (tab) {
            case ANIMATION -> {
                int cw = (pw - 6) / 2;
                int i = 0;
                for (Avatar.Anim a : Avatar.Anim.values()) {
                    int cx = px + (i % 2) * (cw + 6), cy = top + (i / 2) * 22;
                    cells.add(new Cell(cx, cy, cw, 20, a.label, ItemStack.EMPTY, a.name().equalsIgnoreCase(cfg.avatarAnimation),
                            () -> { cfg.avatarAnimation = a.name().toLowerCase(); save(); }));
                    i++;
                }
            }
            case MAIN, OFF -> {
                boolean main = tab == Tab.MAIN;
                int size = 26, per = Math.max(1, (pw + 4) / (size + 4));
                int i = 0;
                for (String id : Avatar.TOOLS) {
                    int cx = px + (i % per) * (size + 4), cy = top + (i / per) * (size + 4);
                    String cur = main ? cfg.avatarMainHand : cfg.avatarOffHand;
                    cells.add(new Cell(cx, cy, size, size, id.isEmpty() ? "Empty hand" : nice(id), Avatar.stack(id), id.equals(cur == null ? "" : cur),
                            () -> { if (main) cfg.avatarMainHand = id; else cfg.avatarOffHand = id; save(); }));
                    i++;
                }
            }
            case ARMOR -> {
                int i = 0;
                for (String a : Avatar.ARMOR) {
                    ItemStack icon = a.equals("none") ? ItemStack.EMPTY : a.equals("elytra") ? Avatar.stack("elytra") : Avatar.stack(a + "_chestplate");
                    cells.add(new Cell(px, top + i * 22, pw, 20, a.equals("none") ? "No armour" : nice(a), icon, a.equals(cfg.avatarArmor),
                            () -> { cfg.avatarArmor = a; save(); }));
                    i++;
                }
            }
            case CAPE -> {
                var list = dev.kusai.client.cosmetics.Cosmetics.wardrobe();
                String cur = dev.kusai.client.cosmetics.Cosmetics.currentId();
                int cw = (pw - 6) / 2;
                cells.add(new Cell(px, top, cw, 20, "No cape", ItemStack.EMPTY, cur.equals("none"),
                        () -> dev.kusai.client.cosmetics.Cosmetics.wear(null)));
                int i = 1;
                for (var e : list) {
                    int cx = px + (i % 2) * (cw + 6), cy = top + (i / 2) * 22;
                    String label = textRenderer.trimToWidth(e.name(), cw - 12);
                    cells.add(new Cell(cx, cy, cw, 20, label, ItemStack.EMPTY, e.id().equals(cur),
                            () -> dev.kusai.client.cosmetics.Cosmetics.wear(e)));
                    i++;
                }
                if (list.isEmpty())
                    cells.add(new Cell(px, top + 22, pw, 20, "Start the game from the launcher to get your capes", ItemStack.EMPTY, false, () -> {}));
            }
            case SHIELD -> {
                var list = dev.kusai.client.cosmetics.Shields.list();
                String cur = dev.kusai.client.cosmetics.Shields.currentId();
                int cw = (pw - 6) / 2;
                Runnable hold = () -> {   // so you can see it on the avatar
                    if (!"shield".equals(cfg.avatarOffHand) && !"shield".equals(cfg.avatarMainHand)) { cfg.avatarOffHand = "shield"; save(); }
                };
                cells.add(new Cell(px, top, cw, 20, "Normal shield", ItemStack.EMPTY, cur.equals("none"),
                        () -> { dev.kusai.client.cosmetics.Shields.wear(null); hold.run(); }));
                int i = 1;
                for (var e : list) {
                    int cx = px + (i % 2) * (cw + 6), cy = top + (i / 2) * 22;
                    cells.add(new Cell(cx, cy, cw, 20, textRenderer.trimToWidth(e.name(), cw - 12), ItemStack.EMPTY, e.id().equals(cur),
                            () -> { dev.kusai.client.cosmetics.Shields.wear(e); hold.run(); }));
                    i++;
                }
                if (list.isEmpty())
                    cells.add(new Cell(px, top + 22, pw, 20, "No shield styles yet", ItemStack.EMPTY, false, () -> {}));
            }
            case SKIN -> {
                cells.add(new Cell(px, top, pw, 20, (cfg.showCape ? "Cape: ON" : "Cape: OFF"), ItemStack.EMPTY, cfg.showCape,
                        () -> { cfg.showCape = !cfg.showCape; save(); }));
                cells.add(new Cell(px, top + 22, pw, 20, (cfg.showCustomSkin ? "Custom skin: ON" : "Custom skin: OFF"), ItemStack.EMPTY, cfg.showCustomSkin,
                        () -> { cfg.showCustomSkin = !cfg.showCustomSkin; save(); }));
                cells.add(new Cell(px, top + 44, pw, 20, (cfg.avatarShow ? "Show avatar on main menu: ON" : "Show avatar on main menu: OFF"), ItemStack.EMPTY, cfg.avatarShow,
                        () -> { cfg.avatarShow = !cfg.avatarShow; save(); }));
                cells.add(new Cell(px, top + 66, pw, 20, "More capes", ItemStack.EMPTY, false,
                        () -> client.setScreen(new KusaiMenuScreen(this, 3))));
            }
        }
    }

    /** Where each tab sits: tabs that don't fit on one line go on a second line. {x, y, width} */
    private int[] tabRect(Tab want) {
        int px = panelX(), tx = px, ty = 34, right = width - 12;
        for (Tab t : Tab.values()) {
            int tw = textRenderer.getWidth(t.label) + 12;
            if (tx + tw > right && tx > px) { tx = px; ty += 20; }
            if (t == want) return new int[]{tx, ty, tw};
            tx += tw + 4;
        }
        return new int[]{px, 34, 0};
    }

    private int contentTop() {
        int[] last = tabRect(Tab.values()[Tab.values().length - 1]);
        return last[1] + 24;
    }

    private static void save() {
        KusaiClient.config.save();
    }

    private static String nice(String id) {
        StringBuilder b = new StringBuilder();
        for (String w : id.split("_")) {
            if (w.isEmpty()) continue;
            if (b.length() > 0) b.append(' ');
            b.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
        }
        return b.toString();
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        build();
        KusaiDraw.auraFill(ctx, 0, 0, width, height, 0);
        ctx.drawText(textRenderer, "Avatar", 16, 14, 0xFFFFFFFF, true);
        ctx.drawText(textRenderer, "Drag to turn  •  click a choice", 16, 26, 0xFF8C8C8C, false);

        // left: the avatar on a glowing stand
        int ax1 = 16, ax2 = panelX() - 16, ay1 = 40, ay2 = height - 34;
        KusaiDraw.glow(ctx, (ax1 + ax2) / 2, ay2 - 20, (ax2 - ax1) * 2 / 3, 0x50FFFFFF);
        ctx.fill((ax1 + ax2) / 2 - 40, ay2 - 4, (ax1 + ax2) / 2 + 40, ay2 - 3, 0x60FFFFFF);
        avatar.draw(ctx, ax1, ay1, ax2, ay2, dragging ? (ax1 + ax2) / 2f : mouseX, dragging ? (ay1 + ay2) / 2f : mouseY);

        // tabs
        int px = panelX();
        for (Tab t : Tab.values()) {
            int[] r = tabRect(t);
            boolean sel = t == tab, hover = mouseX >= r[0] && mouseX < r[0] + r[2] && mouseY >= r[1] && mouseY < r[1] + 16;
            KusaiDraw.box(ctx, r[0], r[1], r[2], 16, sel ? 0xF0FFFFFF : hover ? 0xF0303030 : 0xE0121212);
            ctx.drawText(textRenderer, t.label, r[0] + 6, r[1] + 4, sel ? 0xFF000000 : 0xFFFFFFFF, false);
        }

        ctx.enableScissor(px - 2, contentTop() - 2, width, height - 30);
        String tip = null;
        for (Cell c : cells) {
            boolean hover = c.hit(mouseX, mouseY) && mouseY >= contentTop() - 2 && mouseY < height - 30;
            KusaiDraw.box(ctx, c.x, c.y, c.w, c.h, c.selected ? 0xF0FFFFFF : hover ? 0xF0303030 : 0xE0121212);
            if (c.selected && !(tab == Tab.MAIN || tab == Tab.OFF)) KusaiDraw.outline(ctx, c.x, c.y, c.w, c.h, 0xFFFFFFFF);
            if (tab == Tab.MAIN || tab == Tab.OFF) {
                if (c.item.isEmpty()) ctx.drawCenteredTextWithShadow(textRenderer, "–", c.x + c.w / 2, c.y + (c.h - 8) / 2, c.selected ? 0xFF000000 : 0xFFFFFFFF);
                else ctx.drawItem(c.item, c.x + (c.w - 16) / 2, c.y + (c.h - 16) / 2);
                if (hover) tip = c.label;
            } else {
                int tx2 = c.x + 6;
                if (!c.item.isEmpty()) { ctx.drawItem(c.item, c.x + 2, c.y + 2); tx2 = c.x + 22; }
                ctx.drawText(textRenderer, c.label, tx2, c.y + 6, c.selected ? 0xFF000000 : 0xFFFFFFFF, false);
            }
        }
        ctx.disableScissor();
        if (tip != null) ctx.drawTooltip(textRenderer, Text.literal(tip), mouseX, mouseY);

        // done
        int bw = 80, bx = width - 16 - bw, by = height - 26;
        boolean hover = mouseX >= bx && mouseX < bx + bw && mouseY >= by && mouseY < by + 18;
        KusaiDraw.box(ctx, bx, by, bw, 18, hover ? 0xF0DDDDDD : 0xF0FFFFFF);
        ctx.drawCenteredTextWithShadow(textRenderer, "Done", bx + bw / 2, by + 5, 0xFF000000);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        double mx = click.x(), my = click.y();
        try {
            int px = panelX();
            for (Tab t : Tab.values()) {
                int[] r = tabRect(t);
                if (mx >= r[0] && mx < r[0] + r[2] && my >= r[1] && my < r[1] + 16) { tab = t; scroll = 0; return true; }
            }
            int bw = 80, bx = width - 16 - bw, by = height - 26;
            if (mx >= bx && mx < bx + bw && my >= by && my < by + 18) { close(); return true; }
            if (my >= contentTop() - 2 && my < height - 30) {
                build();
                for (Cell c : cells) if (c.hit(mx, my)) { c.action.run(); return true; }
            }
            if (mx < px - 16) { dragging = true; lastDragX = mx; return true; }
        } catch (Throwable e) {
            KusaiClient.LOG.error("Avatar screen click failed", e);
            return true;
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseDragged(Click click, double dx, double dy) {
        if (dragging) {
            avatar.dragYaw += (float) (click.x() - lastDragX) * 2.5f;
            lastDragX = click.x();
            return true;
        }
        return super.mouseDragged(click, dx, dy);
    }

    @Override
    public boolean mouseReleased(Click click) {
        dragging = false;
        return super.mouseReleased(click);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double h, double v) {
        scroll = Math.max(0, scroll - (int) (v * 16));
        return true;
    }

    @Override
    public void close() {
        client.setScreen(parent);
    }
}
