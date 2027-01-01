package com.splinterwood.questing.client;

import com.splinterwood.questing.SplinterwoodQuesting;
import com.splinterwood.questing.jobs.GuildRecord;
import com.splinterwood.questing.jobs.Job;
import com.splinterwood.questing.jobs.Jobs;
import com.splinterwood.questing.jobs.Rank;
import com.splinterwood.questing.money.Currency;
import com.splinterwood.questing.net.Packets;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

/** the board: today's jobs. Hilda's desk: the jobs you've taken. */
final class JobsScreen extends Screen {
    private static final int W = 310, ROW = 27, TOP = 31, BUTTON = 50;
    private final boolean desk;
    private final String line;
    private final Currency currency = Currency.of(Minecraft.getInstance().level);
    private List<Job> shown = List.of();
    private int x, y, h, top, sure = -1;

    JobsScreen(boolean desk, String line) {
        super(Component.translatable(desk ? "npc.splinterwood_questing.hilda" : "block.splinterwood_questing.job_board"));
        this.desk = desk;
        this.line = line;
    }

    private static Component text(String key, Object... with) { return Component.translatable("gui.splinterwood_questing.jobs." + key, with); }
    private static GuildRecord guild() { return ClientCharacter.get().guild; }
    private List<Job> jobs() { return desk ? guild().taken : guild().offers; }

    @Override
    protected void init() {
        shown = List.copyOf(jobs());
        int rows = desk ? GuildRecord.MOST : 6;
        h = TOP + rows * ROW + (desk ? 26 : 0) + 18;
        x = (width - W) / 2;
        y = (height - h) / 2;
        top = y + TOP + (desk ? 26 : 0);
        for (int i = 0; i < shown.size(); i++) {
            Job j = shown.get(i);
            int by = top + i * ROW + 5;
            if (!desk) addRenderableWidget(new Ui.Plate(x + W - BUTTON - 12, by, BUTTON, 16, text("take"), true, b -> send(Jobs.Choice.TAKE, j))).active = guild().taken.size() < GuildRecord.MOST;
            else if (Jobs.ready(minecraft.player, j)) addRenderableWidget(new Ui.Plate(x + W - BUTTON - 12, by, BUTTON, 16, text("turn_in"), true, b -> send(Jobs.Choice.TURN_IN, j)));
            else addRenderableWidget(new Ui.Plate(x + W - BUTTON - 12, by, BUTTON, 16, text(sure == j.id() ? "sure" : "give_up"), false, b -> {
                if (sure == j.id()) send(Jobs.Choice.GIVE_UP, j);
                else { sure = j.id(); rebuildWidgets(); }
            }));
        }
    }

    private void send(Jobs.Choice c, Job j) { PacketDistributor.sendToServer(new Packets.JobChoice(c.ordinal(), j.id())); }
    /** the server's answer arrives as a new character */
    @Override public void tick() { if (!shown.equals(jobs())) rebuildWidgets(); }

    static ItemStack icon(Job j) {
        return switch (j.kind()) {
            case GATHER -> new ItemStack(Jobs.item(j));
            case DELIVER -> SplinterwoodQuesting.PACKAGE.toStack();
            case KILL -> {
                SpawnEggItem egg = SpawnEggItem.byId(BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse(j.what())));
                yield new ItemStack(egg == null ? Items.IRON_SWORD : egg);
            }
        };
    }

    /** "Zombie", "Coal", or who the package is for */
    static Component what(Job j) {
        return switch (j.kind()) {
            case GATHER -> Jobs.item(j).getDescription();
            case DELIVER -> Component.literal(j.who());
            case KILL -> BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse(j.what())).getDescription();
        };
    }

    private static final String[] WAYS = {"south", "southwest", "west", "northwest", "north", "northeast", "east", "southeast"};
    private Component details(Job j) {
        int xp = j.rank().xp, points = j.rank().points;
        if (desk) return Jobs.ready(minecraft.player, j) ? text("ready") : j.kind() == Job.Kind.DELIVER ? text("on_the_way") : text("progress", Jobs.progress(minecraft.player, j), j.count());
        if (j.kind() != Job.Kind.DELIVER || j.to().isEmpty()) return text("for", j.who(), xp, points);
        double dx = j.to().get().pos().getX() - minecraft.player.getX(), dz = j.to().get().pos().getZ() - minecraft.player.getZ();
        int way = Math.floorMod((int) Math.round(Math.toDegrees(Math.atan2(-dx, dz)) / 45), 8);
        return text("to", String.format("%,d", Math.round(Math.hypot(dx, dz) / 10) * 10), Component.translatable("gui.splinterwood_questing.way." + WAYS[way]), xp, points);
    }

    private String fit(Component c, int w) {
        String s = c.getString();
        return font.width(s) <= w ? s : font.plainSubstrByWidth(s, w - 6) + "...";
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.renderBackground(g, mouseX, mouseY, partial);
        Ui.panel(g, x, y, W, h);
        g.drawString(font, title, x + 9, y + 8, Ui.BRASS, false);
        Rank rank = guild().rank(), next = rank.next();
        Component r = text("rank", rank.label());
        g.drawString(font, r, x + W - 9 - font.width(r), y + 8, rank.color, false);
        Component points = next == null ? text("top") : text("next", guild().points, next.needs, next.label());
        g.drawString(font, points, x + W - 9 - font.width(points), y + 19, Ui.MUTED, false);
        Ui.bar(g, x + 9, y + 20, W - 26 - font.width(points), 5, next == null ? 1 : (guild().points - rank.needs) / (float) (next.needs - rank.needs), rank.color);
        if (desk) {
            int ly = y + TOP + 2;
            for (var l : font.split(FormattedText.of("\"" + Component.translatable("npc.splinterwood_questing.hilda." + line).getString() + "\""), W - 20)) { g.drawString(font, l, x + 9, ly, Ui.TEXT, false); ly += 10; }
        }
        for (int i = 0; i < shown.size(); i++) {
            Job j = shown.get(i);
            int ry = top + i * ROW;
            Ui.inset(g, x + 8, ry, W - 16, ROW - 2);
            g.fill(x + 9, ry + 1, x + 11, ry + ROW - 3, j.rank().color);
            g.renderItem(icon(j), x + 15, ry + 4);
            int right = x + W - BUTTON - 18;
            int cx = coins(g, j.pay(), right, ry + 4);
            g.drawString(font, fit(text(j.kind().getSerializedName(), what(j), j.count()), cx - x - 40), x + 36, ry + 4, Ui.TEXT, false);
            g.drawString(font, fit(details(j), right - x - 36), x + 36, ry + 14, desk && Jobs.ready(minecraft.player, j) ? Ui.GAIN : Ui.MUTED, false);
        }
        if (shown.isEmpty()) g.drawCenteredString(font, text(desk ? "none_taken" : "none_left"), x + W / 2, top + 24, Ui.MUTED);
        g.drawCenteredString(font, desk ? text("find_more") : text("yours", guild().taken.size(), GuildRecord.MOST), x + W / 2, y + h - 14, Ui.MUTED);
    }

    /** as few coins as possible, ending at the right; gives back where they start */
    private int coins(GuiGraphics g, long amount, int right, int ty) {
        int cx = right;
        for (Currency.Coin coin : Currency.Coin.values()) {
            long n = Currency.shown(amount, coin);
            if (n == 0) continue;
            cx -= 11;
            Ui.smallItem(g, new ItemStack(SplinterwoodQuesting.COINS.get(currency).get(coin).get()), cx, ty - 2);
            cx -= font.width("" + n) + 1;
            g.drawString(font, "" + n, cx, ty, Ui.TEXT, false);
            cx -= 4;
        }
        return cx;
    }

    @Override public boolean isPauseScreen() { return false; }
}
