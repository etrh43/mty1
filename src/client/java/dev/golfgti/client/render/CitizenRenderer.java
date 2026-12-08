package dev.golfgti.client.render;

import dev.golfgti.GolfGti;
import dev.golfgti.village.Holdup;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.MobEntityRenderer;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.feature.HeldItemFeatureRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

/** Draws a villager as one of the people of {@link CitizenModel}, in what its trade wears, or in nothing if it was made to strip. */
public class CitizenRenderer extends MobEntityRenderer<VillagerEntity, CitizenModel> {
	/** The trades tools/gen_citizens.py paints something for. */
	private static final String[] TRADES = {"armorer", "butcher", "cartographer", "cleric", "farmer", "fisherman", "fletcher", "leatherworker", "librarian",
			"mason", "shepherd", "toolsmith", "weaponsmith", "dealer", "mechanic"};
	private static final Map<String, Identifier> JOBS = new HashMap<>();
	private static final Map<String, Identifier> SKINS = new HashMap<>();

	static {
		for (String trade : TRADES) {
			JOBS.put(trade, GolfGti.id("textures/entity/citizen/job/" + trade + ".png"));
		}
	}

	public CitizenRenderer(EntityRendererFactory.Context context) {
		super(context, new CitizenModel(context.getPart(CitizenModel.LAYER)), 0.5f);
		addFeature(new JobLayer(this));
		addFeature(new BodyLayer(this));
		addFeature(new FaceLayer<>(this));
		addFeature(new StrapLayer(this, context.getItemRenderer()));
		addFeature(new HeldItemFeatureRenderer<>(this, context.getHeldItemRenderer()));
	}

	@Override
	public Identifier getTexture(VillagerEntity villager) {
		String skin = CitizenModel.look(villager).skin();
		// Children are never stripped, and have no such skin
		String name = Holdup.bare(villager) && !villager.isBaby() ? skin + "_bare" : skin;
		return SKINS.computeIfAbsent(name, key -> GolfGti.id("textures/entity/citizen/" + key + ".png"));
	}

	@Override
	public void render(VillagerEntity villager, float yaw, float tickDelta, MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light) {
		this.shadowRadius = villager.isBaby() ? 0.25f : 0.5f;
		super.render(villager, yaw, tickDelta, matrices, vertexConsumers, light);
	}

	@Override
	protected void scale(VillagerEntity villager, MatrixStack matrices, float amount) {
		CitizenModel.Look look = CitizenModel.look(villager);
		// The model halves a child itself
		float size = 0.9375f * (look.elder() ? 0.95f : look.female() ? 0.97f : 1f);
		// Height is a matter of the picture only (the hitbox is the villager's), and left alone in a scene, whose poses are fitted to one height
		if (!villager.isBaby() && dev.golfgti.village.Intimacy.pose(villager) == 0 && villager.getAttachedOrElse(dev.golfgti.village.Direct.POSTURE, 0) == 0
				&& dev.golfgti.village.Body.rounded(dev.golfgti.village.Person.female(villager))) {
			size *= dev.golfgti.village.Body.of(villager).height();
		}
		matrices.scale(size, size, size);
	}

	/** The body hair and the marks of age of a bare grown villager. */
	private static final class BodyLayer extends FeatureRenderer<VillagerEntity, CitizenModel> {
		BodyLayer(FeatureRendererContext<VillagerEntity, CitizenModel> context) {
			super(context);
		}

		@Override
		public void render(MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light, VillagerEntity villager, float limbAngle, float limbDistance,
				float tickDelta, float animationProgress, float headYaw, float headPitch) {
			if (!dev.golfgti.village.Body.nude(!villager.isBaby(), Holdup.bare(villager)) || villager.isInvisible()) {
				return;
			}
			BodyDetail.draw(vertexConsumers, dev.golfgti.village.Body.of(villager), CitizenModel.look(villager).female(),
					(buffer, color) -> getContextModel().render(matrices, buffer, light, net.minecraft.client.render.OverlayTexture.DEFAULT_UV, color));
		}
	}

	/** The strap-on a woman wears to lead: the item itself, set at her hips. */
	private static final class StrapLayer extends FeatureRenderer<VillagerEntity, CitizenModel> {
		private final net.minecraft.client.render.item.ItemRenderer items;
		private final net.minecraft.item.ItemStack strap = new net.minecraft.item.ItemStack(dev.golfgti.village.Toys.STRAP_ON);

		StrapLayer(FeatureRendererContext<VillagerEntity, CitizenModel> context, net.minecraft.client.render.item.ItemRenderer items) {
			super(context);
			this.items = items;
		}

		@Override
		public void render(MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light, VillagerEntity villager, float limbAngle, float limbDistance,
				float tickDelta, float animationProgress, float headYaw, float headPitch) {
			if (villager.isBaby() || villager.isInvisible() || !dev.golfgti.village.Toys.strapped(villager) || !Holdup.bare(villager)) {
				return;
			}
			matrices.push();
			getContextModel().toStrap(matrices);
			this.items.renderItem(this.strap, net.minecraft.client.render.model.json.ModelTransformationMode.NONE, light, net.minecraft.client.render.OverlayTexture.DEFAULT_UV,
					matrices, vertexConsumers, villager.getWorld(), villager.getId());
			matrices.pop();
		}
	}

	/** The apron, hat or sash of a villager's trade, over its own clothes. */
	private static final class JobLayer extends FeatureRenderer<VillagerEntity, CitizenModel> {
		JobLayer(FeatureRendererContext<VillagerEntity, CitizenModel> context) {
			super(context);
		}

		@Override
		public void render(MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light, VillagerEntity villager, float limbAngle, float limbDistance,
				float tickDelta, float animationProgress, float headYaw, float headPitch) {
			if (villager.isBaby() || villager.isInvisible() || Holdup.bare(villager)) {
				return;
			}
			Identifier job = JOBS.get(Registries.VILLAGER_PROFESSION.getId(villager.getVillagerData().getProfession()).getPath());
			if (job != null) {
				renderModel(getContextModel(), job, matrices, vertexConsumers, light, villager, -1);
			}
		}
	}
}
