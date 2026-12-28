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
        for (Moves m : Moves.values()) {
            SHOTS.add(new Shot("0", CameraType.FIRST_PERSON, m, NONE));
            SHOTS.add(new Shot("0hit", CameraType.FIRST_PERSON, m, 0));
            SHOTS.add(new Shot("2", CameraType.THIRD_PERSON_FRONT, m, NONE));
            SHOTS.add(new Shot("2hit", CameraType.THIRD_PERSON_FRONT, m, 38));
        }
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
        ticks++;
        if (ticks == 20) {
            mc.player.connection.sendCommand("gamerule sendCommandFeedback false");
            mc.player.connection.sendCommand("time set noon");
            var server = mc.getSingleplayerServer();
            server.execute(() -> {
                var p = server.getPlayerList().getPlayers().getFirst();
                p.setItemInHand(InteractionHand.MAIN_HAND, Items.IRON_SWORD.getDefaultInstance());
                p.setItemInHand(InteractionHand.OFF_HAND, SplinterwoodQuesting.SHORT_SHIELD.get().getDefaultInstance());
            });
        }
        if (ticks == 40) { mc.options.hideGui = false; mc.gui.getChat().clearMessages(true); mc.player.connection.sendCommand("tick rate 2"); }
        if (ticks < 60) return;
        if (shot < 0 || age > 13) {
            shot++;
            age = -2;
            if (shot >= SHOTS.size()) {
                System.out.println("PICTURES_DONE");
                mc.stop();
                return;
            }
            ready(SHOTS.get(shot));
            mc.options.setCameraType(SHOTS.get(shot).view);
            // the shield moves happen while blocking
            mc.options.keyUse.setDown(!SHOTS.get(shot).move.sword());
        }
        age++;
        Shot s = SHOTS.get(shot);
        if (age == 0) {
            if (s.move.sword()) {
                FighterInput.next(s.move);
                if (s.name.equals("click")) net.minecraft.client.KeyMapping.click(mc.options.keyAttack.getKey());
                else FighterInput.swing(mc.player);
                System.out.println("TEST swing " + s.name + " " + s.move + " at " + mc.level.getGameTime());
            } else FighterAnims.play(mc.player, s.move);
        }
        if (age == 13) System.out.printf("TEST end %s %s moved %.2f%n", s.name, s.move, mc.player.position().distanceTo(new net.minecraft.world.phys.Vec3(0.5, mc.player.getY(), 0.5)));
        name = String.format("%s_%s_%02d", s.name, s.move.animation(), age);
        part = age >= 0 ? 0 : 3;
    }

    /** back to the start, with a fresh enemy (or none) */
    private static void ready(Shot s) {
        var server = Minecraft.getInstance().getSingleplayerServer();
        server.execute(() -> {
            var p = server.getPlayerList().getPlayers().getFirst();
            ENEMIES.forEach(net.minecraft.world.entity.Entity::discard);
            ENEMIES.clear();
            p.connection.teleport(0.5, p.getY(), 0.5, 0, 0);
            if (s.enemy == NONE) return;
            stand(p, s.enemy);
            if (s.name.equals("click")) stand(p, 40);
        });
    }

    private static void stand(net.minecraft.server.level.ServerPlayer p, float angle) {
            double a = Math.toRadians(angle);
            var m = net.minecraft.world.entity.EntityType.HUSK.create(p.serverLevel());
            m.setNoAi(true);
            m.moveTo(0.5 - Math.sin(a) * 2.7, p.getY(), 0.5 + Math.cos(a) * 2.7, 180, 0);
            m.setYHeadRot(180);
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
