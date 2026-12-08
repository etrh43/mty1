package dev.golfgti.combat;

import dev.golfgti.GolfGti;
import dev.golfgti.village.CarDealerEntity;
import dev.golfgti.village.DancerEntity;
import dev.golfgti.village.Person;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.entity.passive.MerchantEntity;
import net.minecraft.entity.passive.PassiveEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.math.Box;

/**
 * What people cry out when they are hurt, and what is heard of the hurt itself. Grown villagers, shopkeepers, dancers and the
 * player have voices; children, animals and monsters keep whatever the game gives them.
 */
public final class Voice {
	public enum Cry {
		PAIN, SCREAM, AGONY, BURN, GRUNT, WHIMPER, GASP, FRIGHT, RATTLE;

		private final SoundEvent female = GolfGti.sound("voice_" + name().toLowerCase() + "_f");
		private final SoundEvent male = GolfGti.sound("voice_" + name().toLowerCase() + "_m");
	}

	public static final SoundEvent PANT = GolfGti.sound("voice_pant");
	public static final SoundEvent FLESH_SHOT = GolfGti.sound("flesh_shot");
	public static final SoundEvent BODY_FALL = GolfGti.sound("body_fall");
	public static final SoundEvent BLOOD_DRIP = GolfGti.sound("blood_drip");

	private static final double WITNESS_RANGE = 16;
	private static final int WITNESSES = 2;
	/** At most this many voices in a crowd in the same half second. */
	private static final int CROWD = 4;

	private static final Map<Entity, Long> QUIET_UNTIL = new WeakHashMap<>();
	private static long crowdWindow = Long.MIN_VALUE;
	private static int crowd;

	private Voice() {
	}

	public static void init() {
		// The enum is a class of its own: left untouched, its sounds would register at the first cry, after the registry is frozen
		Cry.values();
	}

	/** Whether this one cries out: a grown person, never a child. */
	public static boolean speaks(Entity entity) {
		if (entity instanceof ServerPlayerEntity) {
			return true;
		}
		return (entity instanceof MerchantEntity || entity instanceof DancerEntity || entity instanceof CarDealerEntity || entity instanceof dev.golfgti.crime.LawmanEntity)
				&& !(entity instanceof PassiveEntity young && young.isBaby());
	}

	private static boolean female(Entity entity) {
		return !(entity instanceof ServerPlayerEntity) && Person.female(entity);
	}

	/** One cry from this body, if it may: its own cooldown has run out and the crowd is not already shouting. */
	public static boolean cry(LivingEntity body, Cry cry, float volume, int cooldown) {
		if (!speaks(body) || !(body.getWorld() instanceof ServerWorld world)) {
			return false;
		}
		long now = world.getTime();
		if (now < QUIET_UNTIL.getOrDefault(body, 0L)) {
			return false;
		}
		if (now / 10 != crowdWindow) {
			crowdWindow = now / 10;
			crowd = 0;
		}
		if (crowd >= CROWD) {
			return false;
		}
		crowd++;
		QUIET_UNTIL.put(body, now + cooldown + world.random.nextInt(Math.max(1, cooldown / 4)));
		float pitch = (female(body) ? 0.95f : 0.9f) + world.random.nextFloat() * 0.2f;
		SoundCategory category = body instanceof ServerPlayerEntity ? SoundCategory.PLAYERS : body.getSoundCategory();
		world.playSound(null, body.getX(), body.getEyeY() - 0.2, body.getZ(), female(body) ? cry.female : cry.male, category, volume, pitch);
		return true;
	}

	/** After harm that did not kill: a cry to suit what did it and how badly. */
	public static void hurt(LivingEntity body, DamageSource source, float taken) {
		if (taken < 0.5f || source.isOf(GolfGti.BLEEDING) || !(body.getWorld() instanceof ServerWorld world)) {
			return;
		}
		boolean shot = source.isOf(GolfGti.SHOT) || source.getSource() instanceof ProjectileEntity;
		if (shot && !(body instanceof ServerPlayerEntity player && player.isCreative())) {
			world.playSound(null, body.getX(), body.getY() + body.getHeight() * 0.6, body.getZ(), FLESH_SHOT, SoundCategory.PLAYERS, 0.8f,
					0.9f + world.random.nextFloat() * 0.2f);
		}
		if (!speaks(body)) {
			return;
		}
		boolean heavy = taken >= 7f;
		if (source.isIn(DamageTypeTags.IS_FIRE)) {
			cry(body, Cry.BURN, 1f, 60);
		} else if (source.isOf(GolfGti.RUN_OVER)) {
			cry(body, taken >= 5f ? Cry.AGONY : Cry.SCREAM, 1f, 60);
		} else if (source.isIn(DamageTypeTags.IS_EXPLOSION)) {
			cry(body, heavy ? Cry.AGONY : Cry.SCREAM, 1f, 60);
		} else if (shot) {
			cry(body, heavy ? Cry.SCREAM : Cry.PAIN, 1f, 25);
		} else if (source.isOf(GolfGti.DRAGGED) || source.isOf(DamageTypes.FLY_INTO_WALL) || source.isIn(DamageTypeTags.IS_FALL)) {
			cry(body, Cry.GRUNT, 0.9f, 30);
		} else if (source.getAttacker() instanceof LivingEntity attacker && attacker.getMainHandStack().getItem() instanceof WeaponItem weapon) {
			if (weapon.kind.blunt) {
				cry(body, heavy ? Cry.PAIN : Cry.GRUNT, 1f, 25);
			} else {
				cry(body, heavy ? Cry.AGONY : Cry.SCREAM, 1f, 30);
			}
		} else if (source.getAttacker() != null) {
			cry(body, Cry.GRUNT, 0.9f, 25);
		}
		if (shot) {
			witness(body);
		}
	}

	/** On death: the last breath, the fall, and a fright for whoever saw. */
	public static void died(LivingEntity body, DamageSource source) {
		if (!speaks(body) || !(body.getWorld() instanceof ServerWorld world)) {
			return;
		}
		QUIET_UNTIL.remove(body);
		cry(body, Cry.RATTLE, 0.9f, 0);
		world.playSound(null, body.getX(), body.getY(), body.getZ(), BODY_FALL, SoundCategory.PLAYERS, 0.8f, 0.9f + world.random.nextFloat() * 0.2f);
		witness(body);
	}

	/** Losing a limb: the worst of it. */
	public static void maimed(LivingEntity body) {
		QUIET_UNTIL.remove(body);
		cry(body, Cry.AGONY, 1f, 100);
	}

	/** Grown villagers who can see it cry out, and not many at once. */
	private static void witness(LivingEntity body) {
		if (!(body.getWorld() instanceof ServerWorld world)) {
			return;
		}
		int heard = 0;
		Box area = body.getBoundingBox().expand(WITNESS_RANGE, 6, WITNESS_RANGE);
		for (MerchantEntity villager : world.getEntitiesByClass(MerchantEntity.class, area, v -> v != body && v.isAlive() && v.canSee(body))) {
			if (heard >= WITNESSES) {
				return;
			}
			if (cry(villager, world.random.nextInt(3) == 0 ? Cry.GASP : Cry.FRIGHT, 0.9f, 120)) {
				heard++;
			}
		}
	}

	/** Called as a wound drains: groaning that weakens as the health goes, heavy breathing from the player. */
	public static void suffer(LivingEntity body) {
		if (!speaks(body) || !body.isAlive()) {
			return;
		}
		float left = body.getHealth() / body.getMaxHealth();
		if (left > 0.7f || !(body.getWorld() instanceof ServerWorld world)) {
			return;
		}
		float volume = 0.3f + 0.7f * left;
		if (body instanceof ServerPlayerEntity) {
			if (QUIET_UNTIL.getOrDefault(body, 0L) <= world.getTime()) {
				QUIET_UNTIL.put(body, world.getTime() + 90);
				world.playSound(null, body.getX(), body.getEyeY() - 0.2, body.getZ(), PANT, SoundCategory.PLAYERS, volume, 0.95f + world.random.nextFloat() * 0.1f);
			}
		} else {
			cry(body, Cry.WHIMPER, volume, 100);
		}
		if (world.random.nextInt(3) == 0) {
			world.playSound(null, body.getX(), body.getY() + 0.1, body.getZ(), BLOOD_DRIP, SoundCategory.PLAYERS, 0.5f, 0.9f + world.random.nextFloat() * 0.2f);
		}
	}
}
