package dev.golfgti.client.render;

import java.util.HashMap;
import java.util.Map;

import dev.golfgti.village.DancerEntity;
import dev.golfgti.village.Intimacy;
import dev.golfgti.village.PatronEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.EntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;

/**
 * What a face does: it blinks, shuts its eyes asleep, dead or wincing, smiles and opens its mouth. Each skin has
 * small sheets beside it (tools/gen_faces.py: the skin's own layout, empty but for the lids or the mouth), and
 * the model is drawn once more with whichever apply, over the face painted on the skin. A skin without sheets
 * (a face the generator could not find the eyes of) is left as it is.
 */
public class FaceLayer<T extends LivingEntity, M extends EntityModel<T>> extends FeatureRenderer<T, M> {
	public static final int NONE = 0, SMILE = 1, OPEN = 2;
	private static final String[] MOUTHS = {null, "_smile", "_open"};
	private static final Identifier ABSENT = Identifier.of("golfgti", "absent");
	private static final Map<String, Identifier> SHEETS = new HashMap<>();

	public FaceLayer(FeatureRendererContext<T, M> context) {
		super(context);
	}

	/** Forgotten with the resources: a pack may bring sheets or take them away. */
	public static void reload() {
		SHEETS.clear();
	}

	/** Whether the eyes are shut in a blink at this moment: three ticks every three to five seconds, at times of his own, now and then twice over. */
	public static boolean blink(int id, float age) {
		int own = Math.floorMod(id * 7919, 4096);
		float period = 62f + own % 41;
		float t = (age + own) % period;
		return t < 3f || own % 3 == 0 && t >= 6f && t < 8.5f;
	}

	private static boolean shut(LivingEntity entity, float age, float tickDelta) {
		if (entity.isSleeping() || entity.isDead() || entity.hurtTime > 0) {
			return true;
		}
		if (Intimacy.pose(entity) != 0) {
			LovePose.Moment moment = LovePose.moment(entity, tickDelta);
			if (moment.shudder() > 0.05f || moment.tension() > 0.8f) {
				return true;
			}
		}
		return blink(entity.getId(), age);
	}

	private static int mouth(LivingEntity entity, float age, float tickDelta) {
		if (entity.isDead()) {
			return NONE;
		}
		if (entity.hurtTime > 0) {
			return OPEN;
		}
		if (Intimacy.pose(entity) != 0) {
			LovePose.Moment moment = LovePose.moment(entity, tickDelta);
			// Open at the height of it, and before that for a part of every breath, longer as it builds
			if (moment.shudder() > 0.05f) {
				return OPEN;
			}
			float breath = (age + Math.floorMod(entity.getId() * 13, 40)) % 40f / 40f;
			return breath < 0.15f + 0.55f * MathHelper.clamp(moment.tension(), 0f, 1f) ? OPEN : NONE;
		}
		if (entity instanceof PatronEntity patron) {
			float t = PatronModel.reacting(patron, age);
			return t < 0f || t > 0.85f ? NONE : patron.reaction == PatronEntity.CHEER ? OPEN : SMILE;
		}
		if (entity instanceof DancerEntity dancer) {
			float since = age - dancer.reactionAge;
			if (dancer.reaction != 0 && since >= 0f && since < DancerEntity.REACTION_TICKS * 2f) {
				return SMILE;
			}
			// At the pole she smiles at the room for a few seconds in every twenty or so
			if (dancer.mode() == DancerEntity.ON_POLE) {
				int own = Math.floorMod(dancer.getId() * 5417, 400);
				return (age + own) % (380f + own % 90) < 90f ? SMILE : NONE;
			}
		}
		return NONE;
	}

	private static Identifier sheet(Identifier skin, String kind) {
		String key = skin.getPath() + kind;
		Identifier found = SHEETS.get(key);
		if (found == null) {
			String path = skin.getPath();
			Identifier id = Identifier.of(skin.getNamespace(), path.replace("textures/entity/", "textures/face/").replace(".png", kind + ".png"));
			found = path.startsWith("textures/entity/") && MinecraftClient.getInstance().getResourceManager().getResource(id).isPresent() ? id : ABSENT;
			SHEETS.put(key, found);
		}
		return found == ABSENT ? null : found;
	}

	@Override
	public void render(MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light, T entity, float limbAngle, float limbDistance, float tickDelta,
			float age, float headYaw, float headPitch) {
		if (entity.isInvisible()) {
			return;
		}
		boolean shut = shut(entity, age, tickDelta);
		int mouth = mouth(entity, age, tickDelta);
		if (!shut && mouth == NONE) {
			return;
		}
		Identifier skin = getTexture(entity);
		int overlay = LivingEntityRenderer.getOverlay(entity, 0f);
		if (shut) {
			draw(sheet(skin, "_lids"), matrices, vertexConsumers, light, overlay);
		}
		if (mouth != NONE) {
			draw(sheet(skin, MOUTHS[mouth]), matrices, vertexConsumers, light, overlay);
		}
	}

	private void draw(Identifier sheet, MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light, int overlay) {
		if (sheet != null) {
			getContextModel().render(matrices, vertexConsumers.getBuffer(RenderLayer.getEntityCutoutNoCull(sheet)), light, overlay);
		}
	}
}
