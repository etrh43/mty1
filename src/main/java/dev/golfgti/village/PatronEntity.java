package dev.golfgti.village;

import java.util.List;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.ai.goal.LookAroundGoal;
import net.minecraft.entity.ai.goal.LookAtEntityGoal;
import net.minecraft.entity.ai.goal.SwimGoal;
import net.minecraft.entity.ai.goal.WanderAroundGoal;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtHelper;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * A guest of the Vanilla Unicorn: a grown man or woman out for the night, who finds a place before the stage,
 * watches whoever is at the pole, cheers, whistles, claps, now and then walks up to hand her an emerald, and now
 * and then goes to the bar. The barman sees to how many there are (see {@link BartenderEntity}). Like the staff, a
 * patron keeps to the club and cannot be hurt.
 */
public class PatronEntity extends PathAwareEntity {
	/** How many skins there are: the first four are men, the rest women. */
	public static final int LOOKS = 6;
	/** What he has just done, sent to the clients as an entity status: arms up, hands together, a hand held out. */
	public static final byte CHEER = 83;
	public static final byte CLAP = 84;
	public static final byte TIP = 85;
	public static final float REACTION_TICKS = 44f;
	/** How far from where he first stood a patron goes, and how far off he sees a dancer. */
	private static final int RANGE = 12;
	private static final double SIGHT = 12.0;
	/** How near her he comes to hand over a tip. */
	private static final double REACH = 2.8;
	private static final int WATCHING = 0, TIPPING = 1, TO_BAR = 2, AT_BAR = 3;
	private static final String HOME = "Home";
	private static final String LOOK = "Look";
	private static final TrackedData<Integer> LOOK_DATA = DataTracker.registerData(PatronEntity.class, TrackedDataHandlerRegistry.INTEGER);

	private boolean chosen;
	private DancerEntity watched;
	private int doing = WATCHING;
	/** Ticks until he next looks for a dancer, until he next does something, and left of what he is doing. */
	private int look;
	private int next = 100;
	private int timer;
	/** Client side: the last thing he did and the age it began at. */
	public byte reaction;
	public int reactionAge = -1000;

	public PatronEntity(EntityType<? extends PatronEntity> type, World world) {
		super(type, world);
		setPersistent();
	}

	@Override
	protected void initDataTracker(DataTracker.Builder builder) {
		super.initDataTracker(builder);
		builder.add(LOOK_DATA, 0);
	}

	@Override
	protected void initGoals() {
		this.goalSelector.add(0, new SwimGoal(this));
		this.goalSelector.add(2, new WanderAroundGoal(this, 0.5, 200) {
			@Override
			public boolean canStart() {
				return PatronEntity.this.watched == null && PatronEntity.this.doing == WATCHING && super.canStart();
			}
		});
		this.goalSelector.add(3, new LookAtEntityGoal(this, PlayerEntity.class, 5.0f, 0.05f));
		this.goalSelector.add(4, new LookAroundGoal(this));
	}

	/** Which of the skins is his. */
	public int look() {
		return Math.floorMod(this.dataTracker.get(LOOK_DATA), LOOKS);
	}

	public boolean female() {
		return look() >= 4;
	}

	/** Whether he has someone at the pole to look at: the client's model keeps time with the music then. */
	public boolean watching() {
		return this.watched != null;
	}

	@Override
	protected void mobTick() {
		super.mobTick();
		if (!this.chosen) {
			this.chosen = true;
			this.dataTracker.set(LOOK_DATA, this.random.nextInt(LOOKS));
		}
		if (!hasPositionTarget()) {
			setPositionTarget(getBlockPos(), RANGE);
		}
		if (--this.look <= 0) {
			this.look = 40;
			this.watched = find();
		}
		if (this.watched != null && (!this.watched.isAlive() || this.watched.mode() != DancerEntity.ON_POLE)) {
			this.watched = null;
		}
		switch (this.doing) {
			case TIPPING -> tip();
			case TO_BAR, AT_BAR -> bar();
			default -> watch();
		}
	}

	/** The nearest dancer at her pole on this floor. */
	private DancerEntity find() {
		List<DancerEntity> dancers = getWorld().getEntitiesByClass(DancerEntity.class, getBoundingBox().expand(SIGHT, 2.5, SIGHT),
				dancer -> dancer.isAlive() && dancer.mode() == DancerEntity.ON_POLE && !(dancer instanceof StreetwalkerEntity));
		DancerEntity nearest = null;
		for (DancerEntity dancer : dancers) {
			if (nearest == null || squaredDistanceTo(dancer) < squaredDistanceTo(nearest)) {
				nearest = dancer;
			}
		}
		return nearest;
	}

	/** Where he stands to watch her: between her and where he came in, a place of his own a few blocks off. */
	private Vec3d place(DancerEntity dancer) {
		BlockPos home = getPositionTarget();
		Vec3d out = new Vec3d(home.getX() + 0.5 - dancer.getX(), 0.0, home.getZ() + 0.5 - dancer.getZ());
		if (out.lengthSquared() < 1.0) {
			out = new Vec3d(1.0, 0.0, 0.0);
		}
		int own = Math.floorMod(getUuid().hashCode(), 1000);
		float turn = (own % 9 - 4) * 0.22f;
		double far = 3.0 + (own / 9 % 5) * 0.55;
		return dancer.getPos().add(out.normalize().rotateY(turn).multiply(far));
	}

	private void watch() {
		if (this.watched == null) {
			return;
		}
		Vec3d place = place(this.watched);
		double off = Math.hypot(place.x - getX(), place.z - getZ());
		if (off > 1.6 && getNavigation().isIdle() && this.age % 20 == 0) {
			getNavigation().startMovingTo(place.x, getY(), place.z, 0.5);
		}
		if (getNavigation().isIdle()) {
			getLookControl().lookAt(this.watched, 30f, 30f);
		}
		if (--this.next > 0 || !canSee(this.watched)) {
			return;
		}
		this.next = 240 + this.random.nextInt(480);
		int what = this.random.nextInt(20);
		if (what < 9) {
			react(CHEER);
		} else if (what < 13) {
			react(CLAP);
		} else if (what < 17) {
			this.doing = TIPPING;
			this.timer = 240;
		} else {
			this.doing = TO_BAR;
			this.timer = 300;
		}
	}

	/** He lets her know: the clients show it, and it is heard. */
	private void react(byte how) {
		getWorld().sendEntityStatus(this, how);
		if (how == CLAP) {
			playSound(Club.APPLAUSE, 0.5f, 0.95f + 0.1f * this.random.nextFloat());
		} else if (this.random.nextInt(3) == 0) {
			playSound(Club.WHISTLE, 0.5f, 0.92f + 0.16f * this.random.nextFloat());
		} else {
			playSound(Club.CHEER, 0.55f, (female() ? 1.05f : 0.95f) + 0.08f * this.random.nextFloat());
		}
	}

	/** Up to the stage with an emerald, and back. */
	private void tip() {
		if (this.watched == null || --this.timer <= 0) {
			this.doing = WATCHING;
			return;
		}
		double off = Math.hypot(this.watched.getX() - getX(), this.watched.getZ() - getZ());
		if (off > REACH && this.timer > 100) {
			if (getNavigation().isIdle() && this.timer % 10 == 0) {
				getNavigation().startMovingTo(this.watched.getX(), getY(), this.watched.getZ(), 0.55);
			}
			return;
		}
		if (off > 2.0 * REACH) {
			// The stage's edge kept him too far off: he keeps his emerald
			this.doing = WATCHING;
			return;
		}
		getNavigation().stop();
		getLookControl().lookAt(this.watched, 60f, 30f);
		getWorld().sendEntityStatus(this, TIP);
		this.watched.thanked();
		this.doing = WATCHING;
	}

	/** To the barman for a drink, a while at the bar with it, and back. */
	private void bar() {
		if (--this.timer <= 0) {
			this.doing = WATCHING;
			return;
		}
		if (this.doing == AT_BAR) {
			if (this.timer == 60) {
				playSound(SoundEvents.ENTITY_GENERIC_DRINK, 0.5f, 0.9f + 0.2f * this.random.nextFloat());
			}
			return;
		}
		List<BartenderEntity> barmen = getWorld().getEntitiesByClass(BartenderEntity.class, getBoundingBox().expand(RANGE, 2.5, RANGE), BartenderEntity::isAlive);
		if (barmen.isEmpty()) {
			this.doing = WATCHING;
			return;
		}
		BartenderEntity barman = barmen.get(0);
		if (squaredDistanceTo(barman) < 9.0 || this.timer < 100) {
			getNavigation().stop();
			getLookControl().lookAt(barman, 60f, 30f);
			this.doing = AT_BAR;
			this.timer = 120;
		} else if (getNavigation().isIdle() && this.timer % 10 == 0) {
			getNavigation().startMovingTo(barman, 0.5);
		}
	}

	/** Someone has tipped a dancer: the patrons who were watching her let it be heard, one after another. */
	public static void rouse(DancerEntity dancer) {
		for (PatronEntity patron : dancer.getWorld().getEntitiesByClass(PatronEntity.class, dancer.getBoundingBox().expand(SIGHT, 2.5, SIGHT), PatronEntity::isAlive)) {
			if (patron.watched == dancer && patron.doing == WATCHING && patron.random.nextInt(3) != 0) {
				patron.next = Math.min(patron.next, 4 + patron.random.nextInt(30));
			}
		}
	}

	@Override
	protected ActionResult interactMob(PlayerEntity player, Hand hand) {
		if (hand == Hand.MAIN_HAND && !getWorld().isClient) {
			player.sendMessage(Text.translatable("message.golfgti.patron_talk_" + this.random.nextInt(6), getDisplayName()), true);
		}
		return ActionResult.success(getWorld().isClient);
	}

	@Override
	public void handleStatus(byte status) {
		if (status == CHEER || status == CLAP || status == TIP) {
			this.reaction = status;
			this.reactionAge = this.age;
		} else {
			super.handleStatus(status);
		}
	}

	@Override
	public boolean isInvulnerableTo(DamageSource source) {
		return ShopNpc.immune(source) || super.isInvulnerableTo(source);
	}

	@Override
	public boolean canImmediatelyDespawn(double distanceSquared) {
		return false;
	}

	@Override
	public void writeCustomDataToNbt(NbtCompound nbt) {
		super.writeCustomDataToNbt(nbt);
		if (hasPositionTarget()) {
			nbt.put(HOME, NbtHelper.fromBlockPos(getPositionTarget()));
		}
		if (this.chosen) {
			nbt.putInt(LOOK, look());
		}
	}

	@Override
	public void readCustomDataFromNbt(NbtCompound nbt) {
		super.readCustomDataFromNbt(nbt);
		NbtHelper.toBlockPos(nbt, HOME).ifPresent((BlockPos home) -> setPositionTarget(home, RANGE));
		if (nbt.contains(LOOK)) {
			this.chosen = true;
			this.dataTracker.set(LOOK_DATA, nbt.getInt(LOOK));
		}
	}

	/**
	 * The barman keeps the house: a few guests by day and more by night wherever someone is at the pole, each let in
	 * a few blocks from her on his side of the room, and the late ones gone again when no player is by to see.
	 */
	static void keep(BartenderEntity barman) {
		if (!(barman.getWorld() instanceof ServerWorld world)) {
			return;
		}
		List<PatronEntity> patrons = world.getEntitiesByClass(PatronEntity.class, barman.getBoundingBox().expand(20.0, 4.0, 20.0), PatronEntity::isAlive);
		int wanted = world.isNight() ? 5 : 3;
		if (patrons.size() > wanted) {
			PatronEntity last = patrons.get(patrons.size() - 1);
			if (world.getClosestPlayer(last, 16.0) == null) {
				last.discard();
			}
			return;
		}
		if (patrons.size() == wanted) {
			return;
		}
		List<DancerEntity> dancers = world.getEntitiesByClass(DancerEntity.class, barman.getBoundingBox().expand(16.0, 2.5, 16.0),
				dancer -> dancer.isAlive() && dancer.mode() == DancerEntity.ON_POLE && !(dancer instanceof StreetwalkerEntity));
		if (dancers.isEmpty()) {
			return;
		}
		DancerEntity dancer = dancers.get(barman.getRandom().nextInt(dancers.size()));
		Vec3d out = barman.getPos().subtract(dancer.getPos()).multiply(1.0, 0.0, 1.0);
		if (out.lengthSquared() < 1.0) {
			return;
		}
		PatronEntity patron = Village.PATRON.create(world);
		if (patron == null) {
			return;
		}
		for (int attempt = 0; attempt < 8; attempt++) {
			Vec3d at = dancer.getPos().add(out.normalize().rotateY((barman.getRandom().nextFloat() - 0.5f) * 1.8f).multiply(3.0 + 2.5 * barman.getRandom().nextFloat()));
			BlockPos feet = BlockPos.ofFloored(at.x, barman.getY() + 0.2, at.z);
			patron.refreshPositionAndAngles(feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5, barman.getRandom().nextFloat() * 360f, 0f);
			// Never under a player's nose
			if (world.getBlockState(feet.down()).isSideSolidFullSquare(world, feet.down(), net.minecraft.util.math.Direction.UP) && world.isSpaceEmpty(patron)
					&& world.getClosestPlayer(patron, 5.0) == null) {
				world.spawnEntity(patron);
				return;
			}
		}
		patron.discard();
	}
}
