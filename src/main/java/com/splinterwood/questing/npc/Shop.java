package com.splinterwood.questing.npc;

import com.splinterwood.questing.SplinterwoodQuesting;
import com.splinterwood.questing.character.CharacterData;
import com.splinterwood.questing.character.StatEffects;
import com.splinterwood.questing.jobs.Rank;
import com.splinterwood.questing.money.Currency;
import com.splinterwood.questing.money.Purse;
import com.splinterwood.questing.net.Packets;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

/** what each shopkeeper sells. They only sell: nobody here buys your things. */
public enum Shop {
    BAR, CLASS_GEAR;

    /** price in copper for one, before your discount */
    public record Ware(Item item, long price, Rank needs) {
        Ware(Item item, long price) { this(item, price, Rank.COPPER); }
        /** not before you have that guild rank */
        public boolean open(CharacterData c) { return c.guild.rank().ordinal() >= needs.ordinal(); }
    }
    /** somebody who runs one of these */
    public interface Keeper {
        Shop shop();
        void sold();
        void chat();
    }

    public static final int MOST = 16, TIPS = 7, ACROSS = 5;
    private static final String[] TIERS = {"wooden", "stone", "iron", "golden", "diamond"};
    private static final long[] TIER_PRICES = {60, 150, 750, 1000, 5000};
    /** each rank gets something better, but never as good as the next one */
    private static final Rank[] TIER_RANKS = {Rank.COPPER, Rank.COPPER, Rank.SILVER, Rank.GOLD, Rank.AMBER};
    private List<Ware> wares;

    /** the same on both sides, because it only depends on the mods that are there */
    public List<Ware> wares() {
        if (wares != null) return wares;
        List<Ware> w = new ArrayList<>();
        if (this == CLASS_GEAR) {
            // a row for each kind of weapon, cheapest first
            for (String kind : new String[] {"sword", "spear", "trident", "mace"}) for (int i = 0; i < TIERS.length; i++)
                w.add(new Ware(BuiltInRegistries.ITEM.get(kind.equals("sword") ? ResourceLocation.withDefaultNamespace(TIERS[i] + "_sword") : SplinterwoodQuesting.id(TIERS[i] + "_" + kind)), TIER_PRICES[i], TIER_RANKS[i]));
            w.add(new Ware(SplinterwoodQuesting.SHORT_SHIELD.get(), 400));
            w.add(new Ware(SplinterwoodQuesting.ROOKIE_HELMET.get(), 500));
            w.add(new Ware(SplinterwoodQuesting.ROOKIE_CHESTPLATE.get(), 800));
            w.add(new Ware(SplinterwoodQuesting.ROOKIE_LEGGINGS.get(), 650));
            w.add(new Ware(SplinterwoodQuesting.ROOKIE_BOOTS.get(), 350));
        } else {
            for (Item i : new Item[] {Items.BREAD, Items.BAKED_POTATO, Items.COOKIE, Items.PUMPKIN_PIE, Items.COOKED_CHICKEN, Items.COOKED_PORKCHOP, Items.COOKED_BEEF, Items.MUSHROOM_STEW, Items.RABBIT_STEW, Items.HONEY_BOTTLE}) w.add(food(i));
            // the brewery mod's meals and drinks, if it's there
            for (Item i : BuiltInRegistries.ITEM) if (BuiltInRegistries.ITEM.getKey(i).getNamespace().equals("brewery") && i.components().has(DataComponents.FOOD)) {
                String id = BuiltInRegistries.ITEM.getKey(i).getPath();
                w.add(id.startsWith("beer") ? new Ware(i, 8) : id.startsWith("whiskey") ? new Ware(i, 30) : new Ware(i, Math.max(15, food(i).price)));
            }
        }
        return wares = List.copyOf(w);
    }

    private static Ware food(Item i) {
        FoodProperties f = i.components().get(DataComponents.FOOD);
        return new Ware(i, f == null ? 10 : Math.max(3, Math.round(f.nutrition() * 1.5 + f.saturation() * 0.4)));
    }

    /** charisma and Haggler lower it */
    public static long price(CharacterData c, Ware w) { return Math.max(1, Math.round(w.price * (1 - StatEffects.discount(c)))); }

    static <T extends Person & Keeper> void open(ServerPlayer p, T who, String line) { PacketDistributor.sendToPlayer(p, new Packets.OpenPerson(who.getId(), line)); }

    /** what: which ware, or -1 for a tip. Also how you talk to the guild master. */
    public static void ask(ServerPlayer p, int entity, int what, int count) {
        if (!(p.level().getEntity(entity) instanceof Person who) || !who.isAlive() || !p.isAlive() || p.isSpectator() || who.distanceToSqr(p) > 8 * 8) return;
        if (who instanceof GuildMaster master) { master.asked(p, what); return; }
        if (!(who instanceof Keeper keeper)) return;
        if (what == -1) {
            keeper.chat();
            PacketDistributor.sendToPlayer(p, new Packets.OpenPerson(entity, "tip." + (1 + p.getRandom().nextInt(TIPS))));
            return;
        }
        List<Ware> wares = keeper.shop().wares();
        if (what < 0 || what >= wares.size() || count < 1 || count > MOST) return;
        Ware w = wares.get(what);
        if (!w.open(CharacterData.of(p))) return;
        if (!Purse.pay(p, Currency.of(p.level()), price(CharacterData.of(p), w) * count)) { p.displayClientMessage(Component.translatable("message.splinterwood_questing.cant_afford"), true); return; }
        for (int left = count; left > 0; ) {
            ItemStack s = new ItemStack(w.item);
            s.setCount(Math.min(left, s.getMaxStackSize()));
            left -= s.getCount();
            ItemHandlerHelper.giveItemToPlayer(p, s); // on the floor if there's no room
        }
        p.level().playSound(null, who.blockPosition(), SoundEvents.CHAIN_PLACE, SoundSource.NEUTRAL, 0.6F, 1.7F);
        keeper.sold();
    }
}
