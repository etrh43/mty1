package dev.golfgti.village;

import dev.golfgti.GolfGti;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;

/** The toys as items: a vibrator, a wand, a plug and a strap-on. {@link Toybox} has what is free of the game. */
public final class Toys {
	/** What one of the two wears in a scene, as bits ({@link Toybox#STRAP}, {@link Toybox#PLUGGED}); shown, not saved. */
	public static final AttachmentType<Integer> WORN = AttachmentRegistry.<Integer>builder().syncWith(PacketCodecs.VAR_INT, AttachmentSyncPredicate.all())
			.buildAndRegister(GolfGti.id("toy_worn"));

	public static final Item VIBRATOR = Registry.register(Registries.ITEM, GolfGti.id("vibrator"), new ToyItem());
	public static final Item WAND = Registry.register(Registries.ITEM, GolfGti.id("wand"), new ToyItem());
	public static final Item PLUG = Registry.register(Registries.ITEM, GolfGti.id("plug"), new ToyItem());
	public static final Item STRAP_ON = Registry.register(Registries.ITEM, GolfGti.id("strap_on"), new Item(new Item.Settings().maxCount(1)));

	private static final int SOLO_TICKS = 400;

	private Toys() {
	}

	public static void init() {
		ItemGroupEvents.modifyEntriesEvent(RegistryKey.of(RegistryKeys.ITEM_GROUP, GolfGti.id("main"))).register(entries -> {
			entries.add(VIBRATOR);
			entries.add(WAND);
			entries.add(PLUG);
			entries.add(STRAP_ON);
		});
	}

	static boolean has(ServerPlayerEntity player, Item item) {
		return player.getAbilities().creativeMode || player.getInventory().count(item) > 0;
	}

	/** The toy a player has to use on another: the wand before the vibrator. */
	static int pick(ServerPlayerEntity player) {
		return has(player, WAND) ? Toybox.WAND : has(player, VIBRATOR) ? Toybox.VIBRATOR : Toybox.NONE;
	}

	public static boolean strapped(Entity entity) {
		return (entity.getAttachedOrElse(WORN, 0) & Toybox.STRAP) != 0;
	}

	static void wear(LivingEntity body, int bit, boolean on) {
		int worn = body.getAttachedOrElse(WORN, 0);
		int now = on ? worn | bit : worn & ~bit;
		if (now == 0) {
			body.removeAttached(WORN);
		} else if (now != worn) {
			body.setAttached(WORN, now);
		}
	}

	/** Used from the hand, alone: the player takes a while to himself where he stands. In a scene the menu of positions has them. */
	private static final class ToyItem extends Item {
		ToyItem() {
			super(new Item.Settings().maxCount(1));
		}

		@Override
		public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
			ItemStack stack = user.getStackInHand(hand);
			if (!(user instanceof ServerPlayerEntity player)) {
				return TypedActionResult.success(stack, world.isClient());
			}
			if (Intimacy.busy(player)) {
				player.sendMessage(Text.translatable("message.golfgti.toy_menu"), true);
				return TypedActionResult.success(stack);
			}
			if (!Intimacy.beginSolo(player, player.getPos(), player.getYaw(), SOLO_TICKS, whole -> { })) {
				return TypedActionResult.pass(stack);
			}
			Intimacy.buzz(player, stack.isOf(WAND) ? Toybox.WAND : stack.isOf(VIBRATOR) ? Toybox.VIBRATOR : Toybox.NONE);
			player.sendMessage(Text.translatable("message.golfgti.toy_alone"), true);
			return TypedActionResult.success(stack);
		}
	}
}
