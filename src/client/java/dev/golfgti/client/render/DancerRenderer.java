package dev.golfgti.client.render;

import dev.golfgti.GolfGti;
import dev.golfgti.village.DancerEntity;
import dev.golfgti.village.Figure;
import dev.golfgti.village.HoleActs;
import dev.golfgti.village.Intimacy;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.MobEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;

/** Draws a dancer going round her pole. She herself stays where she is: only the figure turns. */
public class DancerRenderer extends MobEntityRenderer<DancerEntity, DancerModel> {
	/** One skin a look and a costume, in the orders of {@link DancerEntity#look()} and {@link DancerEntity#costume()}: tools/dancer_art.py. */
	private static final String[] LOOKS = {"blonde", "brunette", "raven", "red", "ebony", "silver"};
	private static final String[] COSTUMES = {"sequins", "bodysuit", "bikini", "lingerie", "topless", "nude", "street"};
	private static final Identifier[][] TEXTURES = new Identifier[LOOKS.length][COSTUMES.length];

	static {
		for (int look = 0; look < LOOKS.length; look++) {
			for (int costume = 0; costume < COSTUMES.length; costume++) {
				TEXTURES[look][costume] = GolfGti.id("textures/entity/npc/dancer_" + LOOKS[look] + "_" + COSTUMES[costume] + ".png");
			}
		}
	}

	public DancerRenderer(EntityRendererFactory.Context context) {
		super(context, new DancerModel(context.getPart(DancerModel.LAYER)), 0.4f);
		addFeature(new FaceLayer<>(this));
	}

	@Override
	protected void setupTransforms(DancerEntity dancer, MatrixStack matrices, float animationProgress, float bodyYaw, float tickDelta, float scale) {
		if (dancer.mode() == DancerEntity.ON_POLE) {
			// The pole is in front of her; the whole figure is turned about it, so she goes on facing it
			float yaw = bodyYaw * MathHelper.RADIANS_PER_DEGREE;
			float x = -MathHelper.sin(yaw) * DancerEntity.POLE;
			float z = MathHelper.cos(yaw) * DancerEntity.POLE;
			matrices.translate(x, 0f, z);
			matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(DancerModel.turn(dancer, DancerModel.time(dancer, animationProgress))));
			matrices.translate(-x, 0f, -z);
		}
		super.setupTransforms(dancer, matrices, animationProgress, bodyYaw, tickDelta, scale);
	}

	@Override
	protected void scale(DancerEntity dancer, MatrixStack matrices, float amount) {
		float height = Figure.of(dancer.look()).height();
		matrices.scale(height, height, height);
	}

	/** Nobody is told who is at the window of a stall: her name is not shown there. */
	@Override
	protected boolean hasLabel(DancerEntity dancer) {
		return dancer.mode() != DancerEntity.GLORY && !HoleActs.hers(Intimacy.pose(dancer)) && super.hasLabel(dancer);
	}

	@Override
	public Identifier getTexture(DancerEntity dancer) {
		return TEXTURES[dancer.look() % LOOKS.length][dancer.costume() % COSTUMES.length];
	}
}
