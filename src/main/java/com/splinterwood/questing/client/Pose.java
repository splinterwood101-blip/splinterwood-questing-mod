package com.splinterwood.questing.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.logging.LogUtils;
import com.splinterwood.questing.SplinterwoodQuesting;
import net.minecraft.server.packs.resources.ResourceManager;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.io.Reader;
import java.util.HashMap;
import java.util.Map;

/** where something is at one moment (pixels) and how it's turned; made by tools/export_animations.py */
record Pose(Vector3f at, Quaternionf turn) {
    static final Pose NONE = new Pose(new Vector3f(), new Quaternionf());

    Pose toward(Pose b, float f) {
        return f <= 0 ? this : f >= 1 ? b : new Pose(new Vector3f(at).lerp(b.at, f), new Quaternionf(turn).slerp(b.turn, f));
    }

    /** ease out of an old pose: f runs from 0 to 1 */
    static Pose ease(Pose from, Pose to, float f) {
        return from == null || f >= 1 ? to : from.toward(to, f * f * (3 - 2 * f));
    }

    /** as a wrist: moves the sword inside the hand, while drawing in the arm's own (upside-down) space */
    void moveSword(PoseStack pose) {
        pose.translate(-at.x / 16, -at.y / 16, at.z / 16);
        pose.mulPose(new Quaternionf(-turn.x, -turn.y, turn.z, turn.w));
    }

    /** one animation: a list of poses for each part it moves */
    record Anim(boolean loop, float rate, Map<String, Pose[]> parts) {
        float ticks() { return (parts.values().iterator().next().length - 1) / rate * 20; }

        Pose at(String part, float ticks) {
            Pose[] p = parts.get(part);
            if (p == null) return NONE;
            float f = Math.max(0, ticks) / 20 * rate, end = p.length - 1;
            f = loop ? f % end : Math.min(f, end);
            int i = Math.min((int) f, p.length - 2);
            return p[i].toward(p[i + 1], f - i);
        }
    }

    static Map<String, Anim> load(ResourceManager manager, String file) {
        Map<String, Anim> out = new HashMap<>();
        try (Reader r = manager.getResourceOrThrow(SplinterwoodQuesting.id("fighter/" + file + ".json")).openAsReader()) {
            JsonObject o = JsonParser.parseReader(r).getAsJsonObject();
            float rate = o.get("frames_per_second").getAsFloat();
            for (var e : o.getAsJsonObject("animations").entrySet()) {
                Map<String, Pose[]> parts = new HashMap<>();
                boolean loop = false;
                for (var part : e.getValue().getAsJsonObject().entrySet()) {
                    if (part.getValue().isJsonArray()) parts.put(part.getKey(), poses(part.getValue().getAsJsonArray()));
                    else loop = part.getValue().getAsBoolean();
                }
                out.put(e.getKey(), new Anim(loop, rate, parts));
            }
        } catch (Exception e) {
            LogUtils.getLogger().error("Couldn't load the fighter animations: {}", file, e);
        }
        return out;
    }

    private static Pose[] poses(JsonArray a) {
        Pose[] out = new Pose[a.size()];
        for (int i = 0; i < out.length; i++) {
            JsonArray f = a.get(i).getAsJsonArray();
            float[] v = new float[7];
            for (int n = 0; n < 7; n++) v[n] = f.get(n).getAsFloat();
            out[i] = new Pose(new Vector3f(v[0], v[1], v[2]), new Quaternionf(v[3], v[4], v[5], v[6]).normalize());
        }
        return out;
    }
}
