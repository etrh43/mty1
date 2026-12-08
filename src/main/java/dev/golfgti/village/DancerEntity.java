package dev.golfgti.village;

import dev.golfgti.net.OpenDancerChoicePayload;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtString;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvent;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.block.BedBlock;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * A dancer of the Vanilla Unicorn. She keeps to her pole, facing it: the turn round it is drawn, not moved. She
 * has a look, a costume and a name of her own, kept with her. An emerald handed to her is a tip, answered with
 * a blown kiss or a wave; the dancer of the VIP room leaves her pole for it, comes over to the guest and dances
 * for him alone before going back. Who dances in the VIP room is the guest's to say: used with anything but an
 * emerald, she offers the choice of the four and of what is worn.
 */
public class DancerEntity extends PathAwareEntity {
	/** How far in front of her the pole stands, in blocks: the template puts her so, and the renderer turns her about it. */
	public static final float POLE = 0.6f;
	/** How many looks there are (hair, its style, eyes, colour) and how many costumes to each. */
	public static final int LOOKS = 6;
	public static final int COSTUMES = 3;
	/** Two more, not among those she may have for her own, for the VIP room where the game rule allows them: lingerie, and the same without its bra. */
	public static final int VIP_COSTUME = 3;
	public static final int TOPLESS = 4;
	/** Nothing but her heels: not to be asked for, but tipped for. */
	public static final int NUDE = 5;
	/** Not the club's: what {@link StreetwalkerEntity} wears. */
	public static final int STREET_COSTUME = 6;
	public static final int ALL_COSTUMES = 7;
	/** Ticks after the last tip before she dresses again and the count starts over. */
	private static final int DRESS_TICKS = 3600;
	/** What she is doing: {@link #mode()}. */
	public static final int ON_POLE = 0;
	public static final int COMING = 1;
	public static final int PRIVATE = 2;
	public static final int RETURNING = 3;
	/** A private dance has turns of this: close to the guest, her back to him. */
	public static final int LAP = 4;
	/** Those of {@link StreetwalkerEntity}: waiting on her corner, and in a client's arms. */
	public static final int STREET = 5;
	public static final int EMBRACE = 6;
	/** After it: she puts her hair and her skirt to rights. */
	public static final int AFTER = 7;
	/** Shut in the closet behind a stall window, for whoever uses it. */
	public static final int GLORY = 8;
	/** How she answers a tip: sent to the clients as an entity status. */
	public static final byte KISS = 80;
	public static final byte WAVE = 81;
	/** A guest who paid for it has his hand on her breast. */
	public static final byte TOUCH = 82;
	public static final float REACTION_TICKS = 36f;
	public static final float TOUCH_TICKS = 50f;

	private static final TrackedData<Integer> APPEARANCE = DataTracker.registerData(DancerEntity.class, TrackedDataHandlerRegistry.INTEGER);
	private static final TrackedData<Integer> MODE = DataTracker.registerData(DancerEntity.class, TrackedDataHandlerRegistry.INTEGER);
	protected static final String[] NAMES = {"Sapphire", "Roxy", "Candy", "Lola", "Ruby", "Jade", "Misty", "Scarlett", "Amber", "Crystal", "Bella", "Kiki"};
	private static final String VIP = "Vip";
	/** Set on the dancer a club template puts at the glory hole of its stall; she keeps it, and where she is. */
	private static final String GLORY_KEY = "Glory";
	private static final String LOOK = "Look";
	private static final String COSTUME = "Costume";
	private static final String HOME = "PoleHome";
	private static final String HOME_YAW = "PoleYaw";
	private static final String LOOK_NAMES = "LookNames";
	private static final String ASKED_COSTUME = "AskedCostume";
	private static final String TIPS = "Tips";
	private static final String SINCE_TIP = "SinceTip";
	/** How near a guest must be to say who dances. */
	private static final double ASK_REACH = 8.0;
	/** How long a private dance lasts, how long she may take to reach the guest, and how near him she stops. */
	private static final int DANCE_TICKS = 400;
	private static final int LAP_TICKS = 100;
	private static final int WALK_TICKS = 240;
	private static final double NEAR = 1.9;
	private static final double WALK_SPEED = 0.6;

	/** She dances in the VIP room: a tip buys a private dance, which does the player good. */
	private boolean vip;
	/** Whether her look is hers for good: one not yet chosen is, on her first tick, among those her neighbours lack. */
	private boolean chosen;
	/** The costume that is hers; what she is seen in may be the VIP room's instead. */
	private int ownCostume;
	/** In the VIP room: what each of the looks is called there, and the costume a guest asked for, if any did. */
	private final String[] lookNames = new String[LOOKS];
	private int askedCostume = -1;
	/** In the VIP room: the emeralds she has been tipped since she last dressed, and how long ago the last was. */
	private int tips;
	private int sinceTip;
	/** The guest she is walking over to has paid to touch her. */
	private boolean touchPaid;
	/** Or to have her. */
	private boolean morePaid;
	private boolean dominaPaid;
	/** Paid to take a guest to the bedroom: whether she is leading him there yet, and to which bed. */
	private boolean bedPaid;
	/** The guest paid for the bedroom to play there, not for the usual: the session of play begins at the bed. */
	private boolean playing;
	private boolean leading;
	private BlockPos bed;
	/** Where she was, and which way she faced, when she was put in the stall closet. */
	private Vec3d stallFrom;
	private float stallYaw;
	/** The one kept at the glory hole of a restroom stall for good: where, which way, and the day her look was last chosen. */
	private boolean glory;
	private Vec3d gloryAt;
	private float gloryYaw;
	private long gloryDay = Long.MIN_VALUE;
	private boolean settled;
	private Vec3d home;
	private float homeYaw;
	private PlayerEntity guest;
	private int timer;
	/** Client side: the last answer to a tip and the age it began at. */
	public byte reaction;
	public int reactionAge;

	public DancerEntity(EntityType<? extends DancerEntity> type, World world) {
		super(type, world);
		setPersistent();
	}

	@Override
	protected void initDataTracker(DataTracker.Builder builder) {
		super.initDataTracker(builder);
		builder.add(APPEARANCE, 0);
		builder.add(MODE, ON_POLE);
	}

	/** Which of the looks is hers. */
	public int look() {
		return this.dataTracker.get(APPEARANCE) % LOOKS;
	}

	/** Which costume she wears. */
	public int costume() {
		return this.dataTracker.get(APPEARANCE) / LOOKS % ALL_COSTUMES;
	}

	public int mode() {
		return this.dataTracker.get(MODE);
	}

	protected void setMode(int mode) {
		this.dataTracker.set(MODE, mode);
	}

	protected void setAppearance(int look, int costume) {
		this.dataTracker.set(APPEARANCE, Math.floorMod(look, LOOKS) + LOOKS * Math.floorMod(costume, ALL_COSTUMES));
	}

	@Override
	protected void mobTick() {
		super.mobTick();
		live();
	}

	/** What she does each tick. */
	protected void live() {
		if (Intimacy.busy(this)) {
			return;
		}
		if (!this.settled) {
			settle();
		}
		if (this.glory) {
			holdStation();
			return;
		}
		if (this.tips > 0 && ++this.sinceTip > DRESS_TICKS) {
			this.tips = 0;
		}
		int costume = this.vip ? vipCostume() : this.ownCostume;
		if (costume() != costume) {
			setAppearance(look(), costume);
		}
		switch (mode()) {
			case COMING -> come();
			case PRIVATE, LAP -> dance();
			case RETURNING -> goBack();
			case GLORY -> keepStall();
			default -> keepToPole();
		}
	}

	/** Her first moment in the world: a look and a name the dancers about her do not have, and where her pole is. */
	private void settle() {
		List<DancerEntity> others = getWorld().getEntitiesByClass(DancerEntity.class, getBoundingBox().expand(16.0), other -> other != this && other.settled);
		if (!this.chosen) {
			List<Integer> free = new ArrayList<>();
			for (int look = 0; look < LOOKS; look++) {
				int candidate = look;
				if (others.stream().noneMatch(other -> other.look() == candidate)) {
					free.add(look);
				}
			}
			int look = free.isEmpty() ? this.random.nextInt(LOOKS) : free.get(this.random.nextInt(free.size()));
			this.ownCostume = this.random.nextInt(COSTUMES);
			setAppearance(look, this.ownCostume);
			this.chosen = true;
		}
		if (!hasCustomName()) {
			List<String> free = new ArrayList<>();
			for (String name : NAMES) {
				if (others.stream().noneMatch(other -> other.hasCustomName() && name.equals(other.getCustomName().getString()))) {
					free.add(name);
				}
			}
			setCustomName(Text.literal(free.isEmpty() ? NAMES[this.random.nextInt(NAMES.length)] : free.get(this.random.nextInt(free.size()))));
		}
		if (this.home == null) {
			this.home = getPos();
			this.homeYaw = getYaw();
		}
		if (this.vip) {
			nameLooks(others);
		}
		this.settled = true;
	}

	/** In the VIP room any of the looks may be asked for: each has a name there, none of them a neighbour's. */
	private void nameLooks(List<DancerEntity> others) {
		List<String> free = new ArrayList<>(Arrays.asList(NAMES));
		for (DancerEntity other : others) {
			if (other.hasCustomName()) {
				free.remove(other.getCustomName().getString());
			}
		}
		if (this.lookNames[look()] == null) {
			this.lookNames[look()] = getCustomName().getString();
		}
		for (String name : this.lookNames) {
			free.remove(name);
		}
		for (int look = 0; look < LOOKS; look++) {
			if (this.lookNames[look] == null) {
				this.lookNames[look] = free.isEmpty() ? NAMES[this.random.nextInt(NAMES.length)] : free.remove(this.random.nextInt(free.size()));
			}
		}
	}

	/** What the VIP room's dancer wears: what was asked for, or else lingerie where the world allows it. */
	private int vipCostume() {
		int stripped = adult() ? Tipping.stripped(this.tips) : -1;
		if (stripped >= 0) {
			return stripped;
		}
		if (this.askedCostume < 0) {
			return adult() ? VIP_COSTUME : this.ownCostume;
		}
		return this.askedCostume >= VIP_COSTUME && !adult() ? this.ownCostume : this.askedCostume;
	}

	/** The VIP room's dancer has been handed so many emeralds: they count towards what she takes off. */
	private void tipped(PlayerEntity player, int given) {
		if (!this.vip || !adult()) {
			return;
		}
		int before = this.tips;
		this.tips = Math.min(Tipping.ALL, this.tips + given);
		if (this.tips >= Tipping.ALL && !Play.acquainted(this, player)) {
			// Tipped to the top: a regular
			Play.trustBy(this, player, 0);
		}
		this.sinceTip = 0;
		if (Tipping.stripped(this.tips) != Tipping.stripped(before)) {
			player.sendMessage(Text.translatable(this.tips >= Tipping.ALL ? "message.golfgti.dancer_strips" : "message.golfgti.dancer_top", getDisplayName()), false);
			if (getWorld() instanceof ServerWorld world) {
				world.spawnParticles(ParticleTypes.HEART, getX(), getY() + 1.2, getZ(), 12, 0.4, 0.6, 0.4, 0.0);
			}
		} else if (this.tips < Tipping.ALL) {
			player.sendMessage(Text.translatable("message.golfgti.dancer_tips", this.tips, Tipping.ALL), true);
		}
	}

	/** A guest of the VIP room pays to touch her breast: she takes the emeralds, comes over and lets him. */
	public void touch(ServerPlayerEntity player, boolean more) {
		int price = more ? Tipping.MORE : Tipping.TOUCH;
		if (!this.vip || !this.settled || !adult() || !isAlive() || player.isSpectator() || squaredDistanceTo(player) > ASK_REACH * ASK_REACH) {
			return;
		}
		if (mode() != ON_POLE) {
			player.sendMessage(Text.translatable("message.golfgti.dancer_busy", getDisplayName()), true);
			return;
		}
		if (!player.getAbilities().creativeMode) {
			if (player.getInventory().count(Items.EMERALD) < price) {
				player.sendMessage(Text.translatable("message.golfgti.streetwalker_short", getDisplayName(), price), true);
				return;
			}
			player.getInventory().remove(stack -> stack.isOf(Items.EMERALD), price, player.playerScreenHandler.getCraftingInput());
		}
		this.touchPaid = !more;
		this.morePaid = more;
		this.guest = player;
		this.timer = WALK_TICKS;
		setMode(COMING);
		playSound(Club.TIP, 0.7f, 1.0f);
		player.sendMessage(Text.translatable("message.golfgti.streetwalker_coming", getDisplayName()), true);
	}

	/** A guest of the VIP room has said who is to dance and in what: she is on the podium at once. */
	public void choose(ServerPlayerEntity player, int look, int costume) {
		if (!this.vip || !this.settled || !isAlive() || player.isSpectator() || squaredDistanceTo(player) > ASK_REACH * ASK_REACH
				|| look < 0 || look >= LOOKS || costume < 0 || costume > TOPLESS || costume >= VIP_COSTUME && !adult()) {
			return;
		}
		if (mode() != ON_POLE) {
			player.sendMessage(Text.translatable("message.golfgti.dancer_busy", getDisplayName()), true);
			return;
		}
		boolean other = look != look();
		if (other) {
			// The tips were the other's
			this.tips = 0;
		}
		this.askedCostume = costume;
		setAppearance(look, vipCostume());
		setCustomName(Text.literal(this.lookNames[look]));
		if (getWorld() instanceof ServerWorld world) {
			world.spawnParticles(other ? ParticleTypes.POOF : ParticleTypes.HEART, getX(), getY() + 1.0, getZ(), other ? 14 : 4, 0.3, 0.6, 0.3, 0.02);
			world.sendEntityStatus(this, WAVE);
		}
		playSound(Club.TIP, 0.5f, 1.3f);
		player.sendMessage(Text.translatable("message.golfgti.dancer_chosen", getDisplayName()), true);
	}

	private void keepToPole() {
		double dx = getX() - this.home.x;
		double dz = getZ() - this.home.z;
		if (dx * dx + dz * dz > 0.25) {
			// Moved off it while the game was away, or pushed
			this.timer = WALK_TICKS;
			setMode(RETURNING);
			return;
		}
		face(this.homeYaw);
	}

	/** A guest of the VIP room pays her to give the orders: she takes the emeralds and comes over. */
	public void domina(ServerPlayerEntity player) {
		if (!this.vip || !this.settled || !adult() || !isAlive() || isBaby() || player.isSpectator() || squaredDistanceTo(player) > ASK_REACH * ASK_REACH) {
			return;
		}
		if (mode() != ON_POLE) {
			player.sendMessage(Text.translatable("message.golfgti.dancer_busy", getDisplayName()), true);
			return;
		}
		if (!Arousal.ready(player)) {
			return;
		}
		if (!player.getAbilities().creativeMode) {
			if (player.getInventory().count(Items.EMERALD) < Dominance.PRICE) {
				player.sendMessage(Text.translatable("message.golfgti.streetwalker_short", getDisplayName(), Dominance.PRICE), true);
				return;
			}
			player.getInventory().remove(stack -> stack.isOf(Items.EMERALD), Dominance.PRICE, player.playerScreenHandler.getCraftingInput());
		}
		this.dominaPaid = true;
		this.guest = player;
		this.timer = WALK_TICKS;
		setMode(COMING);
		playSound(Club.TIP, 0.7f, 1.0f);
		player.sendMessage(Text.translatable("message.golfgti.streetwalker_coming", getDisplayName()), true);
	}

	private void come() {
		if (this.leading) {
			lead();
			return;
		}
		if (!hasGuest(12.0)) {
			leave();
			return;
		}
		if (squaredDistanceTo(this.guest) < NEAR * NEAR || --this.timer <= 0 && squaredDistanceTo(this.guest) < 36.0) {
			getNavigation().stop();
			if (this.bedPaid) {
				this.leading = true;
				this.timer = LEAD_TICKS;
				this.guest.sendMessage(Text.translatable("message.golfgti.bedroom_follow", getDisplayName()), true);
				return;
			}
			if (this.morePaid) {
				PlayerEntity guest = this.guest;
				if (Intimacy.begin(guest, this, List.of(Intimacy.kiss(60), Intimacy.oral(this, 150), Intimacy.behind(this, 190), Intimacy.astride(230)), true, true, whole -> {
					if (whole && guest.isAlive()) {
						treat(guest);
						guest.sendMessage(Text.translatable("message.golfgti.streetwalker_done", getDisplayName()), true);
					}
					leave();
				})) {
					this.morePaid = false;
					return;
				}
				// It could not be: she goes, and he has his emeralds back
				leave();
				return;
			}
			if (this.dominaPaid) {
				this.dominaPaid = false;
				if (this.guest instanceof ServerPlayerEntity guest && Dominance.begin(guest, this, whole -> leave())) {
					this.timer = 2400;
					setMode(PRIVATE);
					face((float) (MathHelper.atan2(this.guest.getZ() - getZ(), this.guest.getX() - getX()) * MathHelper.DEGREES_PER_RADIAN) - 90f);
					return;
				}
				// It could not be: she goes, and he has his emeralds back
				if (this.guest != null && !this.guest.getAbilities().creativeMode) {
					this.guest.getInventory().offerOrDrop(new ItemStack(Items.EMERALD, Dominance.PRICE));
				}
				leave();
				return;
			}
			this.timer = DANCE_TICKS;
			setMode(PRIVATE);
			treat(this.guest);
			if (this.touchPaid) {
				this.touchPaid = false;
				face((float) (MathHelper.atan2(this.guest.getZ() - getZ(), this.guest.getX() - getX()) * MathHelper.DEGREES_PER_RADIAN) - 90f);
				this.guest.swingHand(Hand.MAIN_HAND, true);
				Arousal.add(this.guest, 12);
				this.guest.sendMessage(Text.translatable("message.golfgti.dancer_touch", getDisplayName()), false);
				if (getWorld() instanceof ServerWorld world) {
					world.sendEntityStatus(this, TOUCH);
					world.spawnParticles(ParticleTypes.HEART, getX(), getY() + 1.4, getZ(), 8, 0.3, 0.3, 0.3, 0.0);
				}
			}
			return;
		}
		if (this.timer <= 0) {
			leave();
		} else if (this.age % 10 == 0) {
			getNavigation().startMovingTo(this.guest, WALK_SPEED);
		}
	}

	private void dance() {
		if (!hasGuest(6.0) || --this.timer <= 0) {
			leave();
			return;
		}
		boolean lap = adult() && (DANCE_TICKS - this.timer) / LAP_TICKS % 2 == 1;
		if (mode() != (lap ? LAP : PRIVATE)) {
			setMode(lap ? LAP : PRIVATE);
		}
		float toGuest = (float) (MathHelper.atan2(this.guest.getZ() - getZ(), this.guest.getX() - getX()) * MathHelper.DEGREES_PER_RADIAN) - 90f;
		face(lap ? toGuest + 180f : toGuest);
		if (this.timer % 50 == 0 && getWorld() instanceof ServerWorld world) {
			world.spawnParticles(ParticleTypes.HEART, getX(), getY() + 2.0, getZ(), 2, 0.3, 0.2, 0.3, 0.0);
		}
	}

	private void goBack() {
		double dx = getX() - this.home.x;
		double dz = getZ() - this.home.z;
		if (dx * dx + dz * dz < 0.3 || --this.timer <= 0) {
			getNavigation().stop();
			setVelocity(Vec3d.ZERO);
			refreshPositionAndAngles(this.home.x, this.home.y, this.home.z, this.homeYaw, 0f);
			face(this.homeYaw);
			setMode(ON_POLE);
		} else if (this.age % 10 == 0) {
			getNavigation().startMovingTo(this.home.x, this.home.y, this.home.z, WALK_SPEED);
		}
	}

	private boolean hasGuest(double reach) {
		return this.guest != null && this.guest.isAlive() && !this.guest.isSpectator() && this.guest.getWorld() == getWorld()
				&& squaredDistanceTo(this.guest) < reach * reach;
	}

	/** Whether the world allows the VIP room its lingerie and lap dance. */
	protected boolean adult() {
		return getWorld().getGameRules().getBoolean(Village.ADULT_RULE);
	}

	// ---------------------------------------------------------------- the bedroom

	/** The most ticks she takes to lead a guest to the bed, and how near the two of them must be to it for the scene to begin. */
	private static final int LEAD_TICKS = 700;
	private static final double AT_BED = 3.0;

	/** The nearest bed that is free, in the rooms of this floor: a club of an older version has none, and is without a bedroom. */
	private BlockPos findBed() {
		if (this.home == null) {
			return null;
		}
		World world = getWorld();
		return BlockPos.findClosest(BlockPos.ofFloored(this.home), 10, 1, pos -> {
			BlockState state = world.getBlockState(pos);
			return state.getBlock() instanceof BedBlock && !state.get(BedBlock.OCCUPIED) && world.getBlockState(pos.up()).getCollisionShape(world, pos.up()).isEmpty();
		}).orElse(null);
	}

	/** Whether this dancer's club has a bedroom: a bed in the floor of her pole. */
	public boolean hasBedroom() {
		return findBed() != null;
	}

	/** A regular of the VIP room offers her a session of play at the bedroom, for the price of it: she agrees, or she does not, before anything is paid. */
	public void play(ServerPlayerEntity player) {
		if (player.isSpectator() || !this.vip || !this.settled || !isAlive() || squaredDistanceTo(player) > ASK_REACH * ASK_REACH) {
			return;
		}
		if (isBaby() || !adult()) {
			player.sendMessage(Text.translatable("message.golfgti.play_adults", getDisplayName()), true);
			return;
		}
		if (!Play.acquainted(this, player)) {
			player.sendMessage(Text.translatable("message.golfgti.play_stranger", getDisplayName()), true);
			return;
		}
		if (!Play.submissive(this)) {
			Play.decline(player, this);
			return;
		}
		if (Holdup.cowed(this) || Play.trust(this, player) < Consent.START_MIN) {
			player.sendMessage(Text.translatable("message.golfgti.play_distrust", getDisplayName()), true);
			return;
		}
		bedroom(player);
		if (this.bedPaid) {
			this.playing = true;
		}
	}

	/** A guest of the VIP room pays to be taken to the bedroom: she takes the emeralds, comes over, leads him there and has him on the bed. */
	public void bedroom(ServerPlayerEntity player) {
		if (!this.vip || !this.settled || !adult() || !isAlive() || isBaby() || player.isSpectator() || squaredDistanceTo(player) > ASK_REACH * ASK_REACH) {
			return;
		}
		if (mode() != ON_POLE) {
			player.sendMessage(Text.translatable("message.golfgti.dancer_busy", getDisplayName()), true);
			return;
		}
		BlockPos found = findBed();
		if (found == null) {
			player.sendMessage(Text.translatable("message.golfgti.bedroom_none"), true);
			return;
		}
		if (Intimacy.busy(player) || !Arousal.ready(player)) {
			return;
		}
		if (!player.getAbilities().creativeMode) {
			if (player.getInventory().count(Items.EMERALD) < Tipping.BED) {
				player.sendMessage(Text.translatable("message.golfgti.streetwalker_short", getDisplayName(), Tipping.BED), true);
				return;
			}
			player.getInventory().remove(stack -> stack.isOf(Items.EMERALD), Tipping.BED, player.playerScreenHandler.getCraftingInput());
		}
		this.bedPaid = true;
		this.leading = false;
		this.bed = found;
		this.guest = player;
		this.timer = WALK_TICKS;
		setMode(COMING);
		playSound(Club.TIP, 0.7f, 1.0f);
		player.sendMessage(Text.translatable("message.golfgti.streetwalker_coming", getDisplayName()), true);
	}

	/** On the way to the bed, the guest behind her: she waits for him where he lags, and the scene begins when both are at it. */
	private void lead() {
		if (!hasGuest(40.0) || --this.timer <= 0 || this.bed == null || this.guest.getY() - this.bed.getY() > 4.0 || this.bed.getY() - this.guest.getY() > 4.0) {
			leave();
			return;
		}
		Vec3d at = Vec3d.ofBottomCenter(this.bed);
		boolean here = squaredDistanceTo(at) < AT_BED * AT_BED;
		if (here && this.guest.squaredDistanceTo(at) < AT_BED * AT_BED) {
			getNavigation().stop();
			PlayerEntity guest = this.guest;
			if (this.playing) {
				this.playing = false;
				if (guest instanceof ServerPlayerEntity player && Play.invite(player, this, this::leave)) {
					this.bedPaid = false;
					this.leading = false;
					return;
				}
				leave();
				return;
			}
			if (Intimacy.begin(guest, this, List.of(Intimacy.kiss(60), Intimacy.oral(this, 150), Intimacy.behind(this, 190), Intimacy.astride(230)), true, true, whole -> {
				if (whole && guest.isAlive()) {
					treat(guest);
					guest.sendMessage(Text.translatable("message.golfgti.streetwalker_done", getDisplayName()), true);
				}
				leave();
			})) {
				this.bedPaid = false;
				this.leading = false;
				return;
			}
			leave();
			return;
		}
		if (!here && squaredDistanceTo(this.guest) > 49.0) {
			getNavigation().stop();
		} else if (!here && this.age % 10 == 0) {
			getNavigation().startMovingTo(at.x, at.y, at.z, WALK_SPEED);
		} else if (here) {
			getNavigation().stop();
			face((float) (MathHelper.atan2(this.guest.getZ() - getZ(), this.guest.getX() - getX()) * MathHelper.DEGREES_PER_RADIAN) - 90f);
		}
	}

	// ---------------------------------------------------------------- the stall

	/** The one at the glory hole, who is kept there. */
	public boolean isGlory() {
		return this.glory;
	}

	/** A new dancer for the glory hole of a stall, bent over where it has her and turned to its wall. */
	public static DancerEntity atGloryHole(ServerWorld world, Vec3d at, float yaw) {
		DancerEntity dancer = Village.DANCER.create(world);
		if (dancer == null) {
			return null;
		}
		dancer.glory = true;
		dancer.gloryAt = at;
		dancer.gloryYaw = yaw;
		dancer.refreshPositionAndAngles(at.x, at.y, at.z, yaw, 0f);
		return world.spawnEntity(dancer) ? dancer : null;
	}

	/**
	 * Kept where she stands, turned to the wall, bare below the waist (all of her but for what is through the wall, where it is
	 * not seen), and bent over in her pose; with no name over her. Where the world allows no such thing she is not there to be seen.
	 * Each day she is somebody else of the club's looks, so that who it is is never the same, and never told.
	 */
	private void holdStation() {
		if (this.gloryAt == null) {
			this.gloryAt = getPos();
			this.gloryYaw = getYaw();
		}
		setMode(GLORY);
		boolean adult = adult();
		if (isInvisible() == adult) {
			setInvisible(!adult);
		}
		long day = getWorld().getTimeOfDay() / 24000L;
		int costume = adult ? NUDE : this.ownCostume;
		if (day != this.gloryDay) {
			this.gloryDay = day;
			setAppearance(this.random.nextInt(LOOKS), costume);
		} else if (costume() != costume) {
			setAppearance(look(), costume);
		}
		if (getPos().squaredDistanceTo(this.gloryAt) > 1e-4) {
			refreshPositionAndAngles(this.gloryAt.x, this.gloryAt.y, this.gloryAt.z, this.gloryYaw, 0f);
		}
		getNavigation().stop();
		setVelocity(Vec3d.ZERO);
		face(this.gloryYaw);
		Intimacy.station(this, this.gloryYaw);
	}

	/** After a scene: back in her place and her pose. */
	public void returnToStation() {
		if (!this.glory) {
			return;
		}
		setMode(GLORY);
		if (this.gloryAt != null) {
			refreshPositionAndAngles(this.gloryAt.x, this.gloryAt.y, this.gloryAt.z, this.gloryYaw, 0f);
		}
		setVelocity(Vec3d.ZERO);
	}

	/** Whether she is free to be put in the closet of a stall: a grown dancer of the club on her pole, with no guest, who is not on a street corner. */
	public boolean freeForStall() {
		return isAlive() && !isBaby() && this.settled && adult() && !(this instanceof StreetwalkerEntity) && mode() == ON_POLE && this.guest == null && !Intimacy.busy(this);
	}

	/** She is put in the closet, turned to face away from the window; where she was is kept for her to go back to. */
	public void enterStall(Vec3d at, float yaw) {
		this.stallFrom = getPos();
		this.stallYaw = getYaw();
		getNavigation().stop();
		setVelocity(Vec3d.ZERO);
		refreshPositionAndAngles(at.x, at.y, at.z, yaw, 0f);
		face(yaw);
		this.timer = 200;
		setMode(GLORY);
	}

	/** She goes back to where she was, and to her pole. */
	public void leaveStall() {
		if (mode() != GLORY) {
			return;
		}
		getNavigation().stop();
		setVelocity(Vec3d.ZERO);
		if (this.stallFrom != null) {
			refreshPositionAndAngles(this.stallFrom.x, this.stallFrom.y, this.stallFrom.z, this.stallYaw, 0f);
			face(this.stallYaw);
		}
		setMode(ON_POLE);
	}

	/** Shut in the closet before the scene has begun, or after it has ended without her being sent back: not for long. */
	private void keepStall() {
		if (--this.timer <= 0) {
			leaveStall();
		}
	}

	private void leave() {
		this.playing = false;
		if (this.bedPaid) {
			this.bedPaid = false;
			if (this.guest != null && this.guest.isAlive() && !this.guest.getAbilities().creativeMode) {
				this.guest.getInventory().offerOrDrop(new ItemStack(Items.EMERALD, Tipping.BED));
				this.guest.sendMessage(Text.translatable("message.golfgti.bedroom_refund", getDisplayName()), true);
			}
		}
		this.leading = false;
		if (this.dominaPaid) {
			this.dominaPaid = false;
			if (this.guest != null && this.guest.isAlive() && !this.guest.getAbilities().creativeMode) {
				this.guest.getInventory().offerOrDrop(new ItemStack(Items.EMERALD, Dominance.PRICE));
			}
		}
		if (this.morePaid) {
			this.morePaid = false;
			if (this.guest != null && this.guest.isAlive() && !this.guest.getAbilities().creativeMode) {
				this.guest.getInventory().offerOrDrop(new ItemStack(Items.EMERALD, Tipping.MORE));
			}
		}
		if (this.touchPaid) {
			// She never got to him: he has his emeralds back
			this.touchPaid = false;
			if (this.guest != null && !this.guest.getAbilities().creativeMode) {
				this.guest.getInventory().offerOrDrop(new ItemStack(Items.EMERALD, Tipping.TOUCH));
				this.guest.sendMessage(Text.translatable("message.golfgti.streetwalker_refund", getDisplayName()), true);
			}
		}
		this.guest = null;
		this.timer = WALK_TICKS;
		setMode(RETURNING);
	}

	protected void face(float yaw) {
		setYaw(yaw);
		setBodyYaw(yaw);
		setHeadYaw(yaw);
	}

	/** What a private dance does for the guest. */
	private void treat(PlayerEntity player) {
		if (!Play.acquainted(this, player)) {
			Play.trustBy(this, player, 0);
		}
		player.addStatusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, 400, 1));
		player.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 2400, 0));
		if (getWorld() instanceof ServerWorld world) {
			world.spawnParticles(ParticleTypes.HEART, player.getX(), player.getY() + 1.8, player.getZ(), 6, 0.3, 0.2, 0.3, 0.0);
		}
		Arousal.add(player, 6);
		player.sendMessage(Text.translatable("message.golfgti.private_dance"), true);
	}

	@Override
	protected ActionResult interactMob(PlayerEntity player, Hand hand) {
		ItemStack held = player.getStackInHand(hand);
		if (!isAlive() || player.isSpectator()) {
			return ActionResult.PASS;
		}
		if (this.glory) {
			// She stands before the panel and is what a hand reaches first: using her is using the stall
			if (hand != Hand.MAIN_HAND) {
				return ActionResult.PASS;
			}
			if (player instanceof ServerPlayerEntity guest) {
				Stall.useAt(guest, this);
			}
			return ActionResult.success(getWorld().isClient);
		}
		if (!held.isOf(Items.EMERALD)) {
			if (!this.vip || hand != Hand.MAIN_HAND) {
				return ActionResult.PASS;
			}
			if (player instanceof ServerPlayerEntity guest && this.settled) {
				if (player.isSneaking()) {
					domina(guest);
					return ActionResult.success(getWorld().isClient);
				}
				if (mode() == ON_POLE) {
					ServerPlayNetworking.send(guest, new OpenDancerChoicePayload(getId(), look(), costume(), adult(), List.of(this.lookNames)));
				} else {
					player.sendMessage(Text.translatable("message.golfgti.dancer_busy", getDisplayName()), true);
				}
			}
			return ActionResult.success(getWorld().isClient);
		}
		if (hand == Hand.OFF_HAND && this.vip && !player.getMainHandStack().isOf(Items.EMERALD)) {
			// The other hand has asked who dances: what this one holds is not a tip
			return ActionResult.PASS;
		}
		if (getWorld() instanceof ServerWorld world) {
			// Sneaking, he hands over all she still wants for taking everything off
			int given = this.vip && adult() && player.isSneaking() && this.tips < Tipping.ALL ? Math.min(held.getCount(), Tipping.ALL - this.tips) : 1;
			held.decrementUnlessCreative(given, player);
			world.spawnParticles(ParticleTypes.HEART, getX(), getY() + 1.6, getZ(), 5, 0.4, 0.3, 0.4, 0.0);
			playSound(Club.TIP, 0.7f, 0.95f + 0.1f * this.random.nextFloat());
			world.sendEntityStatus(this, this.random.nextBoolean() ? KISS : WAVE);
			PatronEntity.rouse(this);
			if (this.vip && this.settled) {
				tipped(player, given);
				if ((mode() == PRIVATE || mode() == LAP) && this.guest == player) {
					// Another emerald keeps her dancing
					this.timer = DANCE_TICKS;
					treat(player);
				} else if (mode() == ON_POLE || mode() == RETURNING) {
					this.guest = player;
					this.timer = WALK_TICKS;
					setMode(COMING);
					player.sendMessage(Text.translatable("message.golfgti.dancer_coming", getDisplayName()), true);
				}
			}
		}
		return ActionResult.success(getWorld().isClient);
	}

	/** Client side, for a figure shown in a list and not in the world: this look, this costume, dancing. */
	public void show(int look, int costume) {
		setAppearance(look, costume);
		setMode(PRIVATE);
	}

	/** A patron of the house has handed her an emerald: she answers him as she would anyone. */
	void thanked() {
		if (getWorld() instanceof ServerWorld world) {
			world.spawnParticles(ParticleTypes.HEART, getX(), getY() + 1.6, getZ(), 3, 0.4, 0.3, 0.4, 0.0);
			playSound(Club.TIP, 0.6f, 0.95f + 0.1f * this.random.nextFloat());
			world.sendEntityStatus(this, this.random.nextBoolean() ? KISS : WAVE);
		}
	}

	@Override
	public void handleStatus(byte status) {
		if (status == KISS || status == WAVE || status == TOUCH) {
			this.reaction = status;
			this.reactionAge = this.age;
		} else {
			super.handleStatus(status);
		}
	}

	@Override
	public void writeCustomDataToNbt(NbtCompound nbt) {
		super.writeCustomDataToNbt(nbt);
		nbt.putBoolean(VIP, this.vip);
		if (this.glory) {
			nbt.putBoolean(GLORY_KEY, true);
			nbt.putLong(GLORY_KEY + "Day", this.gloryDay);
			if (this.gloryAt != null) {
				nbt.putDouble(GLORY_KEY + "X", this.gloryAt.x);
				nbt.putDouble(GLORY_KEY + "Y", this.gloryAt.y);
				nbt.putDouble(GLORY_KEY + "Z", this.gloryAt.z);
				nbt.putFloat(GLORY_KEY + "Yaw", this.gloryYaw);
			}
		}
		if (this.chosen) {
			nbt.putInt(LOOK, look());
			nbt.putInt(COSTUME, this.ownCostume);
		}
		if (this.lookNames[0] != null) {
			NbtList names = new NbtList();
			for (String name : this.lookNames) {
				names.add(NbtString.of(name));
			}
			nbt.put(LOOK_NAMES, names);
		}
		nbt.putInt(ASKED_COSTUME, this.askedCostume);
		nbt.putInt(TIPS, this.tips);
		nbt.putInt(SINCE_TIP, this.sinceTip);
		if (this.home != null) {
			nbt.putDouble(HOME + "X", this.home.x);
			nbt.putDouble(HOME + "Y", this.home.y);
			nbt.putDouble(HOME + "Z", this.home.z);
			nbt.putFloat(HOME_YAW, this.homeYaw);
		}
	}

	@Override
	public void readCustomDataFromNbt(NbtCompound nbt) {
		super.readCustomDataFromNbt(nbt);
		this.vip = nbt.getBoolean(VIP);
		this.glory = nbt.getBoolean(GLORY_KEY);
		if (this.glory) {
			this.gloryDay = nbt.contains(GLORY_KEY + "Day") ? nbt.getLong(GLORY_KEY + "Day") : Long.MIN_VALUE;
			if (nbt.contains(GLORY_KEY + "X")) {
				this.gloryAt = new Vec3d(nbt.getDouble(GLORY_KEY + "X"), nbt.getDouble(GLORY_KEY + "Y"), nbt.getDouble(GLORY_KEY + "Z"));
				this.gloryYaw = nbt.getFloat(GLORY_KEY + "Yaw");
			}
		}
		if (nbt.contains(LOOK)) {
			this.ownCostume = Math.floorMod(nbt.getInt(COSTUME), COSTUMES);
			setAppearance(nbt.getInt(LOOK), this.ownCostume);
			this.chosen = true;
		}
		NbtList names = nbt.getList(LOOK_NAMES, NbtElement.STRING_TYPE);
		// A list from before there were so many looks is shorter: the rest are named when she settles
		for (int look = 0; look < Math.min(LOOKS, names.size()); look++) {
			this.lookNames[look] = names.getString(look);
		}
		this.askedCostume = nbt.contains(ASKED_COSTUME) ? MathHelper.clamp(nbt.getInt(ASKED_COSTUME), -1, TOPLESS) : -1;
		this.tips = MathHelper.clamp(nbt.getInt(TIPS), 0, Tipping.ALL);
		this.sinceTip = nbt.getInt(SINCE_TIP);
		if (nbt.contains(HOME + "X")) {
			this.home = new Vec3d(nbt.getDouble(HOME + "X"), nbt.getDouble(HOME + "Y"), nbt.getDouble(HOME + "Z"));
			this.homeYaw = nbt.getFloat(HOME_YAW);
		}
	}

	@Override
	public boolean isInvulnerableTo(DamageSource source) {
		return ShopNpc.immune(source) || this.glory && source.isOf(net.minecraft.entity.damage.DamageTypes.IN_WALL) || super.isInvulnerableTo(source);
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	public boolean cannotDespawn() {
		return true;
	}

	@Override
	public boolean canBeLeashed() {
		return false;
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return null;
	}
}
