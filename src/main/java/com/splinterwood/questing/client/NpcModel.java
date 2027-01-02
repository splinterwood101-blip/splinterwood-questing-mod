package com.splinterwood.questing.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.splinterwood.questing.SplinterwoodQuesting;
import com.splinterwood.questing.npc.Person;
import net.minecraft.client.model.AnimationUtils;
import net.minecraft.client.model.ArmedModel;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;

import java.io.Reader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** a person with their own shape and animations from Blockbench: npc/(name).json, made by tools/export_npcs.py */
final class NpcModel<T extends Person> extends HierarchicalModel<T> implements ArmedModel {
    private static final float FADE = 5;
    private record Key(float time, float[] at) {}
    private record Move(Key[] turn, Key[] shift) {}
    private record Anim(float length, boolean loop, Map<String, Move> parts, List<String> hidden) {}

    private final ModelPart root;
    private final Map<String, ModelPart> parts = new HashMap<>();
    private final Map<String, List<ModelPart>> arms = new HashMap<>();
    private final Map<String, Anim> anims = new HashMap<>();
    private float partial;

    NpcModel(ResourceManager manager, String name) {
        try (Reader in = manager.getResourceOrThrow(SplinterwoodQuesting.id("npc/" + name + ".json")).openAsReader()) {
            JsonObject all = JsonParser.parseReader(in).getAsJsonObject();
            MeshDefinition mesh = new MeshDefinition();
            Map<String, PartDefinition> made = new HashMap<>();
            Map<String, String> parents = new HashMap<>();
            for (var e : all.getAsJsonObject("parts").entrySet()) { // parents always come first
                JsonObject o = e.getValue().getAsJsonObject();
                float[] at = floats(o.get("pivot")), turn = floats(o.get("turn"));
                CubeListBuilder cubes = CubeListBuilder.create();
                for (JsonElement c : o.getAsJsonArray("cubes")) {
                    JsonObject b = c.getAsJsonObject();
                    float[] p = floats(b.get("at")), s = floats(b.get("size")), uv = floats(b.get("uv"));
                    cubes.texOffs((int) uv[0], (int) uv[1]).addBox(p[0], p[1], p[2], s[0], s[1], s[2], new CubeDeformation(b.get("grow").getAsFloat()));
                }
                String parent = o.get("parent").isJsonNull() ? null : o.get("parent").getAsString();
                parents.put(e.getKey(), parent);
                made.put(e.getKey(), (parent == null ? mesh.getRoot() : made.get(parent)).addOrReplaceChild(e.getKey(), cubes,
                        PartPose.offsetAndRotation(at[0], at[1], at[2], rad(turn[0]), rad(turn[1]), rad(turn[2]))));
            }
            float[] size = floats(all.get("texture_size"));
            root = LayerDefinition.create(mesh, (int) size[0], (int) size[1]).bakeRoot();
            for (String part : all.getAsJsonObject("parts").keySet()) parts.put(part, (parents.get(part) == null ? root : parts.get(parents.get(part))).getChild(part));
            for (String arm : new String[] {"right_arm", "left_arm"}) { // everything an arm hangs from, for what it holds
                List<ModelPart> chain = new ArrayList<>();
                for (String n = arm; n != null; n = parents.get(n)) chain.add(parts.get(n));
                Collections.reverse(chain);
                arms.put(arm, chain);
            }
            for (var e : all.getAsJsonObject("animations").entrySet()) {
                JsonObject o = e.getValue().getAsJsonObject();
                Map<String, Move> moves = new HashMap<>();
                for (var m : o.getAsJsonObject("parts").entrySet()) moves.put(m.getKey(), new Move(keys(m.getValue().getAsJsonObject().get("turn")), keys(m.getValue().getAsJsonObject().get("move"))));
                anims.put(e.getKey(), new Anim(o.get("length").getAsFloat(), o.get("loop").getAsBoolean(), moves, o.getAsJsonArray("hidden").asList().stream().map(JsonElement::getAsString).toList()));
            }
        } catch (Exception e) {
            throw new RuntimeException("Can't read the person " + name, e);
        }
    }

    private static float rad(float degrees) { return degrees * Mth.DEG_TO_RAD; }

    private static float[] floats(JsonElement e) {
        JsonArray a = e.getAsJsonArray();
        float[] f = new float[a.size()];
        for (int i = 0; i < f.length; i++) f[i] = a.get(i).getAsFloat();
        return f;
    }

    private static Key[] keys(JsonElement e) {
        if (e == null) return new Key[0];
        JsonArray a = e.getAsJsonArray();
        Key[] k = new Key[a.size()];
        for (int i = 0; i < k.length; i++) {
            float[] f = floats(a.get(i));
            k[i] = new Key(f[0], new float[] {f[1], f[2], f[3]});
        }
        return k;
    }

    private static float at(Key[] keys, float time, int axis) {
        if (keys.length == 0) return 0;
        if (time <= keys[0].time) return keys[0].at[axis];
        for (int i = 1; i < keys.length; i++) if (time < keys[i].time)
            return Mth.lerp((time - keys[i - 1].time) / (keys[i].time - keys[i - 1].time), keys[i - 1].at[axis], keys[i].at[axis]);
        return keys[keys.length - 1].at[axis];
    }

    @Override public ModelPart root() { return root; }

    @Override
    public void prepareMobModel(T e, float walk, float speed, float partial) { this.partial = partial; }

    @Override
    public void setupAnim(T e, float walk, float speed, float age, float yaw, float pitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        ModelPart head = parts.get("head"), right = parts.get("right_arm"), left = parts.get("left_arm");
        head.yRot = rad(yaw);
        head.xRot = rad(pitch);
        ModelPart rightLeg = parts.get("right_leg"), leftLeg = parts.get("left_leg");
        if (e.isSeated()) {
            rightLeg.xRot = leftLeg.xRot = rad(-80);
            rightLeg.y -= 1;
            leftLeg.y -= 1;
        } else {
            rightLeg.xRot = Mth.cos(walk * 0.6662F) * 1.4F * speed;
            leftLeg.xRot = Mth.cos(walk * 0.6662F + Mth.PI) * 1.4F * speed;
        }
        Anim now = anims.get(e.act.file());
        for (Anim a : anims.values()) for (String p : a.hidden) parts.get(p).visible = now == null || !now.hidden.contains(p);
        AnimationUtils.bobArms(right, left, age); // breathing
        float in = Mth.clamp((e.tickCount + partial - e.began) / FADE, 0, 1);
        in = in * in * (3 - 2 * in);
        add(e.before, e.tickCount + partial - e.beganBefore, 1 - in, e.sits());
        add(e.act, e.tickCount + partial - e.began, in, e.sits());
    }

    /** eases every animation in and out, so the arms never jump */
    private void add(Person.Act act, float ticks, float how, boolean sits) {
        Anim a = anims.get(act.file());
        if (a == null || how <= 0) return;
        float time = a.loop ? ticks / 20 % a.length : Math.min(ticks / 20, a.length);
        a.parts.forEach((name, move) -> {
            if (sits && name.endsWith("_leg")) return; // the chair decides that
            ModelPart p = parts.get(name);
            p.xRot += rad(at(move.turn, time, 0)) * how;
            p.yRot += rad(at(move.turn, time, 1)) * how;
            p.zRot += rad(at(move.turn, time, 2)) * how;
            p.x += at(move.shift, time, 0) * how;
            p.y += at(move.shift, time, 1) * how;
            p.z += at(move.shift, time, 2) * how;
        });
    }

    @Override
    public void translateToHand(HumanoidArm arm, PoseStack pose) {
        root.translateAndRotate(pose);
        for (ModelPart p : arms.get(arm == HumanoidArm.RIGHT ? "right_arm" : "left_arm")) p.translateAndRotate(pose);
    }
}
