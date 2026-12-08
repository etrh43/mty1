package dev.golfgti.combat;

import java.util.List;

import dev.golfgti.GolfGti;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * A gun of {@link Firearm}: held, aimed and fired as the {@link ShotgunItem} is, its bullet followed and wounding as
 * any other, but fed from a magazine changed with the load key (or round by round), and firing on while the trigger
 * is held if it is an automatic.
 */
public class FirearmItem extends ShotgunItem {
	private static final String ROUNDS = "GunRounds";
	private static final String BURST = "GunBurst";
	private static final String DRY = "GunDry";
	public final Firearm.Kind kind;

	public FirearmItem(Firearm.Kind kind) {
		super(new Item.Settings().maxDamage(kind.durability));
		this.kind = kind;
	}

	public static int rounds(ItemStack stack) {
		NbtComponent held = stack.get(DataComponentTypes.CUSTOM_DATA);
		return held == null || !held.contains(ROUNDS) ? 0 : held.copyNbt().getInt(ROUNDS);
	}

	/** What it is fed with. */
	public Item ammo() {
		return switch (this.kind.shell) {
			case NINE -> GolfGti.ROUND_9MM;
			case FIVE_FIVE_SIX -> GolfGti.ROUND_556;
			case SEVEN_SIX_TWO -> GolfGti.ROUND_762;
			case THREE_OH_EIGHT -> GolfGti.ROUND_308;
			default -> GolfGti.BUCKSHOT_SHELL;
		};
	}

	private SoundEvent report() {
		return switch (this.kind) {
			case PISTOL -> GolfGti.PISTOL_FIRE;
			case SMG -> GolfGti.SMG_FIRE;
			case CARBINE -> GolfGti.RIFLE_FIRE;
			case ASSAULT_RIFLE -> GolfGti.RIFLE_HEAVY_FIRE;
			case SNIPER_RIFLE -> GolfGti.SNIPER_FIRE;
			case SAWN_OFF -> GolfGti.SHOTGUN_FIRE;
		};
	}

	@Override
	protected void pull(ServerWorld world, ServerPlayerEntity player, ItemStack stack) {
		NbtCompound data = data(stack);
		long now = world.getTime();
		long last = since(data, FIRED, now);
		if (last < this.kind.interval || since(data, LOAD, now) < (this.kind.single ? 4 : this.kind.reload)) {
			return;
		}
		int rounds = data.getInt(ROUNDS);
		if (rounds <= 0) {
			if (since(data, DRY, now) < Firearm.DRY_TICKS) {
				return;
			}
			data.putLong(DRY, now);
			stack.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(data));
			Vec3d at = player.getEyePos();
			world.playSound(null, at.x, at.y, at.z, GolfGti.SHOTGUN_DRY, SoundCategory.PLAYERS, 0.6f, 1.2f);
			return;
		}
		int burst = Firearm.burst(this.kind, data.getInt(BURST), last);
		data.putLong(FIRED, now);
		data.putInt(ROUNDS, rounds - 1);
		data.putInt(BURST, burst);
		stack.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(data));
		fire(world, player, this.kind.shell, report(), this.kind.barrel, Firearm.bloom(this.kind, burst));
		stack.damage(1, player, EquipmentSlot.MAINHAND);
	}

	/** A fresh magazine, filled from what is carried; or one round, for the guns that take them singly. */
	@Override
	protected void feed(ServerWorld world, ServerPlayerEntity player, ItemStack stack) {
		NbtCompound data = data(stack);
		long now = world.getTime();
		int rounds = data.getInt(ROUNDS);
		if (rounds >= this.kind.capacity || since(data, LOAD, now) < this.kind.reload || since(data, FIRED, now) < Math.max(4, this.kind.interval)) {
			return;
		}
		Item ammo = ammo();
		boolean free = player.getAbilities().creativeMode;
		int carried = free ? this.kind.capacity : player.getInventory().count(ammo);
		int taken = Firearm.taken(this.kind, rounds, carried);
		if (taken <= 0) {
			return;
		}
		if (!free) {
			int left = taken;
			while (left > 0) {
				ItemStack from = carried(player, held -> held.isOf(ammo));
				if (from.isEmpty()) {
					break;
				}
				int part = Math.min(left, from.getCount());
				from.decrement(part);
				left -= part;
			}
			taken -= left;
		}
		player.stopUsingItem();
		data.putLong(LOAD, now);
		data.putInt(ROUNDS, rounds + taken);
		data.putInt(BURST, 0);
		stack.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(data));
		world.playSound(null, player.getX(), player.getEyeY() - 0.3, player.getZ(), this.kind.single ? GolfGti.SHOTGUN_LOAD : GolfGti.GUN_MAG, SoundCategory.PLAYERS,
				0.8f, (this.kind.single ? 1.1f : 1f) + world.random.nextFloat() * 0.08f);
	}

	/** The bolt of a bolt-action is heard as it is worked, a moment after the shot. */
	@Override
	public void inventoryTick(ItemStack stack, World world, Entity entity, int slot, boolean selected) {
		if (selected && this.kind.bolt && world instanceof ServerWorld server && firedAt(stack) >= 0 && server.getTime() - firedAt(stack) == 6) {
			server.playSound(null, entity.getX(), entity.getEyeY() - 0.2, entity.getZ(), GolfGti.RIFLE_BOLT, SoundCategory.PLAYERS, 0.9f, 0.97f + server.random.nextFloat() * 0.06f);
		}
	}

	@Override
	public void appendTooltip(ItemStack stack, Item.TooltipContext context, List<Text> tooltip, TooltipType type) {
		tooltip.add(Text.translatable(getTranslationKey() + ".tooltip").formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("item.golfgti.firearm.rounds", rounds(stack), this.kind.capacity, Text.translatable(ammo().getTranslationKey())).formatted(Formatting.DARK_GRAY));
		tooltip.add(Text.translatable(this.kind.auto ? "item.golfgti.firearm.tooltip.auto" : this.kind.bolt ? "item.golfgti.firearm.tooltip.bolt" : "item.golfgti.firearm.tooltip.semi")
				.formatted(Formatting.DARK_GRAY));
		tooltip.add(Text.translatable(this.kind.single ? "item.golfgti.firearm.tooltip.single" : "item.golfgti.firearm.tooltip.magazine").formatted(Formatting.DARK_GRAY));
	}
}
