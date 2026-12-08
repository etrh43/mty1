package dev.golfgti.client.render;

import dev.golfgti.GolfGti;
import dev.golfgti.village.PatronEntity;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.MobEntityRenderer;
import net.minecraft.util.Identifier;

/** Draws a patron of the club in whichever of the skins is his. */
public class PatronRenderer extends MobEntityRenderer<PatronEntity, PatronModel> {
	private static final Identifier[] SKINS = new Identifier[PatronEntity.LOOKS];

	static {
		for (int i = 0; i < SKINS.length; i++) {
			SKINS[i] = GolfGti.id("textures/entity/npc/patron_" + i + ".png");
		}
	}

	public PatronRenderer(EntityRendererFactory.Context context) {
		super(context, new PatronModel(context.getPart(PatronModel.LAYER)), 0.5f);
		addFeature(new FaceLayer<>(this));
	}

	@Override
	public Identifier getTexture(PatronEntity patron) {
		return SKINS[patron.look()];
	}
}
