package com.splinterwood.questing.combat;

import com.splinterwood.questing.SplinterwoodQuesting;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** stunned: can't walk, and its hits do nothing (see ShieldCombat) */
public class StaggeredEffect extends MobEffect {
    public StaggeredEffect() {
        super(MobEffectCategory.HARMFUL, 0xF2D45C);
        addAttributeModifier(Attributes.MOVEMENT_SPEED, SplinterwoodQuesting.id("staggered"), -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    }
}
