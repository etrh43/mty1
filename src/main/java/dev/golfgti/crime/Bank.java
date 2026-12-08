package dev.golfgti.crime;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

import com.mojang.serialization.Codec;

import dev.golfgti.GolfGti;
import dev.golfgti.block.VillageDecorBlock;
import dev.golfgti.combat.Trauma;
import dev.golfgti.net.LockStatePayload;
import dev.golfgti.net.LockTryPayload;
import dev.golfgti.net.OpenLockPayload;
import dev.golfgti.village.Direct;
import dev.golfgti.village.Holdup;
import dev.golfgti.village.Intimacy;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.MapColor;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ai.brain.MemoryModuleType;
import net.minecraft.entity.ai.brain.WalkTarget;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.village.VillagerProfession;
import net.minecraft.village.VillagerType;
import net.minecraft.world.explosion.Explosion;

/**
 * The village bank: its safe, its fittings, its clerks and what robbing it brings down on the robber.
 *
 * <p>Two villagers are the bank's clerks. Each stands at a post worked out from the safe and the way it faces, by day and by
 * night; one frightened, held up, tied or otherwise taken up is left alone and walks back afterwards, and a clerk who is lost is
 * replaced in time. The safe ({@link SafeBlock}) is opened by picking its lock ({@link Lockwork}) or by blowing it, and whoever
 * of the village sees or hears it rings the alarm: the bell, the clerks running, the golems, and the district's fear.
 */
public final class Bank {
	/** Enough that a stick of dynamite, TNT or a creeper beside the safe reaches it; obsidian's would have shrugged them off. */
	private static final float RESISTANCE = 6.5f;

	public static final Block SAFE = Registry.register(Registries.BLOCK, GolfGti.id("bank_safe"), new SafeBlock(AbstractBlock.Settings.create()
			.mapColor(MapColor.DARK_GREEN).strength(30f, RESISTANCE).sounds(BlockSoundGroup.NETHERITE).nonOpaque().ticksRandomly()));
	public static final Item SAFE_ITEM = Registry.register(Registries.ITEM, GolfGti.id("bank_safe"), new BlockItem(SAFE, new Item.Settings()));
	public static final Block TELLER_WINDOW = Registry.register(Registries.BLOCK, GolfGti.id("teller_window"), new VillageDecorBlock(
			AbstractBlock.Settings.create().mapColor(MapColor.SPRUCE_BROWN).strength(2.5f, 6f).sounds(BlockSoundGroup.WOOD).nonOpaque(), false,
			new double[][] {{0, 0, 2, 16, 14, 14}, {0, 14, 7.5, 16, 30, 8.5}}));
	public static final Item TELLER_WINDOW_ITEM = Registry.register(Registries.ITEM, GolfGti.id("teller_window"), new BlockItem(TELLER_WINDOW, new Item.Settings()));
	public static final Block DEPOSIT_BOXES = Registry.register(Registries.BLOCK, GolfGti.id("deposit_boxes"), new VillageDecorBlock(
			AbstractBlock.Settings.create().mapColor(MapColor.IRON_GRAY).strength(5f, 12f).sounds(BlockSoundGroup.METAL).nonOpaque(), false,
			new double[][] {{0, 0, 0, 16, 16, 16}}));
	public static final Item DEPOSIT_BOXES_ITEM = Registry.register(Registries.ITEM, GolfGti.id("deposit_boxes"), new BlockItem(DEPOSIT_BOXES, new Item.Settings()));
	public static final Block SIGN = Registry.register(Registries.BLOCK, GolfGti.id("bank_sign"), new VillageDecorBlock(
			AbstractBlock.Settings.create().mapColor(MapColor.DARK_GREEN).strength(2f, 6f).sounds(BlockSoundGroup.METAL).nonOpaque().luminance(state -> 10), false,
			new double[][] {{0, 3, 13, 16, 14, 16}}));
	public static final Item SIGN_ITEM = Registry.register(Registries.ITEM, GolfGti.id("bank_sign"), new BlockItem(SIGN, new Item.Settings()));
	public static final Item LOCKPICK = Registry.register(Registries.ITEM, GolfGti.id("lockpick"), new Item(new Item.Settings().maxCount(16)));

	/** On a clerk: which of the bank's two posts is theirs, 1 or 2. Written into the bank's template for the two it starts with. */
	public static final AttachmentType<Integer> STAFF = AttachmentRegistry.<Integer>builder().persistent(Codec.INT).buildAndRegister(net.minecraft.util.Identifier.of(Lockwork.STAFF_ID));

	/** What the last pin did, as the client is told. */
	public static final int SET = 0, WRONG = 1, SNAPPED = 2, OPENED = 3, NO_PICKS = 4;

	/** How far a safe is looked for round a clerk, and how far the clerks of a safe are counted round it. */
	private static final int REACH = 12;
	/** How far off someone sees or hears a safe being worked on. */
	private static final double NOTICE = 14.0;
	private static final int ALARM_TICKS = 600;
	private static final int SESSION_TICKS = 6000;
	/** One random tick of the safe in this many brings a new clerk for an empty post: some minutes. */
	private static final int HIRES = 6;
	/** After this long on the way without arriving a clerk is simply put at the post. */
	private static final int LOST_TICKS = 600;

	/** A clerk's post: the safe it belongs to, where to stand and which way to look. Unsettled until a safe has been found. */
	private static final class Post {
		BlockPos safe;
		Vec3d spot;
		float yaw;
		long searchAt;
		int away;
	}

	private static final class Pick {
		BlockPos pos;
		int[] order;
		int set;
		long until;
		long last;
	}

	private static final Map<VillagerEntity, Post> CLERKS = new WeakHashMap<>();
	private static final Map<UUID, Pick> PICKS = new HashMap<>();
	/** Safes whose alarm is ringing, with the tick it stops at. */
	private static final Map<BlockPos, Long> ALARMS = new HashMap<>();

	private Bank() {
	}

	public static void init() {
		PayloadTypeRegistry.playS2C().register(OpenLockPayload.ID, OpenLockPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(LockStatePayload.ID, LockStatePayload.CODEC);
		PayloadTypeRegistry.playC2S().register(LockTryPayload.ID, LockTryPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(LockTryPayload.ID, (payload, context) -> press(context.player(), payload.pos(), payload.pin()));
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> PICKS.remove(handler.getPlayer().getUuid()));
		ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> {
			if (entity instanceof VillagerEntity villager && villager.hasAttached(STAFF)) {
				CLERKS.put(villager, new Post());
			}
		});
		ServerTickEvents.END_WORLD_TICK.register(Bank::tick);
	}

	// ---------------------------------------------------------------- the clerks

	private static void tick(ServerWorld world) {
		long now = world.getTime();
		if (now % 2 == 0) {
			for (Iterator<Map.Entry<VillagerEntity, Post>> it = CLERKS.entrySet().iterator(); it.hasNext();) {
				Map.Entry<VillagerEntity, Post> entry = it.next();
				VillagerEntity clerk = entry.getKey();
				if (clerk.isRemoved() || !clerk.isAlive()) {
					it.remove();
				} else if (clerk.getWorld() == world) {
					keep(world, clerk, entry.getValue(), now);
				}
			}
		}
		if (now % 10 == 0 && !ALARMS.isEmpty()) {
			for (Iterator<Map.Entry<BlockPos, Long>> it = ALARMS.entrySet().iterator(); it.hasNext();) {
				Map.Entry<BlockPos, Long> entry = it.next();
				if (now >= entry.getValue()) {
					it.remove();
				} else if (world.isChunkLoaded(entry.getKey()) && world.getBlockState(entry.getKey()).isOf(SAFE)) {
					world.playSound(null, entry.getKey(), SoundEvents.BLOCK_BELL_USE, SoundCategory.BLOCKS, 3f, now % 20 == 0 ? 1.25f : 1.1f);
				}
			}
		}
	}

	/** Where a clerk of this safe stands. */
	private static void settle(Post post, BlockPos safe, BlockState state, int slot) {
		Direction facing = state.get(SafeBlock.FACING);
		Direction right = facing.rotateYClockwise();
		int[] steps = Lockwork.post(slot);
		post.safe = safe;
		post.spot = Vec3d.ofBottomCenter(safe).add(facing.getOffsetX() * steps[0] + right.getOffsetX() * steps[1], 0,
				facing.getOffsetZ() * steps[0] + right.getOffsetZ() * steps[1]);
		post.yaw = facing.asRotation();
	}

	private static BlockPos findSafe(ServerWorld world, BlockPos near) {
		for (BlockPos pos : BlockPos.iterateOutwards(near, REACH, 4, REACH)) {
			BlockState state = world.getBlockState(pos);
			if (state.isOf(SAFE) && state.get(SafeBlock.BANK)) {
				return pos.toImmutable();
			}
		}
		return null;
	}

	/** Whether a clerk is taken up with something that the post must not pull them out of. */
	private static boolean spared(VillagerEntity clerk) {
		return Holdup.cowed(clerk) || Intimacy.busy(clerk) || Direct.ordered(clerk) || clerk.hasVehicle()
				|| clerk.getBrain().hasActivity(net.minecraft.entity.ai.brain.Activity.PANIC);
	}

	private static void keep(ServerWorld world, VillagerEntity clerk, Post post, long now) {
		if (post.spot == null || !world.getBlockState(post.safe).isOf(SAFE)) {
			post.spot = null;
			if (now < post.searchAt) {
				return;
			}
			post.searchAt = now + 200;
			BlockPos safe = findSafe(world, clerk.getBlockPos());
			if (safe == null) {
				return;
			}
			settle(post, safe, world.getBlockState(safe), clerk.getAttachedOrElse(STAFF, 1));
		}
		if (spared(clerk)) {
			post.away = 0;
			return;
		}
		// The bank is never left: a clerk does not go home to bed
		if (clerk.isSleeping()) {
			clerk.wakeUp();
		}
		if (clerk.squaredDistanceTo(post.spot) > 0.8 * 0.8) {
			post.away += 2;
			if (post.away > LOST_TICKS) {
				clerk.refreshPositionAndAngles(post.spot.x, post.spot.y, post.spot.z, post.yaw, 0f);
				post.away = 0;
				return;
			}
			clerk.getBrain().remember(MemoryModuleType.WALK_TARGET, new WalkTarget(post.spot, 0.55f, 0));
			if (now % 20 == 0 && clerk.getNavigation().isIdle()) {
				clerk.getNavigation().startMovingTo(post.spot.x, post.spot.y, post.spot.z, 0.55);
			}
			return;
		}
		post.away = 0;
		clerk.getBrain().forget(MemoryModuleType.WALK_TARGET);
		clerk.getNavigation().stop();
		clerk.setYaw(post.yaw);
		clerk.setBodyYaw(post.yaw);
		if (now % 80 < 60) {
			clerk.setHeadYaw(post.yaw);
		}
	}

	/** From the safe's random tick: a post with nobody at it gets a new clerk after a while. */
	static void staff(ServerWorld world, BlockPos safe, BlockState state, Random random) {
		Law.staffBank(world, safe, state, random);
		boolean first = false;
		boolean second = false;
		for (VillagerEntity villager : world.getEntitiesByClass(VillagerEntity.class, new net.minecraft.util.math.Box(safe).expand(REACH * 2, 8, REACH * 2),
				each -> each.isAlive() && each.hasAttached(STAFF))) {
			first |= villager.getAttachedOrElse(STAFF, 0) == 1;
			second |= villager.getAttachedOrElse(STAFF, 0) != 1;
		}
		if (first && second || random.nextInt(HIRES) != 0) {
			return;
		}
		int slot = first ? 2 : 1;
		VillagerEntity clerk = EntityType.VILLAGER.create(world);
		if (clerk == null) {
			return;
		}
		Post post = new Post();
		settle(post, safe, state, slot);
		clerk.refreshPositionAndAngles(post.spot.x, post.spot.y, post.spot.z, post.yaw, 0f);
		clerk.setVillagerData(clerk.getVillagerData().withProfession(VillagerProfession.NITWIT).withType(VillagerType.forBiome(world.getBiome(safe))));
		clerk.setAttached(STAFF, slot);
		clerk.setPersistent();
		if (world.spawnEntity(clerk)) {
			CLERKS.put(clerk, post);
		}
	}

	// ---------------------------------------------------------------- the alarm

	/** Whether anyone of the village who is free to act sees the player at the safe. */
	private static boolean noticed(ServerWorld world, BlockPos safe, ServerPlayerEntity player) {
		if (player.isSpectator()) {
			return false;
		}
		return Law.seenBy(world, player) || !world.getEntitiesByClass(VillagerEntity.class, new net.minecraft.util.math.Box(safe).expand(NOTICE, 4, NOTICE),
				each -> Dread.witness(each) && !Holdup.cowed(each) && each.canSee(player)).isEmpty();
	}

	/** The bell rings: the clerks run, the golems come, and the district hears of it. */
	static void alarm(ServerWorld world, BlockPos safe, ServerPlayerEntity player) {
		boolean ringing = ALARMS.containsKey(safe);
		ALARMS.put(safe.toImmutable(), world.getTime() + ALARM_TICKS);
		if (ringing) {
			return;
		}
		Vec3d at = Vec3d.ofCenter(safe);
		Law.alarm(world, safe, player);
		int heard = 0;
		for (VillagerEntity villager : world.getEntitiesByClass(VillagerEntity.class, new net.minecraft.util.math.Box(safe).expand(24, 8, 24),
				each -> each.isAlive() && !Holdup.cowed(each))) {
			Trauma.frighten(villager);
			heard++;
		}
		if (player != null && !player.isSpectator()) {
			Dread.add(world, player, safe, Fear.gain(Fear.Act.ROBBERY, Math.max(1, heard)));
			Dread.guards(world, player, at);
			player.sendMessage(Text.translatable("message.golfgti.bank.alarm"), true);
		}
	}

	// ---------------------------------------------------------------- the safe

	private static boolean hasPick(ServerPlayerEntity player) {
		return player.getMainHandStack().isOf(LOCKPICK) || player.getOffHandStack().isOf(LOCKPICK);
	}

	/** The safe has been used by hand. */
	static void use(ServerWorld world, BlockPos pos, BlockState state, ServerPlayerEntity player) {
		switch (state.get(SafeBlock.STATE)) {
			case LOCKED -> {
				if (!hasPick(player)) {
					player.sendMessage(Text.translatable("message.golfgti.bank.locked"), true);
					return;
				}
				long now = world.getTime();
				Pick pick = PICKS.get(player.getUuid());
				if (pick == null || !pick.pos.equals(pos) || now > pick.until) {
					pick = new Pick();
					pick.pos = pos.toImmutable();
					pick.order = Lockwork.order(world.random.nextLong());
					PICKS.put(player.getUuid(), pick);
				}
				pick.until = now + SESSION_TICKS;
				world.playSound(null, pos, SoundEvents.BLOCK_CHAIN_PLACE, SoundCategory.BLOCKS, 0.5f, 1.6f);
				ServerPlayNetworking.send(player, new OpenLockPayload(pos, Lockwork.mask(pick.order, pick.set)));
				if (noticed(world, pos, player)) {
					alarm(world, pos, player);
				}
			}
			case OPEN -> {
				int emeralds = Lockwork.loot(world.random.nextInt(1000), false);
				for (int left = emeralds; left > 0; left -= 64) {
					player.getInventory().offerOrDrop(new ItemStack(Items.EMERALD, Math.min(64, left)));
				}
				world.setBlockState(pos, state.with(SafeBlock.STATE, SafeBlock.Fill.EMPTY));
				world.playSound(null, pos, SoundEvents.BLOCK_AMETHYST_BLOCK_BREAK, SoundCategory.BLOCKS, 0.9f, 0.9f);
				player.sendMessage(Text.translatable("message.golfgti.bank.taken", emeralds), true);
				if (noticed(world, pos, player)) {
					alarm(world, pos, player);
				}
			}
			case EMPTY -> player.sendMessage(Text.translatable("message.golfgti.bank.empty"), true);
			case BLOWN -> player.sendMessage(Text.translatable("message.golfgti.bank.blown"), true);
		}
	}

	/** One pin of the lock is pressed. Everything the client says is checked against the lock as the server has it. */
	private static void press(ServerPlayerEntity player, BlockPos pos, int pin) {
		ServerWorld world = player.getServerWorld();
		Pick pick = PICKS.get(player.getUuid());
		long now = world.getTime();
		if (pick == null || !pick.pos.equals(pos) || now > pick.until || now - pick.last < 3 || player.isSpectator() || !player.isAlive()
				|| player.squaredDistanceTo(Vec3d.ofCenter(pos)) > 36 || !world.isChunkLoaded(pos)) {
			return;
		}
		BlockState state = world.getBlockState(pos);
		if (!state.isOf(SAFE) || state.get(SafeBlock.STATE) != SafeBlock.Fill.LOCKED) {
			PICKS.remove(player.getUuid());
			ServerPlayNetworking.send(player, new LockStatePayload(0, NO_PICKS));
			return;
		}
		if (!hasPick(player)) {
			ServerPlayNetworking.send(player, new LockStatePayload(Lockwork.mask(pick.order, pick.set), NO_PICKS));
			return;
		}
		pick.last = now;
		switch (Lockwork.press(pick.order, pick.set, pin)) {
			case SET -> {
				pick.set++;
				world.playSound(null, pos, SoundEvents.BLOCK_TRIPWIRE_CLICK_ON, SoundCategory.BLOCKS, 0.7f, 1.2f + 0.1f * pick.set);
				ServerPlayNetworking.send(player, new LockStatePayload(Lockwork.mask(pick.order, pick.set), SET));
			}
			case WRONG -> {
				pick.set = 0;
				world.playSound(null, pos, SoundEvents.BLOCK_IRON_TRAPDOOR_CLOSE, SoundCategory.BLOCKS, 0.6f, 1.5f);
				boolean snapped = !player.isCreative() && Lockwork.snaps(world.random.nextInt(100));
				if (snapped) {
					Hand hand = player.getMainHandStack().isOf(LOCKPICK) ? Hand.MAIN_HAND : Hand.OFF_HAND;
					player.getStackInHand(hand).decrement(1);
					world.playSound(null, pos, SoundEvents.ENTITY_ITEM_BREAK, SoundCategory.PLAYERS, 0.8f, 1.6f);
				}
				ServerPlayNetworking.send(player, new LockStatePayload(0, snapped ? hasPick(player) ? SNAPPED : NO_PICKS : WRONG));
			}
			case OPEN -> {
				PICKS.remove(player.getUuid());
				world.setBlockState(pos, state.with(SafeBlock.STATE, SafeBlock.Fill.OPEN));
				world.playSound(null, pos, SoundEvents.BLOCK_IRON_DOOR_OPEN, SoundCategory.BLOCKS, 1f, 0.7f);
				ServerPlayNetworking.send(player, new LockStatePayload((1 << Lockwork.PINS) - 1, OPENED));
			}
			case STALE -> {
				return;
			}
		}
		if (noticed(world, pos, player)) {
			alarm(world, pos, player);
		}
	}

	/** An explosion has reached the safe: one with anything in it is burst open and what the blast left lies in front of it. */
	static void blown(ServerWorld world, BlockPos pos, BlockState state, Explosion explosion) {
		SafeBlock.Fill fill = state.get(SafeBlock.STATE);
		if (fill != SafeBlock.Fill.LOCKED && fill != SafeBlock.Fill.OPEN) {
			return;
		}
		world.setBlockState(pos, state.with(SafeBlock.STATE, SafeBlock.Fill.BLOWN));
		BlockPos front = pos.offset(state.get(SafeBlock.FACING));
		for (int left = Lockwork.loot(world.random.nextInt(1000), true); left > 0; left -= 16) {
			Block.dropStack(world, front, new ItemStack(Items.EMERALD, Math.min(16, left)));
		}
		world.playSound(null, pos, SoundEvents.BLOCK_ANVIL_LAND, SoundCategory.BLOCKS, 1.2f, 0.6f);
		// Nobody needs to have seen it: everyone heard it
		alarm(world, pos, explosion.getCausingEntity() instanceof ServerPlayerEntity player ? player : null);
	}
}
