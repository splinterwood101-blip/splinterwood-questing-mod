package com.splinterwood.questing.mixin;

import com.splinterwood.questing.world.Halls;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.FireBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** a guild hall can't burn down: fire next to it goes out */
@Mixin(FireBlock.class)
abstract class FireBlockMixin {
    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void splinterwood_questing$notTheHall(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo ci) {
        boolean hall = Halls.inside(level, pos);
        for (Direction d : Direction.values()) hall |= Halls.inside(level, pos.relative(d, 2));
        if (!hall) return;
        level.removeBlock(pos, false);
        ci.cancel();
    }
}
