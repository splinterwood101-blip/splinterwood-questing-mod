package com.splinterwood.questing.client;

import com.splinterwood.questing.character.CharacterData;
import com.splinterwood.questing.character.Stat;
import com.splinterwood.questing.net.Packets;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.Map;

/** your class, level and stats, and where you spend stat points. Nothing is final until you press Confirm. */
final class CharacterScreen extends Screen {
    private static final int ROW = 14;
    private final int[] adding = new int[Stat.values().length];
    private final Map<Stat, Button> pluses = new EnumMap<>(Stat.class);
    private Button confirm, undo;
    private int x, y, w, h, side, left, col, stats;
    private Stat shown = Stat.STRENGTH;

    CharacterScreen() { super(Component.translatable("key.splinterwood_questing.character")); }
    private static Component text(String key, Object... with) { return Component.translatable("gui.splinterwood_questing." + key, with); }

    @Override
    protected void init() {
        if (!ClientCharacter.get().chosen()) { minecraft.execute(this::onClose); return; }
        w = Math.min(width - 16, 392);
        h = Math.min(height - 10, 218);
        x = (width - w) / 2;
        y = (height - h) / 2;
        side = w > 350 ? 108 : 0; // no room for the portrait on very small screens
        left = x + 8 + side;
        col = (w - 16 - side - 10) / 2;
        stats = y + 36;
        pluses.clear();
        for (Stat s : Stat.values()) {
            Button b = new Ui.Plate(columnX(s) + col - 11, rowY(s) - 1, 11, 11, Component.literal("+"), true, p -> add(s, hasShiftDown() ? 5 : 1));
            pluses.put(s, addRenderableWidget(b));
        }
        undo = addRenderableWidget(new Ui.Plate(x + w - 8 - 70 - 54, y + h - 24, 50, 17, text("undo"), false, b -> Arrays.fill(adding, 0)));
        confirm = addRenderableWidget(new Ui.Plate(x + w - 8 - 70, y + h - 24, 70, 17, text("confirm"), true, b -> {
            PacketDistributor.sendToServer(new Packets.Spend(Arrays.stream(adding).boxed().toList()));
            Arrays.fill(adding, 0);
        }));
        update();
    }

    private int columnX(Stat s) { return s.body() ? left : left + col + 10; }
    private int rowY(Stat s) { return stats + (s.body() ? s.ordinal() : s.ordinal() - Stat.STRENGTH.ordinal()) * ROW; }
    private int unspent() { return ClientCharacter.get().progress().points - Arrays.stream(adding).sum(); }
    private void add(Stat s, int n) { adding[s.ordinal()] += Math.max(0, Math.min(n, Math.min(unspent(), Stat.MAX - ClientCharacter.get().stat(s) - adding[s.ordinal()]))); }

    @Override public void tick() { update(); }
    private void update() {
        if (confirm == null) return;
        boolean any = Arrays.stream(adding).anyMatch(n -> n > 0);
        confirm.active = undo.active = any;
        pluses.forEach((s, b) -> b.active = unspent() > 0 && ClientCharacter.get().stat(s) + adding[s.ordinal()] < Stat.MAX);
        pluses.values().forEach(b -> b.visible = b.active || any);
    }

    /** this character if the points were confirmed */
    private CharacterData after() {
        CharacterData c = CharacterData.CODEC.encodeStart(NbtOps.INSTANCE, ClientCharacter.get()).flatMap(t -> CharacterData.CODEC.parse(NbtOps.INSTANCE, t)).getOrThrow();
        for (Stat s : Stat.values()) if (adding[s.ordinal()] > 0) c.progress().spent.merge(s, adding[s.ordinal()], Integer::sum);
        return c;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.renderBackground(g, mouseX, mouseY, partial);
        if (confirm == null) return;
        update();
        CharacterData c = ClientCharacter.get(), then = after();
        CharacterData.Progress p = c.progress();
        Ui.panel(g, x, y, w, h);
        Component level = text("level", p.level, c.current.label());
        g.drawString(font, level, x + 8, y + 8, Ui.TEXT, false);
        boolean top = p.level >= CharacterData.MAX_LEVEL;
        Component xp = top ? text("max") : text("xp", p.xp, p.needed());
        g.drawString(font, xp, x + w - 8 - font.width(xp), y + 8, Ui.MUTED, false);
        int bx = x + 8 + Math.max(side, font.width(level) + 8), bw = x + w - 16 - font.width(xp) - bx;
        Ui.bar(g, bx, y + 9, bw, 6, top ? 1 : p.xp / (float) p.needed(), Ui.GAIN);

        if (side > 0) {
            Ui.inset(g, x + 8, y + 22, side - 8, h - 72);
            InventoryScreen.renderEntityInInventoryFollowsMouse(g, x + 9, y + 23, x + side - 1, y + h - 51, 48, 0.0625F, mouseX, mouseY, minecraft.player);
        }
        Ui.header(g, text("body"), left, y + 23, col);
        Ui.header(g, text("attack"), left + col + 10, y + 23, col);
        for (Stat s : Stat.values()) {
            int sx = columnX(s), sy = rowY(s);
            if (mouseX >= sx - 2 && mouseX < sx + col + 2 && mouseY >= sy - 2 && mouseY < sy + ROW - 2) shown = s;
            if (shown == s) g.fill(sx - 2, sy - 2, sx + col + 1, sy + ROW - 3, 0x28FFFFFF);
            Ui.smallItem(g, Ui.icon(s), sx, sy - 1);
            g.drawString(font, s.label(), sx + 13, sy + 1, Ui.TEXT, false);
            String v = "" + then.stat(s);
            g.drawString(font, v, sx + col - 15 - font.width(v), sy + 1, adding[s.ordinal()] > 0 ? Ui.GAIN : Ui.TEXT, false);
        }

        // the stat under the mouse: what it's for (under the attack stats), and what it does for you right now
        int line = stats + 5 * ROW + 3;
        for (FormattedCharSequence part : font.split(shown.about(), col)) {
            g.drawString(font, part, left + col + 10, line, Ui.MUTED, false);
            line += 9;
        }
        Ui.inset(g, x + 8, y + h - 45, w - 16, 15);
        Component now = Ui.effect(shown, c), next = Ui.effect(shown, then);
        boolean changed = now != null && !next.getString().equals(now.getString());
        Component effect = now == null ? shown.label() : changed ? text("after", next) : text("now", now);
        int ex = x + w - 13 - font.width(effect);
        if (now != null) g.drawString(font, effect, ex, y + h - 41, changed ? Ui.GAIN : Ui.TEXT, false);
        if (now == null || x + 13 + font.width(shown.label()) + 6 < ex) g.drawString(font, shown.label(), x + 13, y + h - 41, Ui.BRASS, false);

        g.drawString(font, text("points", unspent()), x + 8, y + h - 19, unspent() > 0 ? Ui.GAIN : Ui.MUTED, false);
        Component perks = text("perks", p.perks);
        perksX = x + 16 + font.width(text("points", 200));
        g.drawString(font, perks, perksX, y + h - 19, Ui.MUTED, false);
        perksWide = font.width(perks);
    }

    private int perksX, perksWide;

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.render(g, mouseX, mouseY, partial);
        if (mouseX >= perksX && mouseX < perksX + perksWide && mouseY >= y + h - 22 && mouseY < y + h - 8)
            g.renderTooltip(font, font.split(text("perks.about"), 170), mouseX, mouseY);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (ClientSetup.CHARACTER_KEY.matches(key, scan)) { onClose(); return true; }
        return super.keyPressed(key, scan, mods);
    }

    @Override public boolean isPauseScreen() { return false; }
}
