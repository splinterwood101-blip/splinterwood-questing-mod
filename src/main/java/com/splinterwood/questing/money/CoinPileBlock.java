package com.splinterwood.questing.money;

import com.mojang.serialization.MapCodec;
import com.splinterwood.questing.SplinterwoodQuesting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;

/** a heap of one kind of coin. It looks the same however many are in it. */
public class CoinPileBlock extends Block {
    public static final int MOST = 64;
    public static final IntegerProperty COINS = IntegerProperty.create("coins", 1, MOST);
    private static final VoxelShape SHAPE = box(1, 0, 1, 15, 4, 15);

    public final Currency currency;
    public final Currency.Coin coin;

    public CoinPileBlock(Currency currency, Currency.Coin coin, Properties p) {
        super(p);
        this.currency = currency;
        this.coin = coin;
        registerDefaultState(defaultBlockState().setValue(COINS, MOST));
    }

    private Item item() { return SplinterwoodQuesting.COINS.get(currency).get(coin).get(); }
    private boolean takes(ItemStack stack) { return stack.is(item()); }

    /** adds what fits. Creative players keep their coins. */
    boolean pour(Level level, BlockPos pos, BlockState state, Player player, ItemStack stack) {
        int room = MOST - state.getValue(COINS), n = Math.min(room, stack.getCount());
        if (!takes(stack) || n <= 0) return false;
        if (!level.isClientSide) {
            level.setBlockAndUpdate(pos, state.setValue(COINS, state.getValue(COINS) + n));
            stack.consume(n, player);
            clink(level, pos);
        }
        return true;
    }

    static void clink(Level level, BlockPos pos) { level.playSound(null, pos, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 0.7F, 1.5F + level.random.nextFloat() * 0.2F); }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!takes(stack)) return stack.isEmpty() ? ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION : ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        // a full pile still swallows the click, so the coins don't end up in the purse by accident
        pour(level, pos, state, player, stack);
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    /** with an empty hand: the whole pile goes into your purse */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.mayBuild()) return InteractionResult.PASS;
        if (player instanceof ServerPlayer p) {
            level.removeBlock(pos, false);
            Purse.putIn(p, new ItemStack(item(), state.getValue(COINS)));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) { return List.of(new ItemStack(item(), state.getValue(COINS))); }
    @Override public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) { return new ItemStack(item()); }
    @Override public Item asItem() { return item(); }

    /** on anything with a top to lie on, so tables and desks from other mods work too */
    @Override protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) { return !level.getBlockState(pos.below()).getCollisionShape(level, pos.below()).isEmpty(); }

    @Override
    protected BlockState updateShape(BlockState state, Direction from, BlockState other, LevelAccessor level, BlockPos pos, BlockPos otherPos) {
        return from == Direction.DOWN && !canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState() : super.updateShape(state, from, other, level, pos, otherPos);
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return SHAPE; }
    @Override protected boolean isPathfindable(BlockState state, PathComputationType type) { return false; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(COINS); }
    @Override protected MapCodec<? extends Block> codec() { return simpleCodec(p -> new CoinPileBlock(currency, coin, p)); }
}
