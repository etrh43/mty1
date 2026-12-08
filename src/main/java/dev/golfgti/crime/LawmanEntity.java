package dev.golfgti.crime;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import dev.golfgti.GolfGti;
import dev.golfgti.combat.BodyArmor;
import dev.golfgti.combat.Melee;
import dev.golfgti.combat.Shotgun;
import net.minecraft.block.BlockState;
import net.minecraft.block.DoorBlock;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.NoPenaltyTargeting;
import net.minecraft.entity.ai.goal.LongDoorInteractGoal;
import net.minecraft.entity.ai.goal.SwimGoal;
import net.minecraft.entity.ai.pathing.MobNavigation;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtHelper;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * One of the law: a bank's guard or a village constable (the same man in another coat; which, his entity type says).
 *
 * <p>He has a round he walks and things he does about what he perceives. What he perceives is what is before his face and in
 * sight, or close enough to hear ({@link Statute#perceives}): he can be got behind. What he does about a player follows the
 * player's heat, what they hold and, for a guard, where in his bank they are ({@link Statute#force}): he watches a suspect,
 * orders an armed one or one behind the counter to stop it and waits a little, bars the strongroom door and shoves, takes the
 * baton to one who is wanted and draws on one who is dangerous. A gun pointed at him before he has drawn may make him put his
 * hands up, for as long as he is covered. He loses a man who gets out of his sight and searches where he last saw him. He
 * takes whoever gives up (sneaking, empty-handed) or is beaten down to three hearts: a fine, and out of the bank.
 */
public class LawmanEntity extends PathAwareEntity {
	/** How he holds himself, for the client to draw. */
	public static final int EASE = 0, ALERT = 1, HALT = 2, BATON = 3, AIM = 4, HANDS_UP = 5, RADIO = 6;
	private static final TrackedData<Integer> STANCE = DataTracker.registerData(LawmanEntity.class, TrackedDataHandlerRegistry.INTEGER);

	private enum Mode {
		/** On his round. */
		DUTY,
		/** An eye on a suspect. */
		WATCH,
		/** Has told someone to stop it and is waiting. */
		CONFRONT,
		/** After someone with the baton. */
		SUBDUE,
		/** Gun drawn. */
		ENGAGE,
		/** Lost them: looking where they were last seen. */
		SEARCH,
		/** Hands up under a gun. */
		YIELD,
		/** On the way to an alarm or a shot. */
		RESPOND,
		/** Shooting a monster in the village. */
		VERMIN
	}

	private static final double WALK = 0.62, HURRY = 1.0, RUN = 1.08;
	/** How far from the middle of his beat a constable goes, and from his bank a guard after someone. */
	private static final int BEAT = 40, LEASH = 28;
	/** A baton is blunt: its blow stays under what opens a wound to be dressed ({@code Trauma.MAULED}). */
	private static final float BLOW = 2.6f, BULLET = 7f;

	private Mode mode = Mode.DUTY;
	private UUID wanted;
	private LivingEntity quarry;
	/** The middle of his beat, his post in the bank (1 or 2; 0 a constable), and the bank's safe once it has been found. */
	private BlockPos home;
	private int slot;
	private BlockPos safe;
	private Direction facing;
	private long searchAt;
	/** Where he is in his round, when he next moves on, and whether he is standing a while. */
	private int leg;
	private long nextAt;
	private boolean pausing;
	/** Until when an order stands, when he may next shove, strike, fire and speak, and the strike he has begun. */
	private long deadline;
	private long shoveAt;
	private long strikeAt;
	private int windup;
	private long fireAt;
	private long saidAt;
	/** Ticks the one he is after has had their hands empty and their head down. */
	private int giving;
	/** Ticks uncovered with his hands up. */
	private int nerve;
	/** Hurt by a player with his hands up: he does not put them up again. */
	private boolean provoked;
	private Vec3d lastSeen;
	private long lastSeenAt;
	private long until;
	private int radio;
	/** Whom he has told what lately, and whom he has wished a good day. */
	private final Map<UUID, Long> told = new HashMap<>();
	private final Map<UUID, Long> greeted = new HashMap<>();

	/** Client side: the stance he is leaving, and how far he has come into the one he has. */
	public int stanceFrom;
	public int stanceNow;
	public float stanceBlend = 1f;
	public float stanceBlendBefore = 1f;

	public LawmanEntity(EntityType<? extends LawmanEntity> type, World world) {
		super(type, world);
		setPersistent();
		if (getNavigation() instanceof MobNavigation navigation) {
			navigation.setCanPathThroughDoors(true);
		}
		setEquipmentDropChance(EquipmentSlot.MAINHAND, 0f);
	}

	public static DefaultAttributeContainer.Builder attributes(double armor) {
		return MobEntity.createMobAttributes().add(EntityAttributes.GENERIC_MAX_HEALTH, 30.0).add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.34)
				.add(EntityAttributes.GENERIC_FOLLOW_RANGE, 40.0).add(EntityAttributes.GENERIC_ARMOR, armor).add(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE, 0.3);
	}

	/** Puts one of the law on duty. */
	static LawmanEntity post(ServerWorld world, EntityType<LawmanEntity> type, Vec3d at, float yaw, int slot, BlockPos home) {
		LawmanEntity lawman = type.create(world);
		if (lawman == null) {
			return null;
		}
		lawman.refreshPositionAndAngles(at.x, at.y, at.z, yaw, 0f);
		lawman.headYaw = yaw;
		lawman.bodyYaw = yaw;
		lawman.slot = slot;
		lawman.home = home;
		world.spawnEntity(lawman);
		return lawman;
	}

	@Override
	protected void initDataTracker(DataTracker.Builder builder) {
		super.initDataTracker(builder);
		builder.add(STANCE, EASE);
	}

	@Override
	protected void initGoals() {
		this.goalSelector.add(0, new SwimGoal(this));
		this.goalSelector.add(1, new LongDoorInteractGoal(this, true));
	}

	public boolean guard() {
		return getType() == Law.GUARD;
	}

	public int slot() {
		return this.slot;
	}

	public int stance() {
		return this.dataTracker.get(STANCE);
	}

	/** Which of the two faces of his kind he has. */
	public int look() {
		return (int) (getUuid().getLeastSignificantBits() & 1);
	}

	private void stand(int stance) {
		if (stance() != stance) {
			this.dataTracker.set(STANCE, stance);
		}
	}

	/** On his feet and free to act: one with his hands up sees, but does nothing about it. */
	boolean fit() {
		return isAlive() && this.mode != Mode.YIELD;
	}

	@Override
	public boolean canImmediatelyDespawn(double distanceSquared) {
		return false;
	}

	@Override
	public void writeCustomDataToNbt(NbtCompound nbt) {
		super.writeCustomDataToNbt(nbt);
		nbt.putByte("Slot", (byte) this.slot);
		if (this.home != null) {
			nbt.put("Home", NbtHelper.fromBlockPos(this.home));
		}
	}

	@Override
	public void readCustomDataFromNbt(NbtCompound nbt) {
		super.readCustomDataFromNbt(nbt);
		this.slot = nbt.getByte("Slot");
		NbtHelper.toBlockPos(nbt, "Home").ifPresent(pos -> this.home = pos);
	}

	// ---------------------------------------------------------------- the client's blend

	@Override
	public void tick() {
		super.tick();
		if (getWorld().isClient) {
			int stance = stance();
			if (stance != this.stanceNow) {
				this.stanceFrom = this.stanceNow;
				this.stanceNow = stance;
				this.stanceBlend = 0f;
			}
			this.stanceBlendBefore = this.stanceBlend;
			this.stanceBlend = Math.min(1f, this.stanceBlend + 0.16f);
		}
	}

	// ---------------------------------------------------------------- what he perceives

	private boolean dark(BlockPos pos) {
		return getWorld().getLightLevel(pos) < 6;
	}

	/** Whether he notices the player as they are now: before his face and in sight, or near enough to hear. */
	boolean notices(PlayerEntity player) {
		double distance = distanceTo(player);
		if (distance > Statute.SIGHT + 2) {
			return false;
		}
		double to = MathHelper.atan2(player.getZ() - getZ(), player.getX() - getX()) * 180.0 / Math.PI - 90.0;
		double angle = MathHelper.wrapDegrees(to - this.headYaw);
		boolean alert = hunting() && player.getUuid().equals(this.wanted);
		return Statute.perceives(distance, angle, canSee(player), player.isSneaking(), dark(player.getBlockPos()), alert);
	}

	private boolean hunting() {
		return this.mode == Mode.SUBDUE || this.mode == Mode.ENGAGE || this.mode == Mode.CONFRONT || this.mode == Mode.WATCH;
	}

	/** Whether the player has a gun on him: in hand, close, in sight and pointed his way. */
	private boolean coveredBy(PlayerEntity player) {
		if (Law.arms(player) != Statute.Arms.GUN || squaredDistanceTo(player) > 9 * 9 || !player.canSee(this)) {
			return false;
		}
		Vec3d to = getEyePos().subtract(player.getEyePos()).normalize();
		return player.getRotationVec(1f).dotProduct(to) > 0.95;
	}

	/** Another of the law near who sees the player and is on his feet. */
	private boolean backed(ServerWorld world, PlayerEntity player) {
		return !world.getEntitiesByClass(LawmanEntity.class, getBoundingBox().expand(12, 4, 12),
				each -> each != this && each.fit() && each.canSee(player)).isEmpty();
	}

	private ServerPlayerEntity player(ServerWorld world) {
		return this.wanted != null && world.getPlayerByUuid(this.wanted) instanceof ServerPlayerEntity player && player.isAlive() && !player.isSpectator()
				&& !player.isCreative() ? player : null;
	}

	// ---------------------------------------------------------------- his bank

	private void findSafe(ServerWorld world, long now) {
		if (this.safe != null && world.getBlockState(this.safe).isOf(Bank.SAFE)) {
			return;
		}
		this.safe = null;
		if (!guard() || now < this.searchAt) {
			return;
		}
		this.searchAt = now + 200;
		BlockPos middle = this.home == null ? getBlockPos() : this.home;
		for (BlockPos pos : BlockPos.iterateOutwards(middle, 12, 4, 12)) {
			BlockState state = world.getBlockState(pos);
			if (state.isOf(Bank.SAFE) && state.get(SafeBlock.BANK)) {
				this.safe = pos.toImmutable();
				this.facing = state.get(SafeBlock.FACING);
				return;
			}
		}
	}

	private Statute.Zone zone(BlockPos pos) {
		if (this.safe == null) {
			return Statute.Zone.OUTSIDE;
		}
		Direction right = this.facing.rotateYClockwise();
		int dx = pos.getX() - this.safe.getX();
		int dz = pos.getZ() - this.safe.getZ();
		return Statute.zone(dx * this.facing.getOffsetX() + dz * this.facing.getOffsetZ(), dx * right.getOffsetX() + dz * right.getOffsetZ(),
				pos.getY() - this.safe.getY());
	}

	private Vec3d spot(int[] steps) {
		Direction right = this.facing.rotateYClockwise();
		return Vec3d.ofBottomCenter(this.safe).add(this.facing.getOffsetX() * steps[0] + right.getOffsetX() * steps[1], 0,
				this.facing.getOffsetZ() * steps[0] + right.getOffsetZ() * steps[1]);
	}

	/** Where the player is put on arrest: out of the back rooms of this guard's bank, if that is where they are. */
	Vec3d putOut(PlayerEntity player) {
		Statute.Zone zone = zone(player.getBlockPos());
		return zone == Statute.Zone.STAFF || zone == Statute.Zone.VAULT ? spot(Statute.putOut()) : null;
	}

	/** Opens the strongroom door once he has come up to it: he has to go in after someone. */
	private void unbar(ServerWorld world) {
		BlockPos door = BlockPos.ofFloored(spot(Statute.vaultDoor()));
		BlockState state = world.getBlockState(door);
		if (state.getBlock() instanceof DoorBlock block && !state.get(DoorBlock.OPEN) && squaredDistanceTo(Vec3d.ofCenter(door)) < 3 * 3) {
			block.setOpen(this, world, state, door, true);
		}
	}

	/** The strongroom door is kept shut while nobody is in the doorway or beyond it. */
	private void tendDoor(ServerWorld world) {
		BlockPos door = BlockPos.ofFloored(spot(Statute.vaultDoor()));
		BlockState state = world.getBlockState(door);
		if (!(state.getBlock() instanceof DoorBlock block) || !state.get(DoorBlock.OPEN) || squaredDistanceTo(Vec3d.ofCenter(door)) > 6 * 6) {
			return;
		}
		for (PlayerEntity player : world.getPlayers()) {
			if (zone(player.getBlockPos()) == Statute.Zone.VAULT) {
				return;
			}
		}
		// Nor on one of his own who went in after somebody
		for (LawmanEntity other : world.getEntitiesByClass(LawmanEntity.class, new net.minecraft.util.math.Box(door).expand(4), LawmanEntity::isAlive)) {
			if (zone(other.getBlockPos()) == Statute.Zone.VAULT) {
				return;
			}
		}
		block.setOpen(this, world, state, door, false);
	}

	/** Walks onto a place itself; the game's own way of asking stops a block short of it. */
	private void go(Vec3d spot, double speed) {
		getNavigation().startMovingAlong(getNavigation().findPathTo(spot.x, spot.y, spot.z, 0), speed);
	}

	// ---------------------------------------------------------------- speech

	private void say(ServerPlayerEntity player, String line) {
		long now = getWorld().getTime();
		if (player == null || now - this.saidAt < 30) {
			return;
		}
		this.saidAt = now;
		player.sendMessage(Text.translatable("golfgti.law.says", getName(), Text.translatable("golfgti.law." + line + "." + (1 + this.random.nextInt(3)))), false);
	}

	/** A word into the radio: a moment with his hand at his shoulder, and the rest of the law within call hears of it. */
	private void call() {
		this.radio = 24;
		getWorld().playSound(null, getBlockPos(), SoundEvents.BLOCK_NOTE_BLOCK_HAT.value(), SoundCategory.NEUTRAL, 0.5f, 0.6f);
	}

	// ---------------------------------------------------------------- the tick

	@Override
	protected void mobTick() {
		super.mobTick();
		if (!(getWorld() instanceof ServerWorld world) || !isAlive()) {
			return;
		}
		long now = world.getTime();
		if (this.home == null) {
			this.home = getBlockPos();
		}
		findSafe(world, now);
		if (this.radio > 0) {
			this.radio--;
		}
		switch (this.mode) {
			case DUTY -> duty(world, now);
			case WATCH -> watch(world, now);
			case CONFRONT -> confront(world, now);
			case SUBDUE -> subdue(world, now);
			case ENGAGE -> engage(world, now);
			case SEARCH -> search(world, now);
			case YIELD -> handsUp(world, now);
			case RESPOND -> responding(world, now);
			case VERMIN -> vermin(world, now);
		}
		if (this.radio > 0 && this.mode != Mode.YIELD) {
			stand(RADIO);
		}
	}

	private void to(Mode mode) {
		this.mode = mode;
		this.windup = 0;
		this.giving = 0;
		if (mode != Mode.ENGAGE && mode != Mode.VERMIN) {
			holster();
		}
	}

	private void offDuty() {
		this.wanted = null;
		this.quarry = null;
		this.pausing = false;
		this.nextAt = getWorld().getTime() + 40;
		to(Mode.DUTY);
		stand(EASE);
	}

	private void draw() {
		if (getMainHandStack().isEmpty()) {
			equipStack(EquipmentSlot.MAINHAND, new ItemStack(GolfGti.REVOLVER));
			getWorld().playSound(null, getBlockPos(), SoundEvents.ITEM_ARMOR_EQUIP_LEATHER.value(), SoundCategory.NEUTRAL, 0.7f, 1.3f);
		}
	}

	private void holster() {
		if (!getMainHandStack().isEmpty()) {
			equipStack(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
		}
	}

	/** The player who most wants seeing to among those he notices, and nobody if none of them wants any. */
	private ServerPlayerEntity pressing(ServerWorld world) {
		ServerPlayerEntity worst = null;
		int grade = 0;
		for (ServerPlayerEntity player : world.getPlayers()) {
			if (!player.isAlive() || player.isSpectator() || player.isCreative() || !notices(player)) {
				continue;
			}
			if (Law.heat(player) > 0) {
				Law.seen(player);
			}
			int force = coveredBy(player) ? 9 : Statute.force(Law.heat(player), Law.arms(player), zone(player.getBlockPos()), guard()).ordinal();
			if (force > grade || force == grade && worst != null && squaredDistanceTo(player) < squaredDistanceTo(worst)) {
				worst = player;
				grade = force;
			}
		}
		return grade == 0 ? null : worst;
	}

	/** Does about the player what the rules say. False if they say nothing is to be done. */
	private boolean react(ServerWorld world, ServerPlayerEntity player, long now) {
		if (coveredBy(player) && this.mode != Mode.ENGAGE) {
			this.wanted = player.getUuid();
			if (Statute.yields(Statute.courage(getUuid().getLeastSignificantBits()), guard(), this.provoked || !getMainHandStack().isEmpty(), backed(world, player))) {
				this.nerve = 0;
				to(Mode.YIELD);
				stand(HANDS_UP);
				getNavigation().stop();
				say(player, "yield");
			} else {
				Law.offence(player, Statute.Offence.MENACE, getPos());
				open(player, now);
			}
			return true;
		}
		Statute.Zone zone = zone(player.getBlockPos());
		switch (Statute.force(Law.heat(player), Law.arms(player), zone, guard())) {
			case FIREARM -> open(player, now);
			case BATON -> {
				if (zone == Statute.Zone.VAULT && Law.heat(player) < Statute.WANTED) {
					Law.offence(player, Statute.Offence.TRESPASS, getPos());
				}
				if (this.mode != Mode.SUBDUE && this.mode != Mode.ENGAGE) {
					chase(player, now);
				}
			}
			case ORDER -> {
				if (this.mode != Mode.CONFRONT || !player.getUuid().equals(this.wanted)) {
					Statute.Arms arms = Law.arms(player);
					boolean lately = now - this.told.getOrDefault(player.getUuid(), -10000L) < 1200;
					this.wanted = player.getUuid();
					this.deadline = now + Statute.patience(lately, arms);
					this.told.put(player.getUuid(), now);
					to(Mode.CONFRONT);
					stand(HALT);
					getNavigation().stop();
					say(player, zone == Statute.Zone.STAFF ? lately ? "staff_again" : "staff" : lately ? "armed_again" : "armed");
				}
			}
			case WATCH -> {
				if (this.mode != Mode.WATCH) {
					this.wanted = player.getUuid();
					this.until = now + 300;
					to(Mode.WATCH);
					stand(ALERT);
				}
			}
			case NONE -> {
				return false;
			}
		}
		return true;
	}

	/** After the player with the baton. */
	private void chase(ServerPlayerEntity player, long now) {
		this.wanted = player.getUuid();
		this.lastSeen = player.getPos();
		this.lastSeenAt = now;
		this.strikeAt = now + 10;
		to(Mode.SUBDUE);
		stand(BATON);
		call();
		say(player, "halt");
	}

	/** Draws on the player. */
	private void open(ServerPlayerEntity player, long now) {
		if (this.mode == Mode.ENGAGE && player.getUuid().equals(this.wanted)) {
			return;
		}
		this.wanted = player.getUuid();
		this.lastSeen = player.getPos();
		this.lastSeenAt = now;
		to(Mode.ENGAGE);
		draw();
		stand(AIM);
		// Time to drop it before the first shot
		this.fireAt = now + (Law.heat(player) >= Statute.DANGEROUS ? 16 : 34);
		call();
		say(player, "drop");
	}

	// ---------------------------------------------------------------- on duty

	private void duty(ServerWorld world, long now) {
		if ((now + getId()) % 5 == 0) {
			if (!guard()) {
				LivingEntity pest = pest(world);
				if (pest != null) {
					this.quarry = pest;
					to(Mode.VERMIN);
					draw();
					stand(AIM);
					this.fireAt = now + 14;
					return;
				}
			}
			ServerPlayerEntity player = pressing(world);
			if (player != null && react(world, player, now)) {
				return;
			}
			greet(world, now);
		}
		stand(EASE);
		if (this.safe != null) {
			round(world, now);
		} else {
			beat(world, now);
		}
	}

	/** A guard's round in his bank: from place to place, standing a while at each with his back to the wall he keeps. */
	private void round(ServerWorld world, long now) {
		int[][] round = Statute.round(this.slot == 1 ? 1 : 2);
		Vec3d spot = spot(round[this.leg % round.length]);
		if (zone(getBlockPos()) == Statute.Zone.VAULT) {
			// Went in after somebody: he lets himself out
			unbar(world);
		}
		if (squaredDistanceTo(spot) > 0.7 * 0.7) {
			if (getNavigation().isIdle() || now % 20 == 0) {
				go(spot, WALK);
			}
			this.pausing = false;
		} else {
			if (!this.pausing) {
				this.pausing = true;
				this.nextAt = now + (this.slot == 1 ? 300 + this.random.nextInt(260) : 100 + this.random.nextInt(160));
				getNavigation().stop();
			}
			PlayerEntity near = world.getClosestPlayer(this, 7.0);
			if (near != null && notices(near)) {
				getLookControl().lookAt(near, 20f, 20f);
			} else {
				// Toward the hall, which is where trouble comes from
				Vec3d hall = spot(new int[] {8, 0});
				getLookControl().lookAt(hall.x, getEyeY(), hall.z, 6f, 10f);
			}
			if (now >= this.nextAt) {
				this.leg = (this.leg + 1) % round.length;
				this.pausing = false;
			}
		}
		if (now % 20 == 0) {
			tendDoor(world);
		}
	}

	/** A constable's beat: to one of the village, or somewhere about, a pause to look round, and on; never far from its middle. */
	private void beat(ServerWorld world, long now) {
		if (!getNavigation().isIdle()) {
			return;
		}
		if (!this.pausing) {
			this.pausing = true;
			this.nextAt = now + 80 + this.random.nextInt(200);
			return;
		}
		PlayerEntity near = world.getClosestPlayer(this, 6.0);
		if (near != null && notices(near)) {
			getLookControl().lookAt(near, 20f, 20f);
		}
		if (now < this.nextAt) {
			return;
		}
		this.pausing = false;
		Vec3d to = null;
		if (squaredDistanceTo(Vec3d.ofBottomCenter(this.home)) > BEAT * BEAT) {
			to = Vec3d.ofBottomCenter(this.home);
		} else if (this.random.nextInt(5) < 2) {
			List<VillagerEntity> folk = world.getEntitiesByClass(VillagerEntity.class, getBoundingBox().expand(24, 6, 24), each -> each.isAlive() && !each.isSleeping());
			if (!folk.isEmpty()) {
				to = folk.get(this.random.nextInt(folk.size())).getPos();
			}
		}
		if (to == null) {
			to = NoPenaltyTargeting.find(this, 12, 5);
		}
		if (to != null && to.squaredDistanceTo(Vec3d.ofBottomCenter(this.home)) <= (BEAT + 8) * (BEAT + 8)) {
			getNavigation().startMovingTo(to.x, to.y, to.z, WALK);
		}
	}

	private void greet(ServerWorld world, long now) {
		PlayerEntity near = world.getClosestPlayer(this, 4.0);
		if (near instanceof ServerPlayerEntity player && !player.isSpectator() && Law.heat(player) == 0 && notices(player)
				&& now - this.greeted.getOrDefault(player.getUuid(), -100000L) > 6000) {
			this.greeted.put(player.getUuid(), now);
			say(player, guard() ? "greet_guard" : world.isDay() ? "greet_day" : "greet_night");
		}
	}

	/** A monster in the village, in sight: a constable's business. */
	private LivingEntity pest(ServerWorld world) {
		LivingEntity nearest = null;
		for (LivingEntity each : world.getEntitiesByClass(LivingEntity.class, getBoundingBox().expand(14, 5, 14), each -> each instanceof Monster && each.isAlive())) {
			if (canSee(each) && (nearest == null || squaredDistanceTo(each) < squaredDistanceTo(nearest))) {
				nearest = each;
			}
		}
		return nearest;
	}

	// ---------------------------------------------------------------- watching and ordering

	private void watch(ServerWorld world, long now) {
		ServerPlayerEntity player = player(world);
		if (player == null || now > this.until || squaredDistanceTo(player) > 24 * 24) {
			offDuty();
			return;
		}
		getLookControl().lookAt(player, 30f, 30f);
		stand(ALERT);
		if (!guard() && now % 20 == 0) {
			// A constable keeps a suspect in sight from a few steps off
			if (squaredDistanceTo(player) > 7 * 7) {
				getNavigation().startMovingTo(player, WALK * 1.25);
			} else {
				getNavigation().stop();
			}
		}
		if ((now + getId()) % 5 == 0) {
			if (notices(player)) {
				Law.seen(player);
			}
			ServerPlayerEntity worst = pressing(world);
			if (worst == null) {
				if (Law.heat(player) == 0) {
					offDuty();
				}
			} else if (worst != player || Statute.force(Law.heat(player), Law.arms(player), zone(player.getBlockPos()), guard()) != Statute.Force.WATCH
					|| coveredBy(player)) {
				react(world, worst, now);
			}
		}
	}

	private void confront(ServerWorld world, long now) {
		ServerPlayerEntity player = player(world);
		if (player == null || squaredDistanceTo(player) > 20 * 20) {
			offDuty();
			return;
		}
		getLookControl().lookAt(player, 30f, 30f);
		stand(HALT);
		if (coveredBy(player)) {
			react(world, player, now);
			return;
		}
		Statute.Zone zone = zone(player.getBlockPos());
		Statute.Force force = Statute.force(Law.heat(player), Law.arms(player), zone, guard());
		if (force.ordinal() > Statute.Force.ORDER.ordinal()) {
			react(world, player, now);
			return;
		}
		if (force != Statute.Force.ORDER) {
			say(player, "thanks");
			offDuty();
			return;
		}
		if (zone == Statute.Zone.STAFF && this.safe != null) {
			// Between them and the strongroom door, and anyone who comes up to it is put back
			Vec3d bar = spot(Statute.barring());
			if (squaredDistanceTo(bar) > 0.6 * 0.6 && now % 10 == 0) {
				go(bar, HURRY);
			}
			if (player.squaredDistanceTo(bar) < 1.7 * 1.7 && squaredDistanceTo(player) < 2.4 * 2.4 && now >= this.shoveAt) {
				this.shoveAt = now + 16;
				swingHand(Hand.OFF_HAND);
				player.takeKnockback(0.9, -this.facing.getOffsetX(), -this.facing.getOffsetZ());
				player.velocityModified = true;
				world.playSound(null, player.getBlockPos(), SoundEvents.ENTITY_PLAYER_ATTACK_NODAMAGE, SoundCategory.NEUTRAL, 0.8f, 0.8f);
				say(player, "back");
			}
		} else if (!guard() && now % 20 == 0) {
			if (squaredDistanceTo(player) > 6 * 6) {
				getNavigation().startMovingTo(player, HURRY);
			} else {
				getNavigation().stop();
			}
		}
		if (now >= this.deadline) {
			Law.offence(player, Statute.Offence.DEFIANCE, getPos());
			if (this.mode == Mode.CONFRONT) {
				react(world, player, now);
			}
		}
	}

	// ---------------------------------------------------------------- force

	/** Keeps track of the one he is after. False once they are lost, given up on, or taken. */
	private boolean follow(ServerWorld world, ServerPlayerEntity player, long now) {
		if (player == null || Law.heat(player) == 0) {
			offDuty();
			return false;
		}
		if (notices(player)) {
			Law.seen(player);
			this.lastSeen = player.getPos();
			this.lastSeenAt = now;
		} else if (now - this.lastSeenAt > 50) {
			this.until = now + 400;
			to(Mode.SEARCH);
			stand(ALERT);
			return false;
		}
		// A guard does not leave his bank to run a man down across the village: that is the constables' work
		if (guard() && squaredDistanceTo(Vec3d.ofBottomCenter(this.home)) > LEASH * LEASH) {
			say(player, "lost");
			offDuty();
			return false;
		}
		if (this.safe != null && zone(player.getBlockPos()) == Statute.Zone.VAULT) {
			unbar(world);
		}
		// Hands empty and head down: they are giving themselves up
		if (player.isSneaking() && Law.arms(player) == Statute.Arms.NONE && squaredDistanceTo(player) < 10 * 10) {
			if (++this.giving >= 30 && squaredDistanceTo(player) < 4 * 4) {
				take(player);
				return false;
			}
			if (this.giving > 4 && now % 10 == 0) {
				getNavigation().startMovingTo(player, WALK);
			}
			getLookControl().lookAt(player, 30f, 30f);
			return false;
		}
		this.giving = 0;
		return true;
	}

	private void take(ServerPlayerEntity player) {
		say(player, "arrest");
		Law.arrest(this, player);
		offDuty();
	}

	private void subdue(ServerWorld world, long now) {
		ServerPlayerEntity player = player(world);
		if (!follow(world, player, now)) {
			return;
		}
		Statute.Arms arms = Law.arms(player);
		if (Statute.level(Law.heat(player)) >= 3 || arms == Statute.Arms.GUN || arms == Statute.Arms.EXPLOSIVE) {
			open(player, now);
			return;
		}
		stand(BATON);
		getLookControl().lookAt(player, 30f, 30f);
		double distance = squaredDistanceTo(player);
		if (now % 8 == 0 && (distance > 1.6 * 1.6 || !canSee(player))) {
			// Close is not enough if a door's edge or a corner is between them
			getNavigation().startMovingTo(player, RUN);
		}
		if (this.windup > 0) {
			if (--this.windup == 0 && distance < 2.7 * 2.7 && canSee(player)) {
				float harm = Statute.baton(player.getHealth(), BLOW + this.random.nextFloat() * 1.3f);
				if (harm > 0f) {
					// Its own kind of harm, which the difficulty does not scale: the three hearts are left on any setting
					player.damage(getDamageSources().create(Law.BATON, this), harm);
					player.takeKnockback(0.35, getX() - player.getX(), getZ() - player.getZ());
					player.velocityModified = true;
				}
				if (Statute.subdued(player.getHealth())) {
					take(player);
				}
			}
		} else if (distance < 2.3 * 2.3 && now >= this.strikeAt && canSee(player)) {
			this.windup = 7;
			this.strikeAt = now + 24 + this.random.nextInt(14);
			swingHand(Hand.MAIN_HAND);
			world.playSound(null, getBlockPos(), SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, SoundCategory.NEUTRAL, 0.6f, 0.7f);
		}
	}

	private void engage(ServerWorld world, long now) {
		ServerPlayerEntity player = player(world);
		if (!follow(world, player, now)) {
			return;
		}
		Statute.Arms arms = Law.arms(player);
		if (Statute.level(Law.heat(player)) < 3 && arms != Statute.Arms.GUN && arms != Statute.Arms.EXPLOSIVE) {
			// The gun is away: the baton will do
			if (Statute.level(Law.heat(player)) >= 2) {
				chase(player, now);
			} else {
				offDuty();
			}
			return;
		}
		draw();
		stand(AIM);
		getLookControl().lookAt(player, 40f, 40f);
		double distance = distanceTo(player);
		boolean clear = canSee(player);
		boolean hurt = getHealth() < getMaxHealth() * 0.4f;
		if (now % 10 == 0) {
			if (hurt && distance < 9) {
				// Hit hard: he gives ground and calls for the others, and goes on shooting
				Vec3d away = getPos().add(getPos().subtract(player.getPos()).normalize().multiply(6));
				getNavigation().startMovingTo(away.x, away.y, away.z, HURRY);
				if (now % 60 == 0) {
					call();
					for (LawmanEntity other : world.getEntitiesByClass(LawmanEntity.class, getBoundingBox().expand(48, 12, 48), each -> each != this && each.fit())) {
						other.alert(player, getPos());
					}
				}
			} else if (!clear || distance > 11) {
				getNavigation().startMovingTo(player, RUN);
			} else {
				getNavigation().stop();
			}
		}
		if (clear && distance <= 20 && now >= this.fireAt) {
			this.fireAt = now + 24 + this.random.nextInt(18);
			shoot(world, player, distance, hurt);
		}
	}

	private void shoot(ServerWorld world, LivingEntity at, double distance, boolean hurt) {
		Vec3d muzzle = getEyePos().add(getRotationVec(1f).multiply(0.8)).add(0, -0.25, 0);
		world.playSound(null, getX(), getY(), getZ(), GolfGti.REVOLVER_FIRE, SoundCategory.HOSTILE, 2.2f, 0.95f + this.random.nextFloat() * 0.1f);
		world.spawnParticles(ParticleTypes.SMOKE, muzzle.x, muzzle.y, muzzle.z, 4, 0.03, 0.03, 0.03, 0.01);
		if (this.random.nextInt(100) >= Statute.hitChance(distance, at.isSprinting(), dark(at.getBlockPos()), hurt)) {
			return;
		}
		Melee.Zone zone = Statute.struck(this.random.nextInt(100));
		float harm = BodyArmor.stop(at, zone, Shotgun.Shell.MAGNUM, BULLET * zone.harm);
		at.damage(getDamageSources().create(GolfGti.SHOT, this), harm);
	}

	private void search(ServerWorld world, long now) {
		ServerPlayerEntity player = player(world);
		if (player == null || Law.heat(player) == 0 || now > this.until || this.lastSeen == null) {
			if (player != null) {
				say(player, "lost");
			}
			offDuty();
			return;
		}
		if (notices(player)) {
			Law.seen(player);
			this.lastSeenAt = now;
			this.lastSeen = player.getPos();
			if (!react(world, player, now)) {
				offDuty();
			}
			return;
		}
		stand(ALERT);
		if (squaredDistanceTo(this.lastSeen) > 2.5 * 2.5) {
			if (now % 10 == 0) {
				getNavigation().startMovingTo(this.lastSeen.x, this.lastSeen.y, this.lastSeen.z, HURRY);
			}
		} else if (now % 30 == 0) {
			// Arrived and nobody there: he turns about, looking, and tries a little further on
			float turn = this.headYaw + 70f + this.random.nextFloat() * 60f;
			Vec3d look = getPos().add(-MathHelper.sin(turn * MathHelper.RADIANS_PER_DEGREE) * 6, 0, MathHelper.cos(turn * MathHelper.RADIANS_PER_DEGREE) * 6);
			getLookControl().lookAt(look.x, getEyeY(), look.z, 40f, 20f);
			if (this.random.nextInt(3) == 0) {
				Vec3d on = NoPenaltyTargeting.find(this, 6, 3);
				if (on != null) {
					this.lastSeen = on;
				}
			}
		}
	}

	private void handsUp(ServerWorld world, long now) {
		ServerPlayerEntity player = player(world);
		getNavigation().stop();
		stand(HANDS_UP);
		if (player != null) {
			getLookControl().lookAt(player, 30f, 30f);
		}
		boolean covered = player != null && coveredBy(player);
		if (covered) {
			this.nerve = Math.max(0, this.nerve - 2);
			return;
		}
		// The gun is off him: put away or out of reach counts for more than merely turned aside
		this.nerve += player == null || Law.arms(player) != Statute.Arms.GUN || squaredDistanceTo(player) > 12 * 12 ? 3 : 1;
		if (this.nerve < Statute.NERVE) {
			return;
		}
		to(Mode.DUTY);
		call();
		if (player == null) {
			offDuty();
			return;
		}
		if (this.safe != null) {
			Bank.alarm(world, this.safe, player);
		}
		Law.offence(player, Statute.Offence.MENACE, getPos());
		if (this.mode == Mode.DUTY) {
			this.lastSeen = player.getPos();
			this.lastSeenAt = now;
			react(world, player, now);
		}
	}

	private void responding(ServerWorld world, long now) {
		if (this.lastSeen == null || now > this.until) {
			offDuty();
			return;
		}
		stand(ALERT);
		if ((now + getId()) % 5 == 0) {
			ServerPlayerEntity player = pressing(world);
			if (player != null && react(world, player, now)) {
				return;
			}
		}
		if (squaredDistanceTo(this.lastSeen) > 3 * 3) {
			if (now % 10 == 0) {
				getNavigation().startMovingTo(this.lastSeen.x, this.lastSeen.y, this.lastSeen.z, RUN);
			}
		} else if (this.wanted != null) {
			this.until = now + 300;
			to(Mode.SEARCH);
		} else if (now % 40 == 0) {
			float turn = this.headYaw + 90f;
			getLookControl().lookAt(getX() - MathHelper.sin(turn * MathHelper.RADIANS_PER_DEGREE) * 6, getEyeY(),
					getZ() + MathHelper.cos(turn * MathHelper.RADIANS_PER_DEGREE) * 6, 40f, 20f);
		}
	}

	private void vermin(ServerWorld world, long now) {
		LivingEntity pest = this.quarry;
		if (pest == null || !pest.isAlive() || squaredDistanceTo(pest) > 20 * 20) {
			offDuty();
			return;
		}
		if ((now + getId()) % 10 == 0) {
			// People come before monsters
			ServerPlayerEntity player = pressing(world);
			if (player != null && Statute.force(Law.heat(player), Law.arms(player), zone(player.getBlockPos()), guard()).ordinal() >= Statute.Force.BATON.ordinal()
					&& react(world, player, now)) {
				this.quarry = null;
				return;
			}
		}
		draw();
		stand(AIM);
		getLookControl().lookAt(pest, 40f, 40f);
		double distance = distanceTo(pest);
		boolean clear = canSee(pest);
		if (now % 10 == 0) {
			if (distance < 4) {
				Vec3d away = getPos().add(getPos().subtract(pest.getPos()).normalize().multiply(5));
				getNavigation().startMovingTo(away.x, away.y, away.z, HURRY);
			} else if (!clear || distance > 12) {
				getNavigation().startMovingTo(pest, HURRY);
			} else {
				getNavigation().stop();
			}
		}
		if (clear && now >= this.fireAt) {
			this.fireAt = now + 22 + this.random.nextInt(12);
			shoot(world, pest, distance, false);
		}
	}

	// ---------------------------------------------------------------- what reaches him from outside

	/** Word of the player has come: something they did, where. He turns on them if he has them, and goes to look if not. */
	void alert(ServerPlayerEntity player, Vec3d at) {
		if (!isAlive() || !(getWorld() instanceof ServerWorld world) || this.mode == Mode.YIELD) {
			return;
		}
		if (guard() && this.home != null && at.squaredDistanceTo(Vec3d.ofBottomCenter(this.home)) > LEASH * LEASH) {
			return;
		}
		long now = world.getTime();
		boolean has = notices(player) || squaredDistanceTo(player) < 10 * 10 && canSee(player);
		Statute.Force force = Statute.force(Law.heat(player), Law.arms(player), zone(player.getBlockPos()), guard());
		if (has && force.ordinal() >= Statute.Force.BATON.ordinal()) {
			if (force == Statute.Force.FIREARM) {
				open(player, now);
			} else if (this.mode != Mode.SUBDUE && this.mode != Mode.ENGAGE) {
				chase(player, now);
			}
			return;
		}
		if (this.mode == Mode.SUBDUE || this.mode == Mode.ENGAGE) {
			return;
		}
		respond(at, player);
	}

	/** Goes to where something happened. */
	void respond(Vec3d at, ServerPlayerEntity player) {
		if (!isAlive() || this.mode == Mode.YIELD || this.mode == Mode.SUBDUE || this.mode == Mode.ENGAGE) {
			return;
		}
		if (guard() && this.home != null && at.squaredDistanceTo(Vec3d.ofBottomCenter(this.home)) > LEASH * LEASH) {
			return;
		}
		this.wanted = player == null ? null : player.getUuid();
		this.lastSeen = at;
		this.lastSeenAt = getWorld().getTime();
		this.until = getWorld().getTime() + 500;
		to(Mode.RESPOND);
		stand(ALERT);
	}

	/** The player has been taken, by him or another: it is over. */
	void standDown(ServerPlayerEntity player) {
		if (player.getUuid().equals(this.wanted) && this.mode != Mode.DUTY) {
			offDuty();
		}
	}

	@Override
	public boolean damage(DamageSource source, float amount) {
		boolean hit = super.damage(source, amount);
		if (hit && getWorld() instanceof ServerWorld world && source.getAttacker() instanceof ServerPlayerEntity player && !player.isCreative()) {
			boolean shot = source.isOf(GolfGti.SHOT) || source.isIn(DamageTypeTags.IS_EXPLOSION) || source.isIn(DamageTypeTags.IS_PROJECTILE)
					|| source.isIn(DamageTypeTags.IS_FIRE);
			if (this.mode == Mode.YIELD) {
				// Shot or struck with his hands up: there is nothing left to wait for
				this.provoked = true;
				to(Mode.DUTY);
			}
			Law.offence(player, isAlive() ? shot ? Statute.Offence.SHOOTING : Statute.Offence.ASSAULT : Statute.Offence.KILLING, getPos());
			if (isAlive() && this.mode != Mode.ENGAGE && this.mode != Mode.SUBDUE) {
				// He knows where that came from, seen or not
				this.lastSeen = player.getPos();
				this.lastSeenAt = world.getTime();
				this.wanted = player.getUuid();
				if (!react(world, player, world.getTime())) {
					respond(player.getPos(), player);
				}
			}
		}
		return hit;
	}

	/** Spoken to: what he has to say to the player as things stand. One who is wanted and empty-handed gives up this way too. */
	@Override
	protected ActionResult interactMob(PlayerEntity player, Hand hand) {
		if (hand != Hand.MAIN_HAND || !(player instanceof ServerPlayerEntity server) || !isAlive()) {
			return ActionResult.success(getWorld().isClient);
		}
		int level = Statute.level(Law.heat(server));
		if (this.mode == Mode.YIELD) {
			say(server, "yield");
		} else if (level >= 2 && Law.arms(server) == Statute.Arms.NONE && !server.isCreative()) {
			take(server);
		} else if (level >= 2) {
			say(server, "drop");
		} else if (level == 1) {
			say(server, "suspect");
		} else {
			say(server, guard() ? "greet_guard" : getWorld().isDay() ? "greet_day" : "greet_night");
		}
		return ActionResult.CONSUME;
	}
}
