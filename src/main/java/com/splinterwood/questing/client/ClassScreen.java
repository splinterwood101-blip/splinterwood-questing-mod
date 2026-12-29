package com.splinterwood.questing.client;

import com.splinterwood.questing.character.PlayerClass;
import com.splinterwood.questing.character.Stat;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** the first thing you see in a new world: who were you, before you woke up? */
final class ClassScreen extends Screen {
    /** how many cards are shown; the ones without a class yet are blank */
    private static final int CARDS = 4;
    private PlayerClass picked = PlayerClass.FIGHTER;
    private int x, y, w, h, list;

    ClassScreen() { super(text("choose.title")); }
    private static Component text(String key, Object... with) { return Component.translatable("gui.splinterwood_questing." + key, with); }

    @Override
    protected void init() {
        w = Math.min(width - 16, 400);
        h = Math.min(height - 10, 222);
        x = (width - w) / 2;
        y = (height - h) / 2;
        list = w > 340 ? 92 : 74;
        for (int i = 0; i < CARDS; i++) {
            PlayerClass c = PlayerClass.byId(i);
            var card = new Ui.Plate(x + 8, y + 24 + i * 26, list - 8, 22, c == null ? Component.literal("? ? ?") : c.label(), c == picked, b -> { picked = c; rebuildWidgets(); });
            card.active = c != null;
            if (c == null) card.setTooltip(net.minecraft.client.gui.components.Tooltip.create(text("choose.locked")));
            addRenderableWidget(card);
        }
        int bw = Math.min(130, w - list - 24);
        addRenderableWidget(new Ui.Plate(x + w - bw - 8, y + h - 27, bw, 20, text("choose.pick", picked.label()), true, b -> {
            ClientCharacter.choose(picked.ordinal());
            minecraft.setScreen(null);
        }));
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.renderBackground(g, mouseX, mouseY, partial);
        Ui.panel(g, x, y, w, h);
        g.drawCenteredString(font, title, x + w / 2, y + 8, Ui.BRASS);

        int left = x + list + 8, wide = w - list - 16, top = y + 24;
        g.pose().pushPose();
        g.pose().translate(left, top, 0);
        g.pose().scale(1.5F, 1.5F, 1);
        g.drawString(font, picked.label(), 0, 0, Ui.TEXT, false);
        g.pose().popPose();
        g.drawString(font, picked.motto(), left + (int) (font.width(picked.label()) * 1.5F) + 8, top + 4, Ui.MUTED, false);
        top += 17;
        for (FormattedCharSequence line : font.split(picked.lore(), wide)) {
            g.drawString(font, line, left, top, Ui.MUTED, false);
            top += 9;
        }
        top += 5;

        int col = (wide - 10) / 2;
        Ui.header(g, text("body"), left, top, col);
        Ui.header(g, text("attack"), left + col + 10, top, col);
        int a = top + 12, b = top + 12;
        for (Stat s : Stat.values()) {
            int sx = s.body() ? left : left + col + 10, sy = s.body() ? a : b;
            stat(g, s, sx, sy, col);
            if (mouseX >= sx && mouseX < sx + col && mouseY >= sy && mouseY < sy + 11) hovered = s;
            if (s.body()) a += 11; else b += 11;
        }
        // starting gear, under the class cards
        int across = (list - 8) / 20, gy = y + 26 + CARDS * 26;
        g.drawString(font, text("choose.gear"), x + 8, gy, Ui.MUTED, false);
        List<Item> gear = picked.gear();
        for (int i = 0; i < gear.size(); i++) {
            int gx = x + 8 + i % across * 20, at = gy + 11 + i / across * 20;
            Ui.inset(g, gx, at, 18, 18);
            g.renderItem(new ItemStack(gear.get(i)), gx + 1, at + 1);
        }

        int note = y + h - 26;
        for (FormattedCharSequence line : font.split(text("choose.keep"), w - Math.min(130, w - list - 24) - 26)) {
            g.drawString(font, line, x + 8, note, Ui.MUTED, false);
            note += 9;
        }
    }

    private Stat hovered;

    private void stat(GuiGraphics g, Stat s, int sx, int sy, int col) {
        int v = picked.start(s);
        Ui.smallItem(g, Ui.icon(s), sx, sy);
        g.drawString(font, s.label(), sx + 13, sy + 1, Ui.TEXT, false);
        g.drawString(font, "" + v, sx + col - font.width("" + v), sy + 1, v > Stat.AVERAGE ? Ui.GAIN : v < Stat.AVERAGE ? Ui.MUTED : Ui.TEXT, false);
        int bar = col - 13 - 84 - 10;
        if (bar >= 20) Ui.bar(g, sx + col - 12 - bar, sy + 2, bar, 5, v / 10F, v >= Stat.AVERAGE ? Ui.BRASS : Ui.DARK_BRASS);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        hovered = null;
        super.render(g, mouseX, mouseY, partial);
        if (hovered != null) {
            List<FormattedCharSequence> lines = new ArrayList<>(font.split(hovered.about(), 180));
            g.renderTooltip(font, lines, mouseX, mouseY);
        }
    }

    @Override public boolean shouldCloseOnEsc() { return false; }
    @Override public boolean isPauseScreen() { return true; }
}
