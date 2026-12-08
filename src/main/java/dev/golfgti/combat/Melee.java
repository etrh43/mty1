package dev.golfgti.combat;

import dev.golfgti.GolfGti;
import dev.golfgti.entity.CorpseEntity;
import dev.golfgti.entity.Wounds;
import dev.golfgti.net.StrikePayload;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Difficulty;

/**
 * Fighting with a weapon in the hand, after the manner of Half Sword: the weapon goes where the view is turned
 * while the attack button is held, and what it does depends on how fast it was going, where on the body it
 * landed, what kind of weapon it is and what the body was wearing. A quick press without a turn is a thrust.
 *
 * <p>The head takes the most harm and a blow there dazes; an arm struck is weakened and lets go of what it held;
 * a leg struck is lamed. Edges make wounds that go on bleeding, and a hard enough cut that kills takes off the
 * part it landed on. The sledgehammer does none of that, but armour hardly helps against it.
 */
public final class Melee {
	public enum Zone {
		HEAD(1.6f), TORSO(1f), ARM(0.7f), LEG(0.75f);

		public final float harm;

		Zone(float harm) {
			this.harm = harm;
		}
	}

	/** A view turning slower than this many degrees a tick is a blade laid on someone, not a cut. */
	public static final float MIN_CUT = 5f;
	/** The speed of the weapon's end, in m/s, at which a cut does the harm the weapon is rated for. */
	static final double FULL_SWING = 14.0;
	/** The harm from which a cut hard enough to sever takes an arm or a leg off someone it does not kill. */
	static final float SEVERS_LIVING = 4.5f;
	/** Set while a guarded blow is being dealt at its lessened strength, so that it is not guarded twice. */
	private static boolean guarding;
	/** When each player last struck with a weapon, in the time of their world. */
	private static final Map<PlayerEntity, Long> STRUCK = new WeakHashMap<>();

	private Melee() {
	}

	/** What a hand holding this strikes as: a weapon as itself, a bare hand as fists; null for anything else held, which strikes as the game has it. */
	public static WeaponItem.Kind kindOf(ItemStack stack) {
		return stack.getItem() instanceof WeaponItem weapon ? weapon.kind : stack.isEmpty() ? WeaponItem.Kind.FISTS : null;
	}

	/** The ticks a weapon takes to be ready again, by its weight. */
	public static float cooldown(WeaponItem.Kind kind) {
		return Math.max(1f, 20f / (4f + kind.attackSpeed));
	}

	/** How much harder than the knuckles it is for a blow to open a wound, break a bone or draw blood: a bare fist is the more so. */
	static float tough(WeaponItem.Kind kind) {
		return kind == WeaponItem.Kind.FISTS ? 1.5f : 1f;
	}

	/** The air a weapon moves: a heavy sough from the axe and the hammer, a thin hiss from the blade and the fist. */
	private static SoundEvent swingSound(WeaponItem.Kind kind) {
		boolean heavy = kind == WeaponItem.Kind.FIRE_AXE || kind == WeaponItem.Kind.SLEDGEHAMMER;
		return heavy ? GolfGti.MELEE_SWING_HEAVY : GolfGti.MELEE_SWING_LIGHT;
	}

	/** How much of its rated harm a cut does when the view turns this fast (degrees a tick): from a third to half as much again. */
	public static float swing(double reach, float speed) {
		double tip = Math.toRadians(speed) * reach * 20;
		return (float) MathHelper.clamp(tip / FULL_SWING, 0.35, 1.5);
	}

	/**
	 * Where a blow lands: how far up the body (0 to 1) and how far from its middle to one side (-1 to 1). Only what
	 * stands upright has a head on top and arms at its sides; on the rest only the legs are told apart.
	 */
	public static Zone zone(float height, float side, boolean upright) {
		if (!upright) {
			return height < 0.35f ? Zone.LEG : Zone.TORSO;
		}
		if (height >= 0.8f) {
			return Zone.HEAD;
		}
		if (height < 0.42f) {
			return Zone.LEG;
		}
		return Math.abs(side) > 0.55f ? Zone.ARM : Zone.TORSO;
	}

	/**
	 * What makes up for armour, as a factor on the harm before the armour takes its share: a sledgehammer crushes what is
	 * under the plate, a machete stabbed from the guard is put into the gaps, an axe bites through some of it.
	 */
	public static float pierce(WeaponItem.Kind kind, boolean thrust, boolean fromGuard, float armor) {
		if (kind.blunt) {
			// A fist has no weight to crush what is under the plate, whatever is on its knuckles
			return kind == WeaponItem.Kind.BRASS_KNUCKLES || kind == WeaponItem.Kind.FISTS ? 1f : 1f + 0.04f * armor;
		}
		if (thrust && fromGuard && kind == WeaponItem.Kind.MACHETE) {
			return 1f + 0.03f * armor;
		}
		return !thrust && kind == WeaponItem.Kind.FIRE_AXE ? 1f + 0.015f * armor : 1f;
	}

	/** The harm of one blow, before the armour of whoever takes it. */
	public static float harm(WeaponItem.Kind kind, boolean thrust, boolean fromGuard, float speed, boolean chop, boolean charging, Zone zone, float armor) {
		float base = thrust ? kind.thrust * (fromGuard && kind == WeaponItem.Kind.MACHETE ? 1.35f : 1f) : kind.cut * swing(kind.reach, speed);
		if (chop && !thrust && kind != WeaponItem.Kind.MACHETE) {
			// Brought down from overhead, a heavy head has its own weight behind it
			base *= 1.15f;
		}
		if (charging) {
			base *= thrust ? 1.3f : 1.1f;
		}
		return base * zone.harm * pierce(kind, thrust, fromGuard, armor);
	}

	/** Whether a cut this hard takes off what it lands on, if it kills. */
	public static boolean severs(WeaponItem.Kind kind, boolean thrust, float speed) {
		return !thrust && !kind.blunt && swing(kind.reach, speed) >= (kind == WeaponItem.Kind.FIRE_AXE ? 0.7f : 0.95f);
	}

	/** A broken bone knits in two minutes at most. */
	static final int BONE_TICKS = 2400;
	/** What share of its health a blow must take to put a creature on its knee, and under what share it runs. */
	static final float KNEEL_SHARE = 0.35f;
	static final float FLEE_SHARE = 0.3f;

	/** Whether a blunt blow of this much harm to an arm or a leg breaks the bone in it. */
	public static boolean breaks(WeaponItem.Kind kind, Zone zone, float harm) {
		return kind.blunt && (zone == Zone.ARM || zone == Zone.LEG) && harm >= 5f * tough(kind);
	}

	/** How long a bone broken by a blow of this much harm keeps its owner from using the limb: half a minute to two. */
	public static int boneTicks(float harm) {
		return MathHelper.clamp((int) (harm * 240), 600, BONE_TICKS);
	}

	/** 0 for harm that is shrugged off, 1 for a blow that staggers, 2 for one that brings its victim to a knee. */
	public static int reaction(float taken, float healthLeft, float maxHealth) {
		if (taken < 1f || maxHealth <= 0f || healthLeft <= 0f) {
			return 0;
		}
		if (taken >= maxHealth * KNEEL_SHARE || healthLeft < maxHealth * FLEE_SHARE && taken >= 2f) {
			return 2;
		}
		return taken >= 3f ? 1 : 0;
	}

	/** What a blow was before the difficulty of the world was reckoned into it, as it is for a player who is hurt. */
	public static float unscaled(float amount, Difficulty difficulty) {
		return switch (difficulty) {
			case EASY -> amount < 2f ? amount : (amount - 1f) * 2f;
			case HARD -> amount / 1.5f;
			default -> amount;
		};
	}

	public static void strike(ServerPlayerEntity player, StrikePayload strike) {
		ItemStack stack = player.getMainHandStack();
		WeaponItem.Kind kind = kindOf(stack);
		if (kind == null || player.isSpectator() || !player.isAlive() || player.hasVehicle() && stack.isEmpty() || !(player.getWorld() instanceof ServerWorld world)) {
			return;
		}
		Entity found = world.getEntityById(strike.target());
		if (!(found instanceof LivingEntity body) || body == player || !body.isAlive() || !body.isAttackable() || player.isConnectedThroughVehicle(body)) {
			return;
		}
		// Whoever the player is at play with is never struck: a bare hand on one bent over is the play
		if (dev.golfgti.village.Play.struck(player, body)) {
			return;
		}
		// The client says it reached; it may be a little ahead of what is known here, and no more
		Box box = body.getBoundingBox();
		Vec3d eye = player.getEyePos();
		double dx = eye.x - MathHelper.clamp(eye.x, box.minX, box.maxX);
		double dy = eye.y - MathHelper.clamp(eye.y, box.minY, box.maxY);
		double dz = eye.z - MathHelper.clamp(eye.z, box.minZ, box.maxZ);
		double reach = kind.reach + 1.2;
		if (dx * dx + dy * dy + dz * dz > reach * reach || !player.canSee(body)) {
			return;
		}
		// Not the game's own cooldown, which every wave of the hand sets back: a weapon is ready again by its weight
		long now = world.getTime();
		Long last = STRUCK.get(player);
		float ready = last == null ? 1f : MathHelper.clamp((now - last) / cooldown(kind), 0f, 1f);
		if (ready < 0.25f) {
			return;
		}
		STRUCK.put(player, now);
		player.swingHand(Hand.MAIN_HAND, true);
		boolean thrust = strike.thrust();
		boolean fromGuard = player.isUsingItem() && player.getActiveItem() == stack;
		float speed = MathHelper.clamp(strike.speed(), 0f, 60f);
		if (!thrust && speed < MIN_CUT) {
			return;
		}
		float height = MathHelper.clamp(strike.height(), 0f, 1f);
		float side = MathHelper.clamp(strike.side(), -1f, 1f);
		Zone zone = zone(height, side, body.getHeight() > body.getWidth() * 1.3f);
		boolean chop = strike.drop() > Math.abs(strike.turn()) && strike.drop() > MIN_CUT;
		boolean charging = player.isSprinting() || !player.isOnGround() && player.fallDistance > 0.3f;
		float harm = harm(kind, thrust, fromGuard, speed, chop, charging, zone, body.getArmor()) * (0.2f + 0.8f * ready * ready);
		Vec3d at = new Vec3d(body.getX(), body.getY() + body.getHeight() * height, body.getZ());
		DamageSource source = player.getDamageSources().playerAttack(player);
		if (!body.damage(source, harm)) {
			world.playSound(null, at.x, at.y, at.z, swingSound(kind), SoundCategory.PLAYERS, 0.8f, 0.95f + world.random.nextFloat() * 0.1f);
			return;
		}
		if (!stack.isEmpty()) {
			stack.damage(1, player, EquipmentSlot.MAINHAND);
		}
		player.addExhaustion(0.1f);
		if (kind == WeaponItem.Kind.FISTS || kind == WeaponItem.Kind.BRASS_KNUCKLES) {
			dev.golfgti.village.FightBack.struck(body, player);
		}

		// The body goes the way the weapon was going: sideways from a cut, back from a thrust
		double yaw = Math.toRadians(player.getYaw());
		double fx = -Math.sin(yaw);
		double fz = Math.cos(yaw);
		double rx = -Math.cos(yaw);
		double rz = -Math.sin(yaw);
		float swing = thrust ? 1f : swing(kind.reach, speed);
		double turn = thrust || Math.abs(strike.turn()) < 1f ? 0 : Math.signum(strike.turn());
		double push = (kind == WeaponItem.Kind.FISTS ? 0.4 : kind.blunt ? 0.55 : kind == WeaponItem.Kind.FIRE_AXE ? 0.4 : 0.25) * swing;
		body.takeKnockback(push, -(fx * (1 - Math.abs(turn) * 0.6) + rx * turn), -(fz * (1 - Math.abs(turn) * 0.6) + rz * turn));
		body.velocityModified = true;

		boolean armoured = body.getArmor() >= 8;
		world.playSound(null, at.x, at.y, at.z, thrust ? GolfGti.MELEE_STAB : kind.blunt ? GolfGti.MELEE_BLUNT : GolfGti.MELEE_CUT, SoundCategory.PLAYERS, 0.9f, 0.94f + world.random.nextFloat() * 0.12f);
		world.playSound(null, at.x, at.y, at.z, GolfGti.BODY_HIT, SoundCategory.PLAYERS, Math.min(0.6f, 0.15f + harm / 24f), kind.blunt ? 0.75f : 1.05f);
		if (armoured) {
			world.playSound(null, at.x, at.y, at.z, kind.blunt ? GolfGti.MELEE_ARMOR_THUD : GolfGti.MELEE_CLANG, SoundCategory.PLAYERS, 0.5f, 0.92f + world.random.nextFloat() * 0.16f);
		}
		if (armoured) {
			world.spawnParticles(GolfGti.SPARK, at.x, at.y, at.z, 6, 0.08, 0.08, 0.08, 0.3);
		}
		if (kind.blunt) {
			// What a heavy blow shakes out of clothes
			world.spawnParticles(GolfGti.DUST, at.x, at.y, at.z, 3, 0.1, 0.1, 0.1, 0.02);
		}
		if (!kind.blunt || harm >= 6f * tough(kind)) {
			CorpseEntity.bleed(world, at, harm * (kind.blunt ? 0.4 : 0.9));
			if (harm >= 6f && !kind.blunt) {
				CorpseEntity.splash(world, body.getX() + fx * 0.5 + rx * turn * 0.6, body.getY(), body.getZ() + fz * 0.5 + rz * turn * 0.6, Math.min(0.4f, harm / 40f));
			}
		}

		if (!kind.blunt || harm >= 6f * tough(kind)) {
			// Some of it is on the weapon and on whoever swung it
			Trauma.stain(player, kind.blunt ? harm * 0.4f : harm * 1.2f);
			if (!stack.isEmpty()) {
				WeaponItem.stain(stack, now);
			}
		}

		// Which of its own sides the blow was on, for what comes off
		double bodyYaw = Math.toRadians(body.bodyYaw);
		boolean rightSide = (rx * -Math.cos(bodyYaw) + rz * -Math.sin(bodyYaw)) * side > 0;
		if (body.isDead()) {
			int off = 0;
			float violence = 10f;
			if (severs(kind, thrust, speed)) {
				off = switch (zone) {
					case HEAD -> CorpseEntity.HEAD;
					case ARM -> rightSide ? CorpseEntity.ARM_R : CorpseEntity.ARM_L;
					case LEG -> rightSide ? CorpseEntity.LEG_R : CorpseEntity.LEG_L;
					default -> 0;
				};
			} else if (kind.blunt && zone == Zone.HEAD && swing >= 1f) {
				// A skull does not stand up to a sledgehammer
				off = CorpseEntity.HEAD;
				violence = 19.5f;
			}
			CorpseEntity.leave(body, body.getVelocity(), harm / 20f, violence, off);
			Trauma.stain(player, off != 0 ? 25f : 10f);
			return;
		}
		int ticks = MathHelper.clamp((int) (harm * 14), 40, 300);
		switch (zone) {
			case HEAD -> {
				if (harm >= 4f) {
					body.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, kind.blunt ? ticks : ticks / 2, kind.blunt ? 3 : 1, false, false));
					if (kind.blunt) {
						body.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, ticks, 0, false, false));
					}
					if (body instanceof PlayerEntity) {
						body.addStatusEffect(new StatusEffectInstance(StatusEffects.NAUSEA, ticks, 0, false, false));
					}
				}
			}
			case ARM -> {
				body.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, ticks, 0, false, false));
				if (harm >= 5f && body instanceof MobEntity mob && !mob.getMainHandStack().isEmpty()) {
					// It lets go of what it held
					mob.dropStack(mob.getMainHandStack().copy());
					mob.equipStack(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
				}
			}
			case LEG -> body.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, ticks, 2, false, false));
			default -> {
			}
		}
		if (!kind.blunt || harm >= 8f * tough(kind)) {
			Wounds.open(body, kind.blunt ? harm * 0.4f : harm);
		}
		if (breaks(kind, zone, harm)) {
			Trauma.breakBone(body, zone == Zone.LEG, harm);
		}
		// A cut that would have taken the limb off a body takes it off the living as well
		if (harm >= SEVERS_LIVING && (zone == Zone.ARM || zone == Zone.LEG) && severs(kind, thrust, speed)) {
			int part = zone == Zone.ARM ? rightSide ? CorpseEntity.ARM_R : CorpseEntity.ARM_L : rightSide ? CorpseEntity.LEG_R : CorpseEntity.LEG_L;
			double along = 1 - Math.abs(turn) * 0.6;
			if (Trauma.sever(body, part, new Vec3d((fx * along + rx * turn) * 0.3, 0.15, (fz * along + rz * turn) * 0.3))) {
				Trauma.stain(player, 25f);
			}
		}
	}

	/**
	 * Whether a blow at this player goes through as it is. One who holds a weapon up against what comes from in
	 * front takes a third of a blow struck by hand and most of anything shot; the rest goes into the weapon.
	 */
	public static boolean guard(LivingEntity entity, DamageSource source, float amount) {
		if (guarding || !(entity instanceof PlayerEntity player) || !player.isUsingItem() || !(player.getActiveItem().getItem() instanceof WeaponItem)
				|| source.isIn(DamageTypeTags.BYPASSES_SHIELD) || source.getPosition() == null) {
			return true;
		}
		Vec3d from = source.getPosition().subtract(player.getPos());
		Vec3d look = player.getRotationVec(1f);
		double flat = Math.hypot(from.x, from.z) * Math.hypot(look.x, look.z);
		if (flat < 1.0e-4 || (from.x * look.x + from.z * look.z) / flat < 0.3) {
			return true;
		}
		boolean byHand = source.getSource() != null && source.getSource() == source.getAttacker();
		float before = source.isScaledWithDifficulty() ? unscaled(amount, player.getWorld().getDifficulty()) : amount;
		player.getWorld().playSound(null, player.getX(), player.getEyeY(), player.getZ(), GolfGti.MELEE_PARRY, SoundCategory.PLAYERS, 0.9f, 0.95f + player.getRandom().nextFloat() * 0.1f);
		player.getActiveItem().damage(1, player, LivingEntity.getSlotForHand(player.getActiveHand()));
		// The blow knocks the guard down for a moment. A weapon is no shield: held up like one, the game would
		// otherwise have it stop the whole of what is left
		player.stopUsingItem();
		guarding = true;
		try {
			player.damage(source, before * (byHand ? 0.35f : 0.75f));
		} finally {
			guarding = false;
		}
		return false;
	}
}
