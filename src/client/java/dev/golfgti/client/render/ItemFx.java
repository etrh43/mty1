package dev.golfgti.client.render;

import dev.golfgti.GolfGti;
import dev.golfgti.crime.Crime;
import dev.golfgti.village.Filming;
import dev.golfgti.village.Kink;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.item.ModelPredicateProviderRegistry;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * How the redrawn items move: the camera's record light blinks while it is held, the candle's flame leans one way and
 * the other, the lighter shows its flame for a moment after it is flicked, the ledger lies open for a while after it is used,
 * and the camera, ledger and lighter are brought up in the hand to be looked through, read or lit.
 */
public final class ItemFx {
	/** The world time until which an entity's lighter or ledger shows its lit or open model, set when the hand swings. */
	private static final Map<LivingEntity, Long> LIT = new WeakHashMap<>();
	private static final Map<LivingEntity, Long> OPEN = new WeakHashMap<>();

	/** The plain items and blocks that say what they are made of in a line under their name. */
	private static final java.util.Set<Item> TIPPED = new java.util.HashSet<>();

	private ItemFx() {
	}

	public static void register() {
		for (Item item : new Item[] {Kink.RESTRAINTS, Kink.BLINDFOLD, Kink.GAG_ITEM, Kink.CLAMPS_ITEM, Kink.CANDLE, Filming.CAMERA, Filming.TAPE, GolfGti.COLLAR,
				GolfGti.LEASH, Crime.ROPE, Crime.LEDGER, Crime.PLACARD, Crime.RANSOM_NOTE, Kink.CROSS_ITEM, Kink.STOCKS_ITEM, Crime.INTERROGATION_CHAIR_ITEM,
				dev.golfgti.combat.BodyArmor.PLATE_CARRIER, dev.golfgti.combat.BodyArmor.BALLISTIC_HELMET, dev.golfgti.crime.Bank.LOCKPICK, dev.golfgti.crime.Bank.SAFE_ITEM,
				dev.golfgti.crime.Bank.TELLER_WINDOW_ITEM, dev.golfgti.crime.Bank.DEPOSIT_BOXES_ITEM, dev.golfgti.crime.Bank.SIGN_ITEM}) {
			TIPPED.add(item);
		}
		ModelPredicateProviderRegistry.register(Filming.CAMERA, GolfGti.id("blink"), (stack, world, entity, seed) -> entity != null && time() / 10 % 2 == 1 ? 1f : 0f);
		ModelPredicateProviderRegistry.register(Kink.CANDLE, GolfGti.id("flicker"), (stack, world, entity, seed) -> new float[] {0f, 0.5f, 1f, 0.5f}[(int) (time() / 3 % 4)]);
		ModelPredicateProviderRegistry.register(GolfGti.LIGHTER, GolfGti.id("lit"), (stack, world, entity, seed) -> active(LIT, entity, stack) ? 1f : 0f);
		ModelPredicateProviderRegistry.register(GolfGti.LIGHTER, GolfGti.id("flicker"), (stack, world, entity, seed) -> time() / 2 % 2 == 1 ? 1f : 0f);
		ModelPredicateProviderRegistry.register(Crime.LEDGER, GolfGti.id("open"), (stack, world, entity, seed) -> active(OPEN, entity, stack) ? 1f : 0f);
		net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback.EVENT.register((stack, context, type, lines) -> {
			if (!TIPPED.contains(stack.getItem())) {
				return;
			}
			String key = stack.getTranslationKey() + ".tooltip";
			if (net.minecraft.client.resource.language.I18n.hasTranslation(key)) {
				lines.add(1, net.minecraft.text.Text.translatable(key).formatted(net.minecraft.util.Formatting.GRAY));
			}
		});
		net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(client -> {
			if (client.world == null || client.isPaused()) {
				return;
			}
			for (AbstractClientPlayerEntity player : client.world.getPlayers()) {
				if (!player.handSwinging) {
					continue;
				}
				ItemStack held = player.getMainHandStack();
				if (held.isOf(GolfGti.LIGHTER)) {
					LIT.put(player, client.world.getTime() + 36);
				} else if (held.isOf(Crime.LEDGER)) {
					OPEN.put(player, client.world.getTime() + 50);
				}
			}
		});
	}

	private static long time() {
		MinecraftClient client = MinecraftClient.getInstance();
		return client.world == null ? 0L : client.world.getTime();
	}

	private static boolean active(Map<LivingEntity, Long> until, LivingEntity entity, ItemStack stack) {
		if (entity == null || entity.getMainHandStack() != stack) {
			return false;
		}
		Long end = until.get(entity);
		return end != null && time() < end;
	}

	/** Brings the item in the main hand to where it is used, in the space the game draws the hand in. */
	public static void pose(MatrixStack matrices, ItemStack stack, AbstractClientPlayerEntity player, float tickDelta) {
		Item item = stack.getItem();
		float age = player.age + tickDelta;
		if (item == Filming.CAMERA) {
			// Up to the eye, with the small sway of a held breath
			matrices.translate(-0.2f, 0.16f + 0.004f * MathHelper.sin(age * 0.12f), -0.04f);
			matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-8f));
			matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(6f));
		} else if (item == Crime.LEDGER) {
			boolean open = active(OPEN, player, stack);
			matrices.translate(open ? -0.16f : -0.06f, open ? 0.1f : 0.04f, 0f);
			matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(open ? -28f : -10f));
		} else if (item == GolfGti.LIGHTER && active(LIT, player, stack)) {
			matrices.translate(-0.1f, 0.08f, -0.02f);
			matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(10f));
		} else if (item == Crime.ROPE) {
			// Wound round and pulled tight: a turn of the coil and a tug while the hand swings
			float swing = player.getHandSwingProgress(tickDelta);
			float s = MathHelper.sin(swing * (float) Math.PI);
			matrices.translate(-0.06f * s, 0.05f * s, -0.04f * s);
			matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-22f * s));
			matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(24f * MathHelper.sin(swing * 2f * (float) Math.PI)));
		} else if (item == Crime.RANSOM_NOTE) {
			// Held out to be read
			matrices.translate(-0.12f, 0.1f, -0.04f);
			matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-22f));
		}
	}
}
