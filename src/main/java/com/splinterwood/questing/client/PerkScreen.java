package com.splinterwood.questing.client;

import com.splinterwood.questing.character.CharacterData;
import com.splinterwood.questing.character.Perk;
import com.splinterwood.questing.character.Perks;
import com.splinterwood.questing.net.Packets;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** the class's perk trees. Left-click adds a rank, right-click takes it back; nothing is final until you press Confirm. */
final class PerkScreen extends Screen {
    private static final int NODE = 20, ROW = 31;
    private final int[] adding = new int[Perk.values().length];
    private Button confirm, undo;
    private int x, y, w, h, col;
    private Perk shown = Perk.TOUGH;

    PerkScreen() { super(Component.translatable("key.splinterwood_questing.perks")); }
    private static Component text(String key, Object... with) { return Component.translatable("gui.splinterwood_questing." + key, with); }

    @Override
    protected void init() {
        if (!ClientCharacter.get().chosen()) { minecraft.execute(this::onClose); return; }
        w = Math.min(width - 16, 400);
        h = Math.min(height - 10, 222);
        x = (width - w) / 2;
        y = (height - h) / 2;
        col = (w - 28) / 3;
        addRenderableWidget(new Ui.Plate(x + 8, y + h - 22, 80, 16, text("to_stats"), false, b -> minecraft.setScreen(new CharacterScreen())));
        undo = addRenderableWidget(new Ui.Plate(x + w - 132, y + h - 22, 50, 16, text("undo"), false, b -> Arrays.fill(adding, 0)));
        confirm = addRenderableWidget(new Ui.Plate(x + w - 78, y + h - 22, 70, 16, text("confirm"), true, b -> {
            PacketDistributor.sendToServer(new Packets.TakePerks(Arrays.stream(adding).boxed().toList()));
            Arrays.fill(adding, 0);
        }));
        tick();
    }

    @Override public void tick() { if (confirm != null) confirm.active = undo.active = Arrays.stream(adding).anyMatch(n -> n > 0); }

    private static List<Perk.Tree> trees() { return Arrays.stream(Perk.Tree.values()).filter(t -> t.playerClass == ClientCharacter.get().current).toList(); }
    private static List<Perk> perks(Perk.Tree t) { return Arrays.stream(Perk.values()).filter(k -> k.tree == t).toList(); }

    /** the perks you'd have if you confirmed */
    private Map<Perk, Integer> after() {
        Map<Perk, Integer> then = new EnumMap<>(Perk.class);
        then.putAll(ClientCharacter.get().progress().taken);
        for (Perk k : Perk.values()) if (adding[k.ordinal()] > 0) then.merge(k, adding[k.ordinal()], Integer::sum);
        return then;
    }

    private int left() {
        int n = ClientCharacter.get().progress().perks;
        for (Perk k : Perk.values()) n -= adding[k.ordinal()] * k.cost();
        return n;
    }

    private boolean canAdd(Perk k) {
        Map<Perk, Integer> then = after();
        then.merge(k, 1, Integer::sum);
        return left() >= k.cost() && Perks.allowed(then);
    }

    /** false if that isn't possible */
    boolean change(Perk k, int by) {
        if (by > 0 ? !canAdd(k) : adding[k.ordinal()] == 0) return false;
        adding[k.ordinal()] += by;
        if (Perks.allowed(after())) return true;
        adding[k.ordinal()] -= by; // a perk further down still needs it
        return false;
    }

    private int middle(Perk.Tree t) { return x + 8 + t.ordinal() * (col + 6) + col / 2; }
    private int nodeX(Perk k) { return middle(k.tree) - NODE / 2 + (k.big() ? 0 : perks(k.tree).indexOf(k) % 2 == 0 ? -24 : 24); }
    private int nodeY(int row) { return y + 34 + row * ROW; }
    private Perk at(double mx, double my) {
        for (Perk.Tree t : trees()) for (Perk k : perks(t)) if (mx >= nodeX(k) - 2 && mx < nodeX(k) + NODE + 2 && my >= nodeY(k.row) - 2 && my < nodeY(k.row) + NODE + 9) return k;
        return null;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        Perk k = confirm == null ? null : at(mx, my);
        if (k == null || button > 1) return super.mouseClicked(mx, my, button);
        boolean done = change(k, button == 0 ? 1 : -1);
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(done ? SoundEvents.UI_BUTTON_CLICK.value() : SoundEvents.DISPENSER_FAIL, done ? 1.2F : 1, done ? 0.25F : 0.3F));
        tick();
        return true;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.renderBackground(g, mouseX, mouseY, partial);
        if (confirm == null) return;
        CharacterData c = ClientCharacter.get();
        Map<Perk, Integer> then = after();
        Ui.panel(g, x, y, w, h);
        g.drawString(font, text("perks.title", c.current.label()), x + 8, y + 8, Ui.TEXT, false);
        Component points = text("perks", left());
        g.drawString(font, points, x + w - 8 - font.width(points), y + 8, left() > 0 ? Ui.GAIN : Ui.MUTED, false);
        Perk over = at(mouseX, mouseY);
        if (over != null) shown = over;

        for (Perk.Tree t : trees()) {
            int from = middle(t) - col / 2, spent = Perks.spent(then, t);
            int whole = perks(t).stream().mapToInt(k -> k.ranks * k.cost()).sum();
            String sum = spent + "/" + whole;
            g.fill(from, y + 20, from + col, y + h - 60, 0x30000000);
            // long names shrink to leave room for the number
            float fit = Math.min(1, (col - 12 - font.width(sum)) / (float) font.width(t.label()));
            g.pose().pushPose();
            g.pose().translate(from + 3, y + 23 + (1 - fit) * 4, 0);
            g.pose().scale(fit, fit, 1);
            g.drawString(font, t.label(), 0, 0, Ui.BRASS, false);
            g.pose().popPose();
            g.drawString(font, sum, from + col - 3 - font.width(sum), y + 23, spent > 0 ? Ui.GAIN : Ui.MUTED, false);
            for (int row = 0; row < Perk.OPENS.length; row++) {
                int mid = nodeY(row) + NODE / 2, m = middle(t), line = open(then, t, row) ? Ui.BRASS : 0xFF45484E;
                if (row > 0) g.fill(m - 1, nodeY(row - 1) + NODE / 2 + 1, m + 1, mid, line);
                if (row < Perk.OPENS.length - 1) g.fill(m - 24, mid - 1, m + 24, mid + 1, line);
            }
            for (Perk k : perks(t)) node(g, k, then.getOrDefault(k, 0), open(then, t, k.row));
        }

        int rank = then.getOrDefault(shown, 0), box = y + h - 57;
        Ui.inset(g, x + 8, box, w - 16, 32);
        g.drawString(font, shown.label(), x + 13, box + 3, Ui.BRASS, false);
        Component note = !open(then, shown.tree, shown.row) ? text("perks.locked", Perk.OPENS[shown.row] - above(then, shown.tree, shown.row), shown.tree.label())
                : rank == shown.ranks ? text("perks.full") : shown.cost() > 1 ? text("perks.cost", shown.cost()) : text("perks.rank", rank, shown.ranks);
        g.drawString(font, note, x + w - 13 - font.width(note), box + 3, rank == shown.ranks ? Ui.GAIN : Ui.MUTED, false);
        String number = rank == 0 || rank == shown.ranks ? "" + shown.value(Math.max(1, rank)) : shown.value(rank) + " \u2192 " + shown.value(rank + 1);
        int line = box + 13;
        for (FormattedCharSequence part : font.split(shown.about(number), w - 26)) {
            g.drawString(font, part, x + 13, line, Ui.TEXT, false);
            line += 9;
        }
    }

    private static int above(Map<Perk, Integer> then, Perk.Tree t, int row) {
        return then.entrySet().stream().filter(e -> e.getKey().tree == t && e.getKey().row < row).mapToInt(e -> e.getValue() * e.getKey().cost()).sum();
    }
    private static boolean open(Map<Perk, Integer> then, Perk.Tree t, int row) { return above(then, t, row) >= Perk.OPENS[row]; }

    private void node(GuiGraphics g, Perk k, int rank, boolean open) {
        int nx = nodeX(k), ny = nodeY(k.row), grow = k.big() ? 2 : 0;
        int edge = shown == k ? 0xFFF3D08A : rank > 0 ? Ui.BRASS : open ? 0xFF80858E : 0xFF45484E;
        g.fill(nx - grow, ny - grow, nx + NODE + grow, ny + NODE + grow, edge);
        g.fill(nx + 1 - grow, ny + 1 - grow, nx + NODE - 1 + grow, ny + NODE - 1 + grow, rank == k.ranks ? 0xFF5E4523 : Ui.DEEP);
        g.renderItem(Ui.icon(k), nx + 2, ny + 2);
        String s = rank + "/" + k.ranks;
        g.pose().pushPose();
        g.pose().translate(0, 0, 200);
        if (!open) g.fill(nx + 1 - grow, ny + 1 - grow, nx + NODE - 1 + grow, ny + NODE - 1 + grow, 0xA0202226);
        else if (rank == 0) g.fill(nx + 1 - grow, ny + 1 - grow, nx + NODE - 1 + grow, ny + NODE - 1 + grow, 0x50202226);
        g.pose().popPose();
        g.drawString(font, s, nx + (NODE - font.width(s) + 1) / 2, ny + NODE + 1 + grow, adding[k.ordinal()] > 0 ? Ui.GAIN : rank > 0 ? Ui.TEXT : Ui.MUTED, true);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (ClientSetup.PERKS_KEY.matches(key, scan)) { onClose(); return true; }
        return super.keyPressed(key, scan, mods);
    }

    @Override public boolean isPauseScreen() { return false; }
}
