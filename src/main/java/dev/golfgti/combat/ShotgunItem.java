package dev.golfgti.combat;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import dev.golfgti.GolfGti;
import dev.golfgti.entity.CorpseEntity;
import dev.golfgti.entity.Wounds;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalBlockTags;
import net.minecraft.block.BlockState;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ItemStackParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.UseAction;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;
import net.minecraft.world.event.GameEvent;

/**
 * The pump-action shotgun, and what every gun here has in common: the {@link RevolverItem} is one of these with
 * another action. See {@link Shotgun} for how it is worked. The attack button is the trigger finger and
 * the hand on the fore-end, the use button brings it up to the eye, and shells go into the tube one at a time. Each
 * pellet is followed on its own from the muzzle: it slows, drops, and does what is left of it to whatever it meets.
 */
public class ShotgunItem extends Item {
	private static final String TUBE = "GunTube";
	private static final String CHAMBER = "GunChamber";
	private static final String SPENT = "GunSpent";
	private static final String COCKED = "GunCocked";
	private static final String RACK = "GunRack";
	static final String FIRED = "GunFired";
	static final String LOAD = "GunLoad";
	/** Flight is followed in pieces this long, the fall of the shot being put in between them. */
	private static final double PIECE = 8.0;

	public ShotgunItem() {
		this(new Item.Settings().maxDamage(800));
	}

	protected ShotgunItem(Item.Settings settings) {
		super(settings);
	}

	// ------------------------------------------------------------------ what is in it

	static NbtCompound data(ItemStack stack) {
		return stack.getOrDefault(DataComponentTypes.CUSTOM_DATA, NbtComponent.DEFAULT).copyNbt();
	}

	public static Shotgun.State state(ItemStack stack) {
		NbtComponent held = stack.get(DataComponentTypes.CUSTOM_DATA);
		if (held == null) {
			return Shotgun.State.EMPTY;
		}
		NbtCompound data = held.copyNbt();
		String chamber = data.getString(CHAMBER);
		return new Shotgun.State(data.getString(TUBE), chamber.isEmpty() ? (char) 0 : chamber.charAt(0), data.getBoolean(SPENT), data.getBoolean(COCKED));
	}

	private static void store(ItemStack stack, NbtCompound data, Shotgun.State state) {
		data.putString(TUBE, state.tube());
		data.putString(CHAMBER, state.chamber() == 0 ? "" : String.valueOf(state.chamber()));
		data.putBoolean(SPENT, state.spent());
		data.putBoolean(COCKED, state.cocked());
		stack.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(data));
	}

	static long since(NbtCompound data, String key, long now) {
		if (!data.contains(key)) {
			return Long.MAX_VALUE;
		}
		long gone = now - data.getLong(key);
		// A gun brought from another world carries times that mean nothing here
		return gone < 0 ? Long.MAX_VALUE : gone;
	}

	private static long stamp(ItemStack stack, String key) {
		NbtComponent held = stack.get(DataComponentTypes.CUSTOM_DATA);
		return held == null || !held.contains(key) ? -1L : held.copyNbt().getLong(key);
	}

	/** The times, as they stand on the gun, of the last shot, the last working of the slide and the last shell pushed in; -1 for never. */
	public static long firedAt(ItemStack stack) {
		return stamp(stack, FIRED);
	}

	public static long rackAt(ItemStack stack) {
		return stamp(stack, RACK);
	}

	public static long loadAt(ItemStack stack) {
		return stamp(stack, LOAD);
	}
	// ------------------------------------------------------------------ in the hands

	@Override
	public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
		if (hand != Hand.MAIN_HAND) {
			return TypedActionResult.pass(user.getStackInHand(hand));
		}
		user.setCurrentHand(hand);
		return TypedActionResult.consume(user.getStackInHand(hand));
	}

	@Override
	public UseAction getUseAction(ItemStack stack) {
		return UseAction.NONE;
	}

	@Override
	public int getMaxUseTime(ItemStack stack, LivingEntity user) {
		return 72000;
	}

	@Override
	public boolean canMine(BlockState state, World world, BlockPos pos, PlayerEntity miner) {
		return false;
	}

	/** Working the action is no reason to lower the gun and bring it up again. */
	@Override
	public boolean allowComponentsUpdateAnimation(PlayerEntity player, Hand hand, ItemStack oldStack, ItemStack newStack) {
		return false;
	}

	@Override
	public void appendTooltip(ItemStack stack, Item.TooltipContext context, List<Text> tooltip, TooltipType type) {
		Shotgun.State state = state(stack);
		tooltip.add(Text.translatable(getTranslationKey() + ".tooltip").formatted(Formatting.GRAY));
		Shotgun.Shell chambered = Shotgun.Shell.of(state.chamber());
		Text chamber = chambered == null ? Text.translatable("item.golfgti.shotgun.chamber.empty")
				: Text.translatable(state.spent() ? "item.golfgti.shotgun.chamber.spent" : "item.golfgti.shotgun.chamber.live", Text.translatable(shellKey(chambered)));
		tooltip.add(Text.translatable("item.golfgti.shotgun.chamber", chamber).formatted(Formatting.DARK_GRAY));
		tooltip.add(Text.translatable("item.golfgti.shotgun.tube", state.tube().length(), Shotgun.TUBE).formatted(Formatting.DARK_GRAY));
		tooltip.add(Text.translatable("item.golfgti.shotgun.tooltip.1").formatted(Formatting.DARK_GRAY));
		tooltip.add(Text.translatable("item.golfgti.shotgun.tooltip.2").formatted(Formatting.DARK_GRAY));
	}

	private static String shellKey(Shotgun.Shell shell) {
		return shell == Shotgun.Shell.SLUG ? "item.golfgti.shotgun.shell.slug" : "item.golfgti.shotgun.shell.buckshot";
	}

	private static Item shellItem(Shotgun.Shell shell) {
		return shell == Shotgun.Shell.SLUG ? GolfGti.SLUG_SHELL : GolfGti.BUCKSHOT_SHELL;
	}

	private static Shotgun.Shell shellOf(ItemStack stack) {
		return stack.isOf(GolfGti.BUCKSHOT_SHELL) ? Shotgun.Shell.BUCKSHOT : stack.isOf(GolfGti.SLUG_SHELL) ? Shotgun.Shell.SLUG : null;
	}

	private static boolean holds(ServerPlayerEntity player) {
		return player.getMainHandStack().getItem() instanceof ShotgunItem && player.isAlive() && !player.isSpectator();
	}

	// ------------------------------------------------------------------ the action

	/** The attack button: fire, snap on an empty chamber, or work the slide, as the gun stands. */
	public static void trigger(ServerPlayerEntity player) {
		if (!holds(player) || !(player.getWorld() instanceof ServerWorld world)) {
			return;
		}
		ItemStack stack = player.getMainHandStack();
		((ShotgunItem) stack.getItem()).pull(world, player, stack);
	}

	/** One shell, or one round, into the gun held. */
	public static void load(ServerPlayerEntity player) {
		if (!holds(player) || !(player.getWorld() instanceof ServerWorld world)) {
			return;
		}
		ItemStack stack = player.getMainHandStack();
		((ShotgunItem) stack.getItem()).feed(world, player, stack);
	}

	protected void pull(ServerWorld world, ServerPlayerEntity player, ItemStack stack) {
		NbtCompound data = data(stack);
		long now = world.getTime();
		if (since(data, RACK, now) < Shotgun.RACK_TICKS || since(data, LOAD, now) < 4) {
			return;
		}
		Shotgun.State state = state(stack);
		Vec3d at = player.getEyePos();
		switch (state.pull()) {
			case FIRE -> {
				Shotgun.Shell shell = Shotgun.Shell.of(state.chamber());
				data.putLong(FIRED, now);
				store(stack, data, state.fired());
				if (shell != null) {
					fire(world, player, shell, GolfGti.SHOTGUN_FIRE, 1.25);
				}
				stack.damage(1, player, EquipmentSlot.MAINHAND);
			}
			case CLICK -> {
				store(stack, data, state.clicked());
				world.playSound(null, at.x, at.y, at.z, GolfGti.SHOTGUN_DRY, SoundCategory.PLAYERS, 0.7f, 1f);
			}
			case RACK -> {
				if (since(data, FIRED, now) < Shotgun.RECOIL_TICKS) {
					return;
				}
				data.putLong(RACK, now);
				store(stack, data, state.racked());
				world.playSound(null, at.x, at.y, at.z, GolfGti.SHOTGUN_RACK, SoundCategory.PLAYERS, 1f, 0.97f + world.random.nextFloat() * 0.06f);
				Shotgun.Shell out = Shotgun.Shell.of(state.chamber());
				if (out != null) {
					eject(world, player, out, state.spent());
				}
			}
		}
	}

	/** The empty goes out of the port to the right; a shell that was never fired is handed back. */
	private static void eject(ServerWorld world, ServerPlayerEntity player, Shotgun.Shell shell, boolean spent) {
		if (!spent) {
			if (!player.getAbilities().creativeMode) {
				player.getInventory().offerOrDrop(new ItemStack(shellItem(shell)));
			}
			return;
		}
		Vec3d look = player.getRotationVec(1f);
		Vec3d right = new Vec3d(-look.z, 0, look.x).normalize();
		Vec3d port = player.getEyePos().add(look.multiply(0.55)).add(right.multiply(0.32)).add(0, -0.22, 0);
		world.playSound(null, port.x, player.getY(), port.z, GolfGti.SHELL_DROP, SoundCategory.PLAYERS, 0.5f, 0.92f + world.random.nextFloat() * 0.16f);
	}

	/** What is carried that the gun takes, from the other hand first and then from the rest; empty for nothing. */
	static ItemStack carried(ServerPlayerEntity player, java.util.function.Predicate<ItemStack> taken) {
		if (taken.test(player.getOffHandStack())) {
			return player.getOffHandStack();
		}
		for (ItemStack stack : player.getInventory().main) {
			if (taken.test(stack)) {
				return stack;
			}
		}
		return ItemStack.EMPTY;
	}

	/** One shell into the tube, from the other hand first and then from what is carried. */
	protected void feed(ServerWorld world, ServerPlayerEntity player, ItemStack stack) {
		NbtCompound data = data(stack);
		long now = world.getTime();
		Shotgun.State state = state(stack);
		if (state.full() || since(data, RACK, now) < Shotgun.RACK_TICKS || since(data, LOAD, now) < Shotgun.LOAD_TICKS
				|| since(data, FIRED, now) < Shotgun.RECOIL_TICKS) {
			return;
		}
		Shotgun.Shell shell = null;
		ItemStack from = carried(player, held -> shellOf(held) != null);
		if (!from.isEmpty()) {
			shell = shellOf(from);
			if (!player.getAbilities().creativeMode) {
				from.decrement(1);
			}
		} else if (player.getAbilities().creativeMode) {
			shell = Shotgun.Shell.BUCKSHOT;
		}
		if (shell == null) {
			return;
		}
		player.stopUsingItem();
		data.putLong(LOAD, now);
		store(stack, data, state.loaded(shell));
		world.playSound(null, player.getX(), player.getEyeY() - 0.3, player.getZ(), GolfGti.SHOTGUN_LOAD, SoundCategory.PLAYERS, 0.8f, 0.95f + world.random.nextFloat() * 0.1f);
	}

	// ------------------------------------------------------------------ the shot

	/** What one shot has done to one body. */
	private static final class Hits {
		float harm;
		float head;
		float armRight;
		float armLeft;
		float legRight;
		float legLeft;
		float torso;
		int count;
		double nearest = Double.MAX_VALUE;
		Vec3d at;
	}

	private record Mark(Vec3d at, BlockState on) {
	}

	/** One shot let off: report is what it sounds like, barrel how far in front of the eye the muzzle is. */
	static void fire(ServerWorld world, ServerPlayerEntity player, Shotgun.Shell shell, net.minecraft.sound.SoundEvent report, double barrel) {
		fire(world, player, shell, report, barrel, 0f);
	}

	/** The same, from a gun that wanders this many degrees more than the hands alone make it: a burst running away. */
	static void fire(ServerWorld world, ServerPlayerEntity player, Shotgun.Shell shell, net.minecraft.sound.SoundEvent report, double barrel, float loose) {
		dev.golfgti.crime.Law.gunfire(world, player);
		Random random = world.random;
		Vec3d eye = player.getEyePos();
		Vec3d look = player.getRotationVec(1f);
		Vec3d right = new Vec3d(-look.z, 0, look.x);
		right = right.lengthSquared() < 1e-6 ? new Vec3d(1, 0, 0) : right.normalize();
		Vec3d up = right.crossProduct(look).normalize();

		// The gun is not a line drawn from the eye: where it points wanders with the one who holds it
		boolean aimed = player.isUsingItem() && player.getActiveItem() == player.getMainHandStack();
		float wander = (aimed ? 0.25f : 1.3f) + (aimed ? 0.5f : 1f) * loose;
		if (player.isSprinting()) {
			wander += 2.2f;
		}
		if (!player.isOnGround() && !player.hasVehicle()) {
			wander += 3f;
		}
		if (player.isInSneakingPose()) {
			wander *= 0.7f;
		}
		Vec3d bore = turned(look, right, up, random.nextGaussian() * wander, random.nextGaussian() * wander);

		Map<LivingEntity, Hits> struck = new LinkedHashMap<>();
		List<Mark> marks = new ArrayList<>();
		for (int pellet = 0; pellet < shell.pellets; pellet++) {
			fly(world, player, shell, eye, turned(bore, right, up, random.nextGaussian() * shell.spread, random.nextGaussian() * shell.spread), struck, marks);
		}

		Vec3d muzzle = eye.add(look.multiply(barrel)).add(right.multiply(aimed ? 0.0 : 0.22)).add(0, aimed ? -0.08 : -0.2, 0);
		// Heard a long way off; the loudness is only how far it carries
		world.playSound(null, muzzle.x, muzzle.y, muzzle.z, report, SoundCategory.PLAYERS, 10f, 0.96f + random.nextFloat() * 0.08f);
		// Sparks of powder for an instant, and the smoke that hangs where the muzzle was
		world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, muzzle.x + look.x * 0.2, muzzle.y + look.y * 0.2, muzzle.z + look.z * 0.2, 5, 0.03, 0.03, 0.03, 0.6);
		world.spawnParticles(ParticleTypes.WHITE_SMOKE, muzzle.x + look.x * 0.9, muzzle.y + look.y * 0.9, muzzle.z + look.z * 0.9, 3, 0.1, 0.08, 0.1, 0.012);
		// Thin wisps that curl away from the muzzle and hang a while
		world.spawnParticles(GolfGti.WISP, muzzle.x + look.x * 0.4, muzzle.y + look.y * 0.4, muzzle.z + look.z * 0.4, 2, 0.04, 0.04, 0.04, 0.012);
		world.spawnParticles(GolfGti.WISP, muzzle.x + look.x * 1.1, muzzle.y + look.y * 1.1, muzzle.z + look.z * 1.1, 2, 0.12, 0.1, 0.12, 0.008);
		world.emitGameEvent(player, GameEvent.EXPLODE, muzzle);

		int shown = 0;
		for (Mark mark : marks) {
			if (shown++ < 6) {
				world.spawnParticles(new BlockStateParticleEffect(ParticleTypes.BLOCK, mark.on()), mark.at().x, mark.at().y, mark.at().z, 4, 0.04, 0.04, 0.04, 0.05);
			}
		}
		if (!marks.isEmpty()) {
			Vec3d first = marks.get(0).at();
			world.playSound(null, first.x, first.y, first.z, GolfGti.SHOT_IMPACT, SoundCategory.BLOCKS, 0.9f, 0.9f + random.nextFloat() * 0.2f);
		}
		struck.forEach((body, hits) -> wound(world, player, body, hits, look, shell));
		alarm(world, player);
	}

	/** A direction turned this many degrees to the right and up. */
	private static Vec3d turned(Vec3d along, Vec3d right, Vec3d up, double degreesRight, double degreesUp) {
		return along.add(right.multiply(Math.tan(Math.toRadians(degreesRight)))).add(up.multiply(Math.tan(Math.toRadians(degreesUp)))).normalize();
	}

	private static void fly(ServerWorld world, ServerPlayerEntity player, Shotgun.Shell shell, Vec3d from, Vec3d heading, Map<LivingEntity, Hits> struck, List<Mark> marks) {
		Vec3d pos = from;
		double gone = 0;
		int panes = 0;
		while (gone < shell.range) {
			double piece = Math.min(PIECE, shell.range - gone);
			Vec3d to = pos.add(heading.multiply(piece));
			BlockHitResult block = world.raycast(new RaycastContext(pos, to, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.ANY, player));
			Vec3d end = block.getType() == HitResult.Type.MISS ? to : block.getPos();
			EntityHitResult met = ProjectileUtil.raycast(player, pos, end, new Box(pos, end).expand(1.0),
					entity -> entity.isAlive() && !entity.isSpectator() && entity.canHit() && !(entity instanceof CorpseEntity), pos.squaredDistanceTo(end));
			if (met != null) {
				if (met.getEntity() instanceof LivingEntity body && body.isAttackable()) {
					strike(player, shell, body, met.getPos(), gone + pos.distanceTo(met.getPos()), struck);
				} else {
					world.spawnParticles(ParticleTypes.CRIT, met.getPos().x, met.getPos().y, met.getPos().z, 2, 0.02, 0.02, 0.02, 0.1);
				}
				return;
			}
			if (block.getType() != HitResult.Type.MISS) {
				BlockPos where = block.getBlockPos();
				BlockState on = world.getBlockState(where);
				if (!world.getFluidState(where).isEmpty() && on.getCollisionShape(world, where).isEmpty()) {
					// Water stops shot within a pace
					world.spawnParticles(ParticleTypes.SPLASH, end.x, end.y + 0.05, end.z, 3, 0.05, 0.02, 0.05, 0.1);
					return;
				}
				boolean glass = on.isIn(ConventionalBlockTags.GLASS_BLOCKS) || on.isIn(ConventionalBlockTags.GLASS_PANES);
				if (glass && panes++ < 2 && player.canModifyBlocks() && world.canPlayerModifyAt(player, where)) {
					// Glass is no cover: it goes, and the shot goes on through it
					world.breakBlock(where, false, player);
					gone += pos.distanceTo(end);
					pos = end;
					continue;
				}
				marks.add(new Mark(end.subtract(heading.multiply(0.03)), on));
				return;
			}
			gone += piece;
			pos = to;
			// It falls as it goes, and the slower it has become the more it falls in each piece of the way
			double speed = shell.speedAt(gone);
			heading = heading.multiply(speed).add(0, -9.81 * piece / speed, 0).normalize();
		}
	}

	private static void strike(ServerPlayerEntity player, Shotgun.Shell shell, LivingEntity body, Vec3d at, double distance, Map<LivingEntity, Hits> struck) {
		Hits hits = struck.computeIfAbsent(body, key -> new Hits());
		float height = (float) MathHelper.clamp((at.y - body.getY()) / Math.max(0.1, body.getHeight()), 0.0, 1.0);
		double yaw = Math.toRadians(player.getYaw());
		double rx = -Math.cos(yaw);
		double rz = -Math.sin(yaw);
		double across = (at.x - body.getX()) * rx + (at.z - body.getZ()) * rz;
		float side = (float) MathHelper.clamp(across / Math.max(0.1, body.getWidth() * 0.5), -1.0, 1.0);
		Melee.Zone zone = Melee.zone(height, side, body.getHeight() > body.getWidth() * 1.3f);
		float harm = BodyArmor.stop(body, zone, shell, shell.harmAt(distance) * zone.harm);
		// Which of its own sides that is
		double bodyYaw = Math.toRadians(body.bodyYaw);
		boolean rightSide = (rx * -Math.cos(bodyYaw) + rz * -Math.sin(bodyYaw)) * side > 0;
		hits.harm += harm;
		hits.count++;
		switch (zone) {
			case HEAD -> hits.head += harm;
			case ARM -> {
				if (rightSide) {
					hits.armRight += harm;
				} else {
					hits.armLeft += harm;
				}
			}
			case LEG -> {
				if (rightSide) {
					hits.legRight += harm;
				} else {
					hits.legLeft += harm;
				}
			}
			default -> hits.torso += harm;
		}
		if (distance < hits.nearest) {
			hits.nearest = distance;
			hits.at = at;
		}
	}

	private static void wound(ServerWorld world, ServerPlayerEntity player, LivingEntity body, Hits hits, Vec3d look, Shotgun.Shell shell) {
		DamageSource source = player.getDamageSources().create(GolfGti.SHOT, player);
		Vec3d at = hits.at;
		if (!body.isAlive() || !body.damage(source, hits.harm)) {
			return;
		}
		float harm = hits.harm;
		body.takeKnockback(Math.min(0.5, 0.06 + harm * 0.012), -look.x, -look.z);
		body.velocityModified = true;
		world.playSound(null, at.x, at.y, at.z, GolfGti.BODY_HIT, SoundCategory.PLAYERS, Math.min(1f, 0.3f + harm / 12f), 1.1f);
		CorpseEntity.bleed(world, at, harm * 1.4);
		if (harm >= 6f) {
			// What goes through comes out behind, and brings a good deal with it
			Vec3d out = at.add(look.multiply(body.getWidth() * 0.5 + 0.15));
			spray(world, FLESH, out, look, Math.min(14, (int) harm), 0.3);
			CorpseEntity.bleed(world, out, harm * 0.7);
			CorpseEntity.splash(world, body.getX() + look.x * 0.9, body.getY(), body.getZ() + look.z * 0.9, Math.min(0.4f, harm / 40f));
			CorpseEntity.splash(world, body.getX() + look.x * 2.2, body.getY(), body.getZ() + look.z * 2.2, Math.min(0.25f, harm / 70f));
		}
		if (hits.nearest < 2.5) {
			Trauma.stain(player, Math.min(12f, harm * 0.5f));
		}

		// What the shot has done to each part of it
		int[] parts = {CorpseEntity.ARM_R, CorpseEntity.ARM_L, CorpseEntity.LEG_R, CorpseEntity.LEG_L};
		float[] taken = {hits.armRight, hits.armLeft, hits.legRight, hits.legLeft};
		int shot = (hits.head > 0f ? CorpseEntity.HEAD : 0) | (hits.torso > 0f ? Trauma.TORSO : 0);
		int open = (hits.head >= Shotgun.OPENS ? CorpseEntity.HEAD : 0) | (hits.torso >= Shotgun.OPENS * 1.6f ? Trauma.TORSO : 0);
		int off = 0;
		int shattered = 0;
		int broken = 0;
		for (int i = 0; i < parts.length; i++) {
			Shotgun.Limb fate = shell.limb(taken[i]);
			if (fate == Shotgun.Limb.WHOLE) {
				continue;
			}
			shot |= parts[i];
			if (fate != Shotgun.Limb.HIT) {
				open |= parts[i];
			}
			if (fate == Shotgun.Limb.BROKEN) {
				broken |= parts[i];
			} else if (fate == Shotgun.Limb.OFF || fate == Shotgun.Limb.SHATTERED) {
				off |= parts[i];
				// A limb gone at the shoulder or the hip leaves the trunk torn where it was
				open |= Trauma.TORSO;
				if (fate == Shotgun.Limb.SHATTERED) {
					shattered |= parts[i];
				}
			}
		}
		boolean dead = body.isDead();
		if (dead && shell.tears && Shotgun.bursts(hits.head) && !body.isBaby()) {
			off |= CorpseEntity.HEAD;
			shattered |= CorpseEntity.HEAD;
		}
		Trauma.tear(body, shot, open);

		// Its own right hand, to know where its limbs are
		double bodyYaw = Math.toRadians(body.bodyYaw);
		Vec3d bodyRight = new Vec3d(-Math.cos(bodyYaw), 0, -Math.sin(bodyYaw));
		Vec3d thrown = new Vec3d(look.x * 0.3, 0.15, look.z * 0.3);
		if (dead) {
			CorpseEntity.leave(body, body.getVelocity(), harm / 20f, Math.min(19.5f, 12f + harm * 0.25f), off, shattered);
		}
		boolean lost = false;
		for (int part = CorpseEntity.HEAD; part <= CorpseEntity.LEG_L; part <<= 1) {
			if ((off & part) == 0) {
				continue;
			}
			boolean pieces = (shattered & part) != 0;
			if (!dead && !(pieces ? Trauma.shatter(body, part, thrown) : Trauma.sever(body, part, thrown))) {
				// Not something that can lose it and live: the bone is broken instead
				broken |= part;
				continue;
			}
			lost = true;
			if (pieces && !body.isBaby()) {
				boolean leg = (part & Trauma.LEGS) != 0;
				double side = part == CorpseEntity.HEAD ? 0 : (part & (CorpseEntity.ARM_R | CorpseEntity.LEG_R)) != 0 ? 1 : -1;
				double up = part == CorpseEntity.HEAD ? 0.9 : leg ? 0.25 : 0.68;
				burst(world, body.getPos().add(bodyRight.multiply(side * body.getWidth() * (leg ? 0.22 : 0.55))).add(0, body.getHeight() * up, 0), look);
			}
		}
		if (lost && hits.nearest < 4) {
			Trauma.stain(player, 10f);
		}
		if (dead) {
			return;
		}
		int ticks = MathHelper.clamp((int) (harm * 14), 40, 300);
		float arm = Math.max(hits.armRight, hits.armLeft);
		float leg = Math.max(hits.legRight, hits.legLeft);
		if (hits.head >= 3f) {
			body.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, ticks, 2, false, false));
			if (body instanceof PlayerEntity) {
				body.addStatusEffect(new StatusEffectInstance(StatusEffects.NAUSEA, ticks, 0, false, false));
			}
		}
		if (arm >= 2f) {
			body.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, ticks, 0, false, false));
			if (arm >= 5f && body instanceof MobEntity mob && !mob.getMainHandStack().isEmpty()) {
				mob.dropStack(mob.getMainHandStack().copy());
				mob.equipStack(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
			}
		}
		if (leg >= 2f) {
			body.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, ticks, 2, false, false));
		}
		Wounds.open(body, harm);
		if ((broken & Trauma.LEGS) != 0) {
			Trauma.breakBone(body, true, Math.max(6f, leg));
		}
		if ((broken & Trauma.ARMS) != 0) {
			Trauma.breakBone(body, false, Math.max(6f, arm));
		}
	}

	private static final BlockStateParticleEffect FLESH = new BlockStateParticleEffect(ParticleTypes.BLOCK, net.minecraft.block.Blocks.NETHER_WART_BLOCK.getDefaultState());
	private static final ItemStackParticleEffect BONE = new ItemStackParticleEffect(ParticleTypes.ITEM, new ItemStack(net.minecraft.item.Items.BONE));

	/** Bits thrown one at a time, each more or less this way. */
	private static void spray(ServerWorld world, net.minecraft.particle.ParticleEffect what, Vec3d from, Vec3d towards, int count, double scatter) {
		Random random = world.random;
		for (int i = 0; i < count; i++) {
			world.spawnParticles(what, from.x + (random.nextDouble() - 0.5) * 0.2, from.y + (random.nextDouble() - 0.5) * 0.2, from.z + (random.nextDouble() - 0.5) * 0.2, 0,
					towards.x + (random.nextDouble() - 0.5) * 2 * scatter, towards.y + 0.2 + (random.nextDouble() - 0.5) * 2 * scatter, towards.z + (random.nextDouble() - 0.5) * 2 * scatter,
					0.25 + random.nextDouble() * 0.35);
		}
	}

	/** A limb, or a head, that the shot has not left in one piece: flesh, splinters of bone and a great deal of blood. */
	public static void burst(ServerWorld world, Vec3d at, Vec3d look) {
		spray(world, FLESH, at, look, 22, 0.55);
		spray(world, BONE, at, look, 7, 0.45);
		CorpseEntity.bleed(world, at, 26);
		CorpseEntity.splash(world, at.x + look.x * 1.4, at.y - 0.5, at.z + look.z * 1.4, 0.3f);
		world.playSound(null, at.x, at.y, at.z, GolfGti.GORE_SPLAT, SoundCategory.PLAYERS, 1f, 0.75f + world.random.nextFloat() * 0.2f);
	}

	/** A shot is heard by everything: what hunts comes to see, and villagers do not stay to. */
	private static void alarm(ServerWorld world, ServerPlayerEntity player) {
		for (MobEntity mob : world.getEntitiesByClass(MobEntity.class, player.getBoundingBox().expand(48.0), mob -> mob instanceof Monster && mob.isAlive() && mob.getTarget() == null)) {
			mob.getNavigation().startMovingTo(player.getX(), player.getY(), player.getZ(), 1.0);
		}
		for (VillagerEntity villager : world.getEntitiesByClass(VillagerEntity.class, player.getBoundingBox().expand(24.0), LivingEntity::isAlive)) {
			Trauma.frighten(villager);
		}
	}
}
