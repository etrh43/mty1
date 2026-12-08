package dev.golfgti.block;

import com.mojang.serialization.MapCodec;
import dev.golfgti.village.Dealership;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.HorizontalFacingBlock;
import net.minecraft.block.ShapeContext;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.state.StateManager;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;

/**
 * The furniture of the dealership and the garage: a block with a model of its own, turned to one of four
 * sides. Its boxes are given facing north, in sixteenths of a block, and match the model's elements.
 */
public class VillageDecorBlock extends HorizontalFacingBlock {
	// Only the settings are recorded; a block read back through the codec gets a full cube
	public static final MapCodec<VillageDecorBlock> CODEC = createCodec(settings -> new VillageDecorBlock(settings, false, new double[][] {{0, 0, 0, 16, 16, 16}}));

	private final Map<Direction, VoxelShape> shapes = new EnumMap<>(Direction.class);
	private final boolean opensShowroom;

	/** @param opensShowroom using the block opens the list of the nearest dealer, as the desk does */
	public VillageDecorBlock(Settings settings, boolean opensShowroom, double[][] boxes) {
		super(settings);
		this.opensShowroom = opensShowroom;
		for (Direction facing : Direction.Type.HORIZONTAL) {
			VoxelShape shape = VoxelShapes.empty();
			for (double[] box : boxes) {
				shape = VoxelShapes.union(shape, turned(box, facing));
			}
			this.shapes.put(facing, shape.simplify());
		}
		setDefaultState(getDefaultState().with(FACING, Direction.NORTH));
	}

	private static VoxelShape turned(double[] b, Direction facing) {
		return switch (facing) {
			case EAST -> Block.createCuboidShape(16 - b[5], b[1], b[0], 16 - b[2], b[4], b[3]);
			case SOUTH -> Block.createCuboidShape(16 - b[3], b[1], 16 - b[5], 16 - b[0], b[4], 16 - b[2]);
			case WEST -> Block.createCuboidShape(b[2], b[1], 16 - b[3], b[5], b[4], 16 - b[0]);
			default -> Block.createCuboidShape(b[0], b[1], b[2], b[3], b[4], b[5]);
		};
	}

	@Override
	protected MapCodec<? extends HorizontalFacingBlock> getCodec() {
		return CODEC;
	}

	@Override
	protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
		builder.add(FACING);
	}

	@Override
	public BlockState getPlacementState(ItemPlacementContext context) {
		Direction side = context.getSide();
		return getDefaultState().with(FACING, side.getAxis().isHorizontal() ? side : context.getHorizontalPlayerFacing().getOpposite());
	}

	/** Furniture is in the way: without this the game takes anything that is not a full cube for open ground and walks its people into it. */
	@Override
	protected boolean canPathfindThrough(BlockState state, net.minecraft.entity.ai.pathing.NavigationType type) {
		return false;
	}

	@Override
	protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
		return this.shapes.get(state.get(FACING));
	}

	@Override
	protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
		if (!this.opensShowroom) {
			return ActionResult.PASS;
		}
		if (!world.isClient) {
			Dealership.openFromDesk((ServerPlayerEntity) player, pos);
		}
		return ActionResult.success(world.isClient);
	}
}
