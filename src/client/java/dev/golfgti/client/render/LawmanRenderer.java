package dev.golfgti.client.render;

import dev.golfgti.GolfGti;
import dev.golfgti.crime.LawmanEntity;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.MobEntityRenderer;
import net.minecraft.client.render.entity.feature.HeldItemFeatureRenderer;
import net.minecraft.util.Identifier;

/** Draws a bank's guard or a constable: his own model, one of two faces of his kind, and the sidearm in his hand when it is drawn. */
public class LawmanRenderer extends MobEntityRenderer<LawmanEntity, LawmanModel> {
	private static final Identifier[] GUARDS = {GolfGti.id("textures/entity/npc/bank_guard.png"), GolfGti.id("textures/entity/npc/bank_guard_2.png")};
	private static final Identifier[] OFFICERS = {GolfGti.id("textures/entity/npc/police_officer.png"), GolfGti.id("textures/entity/npc/police_officer_2.png")};

	public LawmanRenderer(EntityRendererFactory.Context context) {
		super(context, new LawmanModel(context.getPart(LawmanModel.LAYER)), 0.5f);
		addFeature(new HeldItemFeatureRenderer<>(this, context.getHeldItemRenderer()));
		addFeature(new FaceLayer<>(this));
	}

	@Override
	public Identifier getTexture(LawmanEntity entity) {
		return (entity.guard() ? GUARDS : OFFICERS)[entity.look()];
	}
}
