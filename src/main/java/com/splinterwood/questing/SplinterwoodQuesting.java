package com.splinterwood.questing;

import com.splinterwood.questing.character.CharacterData;
import com.splinterwood.questing.character.ClassArmorItem;
import com.splinterwood.questing.character.ExtraLoot;
import com.splinterwood.questing.combat.FighterTridentItem;
import com.splinterwood.questing.combat.PoleWeaponItem;
import com.splinterwood.questing.combat.ShortShieldItem;
import com.splinterwood.questing.combat.StaggeredEffect;
import com.splinterwood.questing.combat.ThrownWeapon;
import com.splinterwood.questing.combat.WeaponKind;
import com.splinterwood.questing.jobs.JobBoardBlock;
import com.splinterwood.questing.money.CoinItem;
import com.splinterwood.questing.money.CoinPileBlock;
import com.splinterwood.questing.money.Currency;
import com.splinterwood.questing.net.Packets;
import com.splinterwood.questing.npc.GuildMember;
import com.splinterwood.questing.npc.Barkeep;
import com.splinterwood.questing.npc.Golly;
import com.splinterwood.questing.npc.GuildMaster;
import com.splinterwood.questing.npc.Person;
import com.splinterwood.questing.npc.Receptionist;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.Tiers;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Mod(SplinterwoodQuesting.ID)
public final class SplinterwoodQuesting {
    public static final String ID = "splinterwood_questing";

    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ID);
    public static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, ID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ID);

    public static final DeferredItem<ShortShieldItem> SHORT_SHIELD = ITEMS.registerItem("short_shield", ShortShieldItem::new, new Item.Properties().durability(250));
    /** spears hit a little softer than swords, because they reach further */
    private static DeferredItem<PoleWeaponItem> spear(String material, Tier tier) {
        return ITEMS.registerItem(material + "_spear", p -> new PoleWeaponItem(tier, WeaponKind.SPEAR, 2, -2.4F, 1, p), new Item.Properties());
    }
    private static DeferredItem<FighterTridentItem> trident(String material, Tier tier) {
        return ITEMS.registerItem(material + "_trident", p -> new FighterTridentItem(tier, p), new Item.Properties());
    }
    public static final DeferredItem<PoleWeaponItem> WOODEN_SPEAR = spear("wooden", Tiers.WOOD), STONE_SPEAR = spear("stone", Tiers.STONE),
            IRON_SPEAR = spear("iron", Tiers.IRON), GOLDEN_SPEAR = spear("golden", Tiers.GOLD), DIAMOND_SPEAR = spear("diamond", Tiers.DIAMOND);
    public static final DeferredItem<FighterTridentItem> WOODEN_TRIDENT = trident("wooden", Tiers.WOOD), STONE_TRIDENT = trident("stone", Tiers.STONE),
            IRON_TRIDENT = trident("iron", Tiers.IRON), GOLDEN_TRIDENT = trident("golden", Tiers.GOLD), DIAMOND_TRIDENT = trident("diamond", Tiers.DIAMOND);

    /** slow and heavy: hits harder than a sword, about three quarters as often */
    private static DeferredItem<PoleWeaponItem> mace(String material, Tier tier) {
        return ITEMS.registerItem(material + "_mace", p -> new PoleWeaponItem(tier, WeaponKind.MACE, 4, -2.8F, 1, p), new Item.Properties());
    }
    public static final DeferredItem<PoleWeaponItem> WOODEN_MACE = mace("wooden", Tiers.WOOD), STONE_MACE = mace("stone", Tiers.STONE),
            IRON_MACE = mace("iron", Tiers.IRON), GOLDEN_MACE = mace("golden", Tiers.GOLD), DIAMOND_MACE = mace("diamond", Tiers.DIAMOND);

    public static final DeferredRegister<ArmorMaterial> ARMOR = DeferredRegister.create(Registries.ARMOR_MATERIAL, ID);
    /** between leather and iron: 10 armor for the whole set (leather 7, iron 15) */
    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> ROOKIE_FIGHTER = ARMOR.register("rookie_fighter", () -> new ArmorMaterial(
            Map.of(ArmorItem.Type.HELMET, 2, ArmorItem.Type.CHESTPLATE, 4, ArmorItem.Type.LEGGINGS, 3, ArmorItem.Type.BOOTS, 1, ArmorItem.Type.BODY, 4),
            12, SoundEvents.ARMOR_EQUIP_LEATHER, () -> Ingredient.of(Items.LEATHER, Items.IRON_INGOT), List.of(new ArmorMaterial.Layer(id("rookie_fighter"))), 0, 0));
    private static DeferredItem<ClassArmorItem> rookie(ArmorItem.Type type) {
        return ITEMS.registerItem("rookie_fighter_" + type.getName(), p -> new ClassArmorItem("rookie_fighter", ROOKIE_FIGHTER, type, 12, p), new Item.Properties());
    }
    public static final DeferredItem<ClassArmorItem> ROOKIE_HELMET = rookie(ArmorItem.Type.HELMET), ROOKIE_CHESTPLATE = rookie(ArmorItem.Type.CHESTPLATE),
            ROOKIE_LEGGINGS = rookie(ArmorItem.Type.LEGGINGS), ROOKIE_BOOTS = rookie(ArmorItem.Type.BOOTS);

    /** every dimension's coins */
    public static final Map<Currency, Map<Currency.Coin, DeferredItem<CoinItem>>> COINS = new EnumMap<>(Currency.class);
    static {
        for (Currency c : Currency.values()) for (Currency.Coin coin : Currency.Coin.values())
            COINS.computeIfAbsent(c, k -> new EnumMap<>(Currency.Coin.class)).put(coin, ITEMS.registerItem(c.getSerializedName() + "_" + coin.id() + "_coin", p -> new CoinItem(c, coin, p), new Item.Properties()));
    }

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ID);
    /** a pile for every coin. They have no item of their own: you make one with the coins. */
    public static final Map<Currency, Map<Currency.Coin, DeferredBlock<CoinPileBlock>>> PILES = new EnumMap<>(Currency.class);
    static {
        for (Currency c : Currency.values()) for (Currency.Coin coin : Currency.Coin.values())
            PILES.computeIfAbsent(c, k -> new EnumMap<>(Currency.Coin.class)).put(coin, BLOCKS.registerBlock(c.getSerializedName() + "_" + coin.id() + "_coin_pile", p -> new CoinPileBlock(c, coin, p),
                    BlockBehaviour.Properties.of().strength(0.3F).sound(SoundType.CHAIN).noOcclusion().pushReaction(PushReaction.DESTROY)));
    }

    public static final DeferredBlock<JobBoardBlock> JOB_BOARD = BLOCKS.registerBlock("job_board", JobBoardBlock::new, BlockBehaviour.Properties.of().strength(2).sound(SoundType.WOOD).noOcclusion());
    public static final DeferredItem<BlockItem> JOB_BOARD_ITEM = ITEMS.registerSimpleBlockItem(JOB_BOARD);
    /** what you carry on a delivery; it remembers which job it belongs to */
    public static final DeferredItem<Item> PACKAGE = ITEMS.registerSimpleItem("package", new Item.Properties().stacksTo(1));

    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, ID);
    public static final DeferredHolder<EntityType<?>, EntityType<ThrownWeapon>> THROWN_TRIDENT = ENTITIES.register("thrown_trident", () -> EntityType.Builder
            .<ThrownWeapon>of(ThrownWeapon::new, MobCategory.MISC).sized(0.5F, 0.5F).eyeHeight(0.13F).clientTrackingRange(4).updateInterval(20).build("thrown_trident"));
    public static final DeferredHolder<EntityType<?>, EntityType<GuildMember>> GUILD_MEMBER = ENTITIES.register("guild_member", () -> EntityType.Builder
            .<GuildMember>of(GuildMember::new, MobCategory.MISC).sized(0.6F, 1.8F).eyeHeight(1.62F).clientTrackingRange(10).build("guild_member"));
    public static final DeferredHolder<EntityType<?>, EntityType<Receptionist>> RECEPTIONIST = ENTITIES.register("receptionist", () -> EntityType.Builder
            .<Receptionist>of(Receptionist::new, MobCategory.MISC).sized(0.6F, 1.8F).eyeHeight(1.62F).clientTrackingRange(10).build("receptionist"));
    private static <T extends Person> DeferredHolder<EntityType<?>, EntityType<T>> person(String id, EntityType.EntityFactory<T> make) {
        return ENTITIES.register(id, () -> EntityType.Builder.of(make, MobCategory.MISC).sized(0.6F, 1.8F).eyeHeight(1.62F).clientTrackingRange(10).build(id));
    }
    public static final DeferredHolder<EntityType<?>, EntityType<Barkeep>> BARKEEP = person("barkeep", Barkeep::new);
    public static final DeferredHolder<EntityType<?>, EntityType<Golly>> GOLLY = person("golly", Golly::new);
    public static final DeferredHolder<EntityType<?>, EntityType<GuildMaster>> GUILD_MASTER = person("guild_master", GuildMaster::new);
    public static final DeferredItem<DeferredSpawnEggItem> GUILD_MEMBER_EGG = ITEMS.registerItem("guild_member_spawn_egg", p -> new DeferredSpawnEggItem(GUILD_MEMBER, 0x666666, 0x008AFF, p), new Item.Properties()),
            RECEPTIONIST_EGG = ITEMS.registerItem("receptionist_spawn_egg", p -> new DeferredSpawnEggItem(RECEPTIONIST, 0xF01010, 0xF4F014, p), new Item.Properties()),
            BARKEEP_EGG = ITEMS.registerItem("barkeep_spawn_egg", p -> new DeferredSpawnEggItem(BARKEEP, 0x4C6B3C, 0xC4622D, p), new Item.Properties()),
            GOLLY_EGG = ITEMS.registerItem("golly_spawn_egg", p -> new DeferredSpawnEggItem(GOLLY, 0x26242B, 0x7FE04A, p), new Item.Properties()),
            GUILD_MASTER_EGG = ITEMS.registerItem("guild_master_spawn_egg", p -> new DeferredSpawnEggItem(GUILD_MASTER, 0x6E0F0F, 0xF0F014, p), new Item.Properties());

    public static final DeferredHolder<MobEffect, StaggeredEffect> STAGGERED = EFFECTS.register("staggered", StaggeredEffect::new);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup." + ID))
            .icon(() -> SHORT_SHIELD.get().getDefaultInstance())
            .displayItems((params, out) -> ITEMS.getEntries().forEach(i -> { if (i != PACKAGE) out.accept(i.get()); }))
            .build());

    public SplinterwoodQuesting(IEventBus bus) {
        ARMOR.register(bus);
        BLOCKS.register(bus);
        ITEMS.register(bus);
        EFFECTS.register(bus);
        ENTITIES.register(bus);
        TABS.register(bus);
        com.splinterwood.questing.world.GuildHall.register(bus);
        CharacterData.TYPES.register(bus);
        ExtraLoot.TYPES.register(bus);
        bus.addListener(Packets::register);
        bus.addListener((EntityAttributeCreationEvent e) -> { e.put(GUILD_MEMBER.get(), GuildMember.attributes().build()); List.of(RECEPTIONIST, BARKEEP, GOLLY, GUILD_MASTER).forEach(t -> e.put(t.get(), Person.attributes().build())); });
    }

    public static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(ID, path); }
}
