package com.splinterwood.questing.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.splinterwood.questing.SplinterwoodQuesting;
import com.splinterwood.questing.character.ClassArmorItem;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;

import java.io.Reader;
import java.util.HashMap;
import java.util.Map;

/** the shapes of worn armor, one model for each piece */
final class ArmorModels {
    private static final String[] PARTS = {"head", "hat", "body", "right_arm", "left_arm", "right_leg", "left_leg"};
    private static final float[][] PIVOTS = {{0, 0}, {0, 0}, {0, 0}, {-5, 2}, {5, 2}, {-1.9F, 12}, {1.9F, 12}};
    private static final Map<String, HumanoidModel<LivingEntity>> MODELS = new HashMap<>();

    /** Minecraft copies the wearer's pose onto whatever model this returns */
    static final IClientItemExtensions WORN = new IClientItemExtensions() {
        @Override
        public HumanoidModel<?> getHumanoidArmorModel(LivingEntity wearer, ItemStack stack, EquipmentSlot slot, HumanoidModel<?> normal) {
            return stack.getItem() instanceof ClassArmorItem a ? MODELS.getOrDefault(a.set + "/" + a.getType().getName(), (HumanoidModel<LivingEntity>) (Object) normal) : normal;
        }
    };

    static void load(ResourceManager manager) {
        MODELS.clear();
        manager.listResources("armor", id -> id.getNamespace().equals(SplinterwoodQuesting.ID) && id.getPath().endsWith(".json")).forEach((id, file) -> {
            try (Reader in = file.openAsReader()) {
                JsonObject all = JsonParser.parseReader(in).getAsJsonObject();
                JsonArray size = all.getAsJsonArray("texture_size");
                String set = id.getPath().substring("armor/".length(), id.getPath().length() - ".json".length());
                all.getAsJsonObject("pieces").entrySet().forEach(piece -> MODELS.put(set + "/" + piece.getKey(),
                        model(piece.getValue().getAsJsonObject(), size.get(0).getAsInt(), size.get(1).getAsInt())));
            } catch (Exception e) {
                throw new RuntimeException("Can't read the armor " + id, e);
            }
        });
    }

    private static HumanoidModel<LivingEntity> model(JsonObject parts, int width, int height) {
        MeshDefinition mesh = new MeshDefinition();
        for (int i = 0; i < PARTS.length; i++) {
            CubeListBuilder cubes = CubeListBuilder.create();
            if (parts.has(PARTS[i])) for (JsonElement e : parts.getAsJsonArray(PARTS[i])) {
                JsonObject c = e.getAsJsonObject();
                float[] at = numbers(c, "at"), size = numbers(c, "size"), uv = numbers(c, "uv");
                cubes.texOffs((int) uv[0], (int) uv[1]).mirror(c.get("mirror").getAsBoolean())
                        .addBox(at[0], at[1], at[2], size[0], size[1], size[2], new CubeDeformation(c.get("grow").getAsFloat()));
            }
            mesh.getRoot().addOrReplaceChild(PARTS[i], cubes, PartPose.offset(PIVOTS[i][0], PIVOTS[i][1], 0));
        }
        return new HumanoidModel<>(LayerDefinition.create(mesh, width, height).bakeRoot());
    }

    private static float[] numbers(JsonObject from, String key) {
        JsonArray a = from.getAsJsonArray(key);
        float[] f = new float[a.size()];
        for (int i = 0; i < f.length; i++) f[i] = a.get(i).getAsFloat();
        return f;
    }

    private ArmorModels() {}
}
