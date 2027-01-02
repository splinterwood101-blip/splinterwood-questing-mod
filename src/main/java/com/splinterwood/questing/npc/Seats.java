package com.splinterwood.questing.npc;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import com.splinterwood.questing.SplinterwoodQuesting;

/** finds places to sit, including the chairs and benches other mods add */
public final class Seats {
    /** add any block here that should count as a seat */
    static final TagKey<Block> SEATS = TagKey.create(Registries.BLOCK, SplinterwoodQuesting.id("seats"));

    /** where the sitter's seat touches, and which way they face */
    public record Seat(BlockPos pos, Vec3 top, float yaw) {}

    /** null if nobody can sit there */
    public static Seat at(BlockGetter level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        if (s.isAir()) return null;
        boolean stairs = s.getBlock() instanceof StairBlock;
        if (!(stairs ? s.is(BlockTags.WOODEN_STAIRS) && chair(level, pos, s) : s.is(SEATS) || named(s, "chair", "bench", "stool", "couch", "sofa"))) return null;
        if (named(s, "workbench", "toadstool")) return null;
        if (!level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty()) return null;
        Direction face = face(level, pos, s, stairs);
        // on stairs you sit on the low half
        double x = 0.5 + (stairs ? face.getStepX() * 0.2 : 0), z = 0.5 + (stairs ? face.getStepZ() * 0.2 : 0), top = 0;
        VoxelShape shape = s.getCollisionShape(level, pos);
        if (shape.isEmpty()) shape = s.getShape(level, pos);
        for (AABB b : shape.toAabbs()) if (b.minX <= x && x <= b.maxX && b.minZ <= z && z <= b.maxZ) top = Math.max(top, b.maxY);
        if (top < 0.1 || top > 0.9) top = 0.5;
        return new Seat(pos.immutable(), new Vec3(pos.getX() + x, pos.getY() + top, pos.getZ() + z), face.toYRot());
    }

    /** a single stair block, not part of a staircase */
    private static boolean chair(BlockGetter level, BlockPos pos, BlockState s) {
        if (s.getValue(StairBlock.HALF) != Half.BOTTOM) return false;
        Direction up = s.getValue(StairBlock.FACING);
        return !(level.getBlockState(pos.relative(up).above()).getBlock() instanceof StairBlock) && !(level.getBlockState(pos.relative(up.getOpposite()).below()).getBlock() instanceof StairBlock)
                && level.getBlockState(pos.relative(up.getOpposite())).getCollisionShape(level, pos.relative(up.getOpposite())).isEmpty() | table(level, pos.relative(up.getOpposite()));
    }

    /** toward the table or bar if there is one */
    private static Direction face(BlockGetter level, BlockPos pos, BlockState s, boolean stairs) {
        Direction d = s.hasProperty(BlockStateProperties.HORIZONTAL_FACING) ? s.getValue(BlockStateProperties.HORIZONTAL_FACING) : Direction.NORTH;
        if (stairs) return d.getOpposite();
        for (Direction way : new Direction[] {d, d.getOpposite(), d.getClockWise(), d.getCounterClockWise()}) if (table(level, pos.relative(way))) return way;
        return d;
    }

    /** things polite people don't climb on */
    static boolean furniture(BlockState s) { return named(s, "table", "counter", "desk", "chair", "bench", "stool", "couch", "sofa", "drawer", "cupboard", "coin_pile"); }

    private static boolean table(BlockGetter level, BlockPos pos) { return named(level.getBlockState(pos), "table", "counter", "desk"); }

    private static boolean named(BlockState s, String... words) {
        String id = BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath();
        for (String w : words) if (id.contains(w)) return true;
        return false;
    }

    private Seats() {}
}
