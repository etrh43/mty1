package dev.golfgti.client.render;

import dev.golfgti.combat.Ballistic;
import dev.golfgti.combat.BodyArmor;
import dev.golfgti.village.Intimacy;
import net.fabricmc.fabric.api.client.rendering.v1.ArmorRenderer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.item.ItemRenderer;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.client.render.model.json.ModelTransformationMode;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;

/**
 * Draws the plate carrier and the ballistic helmet on whoever wears them: not the game's flat armour layer but the item's own
 * model, hung on the body or the head of the wearer's model so that it bows, turns and nods with it. The models are built at the
 * size of the player model about a torso and a head (tools/looks_armor.py), facing south and upright, where a model part looks
 * north and hangs downward; hence the half turn about x.
 */
public final class BodyArmorRenderer implements ArmorRenderer {
	private BodyArmorRenderer() {
	}

	public static void register() {
		ArmorRenderer.register(new BodyArmorRenderer(), BodyArmor.PLATE_CARRIER, BodyArmor.BALLISTIC_HELMET);
	}

	@Override
	public void render(MatrixStack matrices, VertexConsumerProvider vertexConsumers, ItemStack stack, LivingEntity entity, EquipmentSlot slot, int light,
			BipedEntityModel<LivingEntity> contextModel) {
		boolean head = slot == EquipmentSlot.HEAD;
		// As the armour mixin has it for the game's own: none on one undressed, no helmet round the eyes of who sits in a car
		if (Intimacy.undressed(entity) || head && RiderPose.seenFromWithin(entity)) {
			return;
		}
		ModelPart part = head ? contextModel.head : contextModel.body;
		ItemRenderer items = MinecraftClient.getInstance().getItemRenderer();
		BakedModel model = items.getModel(stack, entity.getWorld(), entity, 0);
		matrices.push();
		part.rotate(matrices);
		matrices.scale(1f, -1f, -1f);
		matrices.translate(0f, (head ? Ballistic.WORN_HEAD : Ballistic.WORN_BODY) / 16f, 0f);
		items.renderItem(stack, ModelTransformationMode.NONE, false, matrices, vertexConsumers, light, OverlayTexture.DEFAULT_UV, model);
		matrices.pop();
	}
}
