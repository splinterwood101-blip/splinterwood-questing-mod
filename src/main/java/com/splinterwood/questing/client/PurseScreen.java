package com.splinterwood.questing.client;

import com.splinterwood.questing.SplinterwoodQuesting;
import com.splinterwood.questing.money.Currency;
import com.splinterwood.questing.net.Packets;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.Map;

/** your coin purse: what you have, and taking coins out or putting them in */
final class PurseScreen extends Screen {
    private static final int W = 232, H = 158, ROW = 25;
    private static final int[] TAKE = {1, 10, 99};
    private final Map<Button, Long> costs = new HashMap<>();
    private final Currency currency = Currency.of(net.minecraft.client.Minecraft.getInstance().level);
    private int x, y;

    PurseScreen() { super(Component.translatable("key.splinterwood_questing.purse")); }
    private static Component text(String key, Object... with) { return Component.translatable("gui.splinterwood_questing." + key, with); }
    private static long money(Currency c) { return ClientCharacter.get().money.getOrDefault(c, 0L); }

    @Override
    protected void init() {
        x = (width - W) / 2;
        y = (height - H) / 2;
        costs.clear();
        for (Currency.Coin coin : Currency.Coin.values()) for (int i = 0; i < TAKE.length; i++) {
            int n = TAKE[i];
            costs.put(addRenderableWidget(new Ui.Plate(x + W - 86 + i * 26, rowY(coin) + 3, 24, 15, Component.literal("" + n), false, b -> send(coin.ordinal(), n))), n * coin.worth());
        }
        addRenderableWidget(new Ui.Plate(x + 8, y + H - 23, W - 16, 16, text("purse.put"), true, b -> send(0, 0)));
        tick();
    }

    private void send(int coin, int count) { PacketDistributor.sendToServer(new Packets.UsePurse(currency.ordinal(), coin, count)); }
    private int rowY(Currency.Coin coin) { return y + 32 + (Currency.Coin.values().length - 1 - coin.ordinal()) * ROW; } // best on top
    @Override public void tick() { costs.forEach((b, cost) -> b.active = money(currency) >= cost); }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.renderBackground(g, mouseX, mouseY, partial);
        Ui.panel(g, x, y, W, H);
        g.drawString(font, title, x + 8, y + 8, Ui.TEXT, false);
        g.drawString(font, currency.label(), x + W - 8 - font.width(currency.label()), y + 8, Ui.BRASS, false);
        Component take = text("purse.take");
        g.drawString(font, take, x + W - 86 + (76 - font.width(take)) / 2, y + 21, Ui.MUTED, false);
        for (Currency.Coin coin : Currency.Coin.values()) {
            int ry = rowY(coin);
            long n = Currency.shown(money(currency), coin);
            Ui.inset(g, x + 8, ry, W - 100, 21);
            g.renderItem(new ItemStack(SplinterwoodQuesting.COINS.get(currency).get(coin).get()), x + 11, ry + 2);
            g.drawString(font, Component.translatable("coin.splinterwood_questing." + coin.id()), x + 32, ry + 7, n > 0 ? Ui.TEXT : Ui.MUTED, false);
            String s = String.format("%,d", n);
            g.drawString(font, s, x + W - 98 - font.width(s), ry + 7, n > 0 ? Ui.TEXT : Ui.MUTED, false);
        }
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (ClientSetup.PURSE_KEY.matches(key, scan)) { onClose(); return true; }
        return super.keyPressed(key, scan, mods);
    }

    @Override public boolean isPauseScreen() { return false; }
}
