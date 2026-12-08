package dev.golfgti.client.render;

import dev.golfgti.GolfGti;
import dev.golfgti.client.ClubSound;
import dev.golfgti.village.Bounce;
import dev.golfgti.village.Club;
import dev.golfgti.village.DancerEntity;
import dev.golfgti.village.DancerPose;
import dev.golfgti.village.Figure;
import dev.golfgti.village.SceneFit;
import java.util.Arrays;
import java.util.Map;
import java.util.WeakHashMap;
import dev.golfgti.village.Body;
import net.minecraft.client.model.Dilation;
import net.minecraft.client.model.ModelData;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelPartBuilder;
import net.minecraft.client.model.ModelPartData;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.client.render.entity.model.EntityModelLayer;
import net.minecraft.client.render.entity.model.SinglePartEntityModel;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * A dancer of the Vanilla Unicorn. Her figure is her own, not the player's: hips, a waist and a chest that turn
 * on one another, arms with elbows, legs with knees, heels, and the hair of every look, of which only her
 * own is shown. Each look has a build of its own ({@link Figure}), which the shared boxes are scaled to. A dance is a pose worked out for every moment and laid on these joints, in time with the club's
 * music where that is heard. Her bust is not rigid: each side is a weight on a spring, carried by her chest;
 * so are her cheeks, carried by her hips, and her hair, carried by her head.
 */
public class DancerModel extends SinglePartEntityModel<DancerEntity> {
	public static final EntityModelLayer LAYER = new EntityModelLayer(GolfGti.id("dancer"), "main");

	// The joints of a pose. LIFT is how far the hips are off their standing height, in sixteenths, up being
	// negative; GROUND, from 0 to 1, is how far that is left to the legs instead, so that the feet stay down.
	// RAISE is added whatever GROUND is: on her knees the hips are that much higher than the leg bones say.
	private static final int LIFT = 0, GROUND = 1, HIP_P = 2, HIP_R = 3, HIP_Y = 4, WAIST_P = 5, WAIST_R = 6, WAIST_Y = 7,
			CHEST_P = 8, CHEST_R = 9, CHEST_Y = 10, HEAD_P = 11, HEAD_Y = 12, HEAD_R = 13,
			R_ARM_P = 14, R_ARM_Y = 15, R_ARM_R = 16, R_ELBOW = 17, L_ARM_P = 18, L_ARM_Y = 19, L_ARM_R = 20, L_ELBOW = 21,
			R_LEG_P = 22, R_LEG_Y = 23, R_LEG_R = 24, R_KNEE = 25, L_LEG_P = 26, L_LEG_Y = 27, L_LEG_R = 28, L_KNEE = 29, RAISE = 30, SLIDE = 31, JOINTS = 32;
	/** A leg from hip to sole, and the height the hips stand at. */
	private static final float THIGH = 6f, SHIN = 7f, STANDING = 24f - THIGH - SHIN;

	// The routines at the pole, in the order danced: stepping round it, a spin, a wave down her body, a climb,
	// a twerk, hanging back from it with a leg swung up, a drop to the floor, and work on her knees
	private static final int ROUND = 0, SPIN = 1, WAVE = 2, CLIMB = 3, TWERK = 4, LEAN = 5, FLOOR = 6, KNEEL = 7, PRIVATE = 8, LAP_DANCE = 9;
	// Each lasts a whole number of sways, so that the beat runs on unbroken from one into the next
	private static final int[] LENGTH = {200, 125, 150, 150, 150, 150, 200, 250};
	/** Degrees a tick each one goes round the pole. */
	private static final float[] SPEED = {2.25f, 9f, 1.2f, 3f, 0.8f, 1.6f, 0.8f, 0.5f};
	private static final int CYCLE = 1375;
	/** Scratch for {@link #routineAt}: the render thread's alone. */
	private static final int[] ORDER = new int[LENGTH.length];
	/** A sway from side to side and back is two beats of the music, a step to each. */
	private static final float SWAY = 2f * Club.BEAT;
	/** She is furthest over on the beat, not passing through the middle. */
	private static final float ON_BEAT = SWAY / 4f;
	/** Ticks over which one routine passes into the next. */
	private static final float BLEND = 14f;

	private final ModelPart root;
	private final ModelPart base;
	private final ModelPart hips;
	private final ModelPart pelvis;
	private final ModelPart buttRight;
	private final ModelPart buttLeft;
	private final ModelPart cleft;
	/** How far each cheek stands off the middle, in parts of her hips' measure: a little always, more the further she is bent at the hips. */
	private static final float PARTED = 0.25f, PARTED_BENT = 0.35f;
	private float parted = PARTED;
	private final ModelPart waist;
	private final ModelPart belly;
	private final ModelPart chest;
	private final ModelPart head;
	private final ModelPart rightArm;
	private final ModelPart rightForearm;
	private final ModelPart leftArm;
	private final ModelPart leftForearm;
	private final ModelPart rightLeg;
	private final ModelPart rightShin;
	private final ModelPart leftLeg;
	private final ModelPart leftShin;
	/** The hair boxes of each look, in the order of {@link DancerEntity#look()}. */
	private final ModelPart[][] hair;
	/** Those that hang, and so stay upright whatever the head does. */
	private final ModelPart[] hanging;
	private final float[] pose = new float[JOINTS];
	private final float[] next = new float[JOINTS];
	/** How far forward all that carries her head leans in the pose last applied. */
	private float lean;

	// The bust: where each side is set in the chest, and how it answers to being carried about
	private static final float BUST_X = 2f, BUST_Y = -4.7f, BUST_Z = -0.7f, BUST_PITCH = -0.3f, BUST_YAW = 0.08f;
	/** Radians of swing for each sixteenth the weight is out of place, down, back and sideways. */
	private static final float SWING_DOWN = 0.16f, SWING_BACK = 0.1f, SWING_ASIDE = 0.1f;
	/** How much of that is a shift of the whole and not a swing, and the most of either. */
	private static final float SHIFT = 0.3f, MOST_SHIFT = 0.7f, MOST_SWING = 0.5f;
	private static final int TOUCH_PUSHES = 4;
	private static final float TOUCH_EVERY = 10f;
	private final ModelPart bustRight;
	private final ModelPart bustLeft;
	// The small curves of the bare dancer (tools/dancer_art.py EXTRAS): over the bust from the topless costume on, and under the cheeks in the nude
	private final ModelPart[] bustCurves;
	private final ModelPart[] buttCurves;
	private Body figure = Body.AVERAGE_BODY;
	// Whether she has the rounded body of 1.75.0 (the dancers are women, who do not): its curves and body-type scaling
	private boolean rounded;
	private int costume;
	// The cheeks, tilted as the bust is, and what a weight out of place does to them and to the hair
	private static final float BUTT_Y = -3.2f, BUTT_Z = 0.2f, BUTT_PITCH = 0.32f, BUTT_YAW = 0.1f;
	private static final float BUTT_SWING = 0.16f, MOST_BUTT = 0.4f, THIGH_GIVE = 0.07f, MOST_GIVE = 0.09f;
	private static final float HAIR_SWING = 0.13f, MOST_HAIR = 1.1f;
	private final Map<DancerEntity, Soft> softs = new WeakHashMap<>();
	private final Matrix4f frame = new Matrix4f();
	private final Matrix3f turned = new Matrix3f();
	private final Vector3f point = new Vector3f();

	/** What of one dancer is not rigid, each a weight on a spring, and what they are reckoned from. */
	private static final class Soft {
		final int look;
		final Bounce right;
		final Bounce left;
		final Bounce cheekRight;
		final Bounce cheekLeft;
		final Bounce hair = new Bounce(0.07f, 0.13f, 0f, 5f);
		Vec3d origin;
		float age = Float.NaN;
		// The touch whose pushes are being given, and how many of them have been
		int touch = -1;
		int pushes;

		Soft(int look) {
			this.look = look;
			Figure figure = Figure.of(look);
			// A fuller one is softer and hangs lower; the two sides a little unlike, so that they do not move as one
			this.right = new Bounce(0.2f / figure.bust(), 0.2f, 1.2f * figure.bust(), 2.6f * figure.bust());
			this.left = new Bounce(0.19f / figure.bust(), 0.19f, 1.2f * figure.bust(), 2.6f * figure.bust());
			this.cheekRight = new Bounce(0.26f / figure.hips(), 0.2f, 0.7f * figure.hips(), 2.2f);
			this.cheekLeft = new Bounce(0.245f / figure.hips(), 0.19f, 0.7f * figure.hips(), 2.2f);
		}
	}

	public DancerModel(ModelPart root) {
		this.root = root;
		this.base = root.getChild("base");
		this.hips = this.base.getChild("hips");
		this.pelvis = this.hips.getChild("pelvis");
		this.buttRight = this.hips.getChild("butt_right");
		this.buttLeft = this.hips.getChild("butt_left");
		this.cleft = this.hips.getChild("cleft");
		this.waist = this.hips.getChild("waist");
		this.belly = this.waist.getChild("belly");
		this.chest = this.waist.getChild("chest");
		this.head = this.chest.getChild("head");
		this.bustRight = this.chest.getChild("bust_right");
		this.bustLeft = this.chest.getChild("bust_left");
		this.rightArm = this.chest.getChild("right_arm");
		this.rightForearm = this.rightArm.getChild("forearm");
		this.leftArm = this.chest.getChild("left_arm");
		this.leftForearm = this.leftArm.getChild("forearm");
		this.bustCurves = new ModelPart[] {this.bustRight.getChild("top"), this.bustRight.getChild("side"), this.bustLeft.getChild("top"), this.bustLeft.getChild("side")};
		this.buttCurves = new ModelPart[] {this.buttRight.getChild("low"), this.buttLeft.getChild("low")};
		for (ModelPart curve : this.bustCurves) {
			curve.visible = false;
		}
		for (ModelPart curve : this.buttCurves) {
			curve.visible = false;
		}
		this.rightLeg = this.base.getChild("right_leg");
		this.rightShin = this.rightLeg.getChild("shin");
		this.leftLeg = this.base.getChild("left_leg");
		this.leftShin = this.leftLeg.getChild("shin");
		ModelPart fall = this.head.getChild("hair_fall");
		ModelPart ponytail = this.head.getChild("ponytail");
		ModelPart tailRight = this.head.getChild("tail_right");
		ModelPart tailLeft = this.head.getChild("tail_left");
		ModelPart braid = this.head.getChild("braid");
		this.hair = new ModelPart[][] {
				{fall, this.head.getChild("lock_right"), this.head.getChild("lock_left")},
				{ponytail, this.head.getChild("knot")},
				{this.head.getChild("bob")},
				{tailRight, tailLeft},
				{this.head.getChild("curls")},
				{braid},
		};
		this.hanging = new ModelPart[] {fall, ponytail, tailRight, tailLeft, braid};
	}

	/**
	 * The sheet is read as 64x64 though it is drawn 128x128, so every unit of the model has two pixels of it:
	 * tools/dancer_art.py has the same boxes.
	 */
	public static TexturedModelData data() {
		ModelData data = new ModelData();
		ModelPartData base = data.getRoot().addChild("base", ModelPartBuilder.create(), ModelTransform.pivot(0f, STANDING, 0f));
		// Hips and waist are joints; the boxes that show them are parts of their own, so that a build can widen them
		ModelPartData hips = base.addChild("hips", ModelPartBuilder.create(), ModelTransform.NONE);
		hips.addChild("pelvis", ModelPartBuilder.create().uv(40, 16).cuboid(-4f, -3f, -2f, 8f, 3f, 4f), ModelTransform.NONE);
		// Buttocks: tilted so that they stand out further below than above
		ModelPartData buttRight = hips.addChild("butt_right", ModelPartBuilder.create().uv(28, 25).cuboid(-2f, 0f, 0f, 4f, 4f, 3f, new Dilation(-0.1f)),
				ModelTransform.of(-2f, BUTT_Y, BUTT_Z, BUTT_PITCH, -BUTT_YAW, 0f));
		ModelPartData buttLeft = hips.addChild("butt_left", ModelPartBuilder.create().uv(42, 25).cuboid(-2f, 0f, 0f, 4f, 4f, 3f, new Dilation(-0.1f)),
				ModelTransform.of(2f, BUTT_Y, BUTT_Z, BUTT_PITCH, BUTT_YAW, 0f));
		// The underside of each cheek, rounded down into the thigh
		buttRight.addChild("low", ModelPartBuilder.create().uv(38, 42).cuboid(-2f, 2.7f, 0.2f, 4f, 2f, 2f, new Dilation(-0.15f)), ModelTransform.rotation(0.3f, 0f, 0f));
		buttLeft.addChild("low", ModelPartBuilder.create().uv(38, 42).mirrored().cuboid(-2f, 2.7f, 0.2f, 4f, 2f, 2f, new Dilation(-0.15f)), ModelTransform.rotation(0.3f, 0f, 0f));
		// What is seen between them: set back from their faces, so that the two stand as cheeks to either side of it
		hips.addChild("cleft", ModelPartBuilder.create().uv(56, 25).cuboid(-0.5f, -0.3f, -1f, 1f, 4f, 2f),
				ModelTransform.of(0f, BUTT_Y, BUTT_Z, BUTT_PITCH, 0f, 0f));
		ModelPartData waist = hips.addChild("waist", ModelPartBuilder.create(), ModelTransform.pivot(0f, -3f, 0f));
		waist.addChild("belly", ModelPartBuilder.create().uv(22, 16).cuboid(-3f, -3f, -1.5f, 6f, 3f, 3f), ModelTransform.NONE);
		ModelPartData chest = waist.addChild("chest", ModelPartBuilder.create().uv(0, 16).cuboid(-4f, -6f, -1.5f, 8f, 6f, 3f), ModelTransform.pivot(0f, -3f, 0f));
		// The bust the other way: the underside stands out further than the top
		ModelPartData bustRight = chest.addChild("bust_right", ModelPartBuilder.create().uv(0, 25).cuboid(-2f, 0f, -3f, 4f, 4f, 3f, new Dilation(-0.05f)),
				ModelTransform.of(-BUST_X, BUST_Y, BUST_Z, BUST_PITCH, BUST_YAW, 0f));
		ModelPartData bustLeft = chest.addChild("bust_left", ModelPartBuilder.create().uv(14, 25).cuboid(-2f, 0f, -3f, 4f, 4f, 3f, new Dilation(-0.05f)),
				ModelTransform.of(BUST_X, BUST_Y, BUST_Z, BUST_PITCH, -BUST_YAW, 0f));
		// The slope above a breast and its outer flank
		bustRight.addChild("top", ModelPartBuilder.create().uv(18, 42).cuboid(-2f, -1.2f, -2.4f, 4f, 2f, 2f, new Dilation(-0.1f)), ModelTransform.rotation(0.5f, 0f, 0f));
		bustLeft.addChild("top", ModelPartBuilder.create().uv(18, 42).mirrored().cuboid(-2f, -1.2f, -2.4f, 4f, 2f, 2f, new Dilation(-0.1f)), ModelTransform.rotation(0.5f, 0f, 0f));
		bustRight.addChild("side", ModelPartBuilder.create().uv(30, 42).cuboid(-2.5f, 0.6f, -2.7f, 2f, 2f, 2f, new Dilation(-0.1f)), ModelTransform.rotation(0f, -0.3f, 0.12f));
		bustLeft.addChild("side", ModelPartBuilder.create().uv(30, 42).mirrored().cuboid(0.5f, 0.6f, -2.7f, 2f, 2f, 2f, new Dilation(-0.1f)), ModelTransform.rotation(0f, 0.3f, -0.12f));
		ModelPartData head = chest.addChild("head", ModelPartBuilder.create().uv(0, 0).cuboid(-4f, -8f, -4f, 8f, 8f, 8f), ModelTransform.pivot(0f, -6f, 0f));
		head.addChild("hat", ModelPartBuilder.create().uv(32, 0).cuboid(-4f, -8f, -4f, 8f, 8f, 8f, new Dilation(0.5f)), ModelTransform.NONE);
		// The hair is anywhere on the foot of the sheet, which is strands all over
		head.addChild("hair_fall", ModelPartBuilder.create().uv(0, 46).cuboid(-4f, 0f, 0f, 8f, 9f, 1f, new Dilation(0.2f)), ModelTransform.pivot(0f, -0.5f, 3.4f));
		head.addChild("lock_right", ModelPartBuilder.create().uv(44, 46).cuboid(-4.7f, -0.5f, -2f, 1f, 5f, 3f), ModelTransform.NONE);
		head.addChild("lock_left", ModelPartBuilder.create().uv(52, 46).cuboid(3.7f, -0.5f, -2f, 1f, 5f, 3f), ModelTransform.NONE);
		head.addChild("knot", ModelPartBuilder.create().uv(44, 54).cuboid(-1f, -8f, 3.6f, 2f, 2f, 2f), ModelTransform.NONE);
		head.addChild("ponytail", ModelPartBuilder.create().uv(18, 46).cuboid(-1.5f, 0f, 0f, 3f, 11f, 2f), ModelTransform.pivot(0f, -7.5f, 5f));
		head.addChild("bob", ModelPartBuilder.create().uv(0, 57).cuboid(-4.5f, 0.5f, 2.5f, 9f, 1f, 2f), ModelTransform.NONE);
		head.addChild("tail_right", ModelPartBuilder.create().uv(28, 46).cuboid(-2f, 0f, -1f, 2f, 10f, 2f), ModelTransform.pivot(-4.4f, -6.5f, 1f));
		head.addChild("tail_left", ModelPartBuilder.create().uv(36, 46).cuboid(0f, 0f, -1f, 2f, 10f, 2f), ModelTransform.pivot(4.4f, -6.5f, 1f));
		// A cloud of curls about the head and over it, and a single plait down the back
		head.addChild("curls", ModelPartBuilder.create().uv(0, 46).cuboid(-4.7f, -8.8f, -1.5f, 9.4f, 8.2f, 6.2f), ModelTransform.NONE);
		head.addChild("braid", ModelPartBuilder.create().uv(18, 46).cuboid(-1f, 0f, 0f, 2f, 12f, 2f, new Dilation(-0.15f)), ModelTransform.pivot(0f, -5.5f, 4f));
		Dilation slim = new Dilation(-0.25f, 0f, -0.25f);
		chest.addChild("right_arm", ModelPartBuilder.create().uv(0, 32).cuboid(-1.5f, -1.5f, -1.5f, 3f, 6f, 3f), ModelTransform.pivot(-5.5f, -4.5f, 0f))
				.addChild("forearm", ModelPartBuilder.create().uv(12, 32).cuboid(-1.5f, 0f, -1.5f, 3f, 6f, 3f, slim), ModelTransform.pivot(0f, 4.5f, 0f));
		chest.addChild("left_arm", ModelPartBuilder.create().uv(0, 32).mirrored().cuboid(-1.5f, -1.5f, -1.5f, 3f, 6f, 3f), ModelTransform.pivot(5.5f, -4.5f, 0f))
				.addChild("forearm", ModelPartBuilder.create().uv(12, 32).mirrored().cuboid(-1.5f, 0f, -1.5f, 3f, 6f, 3f, slim), ModelTransform.pivot(0f, 4.5f, 0f));
		for (int side = -1; side <= 1; side += 2) {
			boolean left = side > 0;
			ModelPartData shin = base.addChild(left ? "left_leg" : "right_leg",
					ModelPartBuilder.create().uv(24, 32).mirrored(left).cuboid(-2f, 0f, -2f, 4f, 6f, 4f), ModelTransform.pivot(2f * side, 0f, 0f))
					.addChild("shin", ModelPartBuilder.create().uv(40, 32).mirrored(left).cuboid(-2f, 0f, -2f, 4f, 6f, 4f, new Dilation(-0.35f, 0f, -0.35f)),
							ModelTransform.pivot(0f, THIGH, 0f));
			// A high heel: the sole under the toes and a spike under the heel, with daylight between
			shin.addChild("toe", ModelPartBuilder.create().uv(0, 41).cuboid(-1.5f, 6f, -3f, 3f, 1f, 3f), ModelTransform.NONE);
			shin.addChild("heel", ModelPartBuilder.create().uv(14, 41).cuboid(-0.5f, 6f, 0.7f, 1f, 1f, 1f), ModelTransform.NONE);
		}
		return TexturedModelData.of(data, 64, 64);
	}

	/** The small curves, which a layer that draws what is hit leaves out. */
	public ModelPart[] curves() {
		return new ModelPart[] {this.bustCurves[0], this.bustCurves[1], this.bustCurves[2], this.bustCurves[3], this.buttCurves[0], this.buttCurves[1]};
	}

	@Override
	public ModelPart getPart() {
		return this.root;
	}

	/**
	 * Where in the round of routines a dancer is: each begins hers at a moment of her own, a whole number of
	 * sways from the others', and all go by the music while it is heard.
	 */
	public static float time(DancerEntity dancer, float age) {
		return beat(age) + SWAY * Math.floorMod(dancer.getId() * 97, Math.round(CYCLE / SWAY));
	}

	/** The time a dance goes by: the music's where it is heard, and her own age where it is not. */
	private static float beat(float age) {
		return ClubSound.clock(age) + ON_BEAT;
	}

	/** How far round the pole she has gone by then, in degrees: the routines turn at different speeds. */
	public static float turn(DancerEntity dancer, float time) {
		float full = 0f;
		for (int i = 0; i < LENGTH.length; i++) {
			full += LENGTH[i] * SPEED[i];
		}
		int rounds = MathHelper.floor(time / CYCLE);
		float within = time - (float) rounds * CYCLE;
		float angle = rounds * full;
		int seed = dancer.getUuid().hashCode();
		for (int i = 0; i < LENGTH.length; i++) {
			int which = routineAt(seed, rounds, i);
			if (within < LENGTH[which]) {
				return angle + within * SPEED[which];
			}
			angle += LENGTH[which] * SPEED[which];
			within -= LENGTH[which];
		}
		return angle;
	}

	/**
	 * Which routine is danced in the given place of a round. No two dancers keep the same order and none keeps hers
	 * from one round to the next: the eight are shuffled by who she is and which round it is. A round is always all
	 * eight, so it lasts as long and turns her as far whatever the order.
	 */
	public static int routineAt(int seed, int round, int place) {
		int[] order = ORDER;
		for (int i = 0; i < order.length; i++) {
			order[i] = i;
		}
		long state = (seed * 0x9E3779B97F4A7C15L) ^ (round * 0xC2B2AE3D27D4EB4FL);
		for (int i = order.length - 1; i > 0; i--) {
			state = state * 6364136223846793005L + 1442695040888963407L;
			int j = (int) Long.remainderUnsigned(state >>> 33, i + 1);
			int swap = order[i];
			order[i] = order[j];
			order[j] = swap;
		}
		return order[place];
	}

	@Override
	public void setAngles(DancerEntity dancer, float limbAngle, float limbDistance, float age, float headYaw, float headPitch) {
		this.rounded = Body.rounded(dev.golfgti.village.Person.female(dancer));
		this.figure = this.rounded ? Body.of(dancer) : Body.AVERAGE_BODY;
		this.costume = dancer.costume();
		float[] p = this.pose;
		int love = dev.golfgti.village.Intimacy.pose(dancer);
		if (love != 0) {
			LovePose.Moment moment = LovePose.moment(dancer, age - MathHelper.floor(age));
			// Kept at the glory hole between scenes: a slow sway of her hips and her weight from one foot to the other
			boolean idle = dancer.mode() == DancerEntity.GLORY && dev.golfgti.village.HoleActs.hers(love);
			if (idle) {
				moment = new LovePose.Moment(moment.time(), 0.3f * MathHelper.sin(age * 0.05f), 0f, 0f);
			}
			love(love, moment, Figure.of(dancer.look()), p);
			if (idle) {
				float shift = 0.06f * MathHelper.sin(age * 0.031f);
				p[R_LEG_R] += shift;
				p[L_LEG_R] += shift;
				p[WAIST_Y] = 0.04f * MathHelper.sin(age * 0.043f);
			}
			int cuffed = dancer.getAttachedOrElse(dev.golfgti.village.Intimacy.TIED, 0);
			if (cuffed >= 2 && !dev.golfgti.village.Intimacy.lying(love)) {
				p[R_ARM_P] = cuffed == 2 ? -2.7f : -1.4f;
				p[L_ARM_P] = cuffed == 2 ? -2.7f : -1.4f;
				p[R_ARM_R] = cuffed == 2 ? 0.7f : 0.12f;
				p[L_ARM_R] = cuffed == 2 ? -0.7f : -0.12f;
				p[R_ELBOW] = -0.05f;
				p[L_ELBOW] = -0.05f;
			}
			if (dev.golfgti.village.Intimacy.tied(dancer) && dev.golfgti.village.Intimacy.lying(love)) {
				p[R_ARM_P] = -3.0f;
				p[L_ARM_P] = -3.0f;
				p[R_ARM_R] = 0.15f;
				p[L_ARM_R] = -0.15f;
				p[R_ELBOW] = -0.05f;
				p[L_ELBOW] = -0.05f;
			}
			apply(p, age, dancer.look());
			bounce(dancer, age);
			return;
		}
		switch (dancer.mode()) {
			case DancerEntity.ON_POLE -> atPole(dancer.getUuid().hashCode(), time(dancer, age));
			case DancerEntity.PRIVATE -> routine(PRIVATE, beat(age), p);
			case DancerEntity.LAP -> routine(LAP_DANCE, beat(age), p);
			case DancerEntity.STREET -> corner(dancer, limbAngle, limbDistance, age, p);
			case DancerEntity.EMBRACE -> embrace(age, p);
			case DancerEntity.AFTER -> tidy(age, p);
			default -> walk(limbAngle, limbDistance, age, p);
		}
		react(dancer, age, p);
		if (dancer.handSwingProgress > 0f) {
			// A punch: the arm driven out ahead
			float punch = MathHelper.sin(dancer.handSwingProgress * MathHelper.PI);
			p[R_ARM_P] = MathHelper.lerp(punch, p[R_ARM_P], -1.55f);
			p[R_ELBOW] = MathHelper.lerp(punch, p[R_ELBOW], -0.2f);
		}
		apply(p, age, dancer.look());
		bounce(dancer, age);
	}

	/**
	 * Carries the weights of her bust, her cheeks and her hair to where her chest, hips and head now are, and
	 * turns what they lag by into the set of each. Where those are in the world is worked out as the renderer
	 * will draw them: her place, her turn about the pole, her heading, her height, and the joints from the hips up.
	 */
	private void bounce(DancerEntity dancer, float age) {
		int look = dancer.look();
		Soft soft = this.softs.get(dancer);
		if (soft == null || soft.look != look) {
			soft = new Soft(look);
			this.softs.put(dancer, soft);
		}
		Figure figure = Figure.of(look);
		float tickDelta = MathHelper.clamp(age - dancer.age, 0f, 1f);
		Vec3d at = dancer.getLerpedPos(tickDelta);
		if (soft.origin == null || soft.origin.squaredDistanceTo(at) > 64.0 * 64.0) {
			soft.origin = at;
			soft.age = Float.NaN;
		}
		float yaw = MathHelper.lerpAngleDegrees(tickDelta, dancer.prevBodyYaw, dancer.bodyYaw);
		Matrix4f m = this.frame.identity().translate((float) (at.x - soft.origin.x) * 16f, (float) (at.y - soft.origin.y) * 16f, (float) (at.z - soft.origin.z) * 16f);
		if (dancer.mode() == DancerEntity.ON_POLE) {
			float heading = yaw * MathHelper.RADIANS_PER_DEGREE;
			float x = -MathHelper.sin(heading) * DancerEntity.POLE * 16f;
			float z = MathHelper.cos(heading) * DancerEntity.POLE * 16f;
			m.translate(x, 0f, z).rotateY(turn(dancer, time(dancer, age)) * MathHelper.RADIANS_PER_DEGREE).translate(-x, 0f, -z);
		}
		m.rotateY((180f - yaw) * MathHelper.RADIANS_PER_DEGREE).scale(-1f, -1f, 1f).scale(figure.height()).translate(0f, -24.016f + this.base.pivotY, 0f);
		m.rotateZYX(this.hips.roll, this.hips.yaw, this.hips.pitch);
		float ticks = Float.isNaN(soft.age) ? Float.MAX_VALUE : age - soft.age;
		soft.age = age;

		// Her cheeks, carried by her hips; the thighs under them give a little as they come down
		m.get3x3(this.turned).transpose();
		for (int side = -1; side <= 1; side += 2) {
			Bounce weight = side < 0 ? soft.cheekRight : soft.cheekLeft;
			ModelPart part = side < 0 ? this.buttRight : this.buttLeft;
			m.transformPosition(side * 2f * figure.hips(), BUTT_Y + 2f, BUTT_Z + 1.7f, this.point);
			weight.follow(this.point.x, this.point.y, this.point.z, ticks);
			this.turned.transform(this.point.set(weight.dx(), weight.dy(), weight.dz()));
			float aside = this.point.x;
			float down = this.point.y - weight.sag();
			// It stands out behind its hinge, where the bust stands out before: so it swings the other way
			part.pitch = BUTT_PITCH - MathHelper.clamp(BUTT_SWING * down, -MOST_BUTT, MOST_BUTT);
			part.yaw = side * BUTT_YAW + MathHelper.clamp(BUTT_SWING * aside, -MOST_BUTT, MOST_BUTT);
			part.pivotX = side * (2f + this.parted) * figure.hips() + MathHelper.clamp(SHIFT * aside, -MOST_SHIFT, MOST_SHIFT);
			part.pivotY = BUTT_Y + MathHelper.clamp(SHIFT * down, -MOST_SHIFT, MOST_SHIFT);
			// Across only: that is the axis the knee turns on, so the shin can be given its own width back
			float give = 1f + MathHelper.clamp(THIGH_GIVE * down, -MOST_GIVE, MOST_GIVE);
			(side < 0 ? this.rightLeg : this.leftLeg).xScale = figure.limbs() * give * this.figure.limb();
			(side < 0 ? this.rightShin : this.leftShin).xScale = 1f / give;
		}

		// Her bust, carried by her chest
		m.translate(0f, -3f, 0f).rotateZYX(this.waist.roll, this.waist.yaw, this.waist.pitch);
		m.translate(0f, -3f, 0f).rotateZYX(this.chest.roll, this.chest.yaw, this.chest.pitch);
		m.get3x3(this.turned).transpose();
		float touched = age - dancer.reactionAge;
		if (dancer.reaction == DancerEntity.TOUCH && touched >= 0f && touched < DancerEntity.TOUCH_TICKS) {
			if (soft.touch != dancer.reactionAge) {
				soft.touch = dancer.reactionAge;
				soft.pushes = 0;
			}
			// A hand on the one side: pressed in and lifted, a few times over
			while (soft.pushes < TOUCH_PUSHES && soft.pushes * TOUCH_EVERY <= touched) {
				m.transformDirection(this.point.set(0.15f, soft.pushes % 2 == 0 ? -0.5f : 0.35f, 0.8f));
				soft.left.push(this.point.x, this.point.y, this.point.z);
				soft.pushes++;
			}
		}
		for (int side = -1; side <= 1; side += 2) {
			Bounce weight = side < 0 ? soft.right : soft.left;
			ModelPart part = side < 0 ? this.bustRight : this.bustLeft;
			m.transformPosition(side * BUST_X, BUST_Y + 2f, BUST_Z - 1.5f, this.point);
			weight.follow(this.point.x, this.point.y, this.point.z, ticks);
			// Out of place as her chest has it: across, down and back, less the hang it has standing still
			this.turned.transform(this.point.set(weight.dx(), weight.dy(), weight.dz()));
			float aside = this.point.x;
			float down = this.point.y - weight.sag();
			float back = this.point.z;
			part.pitch = BUST_PITCH + MathHelper.clamp(SWING_DOWN * down + SWING_BACK * back, -MOST_SWING, MOST_SWING);
			part.yaw = -side * BUST_YAW - MathHelper.clamp(SWING_ASIDE * aside, -MOST_SWING, MOST_SWING);
			part.pivotX = side * BUST_X * Math.max(1f, figure.bust()) + MathHelper.clamp(SHIFT * aside, -MOST_SHIFT, MOST_SHIFT);
			part.pivotY = BUST_Y + MathHelper.clamp(SHIFT * down, -MOST_SHIFT, MOST_SHIFT);
		}

		// Her hair, carried by her head: what hangs trails behind where the head has gone and swings back
		m.translate(0f, -6f, 0f).rotateZYX(this.head.roll, this.head.yaw, this.head.pitch);
		m.get3x3(this.turned).transpose();
		m.transformPosition(0f, 3f, 4.5f, this.point);
		soft.hair.follow(this.point.x, this.point.y, this.point.z, ticks);
		this.turned.transform(this.point.set(soft.hair.dx(), soft.hair.dy(), soft.hair.dz()));
		float behind = MathHelper.clamp(HAIR_SWING * this.point.z, -MOST_HAIR, MOST_HAIR);
		float across = MathHelper.clamp(HAIR_SWING * this.point.x, -MOST_HAIR, MOST_HAIR);
		for (ModelPart part : this.hanging) {
			// It hangs straight down whatever leans under it, and then by what the weight is out
			part.pitch = 0.1f - this.lean + behind;
			part.roll = -across;
		}
		this.hair[3][0].roll += 0.22f;
		this.hair[3][1].roll -= 0.22f;
	}

	/** The pose of the routine she is in, passing into the next one over its last moments. */
	private void atPole(int seed, float time) {
		int round = MathHelper.floor(time / CYCLE);
		float within = time - (float) round * CYCLE;
		int place = 0;
		int which = routineAt(seed, round, 0);
		while (place < LENGTH.length - 1 && within >= LENGTH[which]) {
			within -= LENGTH[which];
			which = routineAt(seed, round, ++place);
		}
		routine(which, within, this.pose);
		float left = LENGTH[which] - within;
		if (left < BLEND) {
			int after = place + 1 < LENGTH.length ? routineAt(seed, round, place + 1) : routineAt(seed, round + 1, 0);
			routine(after, -left, this.next);
			float t = 1f - left / BLEND;
			t = t * t * (3f - 2f * t);
			for (int i = 0; i < JOINTS; i++) {
				this.pose[i] = MathHelper.lerp(t, this.pose[i], this.next[i]);
			}
		}
	}

	/**
	 * One routine at one moment. The pole is straight ahead of her, a little over half a block away. Arms and
	 * legs pitch forward with negative angles; an elbow bends with a negative one and a knee with a positive.
	 */
	private static void routine(int which, float t, float[] p) {
		Arrays.fill(p, 0f);
		float beat = t * MathHelper.TAU / SWAY;
		float s = MathHelper.sin(beat);
		float c = MathHelper.cos(beat);
		switch (which) {
			case ROUND -> {
				// Stepping round it, one hand on the pole above her head, the other out
				p[GROUND] = 1f;
				p[R_ARM_P] = -2.5f + 0.1f * s;
				p[R_ARM_Y] = -0.25f;
				p[R_ELBOW] = -0.35f;
				p[L_ARM_P] = 0.3f * s;
				p[L_ARM_R] = -1.1f - 0.35f * c;
				p[L_ELBOW] = -0.5f - 0.3f * s;
				p[R_LEG_P] = -0.6f * Math.max(0f, s);
				p[R_KNEE] = 1.0f * Math.max(0f, s);
				p[L_LEG_P] = -0.6f * Math.max(0f, -s);
				p[L_KNEE] = 1.0f * Math.max(0f, -s);
				p[R_LEG_R] = 0.06f;
				p[L_LEG_R] = -0.06f;
				p[HIP_R] = 0.12f * s;
				p[WAIST_R] = -0.14f * s;
				p[CHEST_Y] = 0.12f * s;
				p[HEAD_P] = -0.25f + 0.1f * c;
				p[HEAD_Y] = 0.5f * MathHelper.sin(beat * 0.5f);
			}
			case SPIN -> {
				// Off the floor, both hands on the pole, one knee hooked round it, flung back as she goes
				p[LIFT] = -5f;
				p[R_ARM_P] = -2.7f;
				p[R_ARM_Y] = -0.3f;
				p[R_ELBOW] = -0.3f;
				p[L_ARM_P] = -2.15f;
				p[L_ARM_Y] = 0.3f;
				p[L_ELBOW] = -0.6f;
				p[HIP_P] = -0.15f;
				p[WAIST_P] = -0.2f;
				p[CHEST_P] = -0.2f;
				p[HEAD_P] = -0.5f;
				p[R_LEG_P] = -1.35f;
				p[R_KNEE] = 1.7f;
				p[R_LEG_R] = -0.12f;
				p[L_LEG_P] = 0.55f + 0.1f * s;
				p[L_KNEE] = 0.9f + 0.15f * c;
				p[L_LEG_R] = -0.2f;
			}
			case CLIMB -> {
				// Hand over hand up the pole, knees gripping it, a moment at the top and a slide down
				float u = MathHelper.clamp(t / LENGTH[CLIMB], 0f, 1f);
				float up = u < 0.6f ? ease(u / 0.6f) : u < 0.75f ? 1f : 1f - ease((u - 0.75f) / 0.25f);
				float reach = up < 1f && u < 0.6f ? MathHelper.sin(beat * 1.4f) : 0f;
				p[LIFT] = -3f - 14f * up;
				p[R_ARM_P] = -2.75f + 0.35f * reach;
				p[L_ARM_P] = -2.75f - 0.35f * reach;
				p[R_ARM_Y] = -0.3f;
				p[L_ARM_Y] = 0.3f;
				p[R_ELBOW] = -0.6f - 0.4f * reach;
				p[L_ELBOW] = -0.6f + 0.4f * reach;
				p[R_LEG_P] = -1.1f + 0.25f * reach;
				p[L_LEG_P] = -1.1f - 0.25f * reach;
				p[R_KNEE] = 1.5f - 0.3f * reach;
				p[L_KNEE] = 1.5f + 0.3f * reach;
				p[R_LEG_R] = -0.1f;
				p[L_LEG_R] = 0.1f;
				p[CHEST_P] = -0.1f;
				p[HEAD_P] = -0.35f;
				p[HEAD_Y] = u >= 0.6f ? 0.6f * MathHelper.sin(beat * 0.5f) : 0f;
			}
			case FLOOR -> {
				// Down to her heels and up again, twice, knees apart, back arched, a hand in her hair
				p[GROUND] = 1f;
				float q = 0.5f - 0.5f * MathHelper.cos(t * MathHelper.TAU / 100f);
				p[R_LEG_P] = -1.35f * q;
				p[L_LEG_P] = -1.35f * q;
				p[R_LEG_R] = 0.06f + 0.5f * q;
				p[L_LEG_R] = -0.06f - 0.5f * q;
				p[R_KNEE] = 2.3f * q;
				p[L_KNEE] = 2.3f * q;
				p[HIP_P] = 0.2f * q;
				p[WAIST_P] = -0.3f * q;
				p[CHEST_P] = -0.1f * q;
				p[R_ARM_P] = -2.5f - 0.4f * q;
				p[R_ARM_Y] = -0.25f;
				p[R_ELBOW] = -0.35f + 0.2f * q;
				p[L_ARM_P] = -2.9f;
				p[L_ARM_R] = -0.35f;
				p[L_ELBOW] = -2.1f;
				p[HIP_R] = 0.16f * s * (1f - q);
				p[WAIST_R] = -0.2f * s * (1f - q);
				p[HEAD_P] = -0.2f - 0.3f * q;
				p[HEAD_Y] = 0.4f * MathHelper.sin(beat * 0.5f);
			}
			case WAVE -> {
				// Both hands on the pole above her, and a wave let run down her, chest then waist then hips then knees
				p[GROUND] = 1f;
				float w = beat * 0.5f;
				float a = MathHelper.sin(w);
				float k = 0.5f + 0.5f * MathHelper.sin(w - 2.7f);
				p[R_ARM_P] = -2.6f;
				p[L_ARM_P] = -2.6f;
				p[R_ARM_Y] = -0.3f;
				p[L_ARM_Y] = 0.3f;
				p[R_ELBOW] = -0.5f - 0.2f * a;
				p[L_ELBOW] = -0.5f - 0.2f * a;
				p[CHEST_P] = 0.28f * a;
				p[WAIST_P] = 0.3f * MathHelper.sin(w - 0.9f);
				p[HIP_P] = 0.3f * MathHelper.sin(w - 1.8f);
				p[HIP_R] = 0.1f * s;
				p[HEAD_P] = -0.3f - 0.25f * a;
				p[HEAD_Y] = 0.4f * MathHelper.sin(beat * 0.25f);
				p[R_LEG_P] = -0.45f * k;
				p[L_LEG_P] = -0.45f * k;
				p[R_LEG_R] = 0.1f + 0.15f * k;
				p[L_LEG_R] = -0.1f - 0.15f * k;
				p[R_KNEE] = 0.9f * k;
				p[L_KNEE] = 0.9f * k;
			}
			case TWERK -> {
				// Bent over, hands on the pole, knees wide and sinking, her hips going four times to the sway
				p[GROUND] = 1f;
				float fast = MathHelper.sin(beat * 4f);
				float low = 0.5f + 0.5f * MathHelper.sin(beat * 0.25f);
				p[HIP_P] = 0.85f + 0.3f * fast;
				p[HIP_R] = 0.1f * MathHelper.sin(beat * 0.5f);
				p[WAIST_P] = -0.3f - 0.24f * fast;
				p[CHEST_P] = -0.1f;
				p[HEAD_P] = -0.35f;
				p[HEAD_Y] = 0.8f * MathHelper.sin(beat * 0.25f);
				p[R_ARM_P] = -1.5f;
				p[L_ARM_P] = -1.5f;
				p[R_ARM_Y] = -0.2f;
				p[L_ARM_Y] = 0.2f;
				p[R_ELBOW] = -0.3f;
				p[L_ELBOW] = -0.3f;
				p[R_LEG_P] = -0.6f - 0.35f * low;
				p[L_LEG_P] = -0.6f - 0.35f * low;
				p[R_LEG_R] = 0.35f;
				p[L_LEG_R] = -0.35f;
				p[R_KNEE] = 1.1f + 0.55f * low + 0.08f * fast;
				p[L_KNEE] = 1.1f + 0.55f * low + 0.08f * fast;
			}
			case LEAN -> {
				// One hand on the pole and hung back from it at arm's length, her hair falling, a leg swung up beside it
				p[GROUND] = 1f;
				float q = 0.5f - 0.5f * MathHelper.cos(t * MathHelper.TAU / 75f);
				p[HIP_P] = -0.3f * q;
				p[HIP_R] = 0.08f * s;
				p[WAIST_P] = -0.3f * q;
				p[CHEST_P] = -0.2f * q;
				p[HEAD_P] = -0.15f - 0.4f * q;
				p[HEAD_Y] = 0.3f * s;
				p[R_ARM_P] = -1.6f + 0.8f * q;
				p[R_ARM_Y] = -0.25f;
				p[R_ELBOW] = -0.1f;
				p[L_ARM_P] = 0.3f * q;
				p[L_ARM_R] = -1.0f - 0.4f * q;
				p[L_ELBOW] = -0.3f;
				p[R_LEG_P] = -0.1f * q;
				p[R_KNEE] = 0.2f * q;
				p[R_LEG_R] = 0.05f;
				p[L_LEG_P] = -1.75f * q;
				p[L_LEG_R] = -0.12f - 0.45f * q;
				p[L_KNEE] = 0.5f * q * (1f - q) * 4f * 0.5f + 0.1f;
			}
			case KNEEL -> {
				// Down on her knees: arched back with a hand in her hair, sitting to her heels and rising; then
				// forward on all fours, rocking, her back hollowed; then up again
				float k = ease(MathHelper.clamp(t / 25f, 0f, 1f)) * (1f - ease(MathHelper.clamp((t - 225f) / 25f, 0f, 1f)));
				float f = ease(MathHelper.clamp((t - 100f) / 25f, 0f, 1f)) * (1f - ease(MathHelper.clamp((t - 200f) / 25f, 0f, 1f)));
				float sit = 0.5f + 0.5f * MathHelper.sin(beat * 0.5f);
				float rock = MathHelper.sin(beat * 0.5f);
				float arch = MathHelper.sin(beat * 0.5f + 1.2f);
				p[HIP_P] = MathHelper.lerp(f, -0.25f - 0.2f * sit, 1.45f);
				p[HIP_R] = MathHelper.lerp(f, 0.15f, 0.2f) * s;
				p[WAIST_P] = MathHelper.lerp(f, -0.3f, -0.15f + 0.2f * arch);
				p[WAIST_R] = MathHelper.lerp(f, -0.18f, 0f) * s;
				p[CHEST_P] = MathHelper.lerp(f, -0.2f, -0.15f);
				p[HEAD_P] = MathHelper.lerp(f, -0.45f, -0.7f);
				p[HEAD_Y] = 0.5f * MathHelper.sin(beat * 0.25f);
				p[R_ARM_P] = MathHelper.lerp(f, -2.8f, -1.15f + 0.2f * rock);
				p[R_ARM_R] = MathHelper.lerp(f, 0.35f, 0.05f);
				p[R_ELBOW] = MathHelper.lerp(f, -1.8f + 0.3f * s, -0.15f);
				p[L_ARM_P] = MathHelper.lerp(f, -0.3f, -1.15f + 0.2f * rock);
				p[L_ARM_R] = MathHelper.lerp(f, -0.3f, -0.05f);
				p[L_ELBOW] = MathHelper.lerp(f, -1.2f + 0.4f * c, -0.15f);
				// The shins stay flat to the floor whatever the thighs do
				float thigh = MathHelper.lerp(f, -0.9f * sit, -0.3f * rock);
				float apart = MathHelper.lerp(f, 0.45f, 0.2f);
				p[R_LEG_P] = thigh;
				p[L_LEG_P] = thigh;
				p[R_KNEE] = MathHelper.HALF_PI - thigh;
				p[L_KNEE] = MathHelper.HALF_PI - thigh;
				p[R_LEG_R] = apart;
				p[L_LEG_R] = -apart;
				p[RAISE] = -1.6f;
				for (int i = 0; i < JOINTS; i++) {
					p[i] *= k;
				}
				p[GROUND] = 1f;
			}
			case LAP_DANCE -> {
				// Her back to the guest: bent forward from the hips, hands on her knees, hips working
				p[GROUND] = 1f;
				float fast = MathHelper.sin(beat * 2f);
				float dip = 0.5f + 0.5f * MathHelper.sin(beat);
				p[HIP_P] = 0.7f + 0.12f * fast;
				p[HIP_R] = 0.22f * fast;
				p[HIP_Y] = 0.18f * MathHelper.cos(beat * 2f);
				p[WAIST_P] = -0.15f - 0.1f * fast;
				p[CHEST_P] = -0.1f;
				p[HEAD_P] = -0.35f;
				p[HEAD_Y] = 0.9f * MathHelper.sin(beat * 0.25f);
				p[R_ARM_P] = -0.75f;
				p[L_ARM_P] = -0.75f;
				p[R_ARM_R] = 0.1f;
				p[L_ARM_R] = -0.1f;
				p[R_ELBOW] = -0.25f;
				p[L_ELBOW] = -0.25f;
				p[R_LEG_P] = -0.55f - 0.25f * dip;
				p[L_LEG_P] = -0.55f - 0.25f * dip;
				p[R_LEG_R] = 0.28f;
				p[L_LEG_R] = -0.28f;
				p[R_KNEE] = 1.0f + 0.45f * dip;
				p[L_KNEE] = 1.0f + 0.45f * dip;
			}
			default -> {
				// For one guest, with no pole: hips from side to side, hands through her hair, sinking and rising
				p[GROUND] = 1f;
				float slow = MathHelper.sin(beat * 0.5f);
				float dip = 0.5f - 0.5f * MathHelper.cos(beat * 0.5f);
				p[HIP_R] = 0.22f * s;
				p[HIP_Y] = 0.25f * slow;
				p[WAIST_R] = -0.26f * s;
				p[WAIST_P] = -0.12f * dip;
				p[CHEST_R] = 0.1f * s;
				p[CHEST_Y] = -0.2f * slow;
				p[HEAD_R] = 0.1f * s;
				p[HEAD_Y] = 0.3f * slow;
				p[HEAD_P] = -0.1f;
				p[R_ARM_P] = -2.8f;
				p[R_ARM_R] = 0.35f;
				p[R_ELBOW] = -1.7f + 0.3f * s;
				p[L_ARM_P] = -0.4f + 0.3f * c;
				p[L_ARM_R] = -0.7f - 0.2f * s;
				p[L_ELBOW] = -0.8f;
				p[R_LEG_P] = -0.5f * dip;
				p[L_LEG_P] = -0.5f * dip;
				p[R_LEG_R] = 0.12f + 0.2f * dip;
				p[L_LEG_R] = -0.12f - 0.2f * dip;
				p[R_KNEE] = 0.9f * dip;
				p[L_KNEE] = 0.9f * dip;
			}
		}
	}

	/** Her part in each act of {@link dev.golfgti.village.Intimacy}; LovePose has the other's. */
	private static void love(int pose, LovePose.Moment moment, Figure figure, float[] p) {
		java.util.Arrays.fill(p, 0f);
		float time = moment.time();
		float height = figure.height();
		float beat = moment.beat();
		switch (pose) {
			case dev.golfgti.village.Intimacy.KNEEL -> {
				// Sitting back on her heels before him and leaning to him as far as brings her mouth to his sex,
				// her hands on his thighs, her head working
				float lean = SceneFit.kneelLean(height);
				p[HIP_P] = SceneFit.HIP_SHARE * lean;
				p[WAIST_P] = SceneFit.WAIST_SHARE * lean + 0.02f * beat;
				p[CHEST_P] = SceneFit.CHEST_SHARE * lean;
				p[HEAD_P] = SceneFit.FACE_DOWN - lean + 0.05f * beat;
				p[R_ARM_P] = -1.1f - lean;
				p[L_ARM_P] = -1.1f - lean;
				p[R_ARM_R] = 0.12f;
				p[L_ARM_R] = -0.12f;
				p[R_ELBOW] = -0.6f;
				p[L_ELBOW] = -0.6f;
				p[R_LEG_P] = SceneFit.KNEEL_THIGH;
				p[L_LEG_P] = SceneFit.KNEEL_THIGH;
				p[R_KNEE] = SceneFit.KNEEL_KNEE;
				p[L_KNEE] = SceneFit.KNEEL_KNEE;
				p[R_LEG_R] = SceneFit.KNEEL_APART;
				p[L_LEG_R] = -SceneFit.KNEEL_APART;
				p[RAISE] = SceneFit.KNEEL_RAISE;
			}
			case dev.golfgti.village.Intimacy.STAND -> {
				// Standing over him as he kneels to her, her knees bent and apart to bring her down to his mouth,
				// her hands on his head, her eyes on him
				float squat = SceneFit.squat(height);
				p[HIP_P] = -0.1f + 0.04f * beat;
				p[WAIST_P] = 0.1f;
				p[HEAD_P] = 0.5f - 0.08f * beat;
				p[R_ARM_P] = -0.5f;
				p[L_ARM_P] = -0.5f;
				p[R_ARM_R] = 0.1f;
				p[L_ARM_R] = -0.1f;
				p[R_ELBOW] = -0.2f;
				p[L_ELBOW] = -0.2f;
				p[R_LEG_P] = -squat;
				p[L_LEG_P] = -squat;
				p[R_KNEE] = 2f * squat;
				p[L_KNEE] = 2f * squat;
				p[R_LEG_R] = SceneFit.STAND_APART;
				p[L_LEG_R] = -SceneFit.STAND_APART;
			}
			case dev.golfgti.village.Intimacy.BENT -> {
				// On all fours, rocked forward and back, her back hollowed, her knees apart about his
				float thigh = -0.25f * beat;
				p[HIP_P] = 1.45f;
				p[HIP_R] = 0.06f * beat;
				p[WAIST_P] = -0.2f - 0.12f * beat;
				p[CHEST_P] = -0.15f;
				p[HEAD_P] = -0.75f + 0.1f * beat;
				p[R_ARM_P] = -1.15f + 0.18f * beat;
				p[L_ARM_P] = -1.15f + 0.18f * beat;
				p[R_ARM_R] = 0.05f;
				p[L_ARM_R] = -0.05f;
				p[R_ELBOW] = -0.15f;
				p[L_ELBOW] = -0.15f;
				p[R_LEG_P] = thigh;
				p[L_LEG_P] = thigh;
				p[R_KNEE] = MathHelper.HALF_PI - thigh;
				p[L_KNEE] = MathHelper.HALF_PI - thigh;
				p[R_LEG_R] = 0.4f;
				p[L_LEG_R] = -0.4f;
				p[RAISE] = -1.6f;
			}
			case dev.golfgti.village.Intimacy.SPREAD -> {
				// On her back under him, her knees up and apart about him, her arms up to his shoulders. Her legs
				// hang from her hips and not from her back, so up is past level
				float thigh = -2.4f - 0.06f * beat;
				float knee = 1.0f;
				float apart = 0.5f;
				p[HIP_P] = -1.5f;
				p[WAIST_P] = 0.05f * beat;
				p[HEAD_P] = 0.25f - 0.1f * beat;
				p[R_ARM_P] = -1.2f;
				p[L_ARM_P] = -1.2f;
				p[R_ARM_R] = 0.3f;
				p[L_ARM_R] = -0.3f;
				p[R_ELBOW] = -0.4f;
				p[L_ELBOW] = -0.4f;
				p[R_LEG_P] = thigh;
				p[L_LEG_P] = thigh;
				p[R_KNEE] = knee;
				p[L_KNEE] = knee;
				p[R_LEG_R] = apart;
				p[L_LEG_R] = -apart;
				p[RAISE] = lain(thigh, knee, apart);
			}
			case dev.golfgti.village.Intimacy.ASTRIDE -> {
				// Kneeling astride him, her knees on the ground either side of him, sinking onto him and rising,
				// her hands on his chest
				float sit = 0.5f + 0.5f * beat;
				float thigh = SceneFit.astrideThigh(sit, height);
				p[HIP_P] = -0.1f - 0.12f * sit;
				p[WAIST_P] = 0.15f + 0.1f * sit;
				p[CHEST_P] = -0.1f;
				p[HEAD_P] = -0.3f + 0.15f * sit;
				p[R_ARM_P] = -0.7f;
				p[L_ARM_P] = -0.7f;
				p[R_ARM_R] = 0.1f;
				p[L_ARM_R] = -0.1f;
				p[R_ELBOW] = -0.45f;
				p[L_ELBOW] = -0.45f;
				p[R_LEG_P] = thigh;
				p[L_LEG_P] = thigh;
				p[R_KNEE] = MathHelper.HALF_PI - thigh;
				p[L_KNEE] = MathHelper.HALF_PI - thigh;
				p[R_LEG_R] = SceneFit.ASTRIDE_APART;
				p[L_LEG_R] = -SceneFit.ASTRIDE_APART;
				p[RAISE] = -SceneFit.KNEE;
			}
			case dev.golfgti.village.Intimacy.LYING, dev.golfgti.village.Intimacy.ASLEEP -> {
				// On her back, her legs out before her
				float thigh = -1.5f;
				float apart = 0.06f;
				p[HIP_P] = -1.5f;
				p[HEAD_P] = 0.1f;
				p[R_ARM_R] = 0.1f;
				p[L_ARM_R] = -0.1f;
				p[R_LEG_P] = thigh;
				p[L_LEG_P] = thigh;
				p[R_LEG_R] = apart;
				p[L_LEG_R] = -apart;
				p[RAISE] = lain(thigh, 0f, apart);
			}
			case dev.golfgti.village.Intimacy.SIXTY_OVER, dev.golfgti.village.Intimacy.STAND_ON_HER, dev.golfgti.village.Intimacy.KNEEL_ON_HIM, dev.golfgti.village.Intimacy.STRADDLE_HER ->
					// Fitted for her build by DancerPose, where what meets is shown
					System.arraycopy(DancerPose.joints(pose, beat, figure), 0, p, 0, JOINTS);
			default -> {
				if (dev.golfgti.village.CarActs.her(pose) || dev.golfgti.village.HoleActs.hers(pose)) {
					// Bent over a bonnet, or at the window of a stall panel, fitted for her build by DancerPose
					System.arraycopy(DancerPose.joints(pose, beat, figure), 0, p, 0, JOINTS);
				} else {
					embrace(time, p);
				}
			}
		}
		p[GROUND] = 1f;
		if (moment.tension() > 0f) {
			System.arraycopy(DancerPose.tensed(p, pose, moment.tension(), moment.shudder()), 0, p, 0, JOINTS);
		}
	}

	/** What puts her hips on the ground as she lies, whatever her legs would have had them at. */
	private static float lain(float thigh, float knee, float apart) {
		return 11f - (THIGH + SHIN - (THIGH * MathHelper.cos(thigh) + SHIN * MathHelper.cos(thigh + knee)) * MathHelper.cos(apart));
	}

	private static float ease(float t) {
		return t * t * (3f - 2f * t);
	}

	/** Going to a guest or back to her pole: a walk from the hips, on heels. */
	private static void walk(float limbAngle, float limbDistance, float age, float[] p) {
		Arrays.fill(p, 0f);
		float stride = Math.min(1f, limbDistance);
		float swing = MathHelper.cos(limbAngle * 0.6662f) * stride;
		float lift = MathHelper.sin(limbAngle * 0.6662f) * stride;
		p[GROUND] = 1f;
		p[R_LEG_P] = 0.8f * swing;
		p[L_LEG_P] = -0.8f * swing;
		p[R_KNEE] = 0.9f * Math.max(0f, lift);
		p[L_KNEE] = 0.9f * Math.max(0f, -lift);
		p[R_ARM_P] = -0.55f * swing;
		p[L_ARM_P] = 0.55f * swing;
		p[R_ARM_R] = 0.14f;
		p[L_ARM_R] = -0.14f;
		p[R_ELBOW] = -0.25f;
		p[L_ELBOW] = -0.25f;
		p[HIP_R] = 0.14f * swing;
		p[HIP_Y] = -0.12f * swing;
		p[WAIST_R] = -0.12f * swing;
		p[CHEST_Y] = 0.1f * swing;
		p[HEAD_P] = 0.03f * MathHelper.sin(age * 0.1f);
	}

	/** On her corner: the weight on one leg, a hand on that hip, and a finger crooked at whoever comes near. */
	private static void corner(DancerEntity walker, float limbAngle, float limbDistance, float age, float[] p) {
		if (limbDistance > 0.08f) {
			walk(limbAngle, limbDistance, age, p);
			return;
		}
		Arrays.fill(p, 0f);
		float s = MathHelper.sin(age * 0.08f);
		p[GROUND] = 1f;
		p[HIP_R] = 0.16f + 0.05f * s;
		p[WAIST_R] = -0.12f - 0.04f * s;
		p[CHEST_R] = -0.04f;
		p[R_LEG_R] = 0.05f;
		p[L_LEG_R] = -0.16f;
		p[L_LEG_P] = -0.25f;
		p[L_KNEE] = 0.45f;
		p[L_ARM_P] = 0.55f;
		p[L_ARM_R] = -0.6f;
		p[L_ELBOW] = -1.6f;
		p[HEAD_R] = 0.08f * s;
		if (walker.getWorld().getClosestPlayer(walker, 6.0) != null) {
			float curl = 0.5f + 0.5f * MathHelper.sin(age * 0.35f);
			p[R_ARM_P] = -1.35f;
			p[R_ARM_R] = 0.15f;
			p[R_ELBOW] = -0.4f - 1.3f * curl;
			p[HEAD_P] = 0.08f;
		} else {
			p[R_ARM_R] = 0.14f;
			p[R_ELBOW] = -0.2f;
		}
	}

	/**
	 * In a client's arms: hers about his neck, the two of them swaying, and every few seconds she leans in to
	 * kiss him, her head on one side and a heel kicked up behind her.
	 */
	private static void embrace(float age, float[] p) {
		Arrays.fill(p, 0f);
		float s = MathHelper.sin(age * 0.12f);
		float kiss = Math.max(0f, MathHelper.sin(age * 0.09f));
		kiss = ease(kiss * kiss);
		p[GROUND] = 1f;
		p[R_ARM_P] = -1.8f - 0.15f * kiss;
		p[R_ARM_Y] = -0.2f;
		p[R_ELBOW] = -0.45f - 0.3f * kiss;
		p[L_ARM_P] = -1.8f - 0.15f * kiss;
		p[L_ARM_Y] = 0.2f;
		p[L_ELBOW] = -0.45f - 0.3f * kiss;
		p[CHEST_P] = 0.1f * kiss;
		p[HEAD_R] = 0.1f + 0.2f * kiss;
		p[HEAD_P] = -0.2f + 0.08f * kiss;
		p[HIP_R] = 0.06f * s;
		p[WAIST_R] = -0.06f * s;
		p[CHEST_Y] = 0.05f * s;
		p[L_LEG_P] = 0.15f * kiss;
		p[L_KNEE] = 1.3f * kiss;
	}

	/** After it: one hand up putting her hair straight, the other smoothing her skirt down, her eyes on what she does. */
	private static void tidy(float age, float[] p) {
		Arrays.fill(p, 0f);
		float s = MathHelper.sin(age * 0.45f);
		float slow = MathHelper.sin(age * 0.1f);
		p[GROUND] = 1f;
		p[R_ARM_P] = -2.55f;
		p[R_ARM_R] = 0.35f;
		p[R_ELBOW] = -1.9f + 0.22f * s;
		p[L_ARM_P] = 0.1f + 0.2f * s;
		p[L_ARM_R] = -0.22f;
		p[L_ELBOW] = -0.35f - 0.25f * s;
		p[HEAD_P] = 0.22f;
		p[HEAD_R] = -0.14f;
		p[HEAD_Y] = 0.2f * slow;
		p[HIP_R] = 0.1f * slow;
		p[WAIST_R] = -0.08f * slow;
		p[R_LEG_R] = 0.05f;
		p[L_LEG_R] = -0.05f;
	}

	/** A blown kiss or a wave over whatever else she is doing, with the hand that is not on the pole. */
	private static void react(DancerEntity dancer, float age, float[] p) {
		boolean touch = dancer.reaction == DancerEntity.TOUCH;
		float t = (age - dancer.reactionAge) / (touch ? DancerEntity.TOUCH_TICKS : DancerEntity.REACTION_TICKS);
		if (dancer.reaction == 0 || t < 0f || t >= 1f) {
			return;
		}
		float w = MathHelper.sin(t * MathHelper.PI);
		w = Math.min(1f, w * 2.5f);
		if (touch) {
			// She holds still for him, her hands up behind her head
			p[R_ARM_P] = MathHelper.lerp(w, p[R_ARM_P], -2.55f);
			p[R_ARM_Y] = MathHelper.lerp(w, p[R_ARM_Y], 0f);
			p[R_ARM_R] = MathHelper.lerp(w, p[R_ARM_R], 0.35f);
			p[R_ELBOW] = MathHelper.lerp(w, p[R_ELBOW], -1.9f);
			p[L_ARM_P] = MathHelper.lerp(w, p[L_ARM_P], -2.55f);
			p[L_ARM_Y] = MathHelper.lerp(w, p[L_ARM_Y], 0f);
			p[L_ARM_R] = MathHelper.lerp(w, p[L_ARM_R], -0.35f);
			p[L_ELBOW] = MathHelper.lerp(w, p[L_ELBOW], -1.9f);
			p[HEAD_P] = MathHelper.lerp(w, p[HEAD_P], -0.12f);
			p[HEAD_Y] = MathHelper.lerp(w, p[HEAD_Y], 0f);
			return;
		}
		float pitch;
		float roll;
		float elbow;
		if (dancer.reaction == DancerEntity.KISS) {
			// The hand to the lips, then out towards him
			float out = ease(MathHelper.clamp((t - 0.4f) / 0.3f, 0f, 1f));
			pitch = MathHelper.lerp(out, -1.2f, -1.45f);
			roll = MathHelper.lerp(out, 0.35f, -0.1f);
			elbow = MathHelper.lerp(out, -2.3f, -0.25f);
			p[HEAD_P] = MathHelper.lerp(w, p[HEAD_P], 0.05f);
			p[HEAD_Y] = MathHelper.lerp(w, p[HEAD_Y], 0f);
		} else {
			pitch = 0f;
			roll = -2.4f + 0.35f * MathHelper.sin(age * 0.9f);
			elbow = -0.5f;
		}
		p[L_ARM_P] = MathHelper.lerp(w, p[L_ARM_P], pitch);
		p[L_ARM_Y] = MathHelper.lerp(w, p[L_ARM_Y], 0f);
		p[L_ARM_R] = MathHelper.lerp(w, p[L_ARM_R], roll);
		p[L_ELBOW] = MathHelper.lerp(w, p[L_ELBOW], elbow);
	}

	private void apply(float[] p, float age, int look) {
		// With the feet down, the hips are as high as the straighter leg holds them
		float right = (THIGH * MathHelper.cos(p[R_LEG_P]) + SHIN * MathHelper.cos(p[R_LEG_P] + p[R_KNEE])) * MathHelper.cos(p[R_LEG_R]);
		float left = (THIGH * MathHelper.cos(p[L_LEG_P]) + SHIN * MathHelper.cos(p[L_LEG_P] + p[L_KNEE])) * MathHelper.cos(p[L_LEG_R]);
		float sunk = THIGH + SHIN - Math.max(right, left);
		this.base.pivotY = STANDING + MathHelper.lerp(p[GROUND], p[LIFT], sunk) + p[RAISE];
		this.base.pivotZ = p[SLIDE];
		set(this.hips, p[HIP_P], p[HIP_Y], p[HIP_R]);
		set(this.waist, p[WAIST_P], p[WAIST_Y], p[WAIST_R]);
		set(this.chest, p[CHEST_P], p[CHEST_Y], p[CHEST_R]);
		set(this.head, p[HEAD_P], p[HEAD_Y], p[HEAD_R]);
		set(this.rightArm, p[R_ARM_P], p[R_ARM_Y], p[R_ARM_R]);
		set(this.leftArm, p[L_ARM_P], p[L_ARM_Y], p[L_ARM_R]);
		this.rightForearm.pitch = p[R_ELBOW];
		this.leftForearm.pitch = p[L_ELBOW];
		set(this.rightLeg, p[R_LEG_P], p[R_LEG_Y], p[R_LEG_R]);
		set(this.leftLeg, p[L_LEG_P], p[L_LEG_Y], p[L_LEG_R]);
		this.rightShin.pitch = p[R_KNEE];
		this.leftShin.pitch = p[L_KNEE];
		for (int i = 0; i < this.hair.length; i++) {
			for (ModelPart part : this.hair[i]) {
				part.visible = i == look;
			}
		}
		this.lean = p[HIP_P] + p[WAIST_P] + p[CHEST_P] + p[HEAD_P];
		// Her build: the shared boxes drawn out or in to it. The legs stand under the hips wherever those end.
		Figure figure = Figure.of(look);
		// What the body type adds to her figure: the bust and hips of her own, thicker or slimmer limbs and trunk, and the curves a bare body has besides
		Body body = this.figure;
		float hipsOf = figure.hips() * body.hips();
		float bustOf = figure.bust() * body.bust();
		boolean topless = this.costume >= DancerEntity.TOPLESS && this.costume <= DancerEntity.NUDE;
		boolean nude = this.costume == DancerEntity.NUDE;
		for (ModelPart curve : this.bustCurves) {
			curve.visible = topless && this.rounded;
		}
		for (ModelPart curve : this.buttCurves) {
			curve.visible = nude && this.rounded;
		}
		for (ModelPart part : this.rounded ? new ModelPart[] {this.rightArm, this.leftArm} : new ModelPart[0]) {
			part.xScale = body.limb();
			part.zScale = body.limb();
		}
		this.pelvis.xScale = hipsOf;
		this.pelvis.zScale = 0.5f + 0.5f * hipsOf;
		this.belly.xScale = figure.waist() * body.trunk();
		this.belly.zScale = figure.waist() * body.trunk();
		for (ModelPart part : new ModelPart[] {this.bustRight, this.bustLeft}) {
			part.xScale = part.yScale = part.zScale = bustOf;
		}
		// Her cheeks part as she bends at the hips, and stay as wide over all: each is as much narrower as it stands off
		this.parted = PARTED + PARTED_BENT * MathHelper.clamp(Math.abs(p[HIP_P]) / 1.45f, 0f, 1f);
		for (ModelPart part : new ModelPart[] {this.buttRight, this.buttLeft}) {
			part.yScale = part.zScale = hipsOf;
			part.xScale = hipsOf * (1f - PARTED / 2f);
		}
		// A little wider than the gap, so that no light shows at its edges
		this.cleft.xScale = 2f * this.parted * hipsOf + 0.2f;
		this.cleft.yScale = this.cleft.zScale = hipsOf;
		this.rightLeg.pivotX = -2f * hipsOf;
		this.leftLeg.pivotX = 2f * hipsOf;
		this.rightLeg.zScale = this.leftLeg.zScale = figure.limbs() * body.limb();
		if (this.rounded) {
			this.rightLeg.xScale = this.leftLeg.xScale = body.limb();
		}
	}

	private static void set(ModelPart part, float pitch, float yaw, float roll) {
		part.pitch = pitch;
		part.yaw = yaw;
		part.roll = roll;
	}
}
