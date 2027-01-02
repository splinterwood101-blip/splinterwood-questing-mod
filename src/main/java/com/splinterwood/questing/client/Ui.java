package com.splinterwood.questing.client;

import com.splinterwood.questing.money.Currency;
import com.splinterwood.questing.SplinterwoodQuesting;
import com.splinterwood.questing.character.CharacterData;
import com.splinterwood.questing.character.Perk;
import com.splinterwood.questing.character.Stat;
import com.splinterwood.questing.character.StatEffects;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.Locale;

/** the look shared by the mod's screens: weathered stone with brass edges, like the builders' ruins */
final class Ui {
    static final int BRASS = 0xFFC79A4B, DARK_BRASS = 0xFF6E5230, STONE = 0xFF2B2E33, DEEP = 0xFF1E2024, INSET = 0xFF16181B;
    static final int TEXT = 0xFFEDE6D6, MUTED = 0xFFA39C8C, GAIN = 0xFF8FCB6B;

    static void panel(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x - 2, y - 2, x + w + 2, y + h + 2, 0xFF0C0D0F);
        g.fill(x - 1, y - 1, x + w + 1, y + h + 1, DARK_BRASS);
        g.fill(x, y, x + w, y + h, STONE);
        g.fill(x, y, x + w, y + 1, 0xFF3C4047);
        for (int i = 0; i < 4; i++) { // brass corner plates
            int cx = i % 2 == 0 ? x - 2 : x + w - 4, cy = i < 2 ? y - 2 : y + h - 4;
            g.fill(cx, cy, cx + 6, cy + 6, BRASS);
            g.fill(cx + 2, cy + 2, cx + 4, cy + 4, DARK_BRASS);
        }
    }

    static void inset(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, INSET);
        g.fill(x + 1, y + 1, x + w, y + h, 0xFF373B41);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, DEEP);
    }

    static void bar(GuiGraphics g, int x, int y, int w, int h, float part, int color) {
        g.fill(x, y, x + w, y + h, INSET);
        int full = Math.round((w - 2) * Math.clamp(part, 0, 1));
        g.fill(x + 1, y + 1, x + 1 + full, y + h - 1, color);
        if (h > 3) g.fill(x + 1, y + 1, x + 1 + full, y + 2, 0x50FFFFFF);
    }

    static void header(GuiGraphics g, Component text, int x, int y, int w) {
        Font f = Minecraft.getInstance().font;
        g.drawString(f, text, x, y, BRASS, false);
        g.fill(x + f.width(text) + 4, y + 4, x + w, y + 5, DARK_BRASS);
    }

    static ItemStack icon(Stat s) {
        return new ItemStack(switch (s) {
            case HEALTH -> Items.GOLDEN_APPLE;
            case DEFENSE -> Items.IRON_CHESTPLATE;
            case SPEED -> Items.FEATHER;
            case ENDURANCE -> Items.COOKED_BEEF;
            case STATUS_IMMUNITY -> Items.MILK_BUCKET;
            case WILLPOWER -> Items.ENDER_EYE;
            case MIND -> Items.LAPIS_LAZULI;
            case STRENGTH -> Items.IRON_AXE;
            case DEXTERITY -> Items.BOW;
            case PSYCO_NETIC -> Items.AMETHYST_SHARD;
            case OCCULT -> Items.BONE;
            case LUCK -> Items.RABBIT_FOOT;
            case CHARISMA -> Items.EMERALD;
            case ALCHEMY -> Items.DRAGON_BREATH;
        });
    }

    static ItemStack icon(Perk k) {
        return new ItemStack(switch (k) {
            case TOUGH -> Items.GOLDEN_APPLE;
            case DEEP_BREATHS -> Items.COOKED_BEEF;
            case DODGE_ROLL -> Items.LEATHER_BOOTS;
            case BREATHER -> Items.CAMPFIRE;
            case STEADY_SHIELD -> SplinterwoodQuesting.SHORT_SHIELD.get();
            case SECOND_WIND -> Items.WIND_CHARGE;
            case NOT_TODAY -> Items.TOTEM_OF_UNDYING;
            case RIPOSTE -> Items.IRON_SWORD;
            case FLOW -> Items.SUGAR;
            case BLOODLUST -> Items.REDSTONE;
            case NO_MERCY -> SplinterwoodQuesting.IRON_MACE.get();
            case RINGING_BLOWS -> Items.BELL;
            case FINISHER -> Items.NETHERITE_AXE;
            case RAGE -> Items.BLAZE_POWDER;
            case HAGGLER -> Items.EMERALD;
            case CROWD_FAVORITE -> Items.EXPERIENCE_BOTTLE;
            case SPOILS -> Items.CHEST;
            case WAR_CRY -> Items.GOAT_HORN;
            case LOYAL_BAND -> Items.BONE;
            case LEAD_BY_EXAMPLE -> Items.GOLDEN_HELMET;
            case CHAMPIONS_CALL -> Items.NETHER_STAR;
        });
    }

    /** as few coins as possible, ending at the right; gives back where they start */
    static int coins(GuiGraphics g, Font font, Currency currency, long amount, int right, int ty) {
        int cx = right;
        for (Currency.Coin coin : Currency.Coin.values()) {
            long n = Currency.shown(amount, coin);
            if (n == 0) continue;
            cx -= 11;
            smallItem(g, new ItemStack(SplinterwoodQuesting.COINS.get(currency).get(coin).get()), cx, ty - 2);
            cx -= font.width("" + n) + 1;
            g.drawString(font, "" + n, cx, ty, TEXT, false);
            cx -= 4;
        }
        return cx;
    }

    static void smallItem(GuiGraphics g, ItemStack stack, int x, int y) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(0.625F, 0.625F, 1);
        g.renderItem(stack, 0, 0);
        g.pose().popPose();
    }

    private static String plus(double v) { return (v < 0 ? "-" : "+") + number(Math.abs(v)) + "%"; }
    private static String number(double v) {
        String s = String.format(Locale.ROOT, "%.1f", v);
        return s.endsWith(".0") ? s.substring(0, s.length() - 2) : s;
    }

    /** what a stat is doing for this character, in words */
    static Component effect(Stat s, CharacterData c) {
        String key = "gui.splinterwood_questing.fx." + s.getSerializedName();
        return switch (s) {
            case HEALTH -> Component.translatable(key, number(10 + StatEffects.health(c) / 2));
            case DEFENSE -> Component.translatable(key, number(StatEffects.armor(c)));
            case SPEED -> Component.translatable(key, plus(StatEffects.speed(c) * 100));
            case ENDURANCE -> Component.translatable(key, number(StatEffects.maxStamina(c)), number(StatEffects.staminaBack(c)));
            case STATUS_IMMUNITY -> Component.translatable(key, number(StatEffects.resist(c, s) * 100) + "%", number(StatEffects.breath(c) * 100) + "%");
            case WILLPOWER -> Component.translatable(key, number(StatEffects.resist(c, s) * 100) + "%");
            case MIND -> Component.translatable(key, number(StatEffects.maxMana(c)));
            case STRENGTH -> Component.translatable(key, plus((StatEffects.weaponDamage(c, s) + StatEffects.anyDamage(c)) * 100), plus(StatEffects.anyDamage(c) * 100));
            case DEXTERITY -> Component.translatable(key, plus((StatEffects.weaponDamage(c, s) + StatEffects.anyDamage(c)) * 100), plus(StatEffects.attackSpeed(c) * 100));
            case LUCK -> Component.translatable(key, number(StatEffects.extraLoot(c) * 100) + "%");
            case CHARISMA -> StatEffects.discount(c) < 0 ? Component.translatable(key + ".worse", number(-StatEffects.discount(c) * 100) + "%") : Component.translatable(key, number(StatEffects.discount(c) * 100) + "%");
            case ALCHEMY -> StatEffects.lasting(c) < 0 ? Component.translatable(key + ".worse", number(-StatEffects.lasting(c) * 100) + "%") : Component.translatable(key, number(StatEffects.lasting(c) * 100) + "%");
            default -> null; // nothing yet
        };
    }

    /** a button in the same style */
    static final class Plate extends Button {
        private final boolean strong;
        Plate(int x, int y, int w, int h, Component text, boolean strong, OnPress press) {
            super(x, y, w, h, text, press, DEFAULT_NARRATION);
            this.strong = strong;
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partial) {
            boolean hot = active && isHoveredOrFocused();
            int x = getX(), y = getY(), w = getWidth(), h = getHeight();
            g.fill(x, y, x + w, y + h, hot ? 0xFFF3D08A : active ? strong ? BRASS : DARK_BRASS : 0xFF3A3C40);
            g.fill(x + 1, y + 1, x + w - 1, y + h - 1, !active ? 0xFF26282C : strong ? hot ? 0xFF7A5A2C : 0xFF5E4523 : hot ? 0xFF4A4336 : 0xFF33363B);
            Font f = Minecraft.getInstance().font;
            g.drawString(f, getMessage(), x + (w - f.width(getMessage()) + 1) / 2, y + (h - 7) / 2, active ? TEXT : 0xFF6C6E72, false);
        }
    }

    private Ui() {}
}
