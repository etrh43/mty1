package dev.golfgti.client.render;

import dev.golfgti.GolfGti;
import dev.golfgti.crime.LawmanEntity;
import net.minecraft.client.model.Dilation;
import net.minecraft.client.model.ModelData;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelPartBuilder;
import net.minecraft.client.model.ModelPartData;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.model.EntityModelLayer;
import net.minecraft.client.render.entity.model.EntityModelPartNames;
import net.minecraft.util.math.MathHelper;

/**
 * A bank's guard or a constable: a man's figure with a peaked cap, a duty belt with its holster and pouches, a radio on the
 * shoulder, a baton (hung at the hip, or in the hand), and for the guard a stab vest over the shirt. The figure is in the top
 * half of the sheet and the additions below it (tools/gen_law.py).
 *
 * <p>How he holds himself is one of the stances of {@link LawmanEntity}, blended from the one before: at ease with his thumbs
 * in his belt, shifting his weight and looking about; a hand on the holster; a palm held out; the baton up; the sidearm in
 * both hands along his line of sight; hands above his head; a hand to the radio.
 */
public class LawmanModel extends BipedEntityModel<LawmanEntity> {
	public static final EntityModelLayer LAYER = new EntityModelLayer(GolfGti.id("lawman"), "main");

	/** Right arm pitch, yaw, roll; left arm pitch, yaw, roll; how far the body leans forward. */
	private static final float[][] POSES = {
		{-0.42f, -0.38f, 0f, -0.42f, 0.38f, 0f, 0f},
		{0.12f, 0f, 0.16f, -0.2f, 0.2f, 0f, 0.04f},
		{0.12f, 0f, 0.16f, -1.45f, -0.12f, 0f, 0.05f},
		{-2.25f, 0.1f, 0.25f, -0.55f, 0.3f, 0f, 0.1f},
		{-1.5708f, -0.08f, 0f, -1.5708f, 0.55f, 0f, 0.06f},
		{-2.85f, 0f, 0.38f, -2.85f, 0f, -0.38f, -0.03f},
		{-0.3f, -0.3f, 0f, -2.0f, -0.7f, 0f, 0f},
	};

	private final ModelPart vest;
	private final ModelPart batonHeld;
	private final ModelPart batonHung;

	public LawmanModel(ModelPart root) {
		super(root);
		this.vest = this.body.getChild("vest");
		this.batonHeld = this.rightArm.getChild("baton");
		this.batonHung = this.body.getChild("baton_hung");
	}

	public static TexturedModelData data() {
		ModelData data = BipedEntityModel.getModelData(Dilation.NONE, 0.0f);
		ModelPartData root = data.getRoot();
		ModelPartData head = root.getChild(EntityModelPartNames.HEAD);
		head.addChild("cap", ModelPartBuilder.create().uv(0, 32).cuboid(-4.5f, -9.6f, -4.5f, 9.0f, 2.0f, 9.0f), ModelTransform.NONE);
		head.addChild("cap_peak", ModelPartBuilder.create().uv(0, 43).cuboid(-4.0f, -7.9f, -7.4f, 8.0f, 1.0f, 3.0f), ModelTransform.NONE);
		ModelPartData body = root.getChild(EntityModelPartNames.BODY);
		body.addChild("vest", ModelPartBuilder.create().uv(28, 48).cuboid(-4.0f, 0.0f, -2.0f, 8.0f, 10.0f, 4.0f, new Dilation(0.3f)), ModelTransform.NONE);
		body.addChild("belt", ModelPartBuilder.create().uv(0, 47).cuboid(-4.5f, 9.4f, -2.5f, 9.0f, 2.0f, 5.0f), ModelTransform.NONE);
		body.addChild("holster", ModelPartBuilder.create().uv(36, 32).cuboid(-6.2f, 9.8f, -1.5f, 2.0f, 4.0f, 3.0f), ModelTransform.NONE);
		body.addChild("radio", ModelPartBuilder.create().uv(46, 32).cuboid(1.6f, 0.6f, -3.0f, 2.0f, 3.0f, 1.0f), ModelTransform.NONE);
		body.addChild("baton_hung", ModelPartBuilder.create().uv(56, 32).cuboid(4.3f, 10.4f, -0.5f, 1.0f, 8.0f, 1.0f), ModelTransform.NONE);
		// Hung on a pivot in the hand and laid forward along it
		root.getChild(EntityModelPartNames.RIGHT_ARM).addChild("baton", ModelPartBuilder.create().uv(52, 32).cuboid(-0.5f, -10.0f, -0.5f, 1.0f, 11.0f, 1.0f),
				ModelTransform.of(-1.0f, 9.0f, 0.0f, 1.35f, 0f, 0f));
		return TexturedModelData.of(data, 64, 64);
	}

	private static float smooth(float x) {
		x = MathHelper.clamp(x, 0f, 1f);
		return x * x * (3f - 2f * x);
	}

	@Override
	public void setAngles(LawmanEntity entity, float limbAngle, float limbDistance, float age, float headYaw, float headPitch) {
		this.rightArmPose = ArmPose.EMPTY;
		this.leftArmPose = ArmPose.EMPTY;
		super.setAngles(entity, limbAngle, limbDistance, age, headYaw, headPitch);
		float partial = age - entity.age;
		float blend = smooth(MathHelper.lerp(partial, entity.stanceBlendBefore, entity.stanceBlend));
		int now = MathHelper.clamp(entity.stanceNow, 0, POSES.length - 1);
		int from = MathHelper.clamp(entity.stanceFrom, 0, POSES.length - 1);
		float[] a = POSES[from];
		float[] b = POSES[now];
		// The walk keeps the arms of one at ease; every other stance holds them
		float held = now == LawmanEntity.EASE ? blend * (1f - smooth(limbDistance / 0.3f)) : from == LawmanEntity.EASE ? Math.max(blend, 1f - smooth(limbDistance / 0.3f)) : 1f;
		float time = age + Math.floorMod(entity.getId() * 7919, 6000);

		float rp = MathHelper.lerp(blend, a[0], b[0]);
		float ry = MathHelper.lerp(blend, a[1], b[1]);
		float rr = MathHelper.lerp(blend, a[2], b[2]);
		float lp = MathHelper.lerp(blend, a[3], b[3]);
		float ly = MathHelper.lerp(blend, a[4], b[4]);
		float lr = MathHelper.lerp(blend, a[5], b[5]);
		float lean = MathHelper.lerp(blend, a[6], b[6]);
		// How much of the aim there is: the arms follow the eyes
		float aim = (now == LawmanEntity.AIM ? blend : 0f) + (from == LawmanEntity.AIM ? 1f - blend : 0f);
		float pitch = headPitch * MathHelper.RADIANS_PER_DEGREE;
		float yaw = headYaw * MathHelper.RADIANS_PER_DEGREE;
		rp += aim * pitch;
		lp += aim * pitch;
		ry += aim * yaw;
		ly += aim * yaw;

		this.rightArm.pitch = MathHelper.lerp(held, this.rightArm.pitch, rp);
		this.rightArm.yaw = MathHelper.lerp(held, this.rightArm.yaw, ry);
		this.rightArm.roll = MathHelper.lerp(held, this.rightArm.roll, rr);
		this.leftArm.pitch = MathHelper.lerp(held, this.leftArm.pitch, lp);
		this.leftArm.yaw = MathHelper.lerp(held, this.leftArm.yaw, ly);
		this.leftArm.roll = MathHelper.lerp(held, this.leftArm.roll, lr);
		this.body.pitch = lean;
		this.head.roll = 0f;

		float ease = (now == LawmanEntity.EASE ? blend : 0f) * (1f - smooth(limbDistance / 0.25f));
		if (ease > 0f) {
			// Standing easy: the weight goes from foot to foot, the shoulders breathe, and every so often he looks along the street
			float shift = MathHelper.sin(time * 0.045f);
			this.body.roll = 0.035f * shift * ease;
			this.head.roll = -0.03f * shift * ease;
			float breath = MathHelper.sin(time * 0.11f);
			this.rightArm.pitch += 0.03f * breath * ease;
			this.leftArm.pitch += 0.03f * breath * ease;
			float cycle = time % 360f;
			float scan = smooth((cycle - 200f) / 30f) * (1f - smooth((cycle - 300f) / 30f));
			this.head.yaw += 0.55f * scan * MathHelper.sin((cycle - 200f) * 0.045f) * ease;
			// and rocks on his heels
			this.head.pitch += 0.04f * MathHelper.sin(time * 0.07f) * ease;
		} else {
			this.body.roll = 0f;
		}
		if (now == LawmanEntity.HANDS_UP) {
			// Not steady
			float tremble = MathHelper.sin(time * 1.9f) * 0.035f * blend;
			this.rightArm.roll += tremble;
			this.leftArm.roll -= tremble;
			this.head.pitch += 0.12f * blend;
		}
		if (now == LawmanEntity.RADIO) {
			this.head.roll = 0.22f * blend;
			this.head.yaw += 0.3f * blend;
		}
		if (now == LawmanEntity.HALT) {
			// The palm is pushed out and drawn back a little: stop
			this.leftArm.pitch += 0.1f * MathHelper.sin(time * 0.35f) * blend;
		}
		boolean baton = now == LawmanEntity.BATON || from == LawmanEntity.BATON && blend < 0.5f;
		if (baton && entity.handSwingProgress > 0f) {
			// The blow: from over the shoulder down across the body, the shoulders into it
			float swing = MathHelper.sin(MathHelper.sqrt(entity.handSwingProgress) * MathHelper.PI);
			this.rightArm.pitch = MathHelper.lerp(swing, this.rightArm.pitch, -0.55f);
			this.rightArm.yaw = MathHelper.lerp(swing, this.rightArm.yaw, -0.55f);
			this.body.yaw = -0.35f * swing;
		} else if (!baton && entity.handSwingProgress > 0f) {
			// A shove with the open hand
			float push = MathHelper.sin(entity.handSwingProgress * MathHelper.PI);
			this.leftArm.pitch = MathHelper.lerp(push, this.leftArm.pitch, -1.5f);
			this.rightArm.pitch = MathHelper.lerp(push, this.rightArm.pitch, -1.4f);
		}
		this.vest.visible = entity.guard();
		this.batonHeld.visible = baton;
		this.batonHung.visible = !baton;
		this.hat.copyTransform(this.head);
	}
}
