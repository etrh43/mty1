package dev.golfgti.crime;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import com.mojang.serialization.Codec;

import dev.golfgti.GolfGti;
import dev.golfgti.combat.DynamiteItem;
import dev.golfgti.combat.MolotovItem;
import dev.golfgti.combat.ShotgunItem;
import dev.golfgti.combat.WeaponItem;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.block.BlockState;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.inventory.Inventories;
import net.minecraft.item.BowItem;
import net.minecraft.item.CrossbowItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.SpawnEggItem;
import net.minecraft.item.SwordItem;
import net.minecraft.item.TridentItem;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;
import net.minecraft.world.poi.PointOfInterestStorage;
import net.minecraft.world.poi.PointOfInterestTypes;

/**
 * The law: the bank's guards and the village's constables ({@link LawmanEntity}), and how wanted each player is.
 *
 * <p>A player's heat (0 to 100, kept on the player, gone with their death) rises with what the law sees or hears of them and
 * falls while none of the law has them in sight; its three levels are a suspect, wanted and dangerous ({@link Statute}). The
 * village's own fear of a player ({@link Dread}) is another thing: that is what the villagers think, this is who is after you.
 */
public final class Law {
	public static final EntityType<LawmanEntity> GUARD = Registry.register(Registries.ENTITY_TYPE, GolfGti.id("bank_guard"),
			EntityType.Builder.<LawmanEntity>create(LawmanEntity::new, SpawnGroup.MISC).dimensions(0.6f, 1.9f).eyeHeight(1.62f).maxTrackingRange(10).build("bank_guard"));
	public static final EntityType<LawmanEntity> OFFICER = Registry.register(Registries.ENTITY_TYPE, GolfGti.id("police_officer"),
			EntityType.Builder.<LawmanEntity>create(LawmanEntity::new, SpawnGroup.MISC).dimensions(0.6f, 1.9f).eyeHeight(1.62f).maxTrackingRange(10).build("police_officer"));
	public static final Item GUARD_SPAWN_EGG = Registry.register(Registries.ITEM, GolfGti.id("bank_guard_spawn_egg"),
			new SpawnEggItem(GUARD, 0x2B2D33, 0xC9A455, new Item.Settings()));
	public static final Item OFFICER_SPAWN_EGG = Registry.register(Registries.ITEM, GolfGti.id("police_officer_spawn_egg"),
			new SpawnEggItem(OFFICER, 0x1F2C4D, 0xD8DCE4, new Item.Settings()));

	public static final net.minecraft.registry.RegistryKey<net.minecraft.entity.damage.DamageType> BATON = net.minecraft.registry.RegistryKey.of(
			net.minecraft.registry.RegistryKeys.DAMAGE_TYPE, GolfGti.id("baton"));

	/** How wanted a player is. Not kept through death: the dead have paid. */
	public static final AttachmentType<Integer> HEAT = AttachmentRegistry.<Integer>builder().persistent(Codec.INT).buildAndRegister(GolfGti.id("heat"));

	/** How far the law hears of a thing and comes, and how far a shot is heard. */
	private static final double CALL = 48.0, SHOT_HEARD = 32.0;
	/** Out of the law's sight this long, in ticks, and the heat begins to fall. */
	private static final int FORGET = 100;
	/** How often a village is looked at for its constables, how far its bell may be from a player, and how many it has. */
	private static final int MUSTER = 300, VILLAGE = 64, CONSTABLES = 2;
	/** One random tick of a bank's safe in this many brings a new guard for an empty post. */
	private static final int HIRES = 10;

	/** When the law last had each player in sight, and when each kind of act was last counted against them. */
	private static final Map<UUID, Long> SEEN = new HashMap<>();
	private static final Map<String, Long> COUNTED = new HashMap<>();

	private Law() {
	}

	public static void init() {
		FabricDefaultAttributeRegistry.register(GUARD, LawmanEntity.attributes(8.0));
		FabricDefaultAttributeRegistry.register(OFFICER, LawmanEntity.attributes(4.0));
		ServerTickEvents.END_WORLD_TICK.register(Law::tick);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> SEEN.remove(handler.getPlayer().getUuid()));
	}

	// ---------------------------------------------------------------- how wanted

	public static int heat(PlayerEntity player) {
		return player.getAttachedOrElse(HEAT, 0);
	}

	/** What the player has in their hands, as the law sees it. */
	public static Statute.Arms arms(PlayerEntity player) {
		Statute.Arms worst = Statute.Arms.NONE;
		for (ItemStack stack : new ItemStack[] {player.getMainHandStack(), player.getOffHandStack()}) {
			Item item = stack.getItem();
			Statute.Arms arms = item instanceof MolotovItem || item instanceof DynamiteItem || stack.isOf(Items.TNT) ? Statute.Arms.EXPLOSIVE
					: item instanceof ShotgunItem || item instanceof BowItem || item instanceof CrossbowItem ? Statute.Arms.GUN
					: item instanceof WeaponItem || item instanceof SwordItem || item instanceof TridentItem ? Statute.Arms.BLADE : Statute.Arms.NONE;
			if (arms.ordinal() > worst.ordinal()) {
				worst = arms;
			}
		}
		return worst;
	}

	/** One of the law has the player in sight now: the heat does not fall. */
	static void seen(ServerPlayerEntity player) {
		SEEN.put(player.getUuid(), player.getWorld().getTime());
	}

	private static List<LawmanEntity> near(ServerWorld world, Vec3d at, double reach) {
		return world.getEntitiesByClass(LawmanEntity.class, Box.of(at, reach * 2, reach, reach * 2), LawmanEntity::isAlive);
	}

	/** Whether any of the law notices the player as they are now. */
	static boolean seenBy(ServerWorld world, ServerPlayerEntity player) {
		for (LawmanEntity lawman : near(world, player.getPos(), Statute.SIGHT)) {
			if (lawman.fit() && lawman.notices(player)) {
				return true;
			}
		}
		return false;
	}

	/** So much more is held against the player, and the law within call comes or turns on them. */
	static void charge(ServerPlayerEntity player, int more, Vec3d at) {
		if (player.isSpectator() || player.isCreative() || more <= 0) {
			return;
		}
		int before = heat(player);
		int after = Statute.add(before, more);
		player.setAttached(HEAT, after);
		seen(player);
		if (Statute.level(after) > Statute.level(before)) {
			player.sendMessage(Text.translatable("message.golfgti.law.level." + Statute.level(after)), true);
		}
		ServerWorld world = player.getServerWorld();
		for (LawmanEntity lawman : near(world, at, CALL)) {
			lawman.alert(player, at);
		}
	}

	/** An offence against the law itself. */
	static void offence(ServerPlayerEntity player, Statute.Offence offence, Vec3d at) {
		charge(player, offence.heat, at);
	}

	private static boolean lately(ServerPlayerEntity player, String what, int ticks) {
		long now = player.getWorld().getTime();
		String key = player.getUuidAsString() + what;
		if (now - COUNTED.getOrDefault(key, -1000L) < ticks) {
			return true;
		}
		COUNTED.put(key, now);
		return false;
	}

	/** A crime against the village, done where the law could see. Unseen by it, it is the village's business alone. */
	static void witnessed(ServerWorld world, ServerPlayerEntity player, Vec3d at, Fear.Act act) {
		if (player.isSpectator() || !seenBy(world, player) || lately(player, act.name(), 40)) {
			return;
		}
		charge(player, Statute.heat(act), at);
	}

	/** A shot. Whoever of the law sees it fired, or is close, holds it against the shooter; the rest within hearing come to look. */
	public static void gunfire(ServerWorld world, ServerPlayerEntity player) {
		if (player.isSpectator() || player.isCreative()) {
			return;
		}
		List<LawmanEntity> heard = near(world, player.getPos(), SHOT_HEARD);
		if (heard.isEmpty()) {
			return;
		}
		boolean known = false;
		for (LawmanEntity lawman : heard) {
			known |= lawman.fit() && (lawman.notices(player) || lawman.squaredDistanceTo(player) < 14 * 14);
		}
		if (known) {
			if (!lately(player, "gunfire", 60)) {
				offence(player, Statute.Offence.GUNFIRE, player.getPos());
			}
			return;
		}
		for (LawmanEntity lawman : heard) {
			lawman.respond(player.getPos(), null);
		}
	}

	/** A bank's alarm: all of the law within call go to its safe, after the robber if the bank knows who it is. */
	static void alarm(ServerWorld world, BlockPos safe, ServerPlayerEntity player) {
		Vec3d at = Vec3d.ofBottomCenter(safe);
		if (player != null && !player.isSpectator() && !player.isCreative()) {
			charge(player, Statute.heat(Fear.Act.ROBBERY), at);
			return;
		}
		for (LawmanEntity lawman : near(world, at, CALL)) {
			lawman.respond(at, null);
		}
	}

	/**
	 * The player is taken: fined, put out of a bank's back rooms, and let go. What they cannot pay is still held against them,
	 * a little.
	 */
	static void arrest(LawmanEntity lawman, ServerPlayerEntity player) {
		ServerWorld world = player.getServerWorld();
		int fine = Statute.fine(heat(player));
		int paid = fine <= 0 ? 0 : Inventories.remove(player.getInventory(), stack -> stack.isOf(Items.EMERALD), fine, false);
		int owing = Statute.owing(fine, paid);
		if (owing > 0) {
			player.setAttached(HEAT, owing);
		} else {
			player.removeAttached(HEAT);
		}
		world.playSound(null, player.getBlockPos(), SoundEvents.BLOCK_CHAIN_PLACE, SoundCategory.PLAYERS, 0.9f, 0.8f);
		player.sendMessage(Text.translatable(paid >= fine ? "message.golfgti.law.fined" : "message.golfgti.law.fined_short", paid, fine), false);
		Vec3d out = lawman.putOut(player);
		if (out != null) {
			player.teleport(world, out.x, out.y, out.z, player.getYaw(), 0f);
		}
		for (LawmanEntity other : near(world, player.getPos(), CALL)) {
			other.standDown(player);
		}
	}

	// ---------------------------------------------------------------- the clock

	private static void tick(ServerWorld world) {
		long now = world.getTime();
		if (now % 20 == 0) {
			for (ServerPlayerEntity player : world.getPlayers()) {
				int heat = heat(player);
				if (heat <= 0 || now - SEEN.getOrDefault(player.getUuid(), -1000L) < FORGET) {
					continue;
				}
				int cooled = Statute.cooled(heat, now / 20);
				if (cooled <= 0) {
					player.removeAttached(HEAT);
					player.sendMessage(Text.translatable("message.golfgti.law.level.0"), true);
				} else {
					player.setAttached(HEAT, cooled);
				}
			}
		}
		if (now % MUSTER == 0 && world.getRegistryKey() == World.OVERWORLD) {
			for (ServerPlayerEntity player : world.getPlayers()) {
				Optional<BlockPos> bell = world.getPointOfInterestStorage().getNearestPosition(type -> type.matchesKey(PointOfInterestTypes.MEETING),
						player.getBlockPos(), VILLAGE, PointOfInterestStorage.OccupationStatus.ANY);
				if (bell.isPresent() && world.getEntitiesByClass(LawmanEntity.class, new Box(bell.get()).expand(VILLAGE), each -> each.isAlive() && !each.guard())
						.size() < CONSTABLES) {
					muster(world, bell.get());
				}
			}
		}
	}

	/** A constable comes on duty somewhere on the ground about the village's bell, which is the middle of his beat. */
	private static void muster(ServerWorld world, BlockPos bell) {
		Random random = world.random;
		for (int tries = 0; tries < 12; tries++) {
			int x = bell.getX() + random.nextBetween(-14, 14);
			int z = bell.getZ() + random.nextBetween(-14, 14);
			BlockPos pos = new BlockPos(x, world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z), z);
			if (Math.abs(pos.getY() - bell.getY()) > 3 || pos.getSquaredDistance(bell) < 16 || !world.getBlockState(pos.down()).isSolidBlock(world, pos.down())
					|| !world.getBlockState(pos).getCollisionShape(world, pos).isEmpty() || !world.getBlockState(pos.up()).getCollisionShape(world, pos.up()).isEmpty()) {
				continue;
			}
			LawmanEntity.post(world, OFFICER, Vec3d.ofBottomCenter(pos), random.nextFloat() * 360f, 0, bell);
			return;
		}
	}

	/** From the safe's random tick: a guard's post with nobody at it is filled after a while. */
	static void staffBank(ServerWorld world, BlockPos safe, BlockState state, Random random) {
		boolean first = false;
		boolean second = false;
		for (LawmanEntity guard : world.getEntitiesByClass(LawmanEntity.class, new Box(safe).expand(32, 8, 32), each -> each.isAlive() && each.guard())) {
			first |= guard.slot() == 1;
			second |= guard.slot() != 1;
		}
		if (first && second || random.nextInt(HIRES) != 0) {
			return;
		}
		int slot = first ? 2 : 1;
		Direction facing = state.get(SafeBlock.FACING);
		int[] steps = Statute.round(slot)[0];
		Direction right = facing.rotateYClockwise();
		Vec3d spot = Vec3d.ofBottomCenter(safe).add(facing.getOffsetX() * steps[0] + right.getOffsetX() * steps[1], 0,
				facing.getOffsetZ() * steps[0] + right.getOffsetZ() * steps[1]);
		LawmanEntity.post(world, GUARD, spot, facing.asRotation(), slot, BlockPos.ofFloored(spot));
	}
}
