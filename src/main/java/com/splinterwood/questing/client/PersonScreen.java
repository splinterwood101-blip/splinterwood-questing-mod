package com.splinterwood.questing.client;

import com.splinterwood.questing.jobs.GuildRecord;
import com.splinterwood.questing.jobs.Rank;
import com.splinterwood.questing.money.Currency;
import com.splinterwood.questing.net.Packets;
import com.splinterwood.questing.npc.GuildMaster;
import com.splinterwood.questing.npc.Person;
import com.splinterwood.questing.npc.Shop;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

/** talking to the bar keeper, Golly or the guild master: what they look like, what they say, and what they have for you */
final class PersonScreen extends Screen {
    private static final int W = 306, H = 172, FACE = 66, CELL = 20, ROWS = 6, SPEECH = 22, MANY = 5;
    final Person person;
    private final List<Shop.Ware> wares;
    private final Currency currency = Currency.of(Minecraft.getInstance().level);
    private String line;
    private Button one, many;
    private int x, y, h, picked, row;

    PersonScreen(Person person, String line) {
        super(person.getName());
        this.person = person;
        this.line = line;
        wares = person instanceof Shop.Keeper k ? k.shop().wares() : List.of();
    }

    private boolean shop() { return !wares.isEmpty(); }
    private static Component text(String key, Object... with) { return Component.translatable("gui.splinterwood_questing.person." + key, with); }
    private long money() { return ClientCharacter.get().money.getOrDefault(currency, 0L); }
    private long price(int i) { return Shop.price(ClientCharacter.get(), wares.get(i)); }
    private boolean open(int i) { return wares.get(i).open(ClientCharacter.get()); }
    private static GuildRecord guild() { return ClientCharacter.get().guild; }
    private void ask(int what, int count) { PacketDistributor.sendToServer(new Packets.AskPerson(person.getId(), what, count)); }
    void say(String line) { this.line = line; rebuildWidgets(); }

    private int gridX() { return x + FACE + 16; }
    private int gridY() { return y + SPEECH + 24; }
    private int sideX() { return gridX() + Shop.ACROSS * CELL + 12; }
    private int rows() { return (wares.size() + Shop.ACROSS - 1) / Shop.ACROSS; }

    @Override
    protected void init() {
        h = shop() ? H : 152;
        x = (width - W) / 2;
        y = (height - h) / 2;
        one = many = null;
        if (shop()) {
            int bx = sideX(), bw = x + W - 9 - bx;
            boolean stacks = new ItemStack(wares.get(picked).item()).getMaxStackSize() > 1;
            int half = stacks ? (bw - 4) / 2 : bw;
            one = addRenderableWidget(new Ui.Plate(bx, y + h - 60, half, 16, text("buy"), true, b -> ask(picked, 1)));
            if (stacks) many = addRenderableWidget(new Ui.Plate(bx + half + 4, y + h - 60, half, 16, text("buy_many", MANY), true, b -> ask(picked, MANY)));
            addRenderableWidget(new Ui.Plate(bx, y + h - 42, bw, 16, text("ask." + person.key()), false, b -> ask(-1, 0)));
            addRenderableWidget(new Ui.Plate(bx, y + h - 24, bw, 16, text("bye"), false, b -> onClose()));
        } else {
            int bx = gridX(), bw = x + W - 9 - bx;
            if (GuildMaster.owed(guild()) != null) one = addRenderableWidget(new Ui.Plate(bx, y + h - 60, bw, 16, text("gift"), true, b -> ask(GuildMaster.GIFT, 1)));
            addRenderableWidget(new Ui.Plate(bx, y + h - 42, bw, 16, text("ask." + person.key()), false, b -> ask(GuildMaster.ADVICE, 1)));
            addRenderableWidget(new Ui.Plate(bx, y + h - 24, bw, 16, text("bye"), false, b -> onClose()));
        }
        tick();
    }

    @Override
    public void tick() {
        if (shop()) {
            if (one != null) one.active = open(picked) && money() >= price(picked);
            if (many != null) many.active = open(picked) && money() >= price(picked) * MANY;
        }
        if (!person.isAlive() || minecraft.player == null || person.distanceToSqr(minecraft.player) > 8 * 8) onClose();
    }

    /** the ware under the mouse, or -1 */
    private int at(double mx, double my) {
        int cx = (int) Math.floor((mx - gridX()) / CELL), cy = (int) Math.floor((my - gridY()) / CELL), i = (row + cy) * Shop.ACROSS + cx;
        return shop() && cx >= 0 && cx < Shop.ACROSS && cy >= 0 && cy < ROWS && i < wares.size() ? i : -1;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        int i = at(mx, my);
        if (i < 0) return super.mouseClicked(mx, my, button);
        picked = i;
        rebuildWidgets();
        minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1));
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        row = Math.clamp(row - (int) Math.signum(dy), 0, Math.max(0, rows() - ROWS));
        return true;
    }

    private int words(GuiGraphics g, Component c, int tx, int ty, int w, int color) {
        for (var l : font.split(c, w)) { g.drawString(font, l, tx, ty, color, false); ty += 10; }
        return ty;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.renderBackground(g, mouseX, mouseY, partial);
        Ui.panel(g, x, y, W, h);
        Ui.inset(g, x + 8, y + 8, FACE, h - 16);
        InventoryScreen.renderEntityInInventoryFollowsMouse(g, x + 9, y + 9, x + 7 + FACE, y + h - 9, 46, 0.0625F, mouseX, mouseY, person);
        int tx = gridX(), tw = x + W - 9 - tx;
        g.drawString(font, title, tx, y + 10, Ui.BRASS, false);
        int ty = y + 22;
        for (var l : font.split(FormattedText.of("\"" + Component.translatable("npc.splinterwood_questing." + person.key() + "." + line).getString() + "\""), tw)) { g.drawString(font, l, tx, ty, Ui.TEXT, false); ty += 10; }
        if (!shop()) { master(g, tx, tw); return; }
        int gx = gridX(), gy = gridY();
        Ui.inset(g, gx - 2, gy - 2, Shop.ACROSS * CELL + 4, ROWS * CELL + 4);
        for (int i = row * Shop.ACROSS; i < Math.min(wares.size(), (row + ROWS) * Shop.ACROSS); i++) {
            int cx = gx + i % Shop.ACROSS * CELL, cy = gy + (i / Shop.ACROSS - row) * CELL;
            if (i == picked) { g.fill(cx, cy, cx + CELL, cy + CELL, Ui.BRASS); g.fill(cx + 1, cy + 1, cx + CELL - 1, cy + CELL - 1, 0xFF4A3A20); }
            else if (i == at(mouseX, mouseY)) g.fill(cx, cy, cx + CELL, cy + CELL, 0xFF33363B);
            g.renderItem(new ItemStack(wares.get(i).item()), cx + 2, cy + 2);
            if (open(i)) continue;
            g.pose().pushPose(); // not for your rank yet
            g.pose().translate(0, 0, 200);
            g.fill(cx + 1, cy + 1, cx + CELL - 1, cy + CELL - 1, 0xB816181B);
            g.pose().popPose();
        }
        if (rows() > ROWS) { // how far down you are
            int all = ROWS * CELL, bar = all * ROWS / rows();
            g.fill(gx + Shop.ACROSS * CELL + 3, gy, gx + Shop.ACROSS * CELL + 5, gy + all, Ui.DEEP);
            g.fill(gx + Shop.ACROSS * CELL + 3, gy + (all - bar) * row / (rows() - ROWS), gx + Shop.ACROSS * CELL + 5, gy + (all - bar) * row / (rows() - ROWS) + bar, Ui.BRASS);
        }
        int sx = sideX(), sw = x + W - 9 - sx, sy = words(g, new ItemStack(wares.get(picked).item()).getHoverName(), sx, gy, sw, Ui.TEXT) + 3;
        if (!open(picked)) {
            Rank needs = wares.get(picked).needs();
            words(g, text("needs", needs.label()), sx, sy + 28, sw, needs.color);
        }
        boolean enough = money() >= price(picked);
        g.drawString(font, text("price"), sx, sy, enough ? Ui.MUTED : 0xFFE0705F, false);
        Ui.coins(g, font, currency, price(picked), sx + sw, sy);
        g.drawString(font, text("purse"), sx, sy + 13, Ui.MUTED, false);
        if (money() > 0) Ui.coins(g, font, currency, money(), sx + sw, sy + 13);
        else g.drawString(font, "0", sx + sw - 6, sy + 13, Ui.TEXT, false);
    }

    private void master(GuiGraphics g, int tx, int tw) {
        Rank rank = guild().rank(), next = rank.next(), owed = GuildMaster.owed(guild());
        int ty = y + 57;
        g.drawString(font, Component.translatable("gui.splinterwood_questing.jobs.rank", rank.label()), tx, ty, rank.color, false);
        Component points = next == null ? Component.translatable("gui.splinterwood_questing.jobs.top") : Component.translatable("gui.splinterwood_questing.jobs.next", guild().points, next.needs, next.label());
        g.drawString(font, points, tx + tw - font.width(points), ty, Ui.MUTED, false);
        Ui.bar(g, tx, ty + 11, tw, 5, next == null ? 1 : (guild().points - rank.needs) / (float) (next.needs - rank.needs), rank.color);
        if (owed == null) return;
        g.drawString(font, text("owed", owed.label()), tx, y + h - 72, Ui.TEXT, false);
        Ui.coins(g, font, currency, GuildMaster.gift(owed), tx + tw, y + h - 72);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.render(g, mouseX, mouseY, partial);
        int i = at(mouseX, mouseY);
        if (i < 0) return;
        ItemStack s = new ItemStack(wares.get(i).item());
        List<Component> lines = new ArrayList<>(getTooltipFromItem(minecraft, s)); // it can cover the price, so it says that too
        StringBuilder price = new StringBuilder();
        for (int c = Currency.Coin.values().length - 1; c >= 0; c--) {
            Currency.Coin coin = Currency.Coin.values()[c];
            long n = Currency.shown(price(i), coin);
            if (n > 0) price.append(price.isEmpty() ? "" : ", ").append(n).append(" ").append(Component.translatable("coin.splinterwood_questing." + coin.id()).getString());
        }
        lines.add(1, Component.literal(price.toString()).withColor(Ui.BRASS & 0xFFFFFF));
        if (!open(i)) lines.add(2, text("needs", wares.get(i).needs().label()).copy().withColor(0xE0705F));
        g.renderTooltip(font, lines, s.getTooltipImage(), s, mouseX, mouseY);
    }

    @Override public boolean isPauseScreen() { return false; }
}
