package dev.golfgti.client.render;

import dev.golfgti.GolfGti;
import dev.golfgti.client.ClubSound;
import dev.golfgti.village.Club;
import dev.golfgti.village.PatronEntity;
import net.minecraft.client.model.Dilation;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.model.EntityModelLayer;
import net.minecraft.util.math.MathHelper;

/**
 * A patron of the club: a plain figure in his own clothes. With someone at the pole and the music heard he nods and
 * shifts his weight on the beat; cheering, his arms go up and shake; clapping, his hands meet in front of his chest;
 * tipping, he holds a hand out to the stage.
 */
public class PatronModel extends BipedEntityModel<PatronEntity> {
	public static final EntityModelLayer LAYER = new EntityModelLayer(GolfGti.id("patron"), "main");

	public PatronModel(ModelPart root) {
		super(root);
	}

	public static TexturedModelData data() {
		return TexturedModelData.of(BipedEntityModel.getModelData(Dilation.NONE, 0.0f), 64, 64);
	}

	/** How far into what he last did he is, from 0 at its start to 1 at its end, or -1 when it is over. */
	public static float reacting(PatronEntity patron, float age) {
		float since = age - patron.reactionAge;
		return since >= 0f && since < PatronEntity.REACTION_TICKS ? since / PatronEntity.REACTION_TICKS : -1f;
	}

	@Override
	public void setAngles(PatronEntity patron, float limbAngle, float limbDistance, float age, float headYaw, float headPitch) {
		super.setAngles(patron, limbAngle, limbDistance, age, headYaw, headPitch);
		this.head.roll = 0f;
		this.body.pivotY = 0f;
		float still = 1f - MathHelper.clamp(limbDistance / 0.25f, 0f, 1f);
		if (ClubSound.playing() && still > 0f) {
			// A nod to every beat and his weight from one foot to the other every two, each a little in his own way
			float beat = (ClubSound.clock(age) + Math.floorMod(patron.getId(), 2) * Club.BEAT) * MathHelper.TAU / Club.BEAT;
			float keen = still * (0.6f + 0.1f * Math.floorMod(patron.getId() * 31, 5));
			this.head.pitch += 0.09f * keen * (0.5f - 0.5f * MathHelper.cos(beat));
			this.head.roll = 0.04f * keen * MathHelper.sin(beat / 2f);
			this.body.roll = 0.03f * keen * MathHelper.sin(beat / 2f);
			this.rightArm.pitch += 0.08f * keen * MathHelper.sin(beat);
			this.leftArm.pitch -= 0.08f * keen * MathHelper.sin(beat);
		} else {
			this.body.roll = 0f;
		}
		float t = reacting(patron, age);
		if (t < 0f) {
			return;
		}
		// In over the first sixth, out over the last third
		float in = MathHelper.clamp(t * 6f, 0f, 1f) * MathHelper.clamp((1f - t) * 3f, 0f, 1f);
		in = in * in * (3f - 2f * in);
		float since = t * PatronEntity.REACTION_TICKS;
		switch (patron.reaction) {
			case PatronEntity.CHEER -> {
				float shake = MathHelper.sin(since * 0.9f);
				this.rightArm.pitch = MathHelper.lerp(in, this.rightArm.pitch, -2.9f + 0.12f * shake);
				this.leftArm.pitch = MathHelper.lerp(in, this.leftArm.pitch, -2.9f - 0.12f * shake);
				this.rightArm.roll = MathHelper.lerp(in, this.rightArm.roll, -0.3f + 0.15f * shake);
				this.leftArm.roll = MathHelper.lerp(in, this.leftArm.roll, 0.3f + 0.15f * shake);
				this.head.pitch -= 0.25f * in;
			}
			case PatronEntity.CLAP -> {
				// Four claps a second: the hands part and meet
				float apart = 0.5f + 0.5f * MathHelper.cos(since * MathHelper.TAU / 5f);
				this.rightArm.pitch = MathHelper.lerp(in, this.rightArm.pitch, -1.25f);
				this.leftArm.pitch = MathHelper.lerp(in, this.leftArm.pitch, -1.25f);
				this.rightArm.yaw = MathHelper.lerp(in, this.rightArm.yaw, -0.75f + 0.3f * apart);
				this.leftArm.yaw = MathHelper.lerp(in, this.leftArm.yaw, 0.75f - 0.3f * apart);
			}
			default -> {
				this.rightArm.pitch = MathHelper.lerp(in, this.rightArm.pitch, -1.5f);
				this.rightArm.yaw = MathHelper.lerp(in, this.rightArm.yaw, -0.15f);
				this.body.pitch = 0.12f * in;
			}
		}
	}
}
