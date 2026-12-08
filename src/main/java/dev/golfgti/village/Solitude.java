package dev.golfgti.village;

import dev.golfgti.combat.Voice;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.ai.brain.MemoryModuleType;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Vec3d;

/**
 * A grown woman of the village, at home with nobody by, now and then takes a toy to bed. A player who finds a window
 * may watch; she may notice, and a stranger at her window is not forgiven lightly. {@link Peeking} has the odds.
 */
public final class Solitude {
	/** One at it: who has watched her, and whom she has let go on watching. */
	private static final class Alone {
		final Set<UUID> watched = new HashSet<>();
		final Set<UUID> welcome = new HashSet<>();
	}

	private static final Map<VillagerEntity, Alone> ALONE = new IdentityHashMap<>();
	/** The time of her world from which each may do so again: about once a day. */
	private static final Map<UUID, Long> NEXT = new HashMap<>();
	private static final int AGAIN = 24000, AFTER_CAUGHT = 72000;

	private Solitude() {
	}

	static void init() {
		ServerTickEvents.END_WORLD_TICK.register(Solitude::tick);
		// Nothing of one world is carried into the next
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			ALONE.clear();
			NEXT.clear();
		});
	}

	private static void tick(ServerWorld world) {
		if (!world.getGameRules().getBoolean(Village.ADULT_RULE)) {
			return;
		}
		long now = world.getTime();
		if (now % 20 == 0) {
			watch(world, now);
		}
		if (now % 200 == 40) {
			seek(world, now);
		}
	}

	private static boolean atHome(ServerWorld world, VillagerEntity villager) {
		return villager.getBrain().getOptionalRegisteredMemory(MemoryModuleType.HOME)
				.filter(home -> home.dimension() == world.getRegistryKey() && home.pos().getSquaredDistance(villager.getBlockPos()) <= 25.0).isPresent()
				&& !world.isSkyVisible(villager.getBlockPos());
	}

	/** Nobody near enough to be company: no villager of any age, and no player. */
	private static boolean alone(ServerWorld world, VillagerEntity villager) {
		return world.getOtherEntities(villager, villager.getBoundingBox().expand(Peeking.COMPANY, 3.0, Peeking.COMPANY),
				other -> other instanceof VillagerEntity || other instanceof PlayerEntity player && !player.isSpectator()).isEmpty();
	}

	/** A toy left in the hand of one the world was shut on is put away: what she holds is saved with her, the scene is not. */
	private static void tidy(VillagerEntity villager) {
		ItemStack held = villager.getMainHandStack();
		if ((held.isOf(Toys.WAND) || held.isOf(Toys.VIBRATOR)) && !ALONE.containsKey(villager)) {
			villager.setStackInHand(Hand.MAIN_HAND, ItemStack.EMPTY);
		}
	}

	private static boolean may(ServerWorld world, VillagerEntity villager, long now) {
		tidy(villager);
		return Person.female(villager) && !villager.isBaby() && villager.isAlive() && !Intimacy.busy(villager) && !villager.isSleeping() && !Holdup.cowed(villager)
				&& !villager.hasCustomer() && villager.getMainHandStack().isEmpty() && NEXT.getOrDefault(villager.getUuid(), 0L) <= now && atHome(world, villager)
				&& alone(world, villager);
	}

	/** Near each player, one woman at most at a time, and not every time one could. */
	private static void seek(ServerWorld world, long now) {
		for (ServerPlayerEntity player : world.getPlayers()) {
			if (player.isSpectator() || ALONE.keySet().stream().anyMatch(each -> each.getWorld() == world && each.squaredDistanceTo(player) < 48.0 * 48.0)) {
				continue;
			}
			List<VillagerEntity> could = world.getEntitiesByClass(VillagerEntity.class, player.getBoundingBox().expand(32.0, 12.0, 32.0), each -> may(world, each, now));
			if (could.isEmpty() || world.getRandom().nextInt(4) != 0) {
				continue;
			}
			begin(world, could.get(world.getRandom().nextInt(could.size())), now);
		}
	}

	private static void begin(ServerWorld world, VillagerEntity villager, long now) {
		boolean wand = world.getRandom().nextBoolean();
		if (!Intimacy.beginAlone(villager, 500 + world.getRandom().nextInt(300), wand ? Toybox.WAND : Toybox.VIBRATOR, whole -> ended(villager, whole))) {
			return;
		}
		villager.setStackInHand(Hand.MAIN_HAND, new ItemStack(wand ? Toys.WAND : Toys.VIBRATOR));
		// Hers to keep: never dropped
		villager.setEquipmentDropChance(EquipmentSlot.MAINHAND, 0f);
		ALONE.put(villager, new Alone());
		NEXT.put(villager.getUuid(), now + AGAIN);
	}

	private static void ended(VillagerEntity villager, boolean whole) {
		ALONE.remove(villager);
		ItemStack held = villager.getMainHandStack();
		if (held.isOf(Toys.WAND) || held.isOf(Toys.VIBRATOR)) {
			villager.setStackInHand(Hand.MAIN_HAND, ItemStack.EMPTY);
		}
		if (whole && villager.getWorld() instanceof ServerWorld world) {
			villager.playSound(dev.golfgti.GolfGti.LOVE_MOAN_F, 0.7f, 1.1f);
			world.spawnParticles(ParticleTypes.HEART, villager.getX(), villager.getY() + 1.2, villager.getZ(), 4, 0.3, 0.15, 0.3, 0.0);
		}
	}

	/** Each second: she is kept awake, company ends it, and whoever watches is warmed by it and may be noticed. */
	private static void watch(ServerWorld world, long now) {
		for (VillagerEntity villager : new ArrayList<>(ALONE.keySet())) {
			if (villager.isRemoved()) {
				ALONE.remove(villager);
				continue;
			}
			if (villager.getWorld() != world) {
				continue;
			}
			if (!villager.isAlive() || !Intimacy.busy(villager)) {
				ended(villager, false);
				continue;
			}
			if (villager.isSleeping()) {
				villager.wakeUp();
			}
			Vec3d her = villager.getPos().add(0.0, 0.9, 0.0);
			if (!world.getEntitiesByClass(VillagerEntity.class, villager.getBoundingBox().expand(Peeking.COMPANY, 3.0, Peeking.COMPANY),
					other -> other != villager && other.isAlive() && Onlookers.sees(world, other.getEyePos(), her)).isEmpty()) {
				Intimacy.interrupt(villager);
				continue;
			}
			Alone alone = ALONE.get(villager);
			for (ServerPlayerEntity player : world.getPlayers()) {
				if (alone == null || !Intimacy.busy(villager)) {
					break;
				}
				double distance = Math.sqrt(player.squaredDistanceTo(villager));
				Vec3d to = her.subtract(player.getEyePos());
				Vec3d look = player.getRotationVec(1f);
				if (player.isSpectator() || !player.isAlive() || distance > Peeking.SIGHT || !Peeking.facing(look.x, look.y, look.z, to.x, to.y, to.z)
						|| !Onlookers.sees(world, player.getEyePos(), her)) {
					continue;
				}
				if (!Intimacy.busy(player)) {
					Arousal.add(player, 2);
				}
				if (alone.watched.add(player.getUuid())) {
					player.sendMessage(Text.translatable("message.golfgti.solitude_peek", villager.getDisplayName()), true);
				}
				if (alone.welcome.contains(player.getUuid()) || world.getRandom().nextInt(100) >= Peeking.noticeChance(distance, player.isSneaking())) {
					continue;
				}
				noticed(world, villager, alone, player, now);
			}
		}
	}

	private static void noticed(ServerWorld world, VillagerEntity villager, Alone alone, ServerPlayerEntity player, long now) {
		if (Peeking.taken(Will.level(villager, player), Courtship.partner(villager, player)) == Peeking.Taken.WELCOME) {
			alone.welcome.add(player.getUuid());
			world.spawnParticles(ParticleTypes.HEART, villager.getX(), villager.getY() + 1.4, villager.getZ(), 3, 0.3, 0.15, 0.3, 0.0);
			player.sendMessage(Text.translatable("message.golfgti.solitude_welcome", villager.getDisplayName()), false);
			return;
		}
		Intimacy.interrupt(villager);
		Voice.cry(villager, Voice.Cry.FRIGHT, 0.8f, 40);
		villager.playSound(SoundEvents.ENTITY_VILLAGER_NO, 1f, villager.getSoundPitch());
		villager.lookAtEntity(player, 60f, 60f);
		Courtship.like(villager, player, -4);
		Play.trustBy(villager, player, Consent.WALKED_OFF);
		NEXT.put(villager.getUuid(), now + AFTER_CAUGHT);
		player.sendMessage(Text.translatable("message.golfgti.solitude_caught", villager.getDisplayName()), false);
	}
}
