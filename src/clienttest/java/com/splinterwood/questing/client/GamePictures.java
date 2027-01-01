package com.splinterwood.questing.client;

import com.splinterwood.questing.SplinterwoodQuesting;
import com.splinterwood.questing.character.Perk;
import com.splinterwood.questing.combat.Moves;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

import java.util.ArrayList;
import java.util.List;

/** GitHub only: opens a flat world, plays every move slowly in each view, and saves pictures (3 a tick: 60 a second) */
@EventBusSubscriber(modid = SplinterwoodQuesting.ID, value = Dist.CLIENT)
public final class GamePictures {
    private static final boolean ON = "moves".equals(System.getenv("SPLINTERWOOD_PICTURES"));
    private record Shot(String name, CameraType view, Moves move, float enemy) {} // enemy: which way it stands (degrees), or NONE
    private static final float NONE = 1000;
    private static final java.util.List<net.minecraft.world.entity.Mob> ENEMIES = new ArrayList<>();
    private static final List<Shot> SHOTS = new ArrayList<>();
    private static int ticks, shot = -1, age;
    private static boolean creating;
    private static int part = 3;
    private static String name;

    static {
        SHOTS.add(new Shot("click", CameraType.FIRST_PERSON, Moves.SWORD_COMBO_1, 0));
        SHOTS.add(new Shot("2hit", CameraType.THIRD_PERSON_FRONT, Moves.SWORD_COMBO_1, 38));
        for (Moves m : Moves.values()) if (m.name().startsWith("SPEAR") || m.name().startsWith("TRIDENT_C") || m.name().startsWith("MACE")) {
            SHOTS.add(new Shot("0hit", CameraType.FIRST_PERSON, m, 0));
            SHOTS.add(new Shot("2hit", CameraType.THIRD_PERSON_FRONT, m, 25));
        }
        SHOTS.add(new Shot("0throw", CameraType.FIRST_PERSON, Moves.TRIDENT_THROW, 0));
        SHOTS.add(new Shot("1throw", CameraType.THIRD_PERSON_BACK, Moves.TRIDENT_THROW, 0));
        SHOTS.add(new Shot("0ground", CameraType.FIRST_PERSON, Moves.TRIDENT_THROW, NONE));
        SHOTS.add(new Shot("0sneak", CameraType.FIRST_PERSON, Moves.TRIDENT_THROW, NONE));
        SHOTS.add(new Shot("0block", CameraType.FIRST_PERSON, Moves.SHIELD_PARRY, NONE));
        SHOTS.add(new Shot("bash", CameraType.FIRST_PERSON, Moves.SHIELD_BASH, 0));
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (!ON) return;
        if (mc.player == null) {
            if (creating || mc.getOverlay() != null || mc.screen == null) return;
            creating = true;
            mc.createWorldOpenFlows().createFreshLevel("pictures",
                    new LevelSettings("pictures", GameType.CREATIVE, false, Difficulty.EASY, true, new GameRules(), WorldDataConfiguration.DEFAULT),
                    new WorldOptions(1, false, false),
                    r -> r.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), mc.screen);
            return;
        }
        if (ticks == 0 && !(mc.screen instanceof ClassScreen)) return;
        ticks++;
        screens(mc);
        if (ticks == 20) {
            mc.player.connection.sendCommand("gamerule sendCommandFeedback false");
            mc.player.connection.sendCommand("time set noon");
        }
        if (ticks == 119) { mc.options.hideGui = false; mc.gui.getChat().clearMessages(true); mc.player.connection.sendCommand("tick rate 2"); }
        if (perks >= 0) { perkTest(mc, perks++); return; }
        if (ticks < 135) return;
        if (shot < 0 || age > 13) {
            shot++;
            if (shot >= SHOTS.size()) {
                perks = 0;
                return;
            }
            age = SHOTS.get(shot).move == Moves.TRIDENT_THROW ? -14 : -8;
            ready(SHOTS.get(shot));
            mc.options.setCameraType(SHOTS.get(shot).view);
            // the shield moves happen while blocking
            mc.options.keyUse.setDown(!SHOTS.get(shot).move.swing() && SHOTS.get(shot).move != Moves.TRIDENT_THROW);
        }
        age++;
        Shot s = SHOTS.get(shot);
        if (s.name.equals("0sneak") && age == -12) mc.options.keyShift.setDown(true);
        if (s.name.equals("0sneak") && age == 3) mc.options.keyShift.setDown(false);
        if (s.name.equals("0ground") && age == 9) {
            var sv = mc.getSingleplayerServer();
            sv.execute(() -> { var p = sv.getPlayerList().getPlayers().getFirst();
                p.serverLevel().getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(com.splinterwood.questing.combat.ThrownWeapon.class), t -> true)
                        .forEach(t -> { System.out.println("TEST lying at " + t.position() + " stuck " + t.stuck() + " " + t.shown()); p.connection.teleport(t.getX(), p.getY(), t.getZ(), 0, 28); }); });
        }
        if (s.move == Moves.TRIDENT_THROW && age == -10) mc.options.keyUse.setDown(true);
        if (s.move == Moves.TRIDENT_THROW && age == -1) { state("aiming " + mc.player.isUsingItem()); picture(s.name + "_aim"); }
        if (age == -1 && s.move.swing()) picture(s.name + "_" + s.move.animation() + "_idle");
        if (age == 0) {
            if (s.move.swing()) {
                FighterInput.next(s.move);
                if (s.name.equals("click")) net.minecraft.client.KeyMapping.click(mc.options.keyAttack.getKey());
                else FighterInput.swing(mc.player);
                System.out.println("TEST swing " + s.name + " " + s.move + " at " + mc.level.getGameTime());
            } else if (s.name.equals("bash")) net.minecraft.client.KeyMapping.click(mc.options.keyAttack.getKey());
            else if (s.move == Moves.TRIDENT_THROW) mc.options.keyUse.setDown(false);
            else FighterAnims.play(mc.player, s.move);
        }
        if (age == 12 && s.move == Moves.MACE_COMBO_3) for (var m : ENEMIES) System.out.println("TEST slammed " + ((net.minecraft.world.entity.LivingEntity) m).getActiveEffects());
        if (age == 13) state(s.name);
        if (age == 13) System.out.printf("TEST end %s %s moved %.2f%n", s.name, s.move, mc.player.position().distanceTo(new net.minecraft.world.phys.Vec3(0.5, mc.player.getY(), 0.5)));
        name = String.format("%s_%s_%02d", s.name, s.move.animation(), age);
        part = age >= 0 ? 0 : 3;
    }

    private static int perks = -1;
    private static net.minecraft.world.entity.LivingEntity husk, wolf;
    private static void server(java.util.function.Consumer<net.minecraft.server.level.ServerPlayer> what) {
        var sv = Minecraft.getInstance().getSingleplayerServer();
        sv.execute(() -> { try { what.accept(sv.getPlayerList().getPlayers().getFirst()); } catch (Throwable t) { System.out.println("TEST FAILED " + t); t.printStackTrace(); } });
    }
    private static void say(String s) { System.out.println("TEST perk " + s); }
    private static java.util.List<Integer> ranks(Object... pairs) {
        Integer[] a = new Integer[Perk.values().length];
        java.util.Arrays.fill(a, 0);
        for (int i = 0; i < pairs.length; i += 2) a[((Perk) pairs[i]).ordinal()] = (Integer) pairs[i + 1];
        return java.util.List.of(a);
    }
    private static net.minecraft.world.item.ItemStack coins(com.splinterwood.questing.money.Currency.Coin coin, int n) { return new net.minecraft.world.item.ItemStack(SplinterwoodQuesting.COINS.get(com.splinterwood.questing.money.Currency.EARTHEN_PLAINS).get(coin).get(), n); }
    private static String coinsLying(net.minecraft.server.level.ServerPlayer p) {
        var sum = new java.util.TreeMap<String, Integer>();
        p.serverLevel().getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(net.minecraft.world.entity.item.ItemEntity.class), t -> t.getItem().getItem() instanceof com.splinterwood.questing.money.CoinItem).forEach(i -> sum.merge(i.getItem().getHoverName().getString(), i.getItem().getCount(), Integer::sum));
        return sum.toString();
    }
    private static void press(Perk k) { net.minecraft.client.KeyMapping.click(Skills.KEYS.get(k).getKey()); }
    private static net.minecraft.world.entity.Mob spawn(net.minecraft.server.level.ServerPlayer p, net.minecraft.world.entity.EntityType<? extends net.minecraft.world.entity.Mob> type, double x, double z, boolean ai) {
        var m = type.create(p.serverLevel());
        m.setNoAi(!ai);
        m.moveTo(p.getX() + x, p.getY(), p.getZ() + z, 180, 0);
        p.serverLevel().addFreshEntity(m);
        return m;
    }

    private static void perkTest(Minecraft mc, int t) {
        switch (t) {
            case 0 -> { mc.options.keyUse.setDown(false); mc.options.setCameraType(CameraType.FIRST_PERSON);
                mc.player.connection.sendCommand("tick rate 20"); mc.player.connection.sendCommand("gamemode survival"); mc.player.connection.sendCommand("splinterwood xp 900000");
                mc.player.connection.sendCommand("kill @e[type=!player]");
                server(p -> { ENEMIES.clear(); p.connection.teleport(0.5, p.getY(), 0.5, 0, 0); p.setItemInHand(InteractionHand.MAIN_HAND, Items.IRON_SWORD.getDefaultInstance()); p.setItemInHand(InteractionHand.OFF_HAND, SplinterwoodQuesting.SHORT_SHIELD.get().getDefaultInstance()); }); }
            case 10 -> { mc.gui.getChat().clearMessages(true); state("level 50"); mc.setScreen(new CharacterScreen()); }
            case 14 -> { picture("perk_0_sheet"); mc.setScreen(new PerkScreen()); }
            case 18 -> { picture("perk_1_empty");
                var s = (PerkScreen) mc.screen;
                say("big perk too early " + s.change(Perk.NOT_TODAY, 1) + ", row two too early " + s.change(Perk.BREATHER, 1));
                for (int i = 0; i < 6; i++) say("tough " + s.change(Perk.TOUGH, 1));
                s.change(Perk.DODGE_ROLL, 1); s.change(Perk.DEEP_BREATHS, 1);
                say("take back one still needed " + s.change(Perk.TOUGH, -1) + " then " + s.change(Perk.TOUGH, -1)); }
            case 22 -> picture("perk_2_adding");
            case 24 -> press("Confirm");
            case 32 -> { say("confirmed " + ClientCharacter.get().progress().taken + " left " + ClientCharacter.get().progress().perks + " max health " + mc.player.getMaxHealth()); mc.setScreen(null); mc.player.connection.sendCommand("splinterwood perks"); }
            case 38 -> { say("given back " + ClientCharacter.get().progress().taken + " left " + ClientCharacter.get().progress().perks);
                net.neoforged.neoforge.network.PacketDistributor.sendToServer(new com.splinterwood.questing.net.Packets.TakePerks(ranks(Perk.RAGE, 1))); }
            case 42 -> { say("cheating refused " + ClientCharacter.get().progress().taken);
                net.neoforged.neoforge.network.PacketDistributor.sendToServer(new com.splinterwood.questing.net.Packets.TakePerks(ranks(
                    Perk.TOUGH, 5, Perk.DEEP_BREATHS, 4, Perk.DODGE_ROLL, 2, Perk.BREATHER, 4, Perk.STEADY_SHIELD, 3, Perk.SECOND_WIND, 4, Perk.NOT_TODAY, 1,
                    Perk.RIPOSTE, 4, Perk.FLOW, 3, Perk.BLOODLUST, 5, Perk.NO_MERCY, 4, Perk.RINGING_BLOWS, 3, Perk.FINISHER, 3, Perk.RAGE, 1))); }
            case 48 -> { say("two trees, left " + ClientCharacter.get().progress().perks + " max health " + mc.player.getMaxHealth()); mc.setScreen(new PerkScreen()); }
            case 52 -> { picture("perk_3_full"); mc.setScreen(null); server(p -> p.setHealth(p.getMaxHealth())); mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT); }
            case 60 -> { mc.options.keyLeft.setDown(true); }
            case 62 -> { say("before roll x " + mc.player.getX() + " stamina " + ClientCharacter.stamina); press(Perk.DODGE_ROLL); }
            case 64 -> { mc.options.keyLeft.setDown(false); server(p -> { float h = p.getHealth(); var m = spawn(p, net.minecraft.world.entity.EntityType.HUSK, 1, 0, false); husk = m;
                p.hurt(p.damageSources().mobAttack(m), 6); say("hit during roll: lost " + (h - p.getHealth())); }); }
            case 80 -> { say("after roll x " + mc.player.getX() + " stamina " + ClientCharacter.stamina); server(p -> { float h = p.getHealth(); p.hurt(p.damageSources().mobAttack((net.minecraft.world.entity.Mob) husk), 6); say("same hit standing: lost " + (h - p.getHealth())); }); mc.options.setCameraType(CameraType.FIRST_PERSON); }
            case 94 -> press(Perk.DODGE_ROLL);
            case 98 -> { picture("perk_4_roll_first"); say("first person roll, pitch " + mc.gameRenderer.getMainCamera().getXRot()); }
            case 104 -> server(p -> { p.setHealth(12); com.splinterwood.questing.character.Stamina.use(p, 60); p.invulnerableTime = 0; p.hurt(p.damageSources().mobAttack((net.minecraft.world.entity.Mob) husk), 8); say("in danger, health " + p.getHealth() + " of " + p.getMaxHealth()); });
            case 108 -> say("second wind, stamina " + ClientCharacter.stamina);
            case 150 -> { picture("perk_9_wind"); server(p -> say("second wind so far, health " + p.getHealth())); }
            case 238 -> server(p -> { com.splinterwood.questing.character.Stamina.use(p, 50); say("steady shield blocks " + com.splinterwood.questing.character.Perks.blocks(p, 0.6F) + ", staggers " + com.splinterwood.questing.character.Perks.stagger(p, 30)); });
            case 241 -> say("before the last combo hit, stamina " + ClientCharacter.stamina);
            case 252 -> say("after it, stamina " + ClientCharacter.stamina);
            case 209 -> server(p -> { say("second wind, health " + p.getHealth()); p.invulnerableTime = 0; p.hurt(p.damageSources().mobAttack((net.minecraft.world.entity.Mob) husk), 500); say("killing blow, health " + p.getHealth() + " alive " + p.isAlive()); });
            case 211 -> picture("perk_5_not_today");
            case 212 -> server(p -> { p.setHealth(p.getMaxHealth()); husk.discard(); p.connection.teleport(0.5, p.getY(), 0.5, 0, 0); husk = spawn(p, net.minecraft.world.entity.EntityType.HUSK, 0, 2.2, false); husk.setHealth(20); husk.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(200); husk.setHealth(200); say("plain hit next"); });
            case 216 -> { FighterInput.next(Moves.SWORD_COMBO_1); FighterInput.swing(mc.player); }
            case 236 -> { say("stamina " + ClientCharacter.stamina + ", rage and hit next (1.3 + bloodlust)"); press(Perk.RAGE); }
            case 240 -> { FighterInput.next(Moves.SWORD_COMBO_3); FighterInput.swing(mc.player); picture("perk_6_rage"); }
            case 262 -> { say("staggered hit next"); server(p -> { husk.addEffect(new net.minecraft.world.effect.MobEffectInstance(SplinterwoodQuesting.STAGGERED, 60)); com.splinterwood.questing.character.Perks.blocked(p, true); }); }
            case 264 -> { FighterInput.next(Moves.SWORD_COMBO_2); FighterInput.swing(mc.player); }
            case 285 -> { mc.player.connection.sendCommand("splinterwood perks"); }
            case 290 -> net.neoforged.neoforge.network.PacketDistributor.sendToServer(new com.splinterwood.questing.net.Packets.TakePerks(ranks(
                    Perk.HAGGLER, 4, Perk.CROWD_FAVORITE, 4, Perk.SPOILS, 4, Perk.WAR_CRY, 3, Perk.LOYAL_BAND, 4, Perk.LEAD_BY_EXAMPLE, 3, Perk.CHAMPIONS_CALL, 1)));
            case 300 -> { say("champion " + ClientCharacter.get().progress().taken); server(p -> { husk.discard();
                var w = (net.minecraft.world.entity.animal.Wolf) spawn(p, net.minecraft.world.entity.EntityType.WOLF, 1.5, 2.5, false); w.tame(p); w.setHealth(10); wolf = w;
                husk = spawn(p, net.minecraft.world.entity.EntityType.HUSK, -1.5, 3, true);
                husk.hurt(p.damageSources().mobAttack(w), 4); }); }
            case 302 -> press(Perk.WAR_CRY);
            case 304 -> server(p -> say("cried, husk at " + husk.distanceTo(p) + " target " + ((net.minecraft.world.entity.Mob) husk).getTarget()));
            case 306 -> { press(Perk.CHAMPIONS_CALL); server(p -> say("wolf health " + wolf.getHealth())); }
            case 320, 330 -> server(p -> { var m = (net.minecraft.world.entity.Mob) husk; say("scared husk at " + m.distanceTo(p) + " walking " + !m.getNavigation().isDone() + " speed " + m.getSpeed() + " noai " + m.isNoAi() + " effects " + m.getActiveEffects() + " goals " + m.goalSelector.getAvailableGoals().stream().filter(g -> g.isRunning()).map(g -> g.getGoal().toString()).toList()); });
            case 340 -> picture("perk_7_call");
            case 370 -> server(p -> { say("called, wolf health " + wolf.getHealth() + "/" + wolf.getMaxHealth() + ", scared husk at " + husk.distanceTo(p) + " target " + ((net.minecraft.world.entity.Mob) husk).getTarget());
                husk.invulnerableTime = 0; husk.hurt(p.damageSources().mobAttack(wolf), 4); wolf.invulnerableTime = 0; wolf.hurt(p.damageSources().mobAttack((net.minecraft.world.entity.Mob) husk), 500); say("killing blow on wolf, health " + wolf.getHealth() + " alive " + wolf.isAlive()); });
            case 376 -> server(p -> { husk.setHealth(1); wolf.setHealth(2); husk.invulnerableTime = 0; husk.hurt(p.damageSources().playerAttack(p), 5); say("you killed it, wolf health " + wolf.getHealth()); });
            case 385 -> server(p -> { var h = spawn(p, net.minecraft.world.entity.EntityType.HUSK, 3, 0, false); h.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN, 200), p); say("200 ticks of slowness from alchemy 3: " + h.getEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN).getDuration()); h.discard();
                var trader = (net.minecraft.world.entity.npc.WanderingTrader) spawn(p, net.minecraft.world.entity.EntityType.WANDERING_TRADER, 0, 2, false);
                var o = trader.getOffers().getFirst(); trader.getOffers().set(0, new net.minecraft.world.item.trading.MerchantOffer(new net.minecraft.world.item.trading.ItemCost(Items.EMERALD, 20), new net.minecraft.world.item.ItemStack(Items.DIAMOND), 5, 1, 0));
                p.interactOn(trader, InteractionHand.MAIN_HAND); say("20 emeralds with haggler, charisma 4: " + trader.getOffers().getFirst().getCostA()); });
            case 392 -> { picture("perk_8_trade"); mc.player.closeContainer(); }
            case 750 -> server(p -> { wolf.invulnerableTime = 0; wolf.hurt(p.damageSources().genericKill(), 500); say("call over, wolf alive " + wolf.isAlive()); });
            case 752 -> { mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT); mc.mouseHandler.releaseMouse(); say("worn " + java.util.stream.StreamSupport.stream(mc.player.getArmorSlots().spliterator(), false).toList() + " armor " + mc.player.getArmorValue()); server(p -> { wolf.discard(); p.connection.teleport(0.5, p.getY(), 0.5, 0, 0); }); }
            case 762 -> picture("armor_front");
            case 763 -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            case 767 -> { picture("armor_back"); mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT); mc.options.keyShift.setDown(true); }
            case 775 -> { picture("armor_sneak"); mc.options.keyShift.setDown(false); mc.options.keyUp.setDown(true); }
            case 787 -> { picture("armor_walk"); mc.options.keyUp.setDown(false); }
            case 795 -> mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player));
            case 798 -> picture("armor_inventory");
            case 800 -> { mc.setScreen(null); server(p -> p.getInventory().items.clear()); mc.player.connection.sendCommand("splinterwood coins 250750499"); }
            case 804 -> { say("purse " + ClientCharacter.get().money); mc.setScreen(new PurseScreen()); }
            case 808 -> { picture("purse_1");
                var out = new com.splinterwood.questing.net.Packets.UsePurse(0, 1, 99); net.neoforged.neoforge.network.PacketDistributor.sendToServer(out); net.neoforged.neoforge.network.PacketDistributor.sendToServer(out);
                net.neoforged.neoforge.network.PacketDistributor.sendToServer(new com.splinterwood.questing.net.Packets.UsePurse(0, 3, 3)); // can't afford it
                net.neoforged.neoforge.network.PacketDistributor.sendToServer(new com.splinterwood.questing.net.Packets.UsePurse(0, 0, 10)); net.neoforged.neoforge.network.PacketDistributor.sendToServer(new com.splinterwood.questing.net.Packets.UsePurse(0, 2, 1)); net.neoforged.neoforge.network.PacketDistributor.sendToServer(new com.splinterwood.questing.net.Packets.UsePurse(0, 3, 1)); }
            case 812 -> { say("took 198 silver, 10 copper, 1 gold, 1 amber, left " + ClientCharacter.get().money + " carrying " + mc.player.getInventory().items.stream().filter(i -> !i.isEmpty()).toList()); mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player)); }
            case 815 -> { picture("purse_2_inventory"); mc.setScreen(null); server(p -> { var s = new net.minecraft.world.item.ItemStack(SplinterwoodQuesting.COINS.get(com.splinterwood.questing.money.Currency.EARTHEN_PLAINS).get(com.splinterwood.questing.money.Currency.Coin.COPPER).get(), 50);
                var i = new net.minecraft.world.entity.item.ItemEntity(p.level(), p.getX(), p.getY(), p.getZ(), s); p.level().addFreshEntity(i); }); }
            case 820 -> { say("walked over 50 copper, left " + ClientCharacter.get().money); mc.setScreen(new PurseScreen()); }
            case 823 -> press("Put in all the coins you're carrying");
            case 827 -> { say("all back in " + ClientCharacter.get().money + " carrying " + mc.player.getInventory().items.stream().filter(i -> !i.isEmpty()).toList());
                server(p -> say("paying too much " + com.splinterwood.questing.money.Purse.pay(p, com.splinterwood.questing.money.Currency.EARTHEN_PLAINS, 999999999L) + ", paying 49 " + com.splinterwood.questing.money.Purse.pay(p, com.splinterwood.questing.money.Currency.EARTHEN_PLAINS, 49)));
                mc.setScreen(new CharacterScreen()); }
            case 831 -> { picture("purse_3_sheet"); mc.setScreen(null); server(p -> p.getInventory().setItem(5, coins(com.splinterwood.questing.money.Currency.Coin.AMBER, 2))); mc.player.connection.sendCommand("kill"); }
            case 840 -> { server(p -> say("fell at death spot " + coinsLying(p))); mc.player.respawn(); }
            case 850 -> say("after dying " + ClientCharacter.get().money);
            case 852 -> server(p -> { p.serverLevel().getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(net.minecraft.world.entity.item.ItemEntity.class), any -> true).forEach(net.minecraft.world.entity.Entity::discard);
                p.connection.teleport(0.5, p.getY(), 0.5, 0, 35);
                for (int i = 0; i < 20; i++) spawn(p, net.minecraft.world.entity.EntityType.HUSK, 6, 6, false).hurt(p.damageSources().playerAttack(p), 1000);
                spawn(p, net.minecraft.world.entity.EntityType.COW, 6, 6, false).hurt(p.damageSources().playerAttack(p), 1000); });
            case 856 -> server(p -> { say("20 husks and a cow dropped " + coinsLying(p)); p.serverLevel().getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(net.minecraft.world.entity.item.ItemEntity.class), any -> true).forEach(net.minecraft.world.entity.Entity::discard); });
            case 860 -> server(p -> { var level = p.serverLevel(); var at = p.blockPosition().offset(0, 0, 2); int n = 0;
                for (var coin : com.splinterwood.questing.money.Currency.Coin.values()) {
                    var spot = at.offset(n % 2 == 0 ? 1 : -1, 0, n / 2); n++;
                    var s = coins(coin, 99); p.setItemInHand(InteractionHand.MAIN_HAND, s); p.setShiftKeyDown(true);
                    var r = p.gameMode.useItemOn(p, level, s, InteractionHand.MAIN_HAND, new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atBottomCenterOf(spot), net.minecraft.core.Direction.UP, spot.below(), false));
                    say("pile " + level.getBlockState(spot) + " kept " + p.getMainHandItem() + " " + r); }
                p.setShiftKeyDown(false); p.setItemInHand(InteractionHand.MAIN_HAND, net.minecraft.world.item.ItemStack.EMPTY); });
            case 862 -> mc.player.connection.sendCommand("kill @e[type=!player]");
            case 866 -> { mc.options.setCameraType(CameraType.FIRST_PERSON); }
            case 868 -> { mc.gui.getChat().clearMessages(true); mc.options.hideGui = true; }
            case 872 -> { picture("piles"); mc.options.hideGui = false; }
            case 874 -> server(p -> { var level = p.serverLevel(); var spot = p.blockPosition().offset(1, 0, 2); var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atBottomCenterOf(spot), net.minecraft.core.Direction.UP, spot, false);
                level.setBlockAndUpdate(spot, level.getBlockState(spot).setValue(com.splinterwood.questing.money.CoinPileBlock.COINS, 50));
                var s = coins(com.splinterwood.questing.money.Currency.Coin.COPPER, 20); p.setItemInHand(InteractionHand.MAIN_HAND, s); p.gameMode.useItemOn(p, level, s, InteractionHand.MAIN_HAND, hit);
                say("50 + 20 copper: " + level.getBlockState(spot) + " kept " + p.getMainHandItem());
                long had = com.splinterwood.questing.money.Purse.has(p, com.splinterwood.questing.money.Currency.EARTHEN_PLAINS);
                p.gameMode.useItemOn(p, level, p.getMainHandItem(), InteractionHand.MAIN_HAND, hit); say("full pile clicked again, kept " + p.getMainHandItem());
                p.setItemInHand(InteractionHand.MAIN_HAND, net.minecraft.world.item.ItemStack.EMPTY); p.gameMode.useItemOn(p, level, net.minecraft.world.item.ItemStack.EMPTY, InteractionHand.MAIN_HAND, hit);
                say("empty hand: " + level.getBlockState(spot) + " purse +" + (com.splinterwood.questing.money.Purse.has(p, com.splinterwood.questing.money.Currency.EARTHEN_PLAINS) - had));
                var silver = p.blockPosition().offset(-1, 0, 2); p.gameMode.destroyBlock(silver); say("broke silver: " + level.getBlockState(silver) + " lying " + coinsLying(p));
                p.serverLevel().getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(net.minecraft.world.entity.item.ItemEntity.class), any -> true).forEach(net.minecraft.world.entity.Entity::discard);
                var gold = p.blockPosition().offset(1, 0, 3); level.setBlockAndUpdate(gold.below(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState()); say("floor gone under gold: " + level.getBlockState(gold) + " lying " + coinsLying(p)); });
            case 880 -> { System.out.println("PICTURES_DONE"); mc.stop(); }
            default -> {}
        }
        if (t >= 62 && t <= 73) picture(String.format("roll_%02d", t - 62));
    }

    private static void picture(String name) { Screenshot.grab(Minecraft.getInstance().gameDirectory, name + ".png", Minecraft.getInstance().getMainRenderTarget(), c -> {}); }
    private static void press(String text) {
        var screen = Minecraft.getInstance().screen;
        if (screen != null) for (var c : screen.children())
            if (c instanceof net.minecraft.client.gui.components.Button b && b.active && b.getMessage().getString().startsWith(text)) { b.onPress(); System.out.println("TEST pressed " + text); return; }
        System.out.println("TEST could not press " + text + " on " + screen);
    }
    private static void state(String when) {
        var c = ClientCharacter.get();
        System.out.println("TEST " + when + ": " + c.origin + (c.chosen() ? " level " + c.progress().level + " xp " + c.progress().xp + " points " + c.progress().points + " spent " + c.progress().spent : "")
                + " hearts " + Minecraft.getInstance().player.getHealth() + "/" + Minecraft.getInstance().player.getMaxHealth() + " stamina " + ClientCharacter.stamina + "/" + ClientCharacter.maxStamina
                + " hands " + Minecraft.getInstance().player.getMainHandItem() + " + " + Minecraft.getInstance().player.getOffhandItem());
    }

    /** the class screen and the character sheet, used the way a player would */
    private static void screens(Minecraft mc) {
        mc.getToasts().clear();
        switch (ticks) {
            case 10 -> { state("joined"); picture("screen_1_class"); }
            case 12 -> press("Begin");
            case 19 -> mc.player.connection.sendCommand("gamemode survival");
            case 20 -> { var sv = mc.getSingleplayerServer(); sv.execute(() -> sv.getPlayerList().getPlayers().getFirst().getInventory().setItem(1, Items.IRON_PICKAXE.getDefaultInstance())); }
            case 22 -> mc.player.getInventory().selected = 1;
            case 28 -> { picture("hold_0_minecraft"); mc.player.getInventory().selected = 0; }
            case 30 -> state("chosen");
            case 32 -> mc.player.connection.sendCommand("splinterwood xp 160");
            case 40 -> { state("after xp"); picture("screen_2_hud"); net.minecraft.client.KeyMapping.click(ClientSetup.CHARACTER_KEY.getKey()); }
            case 48 -> picture("screen_3_sheet");
            case 50 -> { press("+"); press("+"); press("+"); }
            case 54 -> picture("screen_4_adding");
            case 56 -> press("Confirm");
            case 66 -> { state("spent"); picture("screen_5_confirmed"); mc.setScreen(null); }
            case 70 -> { mc.getWindow().setWindowed(640, 480); }
            case 80 -> { mc.options.guiScale().set(2); mc.resizeDisplay(); mc.setScreen(new ClassScreen()); }
            case 86 -> { picture("screen_6_small_class"); mc.setScreen(new CharacterScreen()); }
            case 92 -> { picture("screen_7_small_sheet"); mc.setScreen(null); mc.getWindow().setWindowed(854, 480); }
            case 95 -> mc.player.connection.sendCommand("kill");
            case 99 -> { mc.player.respawn(); mc.setScreen(null); }
            case 104 -> { state("after dying"); picture("screen_8_hud"); }
            case 105 -> mc.player.connection.sendCommand("gamemode creative");
            case 107 -> { var sv = mc.getSingleplayerServer(); sv.execute(() -> { var p = sv.getPlayerList().getPlayers().getFirst(); p.getInventory().clearContent();
                int i = 9; for (var it : SplinterwoodQuesting.ITEMS.getEntries()) p.getInventory().setItem(i++, new net.minecraft.world.item.ItemStack(it.get()));
                for (var piece : List.of(SplinterwoodQuesting.ROOKIE_HELMET, SplinterwoodQuesting.ROOKIE_CHESTPLATE, SplinterwoodQuesting.ROOKIE_LEGGINGS, SplinterwoodQuesting.ROOKIE_BOOTS)) p.setItemSlot(piece.get().getEquipmentSlot(), piece.get().getDefaultInstance());
                p.setItemInHand(InteractionHand.MAIN_HAND, Items.IRON_SWORD.getDefaultInstance()); p.setItemInHand(InteractionHand.OFF_HAND, SplinterwoodQuesting.SHORT_SHIELD.get().getDefaultInstance()); }); }
            case 109 -> mc.player.connection.sendCommand("gamemode survival");
            case 111 -> { mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player)); }
            case 113 -> { picture("inventory"); mc.setScreen(null); mc.player.connection.sendCommand("gamemode creative"); }
            case 106 -> { var sv = mc.getSingleplayerServer(); sv.execute(() -> {
                var p = sv.getPlayerList().getPlayers().getFirst();
                p.setItemInHand(InteractionHand.MAIN_HAND, Items.IRON_SWORD.getDefaultInstance());
                p.setItemInHand(InteractionHand.OFF_HAND, SplinterwoodQuesting.SHORT_SHIELD.get().getDefaultInstance()); }); }
            case 114 -> { picture("hold_1_first"); mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT); }
            case 117 -> picture("hold_2_third");
            default -> {}
        }
    }

    /** back to the start, with a fresh enemy (or none) */
    private static void ready(Shot s) {
        var server = Minecraft.getInstance().getSingleplayerServer();
        server.execute(() -> {
            var p = server.getPlayerList().getPlayers().getFirst();
            ENEMIES.forEach(net.minecraft.world.entity.Entity::discard);
            ENEMIES.clear();
            p.connection.teleport(0.5, p.getY(), 0.5, 0, s.name.equals("0ground") || s.name.equals("0sneak") ? 28 : 0);
            String m = s.move.name();
            boolean thrown = s.move == Moves.TRIDENT_THROW;
            if (m.startsWith("SPEAR")) p.setItemInHand(InteractionHand.MAIN_HAND, SplinterwoodQuesting.IRON_SPEAR.get().getDefaultInstance());
            if (m.startsWith("MACE")) p.setItemInHand(InteractionHand.MAIN_HAND, SplinterwoodQuesting.IRON_MACE.get().getDefaultInstance());
            if (m.startsWith("TRIDENT")) p.setItemInHand(InteractionHand.MAIN_HAND, (thrown ? SplinterwoodQuesting.DIAMOND_TRIDENT : SplinterwoodQuesting.IRON_TRIDENT).get().getDefaultInstance());
            if (s.name.equals("0block")) p.setItemInHand(InteractionHand.MAIN_HAND, SplinterwoodQuesting.DIAMOND_SPEAR.get().getDefaultInstance());
            if (s.name.equals("bash")) p.setItemInHand(InteractionHand.MAIN_HAND, Items.IRON_SWORD.getDefaultInstance());
            p.setItemInHand(InteractionHand.OFF_HAND, thrown && !s.name.equals("0sneak") ? net.minecraft.world.item.ItemStack.EMPTY : SplinterwoodQuesting.SHORT_SHIELD.get().getDefaultInstance());
            if (thrown) p.setGameMode(GameType.SURVIVAL);
            p.serverLevel().getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(com.splinterwood.questing.combat.ThrownWeapon.class), t -> true).forEach(net.minecraft.world.entity.Entity::discard);
            if (s.enemy == NONE) return;
            stand(p, s.enemy);
            if (s.name.equals("click")) stand(p, 40);
            if (s.move == Moves.MACE_COMBO_3) { stand(p, 60); stand(p, 180); }
        });
    }

    private static void stand(net.minecraft.server.level.ServerPlayer p, float angle) {
            double a = Math.toRadians(angle);
            var m = net.minecraft.world.entity.EntityType.HUSK.create(p.serverLevel());
            m.setNoAi(true);
            double far = SHOTS.get(shot).move == Moves.TRIDENT_THROW ? 7 : SHOTS.get(shot).move.name().startsWith("SPEAR") ? 4 : 2.7;
            m.moveTo(0.5 - Math.sin(a) * far, p.getY(), 0.5 + Math.cos(a) * far, 180, 0);
            m.setYHeadRot(180);
            if (SHOTS.get(shot).name.equals("click")) m.setHealth(3); // so the first hit kills it
            p.serverLevel().addFreshEntity(m);
            ENEMIES.add(m);
    }

    @EventBusSubscriber(modid = SplinterwoodQuesting.ID)
    public static final class Damage {
        @SubscribeEvent
        public static void hurt(net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post e) {
            if (ON) System.out.println("TEST damage " + e.getNewDamage() + " at " + e.getEntity().level().getGameTime());
        }
    }

    @SubscribeEvent
    public static void frame(RenderFrameEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (!ON || part > 2 || mc.player == null || e.getPartialTick().getGameTimeDeltaPartialTick(false) < part / 3F) return;
        if (name.startsWith("2")) System.out.printf("TEST drift %s_%d %.3f%n", name, part, FighterAnims.drift(mc.player));
        Screenshot.grab(mc.gameDirectory, name + "_" + part++ + ".png", mc.getMainRenderTarget(), c -> {});
    }
    private GamePictures() {}
}
