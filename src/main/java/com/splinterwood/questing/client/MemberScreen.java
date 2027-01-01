package com.splinterwood.questing.client;

import com.splinterwood.questing.SplinterwoodQuesting;
import com.splinterwood.questing.character.PlayerClass;
import com.splinterwood.questing.money.Currency;
import com.splinterwood.questing.net.Packets;
import com.splinterwood.questing.npc.GuildMember;
import com.splinterwood.questing.npc.Hiring;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

/** talking to a guild member: hire them, or tell them what to do */
final class MemberScreen extends Screen {
    private static final int W = 244, H = 142, FACE = 66;
    private final Packets.OpenMember about;
    private final GuildMember member;
    private final boolean mine;
    private final Currency currency = Currency.of(net.minecraft.client.Minecraft.getInstance().level);
    private Button hire;
    private int x, y;

    MemberScreen(Packets.OpenMember about, GuildMember member) {
        super(member.getName());
        this.about = about;
        this.member = member;
        mine = about.job() != GuildMember.Job.GUILD.ordinal();
    }

    private static Component text(String key, Object... with) { return Component.translatable("gui.splinterwood_questing.member." + key, with); }
    private boolean enough() { return ClientCharacter.get().money.getOrDefault(currency, 0L) >= about.price(); }

    @Override
    protected void init() {
        x = (width - W) / 2;
        y = (height - H) / 2;
        int bx = x + FACE + 16, bw = W - FACE - 24;
        if (mine) {
            boolean waiting = about.job() == GuildMember.Job.WAIT.ordinal();
            addRenderableWidget(new Ui.Plate(bx, y + H - 60, bw, 16, text(waiting ? "follow" : "wait"), true, b -> pick(waiting ? Hiring.Choice.FOLLOW : Hiring.Choice.WAIT)));
            addRenderableWidget(new Ui.Plate(bx, y + H - 42, bw, 16, text("home"), false, b -> pick(Hiring.Choice.GO_HOME)));
        } else hire = addRenderableWidget(new Ui.Plate(bx, y + H - 42, bw, 16, text(about.other().isEmpty() ? "hire" : "swap"), true, b -> pick(Hiring.Choice.HIRE)));
        addRenderableWidget(new Ui.Plate(bx, y + H - 24, bw, 16, text("bye"), false, b -> onClose()));
        tick();
    }

    private void pick(Hiring.Choice c) {
        PacketDistributor.sendToServer(new Packets.MemberChoice(about.entity(), c.ordinal()));
        onClose();
    }

    @Override
    public void tick() {
        if (hire != null) hire.active = enough();
        if (!member.isAlive() || minecraft.player == null || member.distanceToSqr(minecraft.player) > 8 * 8) onClose();
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.renderBackground(g, mouseX, mouseY, partial);
        Ui.panel(g, x, y, W, H);
        Ui.inset(g, x + 8, y + 8, FACE, H - 16);
        InventoryScreen.renderEntityInInventoryFollowsMouse(g, x + 9, y + 9, x + 7 + FACE, y + H - 9, 46, 0.0625F, mouseX, mouseY, member);
        int tx = x + FACE + 16, tw = W - FACE - 24;
        g.drawString(font, title, tx, y + 10, Ui.BRASS, false);
        ItemStack weapon = new ItemStack(BuiltInRegistries.ITEM.byId(about.weapon()));
        Ui.smallItem(g, weapon, tx, y + 21);
        g.drawString(font, Component.translatable("gui.splinterwood_questing.member.class", PlayerClass.FIGHTER.label(), weapon.getHoverName()), tx + 13, y + 23, Ui.MUTED, false);
        Ui.bar(g, tx, y + 34, tw, 5, member.getHealth() / member.getMaxHealth(), 0xFFB5322B);
        Component says = Component.translatable("npc.splinterwood_questing.guild_member." + about.line());
        int line = y + 44;
        for (var l : font.split(FormattedText.of("\"" + says.getString() + "\""), tw)) { g.drawString(font, l, tx, line, Ui.TEXT, false); line += 10; }
        if (mine) return;
        if (!about.other().isEmpty()) g.drawString(font, font.plainSubstrByWidth(text("with", about.other()).getString(), tw), tx, y + H - 70, Ui.MUTED, false);
        int cx = tx;
        Component cost = text(enough() ? "cost" : "short");
        g.drawString(font, cost, cx, y + H - 55, enough() ? Ui.TEXT : 0xFFE0705F, false);
        cx += font.width(cost) + 4;
        for (int i = Currency.Coin.values().length - 1; i >= 0; i--) {
            Currency.Coin coin = Currency.Coin.values()[i];
            long n = Currency.shown(about.price(), coin);
            if (n == 0) continue;
            g.drawString(font, "" + n, cx, y + H - 55, Ui.TEXT, false);
            cx += font.width("" + n) + 1;
            Ui.smallItem(g, new ItemStack(SplinterwoodQuesting.COINS.get(currency).get(coin).get()), cx, y + H - 57);
            cx += 15;
        }
    }

    @Override public boolean isPauseScreen() { return false; }
}
