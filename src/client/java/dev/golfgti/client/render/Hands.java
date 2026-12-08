package dev.golfgti.client.render;

import dev.golfgti.client.Gunplay;
import dev.golfgti.combat.DynamiteItem;
import dev.golfgti.combat.RevolverItem;
import dev.golfgti.combat.ShotgunItem;
import dev.golfgti.combat.WeaponItem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Arm;
import net.minecraft.util.math.RotationAxis;

/**
 * The hands of whoever plays, on what they hold: the game draws a weapon hanging in the air, and this puts the
 * player's own arms to it, in their own skin. Each hold says where on the weapon the hand closes and which way the
 * forearm comes to it, in the space the item itself is drawn in, so the hands go wherever the weapon is taken.
 */
public final class Hands {
	/** Where a hand is and how its forearm lies: blocks right, up and back of where the item is hung, then degrees. */
	private record Hold(float x, float y, float z, float pitch, float yaw, float roll) {
	}

	private static final Hold SHOTGUN_GRIP = new Hold(0f, 0.1f, 0.1f, 15f, 5f, 0f);
	private static final Hold SHOTGUN_FORE = new Hold(0f, 0.12f, -0.55f, 35f, -25f, 0f);
	private static final Hold REVOLVER_GRIP = new Hold(0f, 0.1f, 0.05f, 25f, 5f, 0f);
	private static final Hold REVOLVER_REST = new Hold(-0.03f, 0.06f, 0.05f, 30f, -35f, 0f);
	private static final Hold HAFT = new Hold(0f, 0.15f, 0f, 40f, 10f, 0f);
	private static final Hold STICK = new Hold(0f, 0.13f, 0.05f, 40f, 10f, 0f);

	private Hands() {
	}

	/** Called where the item in the main hand is about to be drawn, with everything done to it already done. */
	public static void draw(AbstractClientPlayerEntity player, ItemStack stack, MatrixStack matrices, VertexConsumerProvider consumers, int light, float tickDelta) {
		if (player.isInvisible() || !(MinecraftClient.getInstance().getEntityRenderDispatcher().getRenderer(player) instanceof PlayerEntityRenderer renderer)) {
			return;
		}
		Item item = stack.getItem();
		Arm main = player.getMainArm();
		Arm other = main.getOpposite();
		if (item instanceof RevolverItem || item instanceof dev.golfgti.combat.FirearmItem firearm && firearm.kind.oneHand) {
			arm(renderer, player, main, main, REVOLVER_GRIP, 0f, matrices, consumers, light);
			// The other hand comes under the butt as the gun is brought up to the eye
			float up = Gunplay.aimed(tickDelta);
			if (up > 0.05f) {
				arm(renderer, player, main, other, REVOLVER_REST, 0.3f * (1f - up), matrices, consumers, light);
			}
		} else if (item instanceof ShotgunItem) {
			arm(renderer, player, main, main, SHOTGUN_GRIP, 0f, matrices, consumers, light);
			// The hand on the fore-end goes back and forward with it
			matrices.push();
			matrices.translate(0f, 0f, 0.12f * Gunplay.slide(stack, tickDelta));
			arm(renderer, player, main, other, SHOTGUN_FORE, 0f, matrices, consumers, light);
			matrices.pop();
		} else if (item instanceof WeaponItem weapon && weapon.kind != WeaponItem.Kind.BRASS_KNUCKLES) {
			arm(renderer, player, main, main, HAFT, 0f, matrices, consumers, light);
		} else if (item instanceof dev.golfgti.combat.MolotovItem && player.isUsingItem() && player.getActiveItem() == stack) {
			// The arm cocks back and up as the bottle is drawn
			float draw = Math.min(1f, (player.getItemUseTime() + tickDelta) / dev.golfgti.combat.Molotov.CHARGE_TICKS);
			Hold cocked = new Hold(STICK.x, STICK.y + 0.07f * draw, STICK.z + 0.1f * draw, STICK.pitch - 22f * draw, STICK.yaw, STICK.roll);
			arm(renderer, player, main, main, cocked, 0f, matrices, consumers, light);
		} else if (item instanceof DynamiteItem || item instanceof dev.golfgti.combat.MolotovItem) {
			arm(renderer, player, main, main, STICK, 0f, matrices, consumers, light);
		}
	}

	/**
	 * One arm, its hand closed at the hold and its forearm running back from there towards whoever looks. Holds are
	 * written for a right-handed player; for a left-handed one everything is the other way about.
	 */
	private static void arm(PlayerEntityRenderer renderer, AbstractClientPlayerEntity player, Arm main, Arm side, Hold hold, float lowered, MatrixStack matrices,
			VertexConsumerProvider consumers, int light) {
		float way = main == Arm.RIGHT ? 1f : -1f;
		matrices.push();
		matrices.translate(hold.x * way, hold.y - lowered, hold.z);
		matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(hold.yaw * way));
		matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(hold.pitch));
		matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(hold.roll * way));
		// The arm of the figure hangs from its shoulder: laid back along the view, with the hand where the hold is
		matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-90f));
		matrices.translate(side == Arm.RIGHT ? 6f / 16f : -6f / 16f, -12f / 16f, 0f);
		if (side == Arm.RIGHT) {
			renderer.renderRightArm(matrices, consumers, light, player);
		} else {
			renderer.renderLeftArm(matrices, consumers, light, player);
		}
		matrices.pop();
	}
}
