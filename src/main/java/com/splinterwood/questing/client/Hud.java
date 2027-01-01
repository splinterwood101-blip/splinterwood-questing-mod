package com.splinterwood.questing.client;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

/** the stamina bar above your food, the skills in the corner, and a short note when you earn class XP */
final class Hud {
    static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.player == null || mc.player.isSpectator() || !ClientCharacter.get().chosen()) return;
        Skills.render(g);
        JobTracker.render(g);
        int x = g.guiWidth() / 2 + 10, y = g.guiHeight() - mc.gui.rightHeight + 2;
        mc.gui.rightHeight += 8;
        // glides between the server's updates
        ClientCharacter.shownStamina += (ClientCharacter.stamina - ClientCharacter.shownStamina) * (1 - (float) Math.pow(0.6, delta.getRealtimeDeltaTicks()));
        boolean flash = ClientCharacter.flash / 3 % 2 == 1;
        if (flash) g.fill(x - 1, y - 1, x + 82, y + 6, 0xFFE0503C);
        Ui.bar(g, x, y, 81, 5, ClientCharacter.shownStamina / ClientCharacter.maxStamina, 0xFFE2B83E);
        if (ClientCharacter.xpNote > 0) {
            float left = ClientCharacter.xpNote - delta.getGameTimeDeltaPartialTick(false);
            int alpha = Mth.clamp((int) (left * 25), 8, 255);
            String s = "+" + ClientCharacter.xpAmount + " XP";
            g.drawString(mc.font, s, x + 81 - mc.font.width(s), y - 11 - (int) ((40 - left) * 0.1F), alpha << 24 | 0x8FCB6B);
        }
    }
    private Hud() {}
}
