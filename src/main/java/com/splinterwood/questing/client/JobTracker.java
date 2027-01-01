package com.splinterwood.questing.client;

import com.splinterwood.questing.jobs.Job;
import com.splinterwood.questing.jobs.Jobs;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** your jobs on the right of the screen, with the way to go for a delivery */
final class JobTracker {
    private static final String[] ARROWS = {"\u2191", "\u2197", "\u2192", "\u2198", "\u2193", "\u2199", "\u2190", "\u2196"};

    static void render(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        var jobs = ClientCharacter.get().guild.taken;
        if (jobs.isEmpty() || mc.getDebugOverlay().showDebugScreen()) return;
        int y = g.guiHeight() / 3 - 10;
        for (Job j : jobs) {
            boolean ready = Jobs.ready(mc.player, j);
            String s = ready ? Component.translatable("gui.splinterwood_questing.jobs.see_hilda").getString() : j.kind() == Job.Kind.DELIVER ? way(mc, j) : JobsScreen.what(j).getString() + " " + Jobs.progress(mc.player, j) + "/" + j.count();
            int w = mc.font.width(s), x = g.guiWidth() - w - 6;
            g.fill(x - 16, y - 2, g.guiWidth() - 2, y + 11, 0x90101114);
            g.fill(g.guiWidth() - 3, y - 2, g.guiWidth() - 2, y + 11, j.rank().color);
            Ui.smallItem(g, ready && j.kind() == Job.Kind.DELIVER ? new ItemStack(net.minecraft.world.item.Items.PAPER) : JobsScreen.icon(j), x - 14, y - 1);
            g.drawString(mc.font, s, x, y + 1, ready ? Ui.GAIN : Ui.TEXT);
            y += 15;
        }
    }

    private static String way(Minecraft mc, Job j) {
        if (j.to().isEmpty() || j.to().get().dimension() != mc.level.dimension()) return j.who() + " ?";
        double dx = j.to().get().pos().getX() - mc.player.getX(), dz = j.to().get().pos().getZ() - mc.player.getZ();
        long far = Math.round(Math.hypot(dx, dz));
        if (far < 60 && j.person().isPresent()) return Component.translatable("gui.splinterwood_questing.jobs.glowing", j.who()).getString();
        double turn = Math.toDegrees(Math.atan2(-dx, dz)) - mc.player.getYRot();
        return String.format("%s %,d ", j.who(), far) + ARROWS[Math.floorMod((int) Math.round(turn / 45), 8)];
    }

    private JobTracker() {}
}
