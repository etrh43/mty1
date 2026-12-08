package dev.golfgti.crime;

import dev.golfgti.combat.Trauma;
import dev.golfgti.village.BartenderEntity;
import dev.golfgti.village.CarDealerEntity;
import dev.golfgti.village.FightBack;
import dev.golfgti.village.Holdup;
import dev.golfgti.village.Intimacy;
import dev.golfgti.village.MechanicEntity;
import dev.golfgti.village.Person;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.brain.MemoryModuleType;
import net.minecraft.entity.ai.brain.WalkTarget;
import net.minecraft.entity.passive.IronGolemEntity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.village.VillageGossipType;

/**
 * What a village feels about a player. Witnessed acts raise a score for the district they happened in (a district is a square of
 * 128 blocks); it fades by the day. By level, grown villagers keep out of the player's way, shopkeepers give way, the timid
 * will not talk, and at the top the brave of them band together, with whatever they can lay hands on, and come for the player.
 */
public final class Dread {
	private static final int DISTRICT = 128;
	private static final int SEES = 16;
	private static final long COOLDOWN = 100;
	private static final Item[] TOOLS = {Items.WOODEN_AXE, Items.STONE_HOE, Items.IRON_SHOVEL, Items.WOODEN_SHOVEL, Items.STONE_AXE};
	private static final long MOB_FOR = 1800;

	private static final Map<String, Long> LAST = new HashMap<>();
	private static final Map<UUID, Integer> LEVEL = new HashMap<>();
	private static final Map<VillagerEntity, Long> DISCOUNTED = new WeakHashMap<>();
	private static final Map<VillagerEntity, Long> ARMED = new WeakHashMap<>();

	private Dread() {
	}

	public static void init() {
		ServerTickEvents.END_WORLD_TICK.register(Dread::tick);
		net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> LEVEL.remove(handler.getPlayer().getUuid()));
	}

	public static long district(BlockPos pos) {
		return (long) Math.floorDiv(pos.getX(), DISTRICT) << 32 | Math.floorDiv(pos.getZ(), DISTRICT) & 0xFFFFFFFFL;
	}

	/** Whether this is somebody who sees what a player does and tells of it: a grown villager or a shopkeeper. */
	static boolean witness(LivingEntity entity) {
		return entity.isAlive() && !entity.isBaby() && (entity instanceof VillagerEntity || entity instanceof MechanicEntity || entity instanceof CarDealerEntity) && !Captive.held(entity)
				&& !entity.isSleeping();
	}

	// ---------------------------------------------------------------- the score

	/** The score of this player in this district as it is now, apart from any message on show. */
	public static int raw(MinecraftServer server, UUID player, BlockPos at) {
		CrimeState.Player data = CrimeState.of(server).players.get(player);
		Fear.Standing standing = data == null ? null : data.standing.get(district(at));
		return standing == null ? 0 : standing.now(server.getOverworld().getTime());
	}

	/** The score the district acts on: the score, and what a body on show adds to it. */
	public static int effective(MinecraftServer server, UUID player, BlockPos at) {
		return Display.effective(raw(server, player, at), Message.strength(server, district(at)));
	}

	static void add(ServerWorld world, ServerPlayerEntity player, BlockPos at, int gain) {
		if (gain <= 0) {
			return;
		}
		MinecraftServer server = world.getServer();
		long now = server.getOverworld().getTime();
		CrimeState state = CrimeState.of(server);
		CrimeState.Player data = state.player(player.getUuid());
		long district = district(at);
		Fear.Standing standing = data.standing.getOrDefault(district, Fear.Standing.NONE);
		data.standing.put(district, standing.with(standing.now(now) + gain, now));
		state.markDirty();
		int level = Fear.level(effective(server, player.getUuid(), at));
		if (level > LEVEL.getOrDefault(player.getUuid(), 0)) {
			player.sendMessage(Text.translatable("golfgti.msg.standing." + level), true);
		}
		LEVEL.put(player.getUuid(), level);
	}

	/**
	 * A player did this where others could see. Whoever of the village is within sight and awake counts as a witness; with none
	 * the act is not known and costs nothing. The called guards come for the worst of it.
	 */
	public static void witnessed(ServerWorld world, ServerPlayerEntity player, Vec3d at, Fear.Act act, LivingEntity victim) {
		if (player.isSpectator()) {
			return;
		}
		Law.witnessed(world, player, at, act);
		long now = world.getTime();
		String key = player.getUuidAsString() + act.ordinal();
		if (act.weight < Fear.Act.KILLING.weight && now - LAST.getOrDefault(key, -COOLDOWN) < COOLDOWN) {
			return;
		}
		List<LivingEntity> seen = world.getEntitiesByClass(LivingEntity.class, Box.of(at, SEES * 2, SEES, SEES * 2),
				each -> each != victim && witness(each) && each.squaredDistanceTo(at) <= SEES * SEES && each.canSee(player));
		if (seen.isEmpty()) {
			return;
		}
		LAST.put(key, now);
		BlockPos where = BlockPos.ofFloored(at);
		add(world, player, where, Fear.gain(act, seen.size()));
		if (act.weight >= Fear.Act.WOUNDING.weight && act != Fear.Act.DISPLAY && act != Fear.Act.TORTURE) {
			int chance = Fear.guardChance(effective(world.getServer(), player.getUuid(), where), Message.strength(world.getServer(), district(where)));
			if (world.random.nextInt(100) < chance) {
				guards(world, player, at);
			}
		}
	}

	/** The village's golems come for the player. */
	static void guards(ServerWorld world, ServerPlayerEntity player, Vec3d near) {
		for (IronGolemEntity golem : world.getEntitiesByClass(IronGolemEntity.class, Box.of(near, 80, 40, 80), IronGolemEntity::isAlive)) {
			if (golem.getTarget() == null && !player.isCreative()) {
				golem.setTarget(player);
			}
		}
	}

	/** A survivor tells the others, who think the worse of the player for it. */
	static void gossip(ServerWorld world, ServerPlayerEntity player, VillagerEntity survivor) {
		long listeners = world.getEntitiesByClass(LivingEntity.class, survivor.getBoundingBox().expand(10), each -> each != survivor && witness(each)).size();
		add(world, player, survivor.getBlockPos(), Fear.gain(Fear.Act.BEATING, (int) listeners));
	}

	// ---------------------------------------------------------------- what villagers do

	private static void tick(ServerWorld world) {
		long now = world.getTime();
		for (ServerPlayerEntity player : world.getPlayers()) {
			if (player.isSpectator() || !player.isAlive()) {
				continue;
			}
			if ((now + player.getId()) % 20 == 0) {
				int score = effective(world.getServer(), player.getUuid(), player.getBlockPos());
				if (Fear.level(score) >= 2) {
					avoid(world, player, score);
				}
				if ((now / 20 + player.getId()) % 10 == 0 && score >= Fear.MOB_FROM) {
					mob(world, player, score, now);
				}
			}
		}
		if (!ARMED.isEmpty() && now % 100 == 0) {
			for (VillagerEntity villager : new ArrayList<>(ARMED.keySet())) {
				if (villager.getWorld() == world && (now > ARMED.get(villager) || !FightBack.fighting(villager) || !villager.isAlive())) {
					villager.equipStack(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
					ARMED.remove(villager);
				}
			}
		}
	}

	/** Villagers who are afraid keep their distance: they cross the street, or at the worst run. */
	private static void avoid(ServerWorld world, ServerPlayerEntity player, int score) {
		int done = 0;
		for (VillagerEntity villager : world.getEntitiesByClass(VillagerEntity.class, player.getBoundingBox().expand(9), each -> each.isAlive() && !each.isBaby() && !Captive.held(each)
				&& !Holdup.afraid(each) && !each.hasCustomer() && !Intimacy.busy(each) && !FightBack.fighting(each))) {
			int courage = Resolve.courage(Person.bits(villager));
			if (done >= 6 || villager.squaredDistanceTo(player) > 49) {
				continue;
			}
			if (Fear.flees(score, courage)) {
				Trauma.frighten(villager);
				done++;
			} else if (Fear.avoids(score, courage)) {
				Vec3d away = villager.getPos().subtract(player.getPos()).multiply(1, 0, 1);
				away = away.lengthSquared() < 1.0e-4 ? new Vec3d(1, 0, 0) : away.normalize().multiply(8);
				villager.getBrain().remember(MemoryModuleType.WALK_TARGET, new WalkTarget(villager.getPos().add(away), 0.6f, 1));
				done++;
			}
		}
	}

	/** Whether the village turns on the player: the brave of it come, with what tools they have. */
	private static void mob(ServerWorld world, ServerPlayerEntity player, int score, long now) {
		MinecraftServer server = world.getServer();
		CrimeState state = CrimeState.of(server);
		CrimeState.Player data = state.player(player.getUuid());
		long district = district(player.getBlockPos());
		Fear.Standing standing = data.standing.getOrDefault(district, Fear.Standing.NONE);
		int bonus = Display.mobBonus(score, Message.strength(server, district)) + (state.resisting.getOrDefault(district, 0L) > now ? 25 : 0);
		if (!Fear.mobs(score, world.random.nextInt(100), now - standing.mobbedAt(), bonus)) {
			return;
		}
		List<VillagerEntity> pool = new ArrayList<>(world.getEntitiesByClass(VillagerEntity.class, player.getBoundingBox().expand(32), each -> each.isAlive() && !each.isBaby() && !Captive.held(each)));
		pool.removeIf(each -> {
			int courage = Resolve.courage(Person.bits(each));
			boolean marked = player.getUuid().equals(Scars.grudge(each));
			return !(courage >= 40 || marked && Injuries.joinsMob(Injuries.grudge(courage, true), courage));
		});
		pool.sort((a, b) -> Double.compare(a.squaredDistanceTo(player), b.squaredDistanceTo(player)));
		int came = 0;
		for (VillagerEntity villager : pool) {
			if (came >= Fear.mobSize(score)) {
				break;
			}
			if (FightBack.mob(world, villager, player)) {
				arm(villager, now);
				came++;
			}
		}
		if (came == 0) {
			return;
		}
		data.standing.put(district, standing.with(standing.now(now), now).mobbed(now));
		state.markDirty();
		if (Fear.level(score) >= 3) {
			guards(world, player, player.getPos());
		}
		player.sendMessage(Text.translatable("golfgti.msg.mob"), false);
	}

	private static void arm(VillagerEntity villager, long now) {
		if (villager.getMainHandStack().isEmpty()) {
			villager.equipStack(EquipmentSlot.MAINHAND, new ItemStack(TOOLS[MathHelper.clamp(villager.getRandom().nextInt(TOOLS.length), 0, TOOLS.length - 1)]));
			villager.setEquipmentDropChance(EquipmentSlot.MAINHAND, 0f);
			ARMED.put(villager, now + MOB_FOR);
		}
	}

	/** A trader's answer to a player who is feared or held a grudge against: null to go on, or a refusal. Fear also buys a discount. */
	public static ActionResult trade(ServerPlayerEntity player, LivingEntity entity) {
		if (!(entity instanceof VillagerEntity villager) || villager.isBaby() || !villager.isAlive()) {
			return null;
		}
		MinecraftServer server = player.getServer();
		boolean grudge = player.getUuid().equals(Scars.grudge(villager));
		int score = effective(server, player.getUuid(), villager.getBlockPos());
		if (grudge || Fear.silent(score, Resolve.courage(Person.bits(villager)))) {
			villager.setHeadRollingTimeLeft(40);
			villager.playSound(net.minecraft.sound.SoundEvents.ENTITY_VILLAGER_NO, 1f, villager.getSoundPitch());
			player.sendMessage(Text.translatable(grudge ? "golfgti.msg.grudge_refuses" : "golfgti.msg.too_afraid"), true);
			return ActionResult.FAIL;
		}
		int discount = Fear.discount(score);
		long now = server.getOverworld().getTime();
		if (discount > 0 && now - DISCOUNTED.getOrDefault(villager, -100000L) > Fear.DAY) {
			DISCOUNTED.put(villager, now);
			villager.getGossip().startGossip(player.getUuid(), VillageGossipType.MAJOR_POSITIVE, discount);
		}
		return null;
	}

	/** The player's standing here, in words. */
	public static Text standing(MinecraftServer server, ServerPlayerEntity player) {
		int score = effective(server, player.getUuid(), player.getBlockPos());
		return Text.translatable("golfgti.msg.standing_here", Text.translatable("golfgti.standing.level." + Fear.level(score)), score);
	}
}
