package com.splinterwood.questing.character;

import com.splinterwood.questing.SplinterwoodQuesting;
import com.splinterwood.questing.combat.ThrownWeapon;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;

import java.util.Set;

/** what each point does, all in one place. "over" is how far a stat is above (or below) 5, an ordinary person. */
@EventBusSubscriber(modid = SplinterwoodQuesting.ID)
public final class StatEffects {
    private static final TagKey<Item> HEAVY = tag("strength_weapons"), QUICK = tag("dexterity_weapons"), EITHER = tag("strength_or_dexterity_weapons");
    private static TagKey<Item> tag(String name) { return TagKey.create(Registries.ITEM, SplinterwoodQuesting.id(name)); }
    private static final Set<Holder<MobEffect>> MENTAL = Set.of(MobEffects.BLINDNESS, MobEffects.DARKNESS, MobEffects.CONFUSION, MobEffects.WEAKNESS, MobEffects.DIG_SLOWDOWN);

    private static int over(CharacterData c, Stat s) { return c.stat(s) - Stat.AVERAGE; }

    // ---- body ----
    /** half hearts */
    public static double health(CharacterData c) { return Math.max(-10, over(c, Stat.HEALTH)) + c.perk(Perk.TOUGH) * 2; }
    public static double armor(CharacterData c) { return Math.max(0, over(c, Stat.DEFENSE) * 0.4); }
    public static double speed(CharacterData c) { return Mth.clamp(over(c, Stat.SPEED) * 0.01, -0.1, 0.3); }
    public static float maxStamina(CharacterData c) { return Math.max(40, 100 + over(c, Stat.ENDURANCE) * 8); }
    /** per second */
    public static float staminaBack(CharacterData c) { return Math.max(8, 18 + over(c, Stat.ENDURANCE) * 0.6F); }
    /** how much shorter bad effects get */
    public static double resist(CharacterData c, Stat s) { return Mth.clamp(over(c, s) * 0.02, 0, 0.8); }
    public static double breath(CharacterData c) { return Math.max(0, over(c, Stat.STATUS_IMMUNITY) * 0.1); }
    public static float maxMana(CharacterData c) { return Math.max(20, 100 + over(c, Stat.MIND) * 10); }

    // ---- attack ----
    public static double anyDamage(CharacterData c) { return over(c, Stat.STRENGTH) * 0.01; }
    public static double weaponDamage(CharacterData c, Stat s) { return over(c, s) * 0.03; }
    public static double attackSpeed(CharacterData c) { return Mth.clamp(over(c, Stat.DEXTERITY) * 0.005, -0.05, 0.25); }
    /** the chance of one extra item from monsters, ores and chests */
    public static double extraLoot(CharacterData c) { return Math.max(0, over(c, Stat.LUCK) * 0.01); }

    // ---- skill ----
    /** how much less villagers ask (below 0: more) */
    public static double discount(CharacterData c) { return Mth.clamp(over(c, Stat.CHARISMA) * 0.01, -0.05, 0.4) + c.perk(Perk.HAGGLER) / 100.0; }
    /** how much longer bad effects from you last on others */
    public static double lasting(CharacterData c) { return Mth.clamp(over(c, Stat.ALCHEMY) * 0.03, -0.12, 1.35); }

    /** the damage a weapon does in this character's hands (1 = normal) */
    public static double damage(CharacterData c, ItemStack weapon) {
        double more = anyDamage(c), heavy = weaponDamage(c, Stat.STRENGTH), quick = weaponDamage(c, Stat.DEXTERITY);
        if (weapon.is(EITHER)) more += Math.max(heavy, quick);
        else if (weapon.is(HEAVY)) more += heavy;
        else if (weapon.is(QUICK)) more += quick;
        return Math.max(0.5, 1 + more);
    }

    static void apply(ServerPlayer p) {
        CharacterData c = CharacterData.of(p);
        set(p, Attributes.MAX_HEALTH, "health", health(c), AttributeModifier.Operation.ADD_VALUE);
        set(p, Attributes.ARMOR, "defense", armor(c), AttributeModifier.Operation.ADD_VALUE);
        set(p, Attributes.MOVEMENT_SPEED, "speed", speed(c), AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        set(p, Attributes.OXYGEN_BONUS, "breath", breath(c), AttributeModifier.Operation.ADD_VALUE);
        set(p, Attributes.ATTACK_SPEED, "dexterity", attackSpeed(c), AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        if (p.getHealth() > p.getMaxHealth()) p.setHealth(p.getMaxHealth());
    }

    private static void set(ServerPlayer p, Holder<Attribute> attribute, String name, double amount, AttributeModifier.Operation how) {
        AttributeInstance a = p.getAttribute(attribute);
        if (a == null) return;
        a.removeModifier(SplinterwoodQuesting.id("stat_" + name));
        // saved with the player, so extra hearts are still full after rejoining
        if (amount != 0) a.addPermanentModifier(new AttributeModifier(SplinterwoodQuesting.id("stat_" + name), amount, how));
    }

    @SubscribeEvent
    public static void onDamage(LivingIncomingDamageEvent e) {
        DamageSource source = e.getSource();
        if (!(source.getEntity() instanceof ServerPlayer p) || !weaponBlow(source)) return;
        CharacterData c = CharacterData.of(p);
        if (c.chosen()) e.setAmount((float) (e.getAmount() * damage(c, weapon(p, source))));
    }

    /** struck with a weapon in hand, or one that was thrown */
    static boolean weaponBlow(DamageSource source) { return source.isDirect() || source.getDirectEntity() instanceof ThrownTrident || source.getDirectEntity() instanceof ThrownWeapon; }

    static ItemStack weapon(ServerPlayer p, DamageSource source) {
        ItemStack w = source.getWeaponItem();
        return w == null || w.isEmpty() ? p.getMainHandItem() : w;
    }

    /** alchemy: poison, slowness and the like last longer on whoever you use them on */
    @SubscribeEvent
    public static void onGiven(MobEffectEvent.Added e) {
        var effect = e.getEffectInstance();
        if (effect == null || e.getEntity() == e.getEffectSource() || !(e.getEffectSource() instanceof ServerPlayer p) || effect.isInfiniteDuration() || effect.getEffect().value().getCategory() != MobEffectCategory.HARMFUL) return;
        CharacterData c = CharacterData.of(p);
        if (c.chosen()) effect.duration = Math.max(1, (int) Math.round(effect.duration * (1 + lasting(c))));
    }

    /** status immunity and willpower make bad effects end sooner */
    @SubscribeEvent
    public static void onEffect(MobEffectEvent.Added e) {
        var effect = e.getEffectInstance();
        if (effect == null || !(e.getEntity() instanceof ServerPlayer p) || effect.isInfiniteDuration() || effect.getEffect().value().getCategory() != MobEffectCategory.HARMFUL) return;
        double less = resist(CharacterData.of(p), MENTAL.contains(effect.getEffect()) ? Stat.WILLPOWER : Stat.STATUS_IMMUNITY);
        if (less > 0) effect.duration = Math.max(1, (int) (effect.duration * (1 - less)));
    }

    private StatEffects() {}
}
