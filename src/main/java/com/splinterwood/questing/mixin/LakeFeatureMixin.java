package com.splinterwood.questing.mixin;

import com.splinterwood.questing.world.GuildHall;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.LakeFeature;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** no lava lake in the dining room */
@Mixin(LakeFeature.class)
abstract class LakeFeatureMixin {
    @Inject(method = "place", at = @At("HEAD"), cancellable = true)
    private void splinterwood_questing$notInTheHall(FeaturePlaceContext<LakeFeature.Configuration> context, CallbackInfoReturnable<Boolean> cir) {
        if (!(context.level() instanceof WorldGenRegion region)) return;
        StructureManager structures = region.getLevel().structureManager().forWorldGenRegion(region);
        BlockPos at = context.origin();
        for (int x = -10; x <= 10; x += 20) for (int z = -10; z <= 10; z += 20) {
            ChunkPos c = new ChunkPos(at.offset(x, 0, z));
            if (!region.hasChunk(c.x, c.z)) continue;
            for (var start : structures.startsForStructure(c, s -> s instanceof GuildHall)) {
                if (start.getBoundingBox().inflatedBy(12).isInside(at)) { cir.setReturnValue(false); return; }
            }
        }
    }
}
