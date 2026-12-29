package com.splinterwood.questing.character;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.splinterwood.questing.SplinterwoodQuesting;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** luck: a small chance of one more of something from monsters, ores and chests */
public final class ExtraLoot extends LootModifier {
    public static final MapCodec<ExtraLoot> CODEC = RecordCodecBuilder.mapCodec(i -> codecStart(i).apply(i, ExtraLoot::new));
    public static final DeferredRegister<MapCodec<? extends IGlobalLootModifier>> TYPES = DeferredRegister.create(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, SplinterwoodQuesting.ID);
    static { TYPES.register("extra_loot", () -> CODEC); }

    public ExtraLoot(LootItemCondition[] conditions) { super(conditions); }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext context) {
        String table = context.getQueriedLootTableId().getPath();
        Entity who = context.getParamOrNull(LootContextParams.THIS_ENTITY);
        if (table.startsWith("entities/")) who = context.getParamOrNull(LootContextParams.LAST_DAMAGE_PLAYER);
        else if (table.startsWith("blocks/")) {
            BlockState ore = context.getParamOrNull(LootContextParams.BLOCK_STATE);
            // not when the ore block itself drops: it could be placed and mined again forever
            if (ore == null || !ore.is(Tags.Blocks.ORES) || loot.stream().anyMatch(s -> s.is(ore.getBlock().asItem()))) return loot;
        } else if (!table.startsWith("chests/")) return loot;
        if (loot.isEmpty() || !(who instanceof ServerPlayer p)) return loot;
        CharacterData c = CharacterData.of(p);
        double chance = StatEffects.extraLoot(c) + (table.startsWith("entities/") ? c.perk(Perk.SPOILS) / 100.0 : 0);
        if (context.getRandom().nextDouble() >= chance) return loot;
        loot.add(loot.get(context.getRandom().nextInt(loot.size())).copyWithCount(1));
        return loot;
    }

    @Override public MapCodec<? extends IGlobalLootModifier> codec() { return CODEC; }
}
