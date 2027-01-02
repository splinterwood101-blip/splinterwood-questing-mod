package com.splinterwood.questing.world;

import com.mojang.serialization.MapCodec;
import com.splinterwood.questing.SplinterwoodQuesting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.TemplateStructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Optional;

/** the adventuring guild's hall, out in the world on flat ground */
public final class GuildHall extends Structure {
    public static final MapCodec<GuildHall> CODEC = simpleCodec(GuildHall::new);
    public static final ResourceKey<Structure> KEY = ResourceKey.create(Registries.STRUCTURE, SplinterwoodQuesting.id("guild_hall"));
    public static final ResourceLocation TEMPLATE = SplinterwoodQuesting.id("guild_hall");

    private static final DeferredRegister<StructureType<?>> TYPES = DeferredRegister.create(Registries.STRUCTURE_TYPE, SplinterwoodQuesting.ID);
    private static final DeferredRegister<StructurePieceType> PIECES = DeferredRegister.create(Registries.STRUCTURE_PIECE, SplinterwoodQuesting.ID);
    public static final DeferredHolder<StructureType<?>, StructureType<GuildHall>> TYPE = TYPES.register("guild_hall", () -> () -> CODEC);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> PIECE = PIECES.register("guild_hall", () -> Piece::new);
    public static void register(IEventBus bus) { TYPES.register(bus); PIECES.register(bus); }

    /** blocks on each side, and how much the ground under it may go up and down */
    private static final int SIZE = 40, UNEVEN = 6, DEEPEST = 12;

    public GuildHall(StructureSettings settings) { super(settings); }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext c) {
        int x = c.chunkPos().getMinBlockX(), z = c.chunkPos().getMinBlockZ(), low = Integer.MAX_VALUE, high = Integer.MIN_VALUE, all = 0, n = 0;
        // a few spots first, and more only if those look good
        for (int step : new int[] {SIZE / 2, SIZE / 4}) for (int dx = 0; dx <= SIZE; dx += step) for (int dz = 0; dz <= SIZE; dz += step) {
            int h = c.chunkGenerator().getFirstFreeHeight(x + dx, z + dz, Heightmap.Types.WORLD_SURFACE_WG, c.heightAccessor(), c.randomState());
            if (h <= c.chunkGenerator().getSeaLevel()) return Optional.empty(); // water, or right at the edge of it
            low = Math.min(low, h);
            high = Math.max(high, h);
            if (high - low > UNEVEN) return Optional.empty();
            all += h;
            n++;
        }
        BlockPos at = new BlockPos(x, Math.round(all / (float) n), z);
        return Optional.of(new GenerationStub(at, b -> b.addPiece(new Piece(c.structureTemplateManager(), at))));
    }

    @Override public StructureType<?> type() { return TYPE.get(); }

    public static final class Piece extends TemplateStructurePiece {
        Piece(StructureTemplateManager templates, BlockPos at) { super(PIECE.get(), 0, templates, TEMPLATE, TEMPLATE.toString(), settings(), at); }
        Piece(StructurePieceSerializationContext c, CompoundTag tag) { super(PIECE.get(), tag, c.structureTemplateManager(), name -> settings()); }

        /** everything stays just like it was built; blocks that hang on others aren't checked while it's half there */
        private static StructurePlaceSettings settings() { return new StructurePlaceSettings().setKnownShape(true); }

        @Override
        public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random, BoundingBox chunk, ChunkPos pos, BlockPos center) {
            super.postProcess(level, structures, generator, random, chunk, pos, center);
            BoundingBox all = getBoundingBox();
            BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
            for (int x = Math.max(all.minX(), chunk.minX()); x <= Math.min(all.maxX(), chunk.maxX()); x++) for (int z = Math.max(all.minZ(), chunk.minZ()); z <= Math.min(all.maxZ(), chunk.maxZ()); z++) {
                boolean floor = !level.getBlockState(p.set(x, all.minY(), z)).isAir();
                p.move(0, -1, 0);
                if (!floor) { // where a hill was cut off, grass again
                    if (level.getBlockState(p).is(Blocks.DIRT)) level.setBlock(p, Blocks.GRASS_BLOCK.defaultBlockState(), 2);
                    continue;
                }
                // and no floor hanging in the air
                for (int i = 0; i < DEEPEST; i++, p.move(0, -1, 0)) {
                    BlockState s = level.getBlockState(p);
                    if (!s.isAir() && !s.canBeReplaced() && !s.is(BlockTags.LEAVES)) break;
                    level.setBlock(p, Blocks.STONE_BRICKS.defaultBlockState(), 2);
                }
            }
        }

        @Override protected void handleDataMarker(String name, BlockPos pos, ServerLevelAccessor level, RandomSource random, BoundingBox box) {}
    }
}
