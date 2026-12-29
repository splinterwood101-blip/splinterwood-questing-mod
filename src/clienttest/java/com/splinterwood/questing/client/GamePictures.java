package com.splinterwood.questing.client;

import com.splinterwood.questing.SplinterwoodQuesting;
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
    private static final boolean ON = System.getenv("SPLINTERWOOD_PICTURES") != null;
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
        if (ticks < 135) return;
        if (shot < 0 || age > 13) {
            shot++;
            if (shot >= SHOTS.size()) {
                System.out.println("PICTURES_DONE");
                mc.stop();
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
