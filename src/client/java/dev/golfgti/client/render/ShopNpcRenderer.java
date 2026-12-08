package dev.golfgti.client.render;

import dev.golfgti.GolfGti;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.MobEntityRenderer;
import net.minecraft.client.render.entity.model.EntityModelLayer;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.util.Identifier;

/** Draws a shopkeeper of the car shop or the garage with his own model and skin. */
public class ShopNpcRenderer<T extends MobEntity> extends MobEntityRenderer<T, ShopNpcModel<T>> {
	private final Identifier texture;

	public ShopNpcRenderer(EntityRendererFactory.Context context, EntityModelLayer layer, boolean toolHand, String skin) {
		super(context, new ShopNpcModel<>(context.getPart(layer), toolHand), 0.5f);
		this.texture = GolfGti.id("textures/entity/npc/" + skin + ".png");
		addFeature(new FaceLayer<>(this));
	}

	@Override
	public Identifier getTexture(T entity) {
		return this.texture;
	}
}
