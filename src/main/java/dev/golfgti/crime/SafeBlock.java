package dev.golfgti.crime;

import java.util.function.BiConsumer;

import com.mojang.serialization.MapCodec;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.HorizontalFacingBlock;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.state.property.EnumProperty;
import net.minecraft.util.ActionResult;
import net.minecraft.util.StringIdentifiable;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;
import net.minecraft.world.explosion.Explosion;

/**
 * The bank's safe. Locked, it is opened by picking its lock (use it with lock picks in hand) or by an explosion against it; open,
 * it is emptied by using it. A blast never removes it: it leaves it blown, with what survived thrown out in front. The safe of a
 * bank fills and locks itself again in time, and sees to it that the bank has its clerks ({@link Bank}).
 */
public class SafeBlock extends HorizontalFacingBlock {
	public static final MapCodec<SafeBlock> CODEC = createCodec(SafeBlock::new);

	public enum Fill implements StringIdentifiable {
		LOCKED("locked"), OPEN("open"), EMPTY("empty"), BLOWN("blown");

		private final String name;

		Fill(String name) {
			this.name = name;
		}

		@Override
		public String asString() {
			return this.name;
		}
	}

	public static final EnumProperty<Fill> STATE = EnumProperty.of("state", Fill.class);
	/** A bank's own safe, which is restocked; one set down by a player is an empty box of steel. */
	public static final BooleanProperty BANK = BooleanProperty.of("bank");

	/** One random tick in this many restocks an emptied safe (about three days) or has a blown one mended (about a week). */
	private static final int RESTOCK = 50, MEND = 120;

	public SafeBlock(Settings settings) {
		super(settings);
		setDefaultState(getDefaultState().with(FACING, net.minecraft.util.math.Direction.NORTH).with(STATE, Fill.EMPTY).with(BANK, false));
	}

	@Override
	protected MapCodec<? extends HorizontalFacingBlock> getCodec() {
		return CODEC;
	}

	@Override
	protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
		builder.add(FACING, STATE, BANK);
	}

	@Override
	public BlockState getPlacementState(ItemPlacementContext context) {
		return getDefaultState().with(FACING, context.getHorizontalPlayerFacing().getOpposite());
	}

	@Override
	protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
		if (world.isClient) {
			return ActionResult.SUCCESS;
		}
		if (player instanceof ServerPlayerEntity server) {
			Bank.use((ServerWorld) world, pos, state, server);
		}
		return ActionResult.CONSUME;
	}

	@Override
	protected void randomTick(BlockState state, ServerWorld world, BlockPos pos, Random random) {
		if (!state.get(BANK)) {
			return;
		}
		Bank.staff(world, pos, state, random);
		Fill fill = state.get(STATE);
		if (fill == Fill.EMPTY && random.nextInt(RESTOCK) == 0 || fill == Fill.BLOWN && random.nextInt(MEND) == 0) {
			world.setBlockState(pos, state.with(STATE, Fill.LOCKED));
		}
	}

	/** A blast that reaches the safe opens it and never takes it away. */
	@Override
	protected void onExploded(BlockState state, World world, BlockPos pos, Explosion explosion, BiConsumer<ItemStack, BlockPos> stackMerger) {
		if (world instanceof ServerWorld server) {
			Bank.blown(server, pos, state, explosion);
		}
	}
}
