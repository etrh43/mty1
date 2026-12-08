package dev.golfgti.village;

import dev.golfgti.GolfGti;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.BedBlock;
import net.minecraft.block.BlockState;
import net.minecraft.block.enums.BedPart;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.brain.MemoryModuleType;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Two grown people together, shown: a kiss, hands held, and the acts of love. "His" and "hers" name the two parts
 * of a scene, not who plays them: two men or two women take them as well as a man and a woman. A scene is a run of stages; in each
 * the two are put where the stage has them and each is told its pose, which the clients draw (LovePose, DancerModel).
 * Only ever between adults: whoever starts a scene sees to that.
 */
public final class Intimacy {
	/** The pose an entity is held in, 0 for none, and what goes with it, as {@link PoseBits} has it. */
	public static final AttachmentType<Integer> POSE = AttachmentRegistry.<Integer>builder()
			.syncWith(PacketCodecs.VAR_INT, AttachmentSyncPredicate.all()).buildAndRegister(GolfGti.id("love_pose"));
	/** 1 on a villager with its clothes off for as long as a scene lasts; on a player 1 for the man of the two and 2 for the woman. */
	public static final AttachmentType<Integer> UNDRESSED = AttachmentRegistry.<Integer>builder()
			.syncWith(PacketCodecs.VAR_INT, AttachmentSyncPredicate.all()).buildAndRegister(GolfGti.id("undressed"));

	/** 1 on whoever is tied to the bed by the other's wish: the arms are over the head. */
	public static final AttachmentType<Integer> TIED = AttachmentRegistry.<Integer>builder()
			.syncWith(PacketCodecs.VAR_INT, AttachmentSyncPredicate.all()).buildAndRegister(GolfGti.id("tied"));
	public static final int KISS = 1;
	/** Hand in hand: the other is on this one's right, or on its left. */
	public static final int HAND_RIGHT = 2;
	public static final int HAND_LEFT = 3;
	public static final int KNEEL = 4;
	public static final int STAND = 5;
	public static final int BENT = 6;
	public static final int KNEEL_BEHIND = 7;
	public static final int LYING = 8;
	public static final int ASTRIDE = 9;
	public static final int ASLEEP = 10;
	/** Face down over one lying under, and that one, on its back with its legs up about the other. */
	public static final int OVER = 11;
	public static final int SPREAD = 12;
	/** On his knees and bowed low before her as she stands, his mouth to her. */
	public static final int KNEEL_LOW = 13;
	/** Standing with a mouth at her, her hips still and her hands on the head of the one who kneels to her. */
	public static final int RECEIVE = 14;
	/** On his back with her over him, head to feet: her mouth at his sex and his at hers or, if the one over him is a man, at his. */
	public static final int SIXTY_UNDER = 15;
	public static final int SIXTY_OVER = 16;
	public static final int SIXTY_OVER_MAN = 17;
	/** One standing with the other kneeling before them, a hand at their sex: a man's, or a woman's. */
	public static final int STAND_ON_HIM = 18;
	public static final int STAND_ON_HER = 19;
	/** Kneeling tall before one standing, one hand at their sex: a man's, or a woman's. */
	public static final int KNEEL_ON_HIM = 20;
	public static final int KNEEL_ON_HER = 21;
	/** Standing over one lying, wide-legged, to make water on them: a man holding his sex, or a woman squatting. */
	public static final int STRADDLE_HIM = 22;
	public static final int STRADDLE_HER = 23;
	/** On his back for a sixty-nine with a dancer over him, his head thrown further back for her longer body. */
	public static final int SIXTY_UNDER_BACK = 24;
	/**
	 * On a car: he stands close behind her, his knees bent, and she is bent over the bonnet with her hands flat on it.
	 * Hers is one of {@link CarActs#LEVELS}, from this id up, for the height of the bonnet.
	 */
	public static final int BONNET_HIM = 25;
	public static final int BONNET_HER = 32;

	/**
	 * The positions a player in a scene may ask for, as {@link dev.golfgti.net.ScenePositionPayload} names them: their
	 * mouth on you, your mouth on them, from behind, them astride you, you on top, a sixty-nine, their hand on you,
	 * your hand on them, you making water on them, and them on you.
	 */
	public static final int POSITIONS = 10;
	/** One more, offered where a car is near: bent over its bonnet. */
	public static final int CAR_POSITION = 10;
	/** Not an act: the player asks for the other to be tied to the bed, or untied. */
	public static final int TIE_POSITION = 11;
	/**
	 * When the last act of a scene began to build to its end, and what each of the two does in it, as {@link Pace#code}
	 * has it; 0 where it is not building.
	 */
	public static final AttachmentType<Integer> CLIMAX = AttachmentRegistry.<Integer>builder()
			.syncWith(PacketCodecs.VAR_INT, AttachmentSyncPredicate.all()).buildAndRegister(GolfGti.id("climax"));

	/** Where the second of the two is put, the first being where the scene is: before it and facing it, before it with its back to it, over it, beside it, under it (the first turned about, over the second). */
	public enum Place { FACING, FRONT, OVER, SIDE, UNDER }

	public record Stage(int his, int hers, Place place, double apart, int ticks) {
	}

	public static Stage kiss(int ticks) {
		return new Stage(KISS, KISS, Place.FACING, 0.6, ticks);
	}

	public static Stage hands(int ticks) {
		return new Stage(HAND_RIGHT, HAND_LEFT, Place.SIDE, 0.75, ticks);
	}

	/** The size a body is drawn at: how far it kneels from one and the like are reckoned by it. */
	private static float size(LivingEntity body) {
		return body instanceof VillagerEntity ? FolkPose.scale(Person.female(body), Person.elder(body)) : FolkPose.MAN;
	}

	/** She kneels to him, as far off as her mouth reaches: a dancer, who is the taller, sits back on her heels. */
	public static Stage oral(LivingEntity hers, int ticks) {
		return new Stage(STAND, KNEEL, Place.FACING, hers instanceof DancerEntity dancer ? SceneFit.oralApart(Figure.of(dancer.look()).height()) : FolkPose.oralApart(size(hers)), ticks);
	}

	/** She goes down on all fours and he kneels behind her. */
	public static Stage behind(LivingEntity hers, int ticks) {
		return new Stage(KNEEL_BEHIND, BENT, Place.FRONT, 0.18, ticks);
	}

	public static Stage astride(int ticks) {
		return new Stage(LYING, ASTRIDE, Place.OVER, 0, ticks);
	}

	/** He kneels to her. */
	public static Stage licking(LivingEntity hers, int ticks) {
		if (male(hers)) {
			// To another man he kneels as one kneels to him
			return new Stage(KNEEL, STAND, Place.FACING, FolkPose.oralApart(FolkPose.MAN), ticks);
		}
		if (hers instanceof DancerEntity) {
			return new Stage(KNEEL_LOW, STAND, Place.FACING, 0.915, ticks);
		}
		return new Stage(KNEEL_LOW, RECEIVE, Place.FACING, FolkPose.LOW_REACH + FolkPose.crotchReach(size(hers)), ticks);
	}

	public static Stage missionary(int ticks) {
		return new Stage(OVER, SPREAD, Place.UNDER, 0, ticks);
	}

	public static Stage asleep(int ticks) {
		return new Stage(ASLEEP, ASLEEP, Place.SIDE, 0.6, ticks);
	}

	/** Who he is with, as the fits of the acts have it: a dancer at her build, or a villager at the size drawn. */
	private static ActFit.Subject subject(LivingEntity body) {
		if (body instanceof DancerEntity dancer) {
			return ActFit.Subject.dancer(Figure.of(dancer.look()));
		}
		return ActFit.Subject.folk(size(body), male(body), Size.of(body));
	}

	/** Head to feet: he on his back, they over him, each mouth at the other's sex. */
	public static Stage sixtyNine(LivingEntity hers, int ticks) {
		ActFit.Subject with = subject(hers);
		return new Stage(ActFit.sixtyUnder(with), ActFit.sixtyOver(with), Place.FRONT, ActFit.sixtyApart(with), ticks);
	}

	/** He stands and they kneel before him, a hand on his sex. */
	public static Stage handOnHim(int ticks) {
		return new Stage(STAND_ON_HIM, KNEEL_ON_HIM, Place.FACING, ActFit.handOnHimApart(), ticks);
	}

	/** He kneels before them as they stand, a hand on their sex. */
	public static Stage handOnThem(LivingEntity hers, int ticks) {
		ActFit.Subject with = subject(hers);
		return new Stage(ActFit.kneelPose(with.man()), ActFit.standPose(with.man()), Place.FACING, ActFit.handOnThemApart(with), ticks);
	}

	/** He stands over them as they lie, and makes water on them. */
	public static Stage waterOnThem(LivingEntity hers, int ticks) {
		return new Stage(STRADDLE_HIM, LYING, Place.FRONT, ActFit.waterOnThemApart(subject(hers)), ticks);
	}

	/** He lies and they stand or squat over him, and make water on him. */
	public static Stage waterOnHim(LivingEntity hers, int ticks) {
		ActFit.Subject with = subject(hers);
		return new Stage(LYING, ActFit.straddlePose(with), Place.FRONT, ActFit.waterOnHimApart(with), ticks);
	}

	/** Who an act brings to the end of it: the first of the two, the second or both; none where it is not one that does. */
	private static int climaxers(Stage stage) {
		return ActFit.climaxers(stage.his(), stage.hers());
	}

	/** A man, whichever part in a scene is his: the player always, a villager as it was born. */
	private static boolean male(LivingEntity body) {
		return body instanceof PlayerEntity || body instanceof VillagerEntity && !Person.female(body);
	}

	private static final class Scene {
		LivingEntity his;
		LivingEntity hers;
		Vec3d at;
		float yaw;
		List<Stage> stages;
		int stage = -1;
		int left;
		int age;
		/** Where each of the two was as the stage began, and how long it has been, for them to be brought to their places by degrees. */
		Vec3d hisFrom;
		Vec3d hersFrom;
		int moved;
		boolean undress;
		boolean rooted;
		/** On a bed, a player may ask for a position, their clothes are off by now, the last stage is the two lying together after. */
		boolean bed;
		boolean choice;
		boolean stripped;
		boolean rest;
		/** The act that builds to a climax, or -1; once it has begun to build, the ticks it has been building. */
		int finale = -1;
		boolean risen;
		boolean spent;
		/** One body alone at a wall, whom nobody sees: the other is not drawn. */
		boolean solo;
		/** At the window of a stall panel: where the front face of the panel is on the floor, and which way the player faces to it. */
		boolean hole;
		Vec3d face;
		boolean scaled;
		boolean tied;
		int rise;
		int risingFrom;
		int hisCostume = -1;
		int hersCostume = -1;
		Consumer<Boolean> after;
		/** A session of play: it holds one stage until the player sets another, and the build to the end may be held back. */
		boolean play;
		boolean edging;
		int edgeAge;
		boolean granted;
		/** The car the two are on, held still while they are, where it was and which way it faced; and where they were before. */
		dev.golfgti.entity.GolfEntity car;
		Vec3d carAt;
		float carYaw;
		Vec3d homeAt;
		float homeYaw;
		boolean homeBed;
		/** Where the man of the two turns his head to, until the scene's age is this: caught watching. */
		Vec3d glanceAt;
		int glanceUntil;
		/** The position last asked for, or -1; whether it is foreplay, and the ticks of that there have been. */
		int position = -1;
		boolean fore;
		int warmth;
		int askedWarm;
		boolean warmed;
		boolean rushed;
		/** The other is to lead in the acts that can be turned round, and does in the one now on: the two change places. */
		boolean reverse;
		boolean swapped;
		/** A toy in use ({@link Toybox#VIBRATOR}, {@link Toybox#WAND}), as the act itself or beside another. */
		int toy;
		boolean toyAlong;
		/** Lines the other has said, and whether the one for lying together after has been. */
		int said;
		boolean afterSaid;
	}

	/** Whether the two have changed places in the stage now on: never while they lie together after. */
	private static boolean swapped(Scene scene) {
		return scene.swapped && !scene.solo && !(scene.rest && scene.stage >= scene.stages.size() - 1);
	}

	/** Whoever has the first pose of the stage, and whoever has the second. */
	private static LivingEntity first(Scene scene) {
		return swapped(scene) ? scene.hers : scene.his;
	}

	private static LivingEntity second(Scene scene) {
		return swapped(scene) ? scene.his : scene.hers;
	}

	/** A scene in which they are undressed, as another may see it: who, and where. */
	public record Sighting(LivingEntity his, LivingEntity hers, Vec3d at) {
	}

	/** The scenes now on in a world in which the two are undressed and in the act. */
	static List<Sighting> sightings(ServerWorld world) {
		List<Sighting> seen = new ArrayList<>();
		for (Scene scene : SCENES) {
			if (scene.stripped && scene.rooted && !scene.solo && scene.his.getWorld() == world && scene.hers.getWorld() == world) {
				seen.add(new Sighting(scene.his, scene.hers, scene.at));
			}
		}
		return seen;
	}

	/** The other of the two in a scene, or null. */
	static LivingEntity partnerOf(LivingEntity body) {
		Scene scene = BUSY.get(body);
		return scene == null ? null : scene.his == body ? scene.hers : scene.his;
	}

	/** The one a player in a scene of their own is choosing a position with, or null: before the end has begun to build. */
	static LivingEntity choicePartner(ServerPlayerEntity player) {
		Scene scene = BUSY.get(player);
		return scene != null && scene.choice && scene.his == player && scene.undress && scene.stage >= 0 && scene.stage < scene.stages.size() - 1 && !scene.risen ? scene.hers : null;
	}

	/** Breaks off the scene that a body is in, as if one of the two had stopped: they dress. */
	static void interrupt(LivingEntity body) {
		Scene scene = BUSY.get(body);
		if (scene != null) {
			end(scene, false);
		}
	}

	/** Has the man of the scene that a body is in turn his head to a point, for some ticks. */
	static void glance(LivingEntity body, Vec3d at, int ticks) {
		Scene scene = BUSY.get(body);
		if (scene != null) {
			scene.glanceAt = at;
			scene.glanceUntil = scene.age + ticks;
		}
	}

	private static final List<Scene> SCENES = new ArrayList<>();
	private static final Map<LivingEntity, Scene> BUSY = new IdentityHashMap<>();

	private Intimacy() {
	}

	static void init() {
		ServerTickEvents.END_SERVER_TICK.register(Intimacy::tick);
		net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.playC2S().register(dev.golfgti.net.ScenePositionPayload.ID, dev.golfgti.net.ScenePositionPayload.CODEC);
		net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.registerGlobalReceiver(dev.golfgti.net.ScenePositionPayload.ID, (payload, context) -> choose(context.player(), payload.position()));
	}

	public static int pose(Entity entity) {
		return PoseBits.pose(entity.getAttachedOrElse(POSE, 0));
	}

	/** The heading an entity in a pose is to be drawn at, whichever way it has turned since; NaN if it is free to turn. */
	public static float heading(Entity entity) {
		return PoseBits.heading(entity.getAttachedOrElse(POSE, 0));
	}

	/** Whether the player in this pose may ask for a position. */
	public static boolean choosing(Entity entity) {
		return PoseBits.choosing(entity.getAttachedOrElse(POSE, 0));
	}

	/** Whether the other of the two, for a player who may ask for a position, is a woman: what the menu calls the acts by. */
	public static boolean partnerIsWoman(Entity entity) {
		return PoseBits.woman(entity.getAttachedOrElse(POSE, 0));
	}

	/** The dancer kept at the glory hole stands in her pose between scenes too, turned to the wall. */
	static void station(LivingEntity body, float yaw) {
		int bits = PoseBits.pack(HoleActs.HER, true, yaw, false, false);
		if (body.getAttachedOrElse(POSE, 0) != bits && !busy(body)) {
			body.setAttached(POSE, bits);
		}
	}

	private static void pose(LivingEntity body, int pose, boolean rooted, float yaw, boolean choice, boolean woman) {
		body.setAttached(POSE, PoseBits.pack(pose, rooted, yaw, choice, woman));
	}

	public static boolean tied(Entity entity) {
		return entity.getAttachedOrElse(TIED, 0) != 0;
	}

	public static boolean undressed(Entity entity) {
		return entity.getAttachedOrElse(UNDRESSED, 0) != 0;
	}

	/** Whether an undressed player is the man of the two. */
	public static boolean man(Entity entity) {
		return entity.getAttachedOrElse(UNDRESSED, 0) == 1;
	}

	/** Whether an undressed player is the woman of the two. */
	public static boolean woman(Entity entity) {
		return entity.getAttachedOrElse(UNDRESSED, 0) == 2;
	}

	/** Undressed and at it, not asleep after, nor making water. */
	public static boolean roused(Entity entity) {
		int pose = pose(entity);
		return undressed(entity) && pose != 0 && pose != ASLEEP && !ActFit.passing(pose);
	}

	/** How a man's sex is turned in a pose: up and out when he is roused, held out before him to make water, else hanging. */
	public static float sexTurn(Entity entity) {
		if (roused(entity)) {
			return FolkPose.ERECT;
		}
		return undressed(entity) && ActFit.passing(pose(entity)) ? FolkActs.HELD : FolkPose.HANGING;
	}

	public static boolean busy(LivingEntity entity) {
		return BUSY.containsKey(entity) || dev.golfgti.crime.Captive.held(entity);
	}

	/**
	 * Starts a scene where the first of the two stands. {@code after} is told whether it ran to its end. False if
	 * either is already in one.
	 */
	public static boolean begin(LivingEntity his, LivingEntity hers, List<Stage> stages, boolean undress, boolean rooted, Consumer<Boolean> after) {
		if (busy(his) || busy(hers) || !his.isAlive() || !hers.isAlive() || his.isBaby() || hers.isBaby() || his.getWorld() != hers.getWorld()) {
			return false;
		}
		// Where the world is not for adults nobody undresses
		if (undress && !his.getWorld().getGameRules().getBoolean(Village.ADULT_RULE)) {
			return false;
		}
		if (undress && !Arousal.ready(his, hers)) {
			return false;
		}
		Scene scene = new Scene();
		scene.his = his;
		scene.hers = hers;
		scene.at = his.getPos();
		// Turned to the other as the two now stand
		scene.yaw = (float) (MathHelper.atan2(hers.getZ() - his.getZ(), hers.getX() - his.getX()) * MathHelper.DEGREES_PER_RADIAN) - 90f;
		scene.stages = stages;
		scene.undress = undress;
		scene.rooted = rooted;
		scene.after = after;
		if (undress && rooted) {
			// They kiss as they are, she with her top off if she is a dancer; the rest comes off as they go on,
			// and when they are done they lie a while together before they dress
			scene.hisCostume = half(his);
			scene.hersCostume = half(hers);
			List<Stage> all = new ArrayList<>(stages);
			all.add(asleep(100));
			scene.stages = all;
			scene.rest = true;
			scene.choice = his instanceof ServerPlayerEntity || hers instanceof ServerPlayerEntity;
			arrange(scene);
			toBed(scene);
			asks(scene);
for (LivingEntity each : List.of(his, hers)) {
				if (each instanceof ServerPlayerEntity player) {
					player.sendMessage(Text.translatable("message.golfgti.love_hint"), true);
				}
			}
		} else if (undress) {
			scene.hisCostume = half(his);
			scene.hersCostume = half(hers);
		}
		SCENES.add(scene);
		BUSY.put(his, scene);
		BUSY.put(hers, scene);
		return true;
	}

	/** How long a held stage of play lasts, an act chosen in play, the wait of one held back, and the window before the end in which it may be. */
	static final int PLAY_TICKS = 3600, PLAY_ACT = 700, EDGE_MAX = 1200, WINDOW = 50, PLAY_REST = 160;
	/** The ticks the closing stage of the last scene had run when it ended: how long the two lay together after. */
	static int lastRest;

	/** A session of play: the two stand side by side, hand in hand, dressed, until the player sets what is next. Whoever starts it has seen to consent. */
	static boolean beginPlay(ServerPlayerEntity player, LivingEntity hers, Consumer<Boolean> after) {
		if (busy(player) || busy(hers) || !player.isAlive() || !hers.isAlive() || hers.isBaby() || player.getWorld() != hers.getWorld()
				|| !player.getWorld().getGameRules().getBoolean(Village.ADULT_RULE) || !Arousal.ready(player)) {
			return false;
		}
		Scene scene = new Scene();
		scene.his = player;
		scene.hers = hers;
		scene.at = player.getPos();
		scene.yaw = (float) (MathHelper.atan2(hers.getZ() - player.getZ(), hers.getX() - player.getX()) * MathHelper.DEGREES_PER_RADIAN) - 90f;
		scene.stages = List.of(hands(PLAY_TICKS), asleep(PLAY_REST));
		scene.undress = true;
		scene.rooted = true;
		scene.rest = true;
		scene.choice = true;
		scene.play = true;
		scene.after = after;
		scene.hisCostume = -1;
		scene.hersCostume = hers instanceof DancerEntity dancer ? dancer.costume() : -1;
		toBed(scene);
		SCENES.add(scene);
		BUSY.put(player, scene);
		BUSY.put(hers, scene);
		return true;
	}

	/** The scene of play the player is in with this one, while it is one in which the stage may be changed. */
	private static Scene playScene(ServerPlayerEntity player, LivingEntity hers) {
		Scene scene = BUSY.get(player);
		return scene != null && scene.play && scene.his == player && scene.hers == hers && scene.stage < scene.stages.size() - 1 && !scene.risen ? scene : null;
	}

	/** Whether the stage of a session of play may be changed just now. */
	static boolean canChange(ServerPlayerEntity player, LivingEntity hers) {
		return playScene(player, hers) != null;
	}

	/** Whom the player is in a session of play with, if anyone. */
	static LivingEntity playPartner(ServerPlayerEntity player) {
		Scene scene = BUSY.get(player);
		return scene != null && scene.play && scene.his == player ? scene.hers : null;
	}

	private static void restage(Scene scene, Stage stage) {
		scene.stages = List.of(stage, scene.stages.get(scene.stages.size() - 1));
		scene.finale = -1;
		scene.stage = -1;
		scene.left = 0;
		scene.risen = false;
		scene.spent = false;
		scene.edging = false;
		scene.granted = false;
		scene.swapped = false;
		scene.fore = false;
		scene.position = -1;
		scene.toy = Toybox.NONE;
		scene.toyAlong = false;
		scene.his.removeAttached(CLIMAX);
		scene.hers.removeAttached(CLIMAX);
	}

	/** Both undress, where they are. */
	static boolean undressBoth(ServerPlayerEntity player, LivingEntity hers) {
		Scene scene = playScene(player, hers);
		if (scene == null) {
			return false;
		}
		if (!scene.stripped) {
			scene.stripped = true;
			strip(scene.his, male(scene.his));
			strip(scene.hers, male(scene.hers));
		}
		return true;
	}

	/** An order: 1 kneel, 2 crawl to him, 3 present bent over, 4 hold still. None of them brings anyone to the end. */
	static boolean order(ServerPlayerEntity player, LivingEntity hers, int order) {
		Scene scene = playScene(player, hers);
		if (scene == null) {
			return false;
		}
		restage(scene, switch (order) {
			case 1 -> new Stage(STAND, KNEEL, Place.FACING, oral(hers, 1).apart() + 0.45, PLAY_TICKS);
			case 2 -> new Stage(STAND, BENT, Place.FACING, 1.1, PLAY_TICKS);
			case 3 -> new Stage(STAND, BENT, Place.FRONT, 0.7, PLAY_TICKS);
			default -> hands(PLAY_TICKS);
		});
		return true;
	}

	/** Whether the session is on a bed, as a bed frame may be used. */
	static boolean onBed(ServerPlayerEntity player) {
		Scene scene = BUSY.get(player);
		return scene != null && scene.play && scene.his == player && scene.bed;
	}

	/**
	 * Holds the other where a restraint has them: on the bed, or standing or bent before a piece of furniture whose spot is the
	 * player's place and heading (see {@link Restraint#anchor}). False when the stage of the session may not be changed.
	 */
	static boolean bind(ServerPlayerEntity player, LivingEntity hers, int kind, Vec3d at, float yaw) {
		Scene scene = playScene(player, hers);
		if (scene == null || kind == Restraint.NONE) {
			return false;
		}
		if (kind == Restraint.BED) {
			if (!scene.bed) {
				return false;
			}
			restage(scene, new Stage(KNEEL, LYING, Place.SIDE, 0.8, PLAY_TICKS));
		} else {
			scene.at = at;
			scene.yaw = yaw;
			scene.bed = false;
			restage(scene, new Stage(STAND, Restraint.pose(kind), Place.FRONT, Restraint.BEHIND, PLAY_TICKS));
		}
		hers.setAttached(TIED, kind);
		return true;
	}

	/** The restraint comes off: the two stand together again where they are. */
	static boolean unbind(ServerPlayerEntity player, LivingEntity hers) {
		Scene scene = playScene(player, hers);
		hers.removeAttached(TIED);
		if (scene == null) {
			return false;
		}
		restage(scene, hands(PLAY_TICKS));
		return true;
	}

	/** The partner of a scene in which a rough act may be asked for: the player's own, undressed and mid-act. Null otherwise. */
	static LivingEntity roughPartner(ServerPlayerEntity player) {
		Scene scene = BUSY.get(player);
		if (scene == null || scene.his != player || !scene.choice || !scene.undress || !scene.stripped || scene.hole || scene.stage < 0 || scene.stage >= scene.stages.size() - 1) {
			return null;
		}
		return scene.hers;
	}

	/** Closes the session into the time the two lie together after. */
	static boolean finish(ServerPlayerEntity player, LivingEntity hers) {
		Scene scene = BUSY.get(player);
		if (scene == null || !scene.play || scene.hers != hers) {
			return false;
		}
		scene.stages = List.of(asleep(PLAY_REST));
		scene.finale = -1;
		scene.stage = -1;
		scene.left = 0;
		scene.risen = false;
		scene.edging = false;
		return true;
	}

	/** Whether the partner is bent over, as a hand may be laid on her. */
	static boolean presenting(LivingEntity hers) {
		return pose(hers) == BENT;
	}

	/** In a session: 0 not near the end, 1 in the last moments before the partner's, 2 held back. */
	static int edge(ServerPlayerEntity player) {
		Scene scene = BUSY.get(player);
		if (scene == null || !scene.play) {
			return 0;
		}
		if (scene.edging) {
			return 2;
		}
		if (scene.stage < 0 || scene.finale != scene.stage || !scene.risen || scene.spent || (climaxers(scene.stages.get(scene.stage)) & Pace.HERS) == 0) {
			return 0;
		}
		int c = Pace.EXTRA - scene.left;
		return c < 0 && c >= -WINDOW ? 1 : 0;
	}

	/** Stops the build just short of the end and holds it there; the rise begins again a little short of where it was when it is let go. */
	static boolean hold(ServerPlayerEntity player) {
		if (edge(player) != 1) {
			return false;
		}
		Scene scene = BUSY.get(player);
		scene.edging = true;
		scene.edgeAge = 0;
		scene.granted = false;
		scene.left = Pace.EXTRA + scene.rise + scene.rise / 3;
		scene.risen = false;
		scene.spent = false;
		scene.his.removeAttached(CLIMAX);
		scene.hers.removeAttached(CLIMAX);
		return true;
	}

	/** Lets the end come; after being held back it is the stronger. False where there is none to let. */
	static boolean release(ServerPlayerEntity player) {
		Scene scene = BUSY.get(player);
		if (scene != null && scene.play && scene.edging) {
			scene.edging = false;
			scene.granted = true;
			return true;
		}
		return edge(player) == 1;
	}

	/** An act of {@link HoleActs} with the dancer on the far side of the window, for her build and his size. */
	public static Stage hole(int act, LivingEntity hers, Size size, int ticks) {
		Figure figure = hers instanceof DancerEntity dancer ? Figure.of(dancer.look()) : Figure.of(0);
		return new Stage(HoleActs.him(act), HoleActs.her(act), Place.FRONT, HoleActs.apart(act, figure, size), ticks);
	}

	/**
	 * Starts a scene at the window of a stall panel: the player on his side, the dancer in the closet on the far side, bent
	 * over with her back to him. He is stood where {@link HoleActs#stand} has him before the front face of the panel for
	 * the act, and she where the act has what meets her at what meets him. False if either is already in a scene.
	 */
	static boolean beginHole(ServerPlayerEntity player, DancerEntity dancer, BlockPos panel, Direction front, int ticks, Consumer<Boolean> after) {
		if (busy(player) || busy(dancer) || !player.isAlive() || !dancer.isAlive() || player.isBaby() || dancer.isBaby() || player.getWorld() != dancer.getWorld()
				|| !player.getWorld().getGameRules().getBoolean(Village.ADULT_RULE) || !Arousal.ready(player, dancer)) {
			return false;
		}
		Scene scene = new Scene();
		scene.his = player;
		scene.hers = dancer;
		scene.hole = true;
		scene.face = new Vec3d(panel.getX() + 0.5 + 0.5 * front.getOffsetX(), panel.getY(), panel.getZ() + 0.5 + 0.5 * front.getOffsetZ());
		scene.yaw = front.getOpposite().asRotation();
		scene.at = player.getPos();
		scene.undress = true;
		scene.rooted = true;
		scene.choice = true;
		scene.rest = true;
		scene.hisCostume = half(player);
		scene.hersCostume = half(dancer);
		Stage first = hole(HoleActs.VAGINAL, dancer, Size.of(player), ticks);
		scene.stages = List.of(first, new Stage(first.his(), first.hers(), first.place(), first.apart(), 60));
		scene.after = after;
		arrange(scene);
		player.sendMessage(Text.translatable("message.golfgti.love_hint"), true);
		SCENES.add(scene);
		BUSY.put(player, scene);
		BUSY.put(dancer, scene);
		return true;
	}

	/** Where the player stands for a stage at the hole: along the line from the face of the wall as far as the act has him (before it, so a negative way on). */
	private static Vec3d holeAt(Scene scene, Stage stage) {
		float rad = scene.yaw * MathHelper.RADIANS_PER_DEGREE;
		double stand = HoleActs.stand(stage.his() - HoleActs.HIM);
		return new Vec3d(scene.face.x - MathHelper.sin(rad) * stand, scene.face.y, scene.face.z + MathHelper.cos(rad) * stand);
	}

	/** A bed that is near and free is where they go: the two lie along it, their heads at its head. */
	private static void toBed(Scene scene) {
		if (!(scene.his.getWorld() instanceof ServerWorld world)) {
			return;
		}
		Optional<BlockPos> found = BlockPos.findClosest(scene.his.getBlockPos(), 3, 2, pos -> {
			BlockState state = world.getBlockState(pos);
			return state.getBlock() instanceof BedBlock && !state.get(BedBlock.OCCUPIED) && world.getBlockState(pos.up()).getCollisionShape(world, pos.up()).isEmpty();
		});
		if (found.isEmpty()) {
			return;
		}
		BlockState state = world.getBlockState(found.get());
		Direction facing = state.get(BedBlock.FACING);
		BlockPos foot = state.get(BedBlock.PART) == BedPart.HEAD ? found.get().offset(facing.getOpposite()) : found.get();
		// Their hips where its two halves meet. One lying has its head behind it, so they face its foot
		scene.at = new Vec3d(foot.getX() + 0.5 + 0.5 * facing.getOffsetX(), foot.getY() + 0.5625, foot.getZ() + 0.5 + 0.5 * facing.getOffsetZ());
		scene.yaw = facing.getOpposite().asRotation();
		scene.bed = true;
	}

	/**
	 * The last act, if it is one that brings someone to the end of it, is lengthened by the climax and the time the two
	 * are spent after; the climax is what the rest of it builds to.
	 */
	private static void arrange(Scene scene) {
		scene.finale = -1;
		int last = scene.stages.size() - (scene.rest ? 2 : 1);
		if (!scene.undress || !scene.rooted || last < 0 || climaxers(scene.stages.get(last)) == 0) {
			return;
		}
		List<Stage> all = new ArrayList<>(scene.stages);
		Stage act = all.get(last);
		int base = act.ticks();
		if (!scene.scaled) {
			// How worked up the player is shortens the build, how little lengthens it; once, so the choice of an act does not compound it
			base = Desire.scaled(base, Arousal.of(scene.his, scene.hers));
			scene.scaled = true;
		}
		all.set(last, new Stage(act.his(), act.hers(), act.place(), act.apart(), base + Pace.EXTRA));
		scene.stages = all;
		scene.finale = last;
	}

	/** The act a player in a scene may ask for by its number, for who they are with; null where it is none that applies to them. */
	static Stage act(int position, LivingEntity with, int ticks) {
		return switch (position) {
			case 0 -> oral(with, ticks);
			case 1 -> licking(with, ticks);
			case 2 -> behind(with, ticks);
			case 3 -> astride(ticks);
			case 4 -> missionary(ticks);
			case 5 -> sixtyNine(with, ticks);
			case 6 -> handOnHim(ticks);
			case 7 -> handOnThem(with, ticks);
			case 8 -> waterOnThem(with, ticks);
			case 9 -> waterOnHim(with, ticks);
			default -> null;
		};
	}

	/** The player in a scene asks for one of the positions: the time that was left is spent in it. */
	public static void choose(ServerPlayerEntity player, int position) {
		Scene scene = BUSY.get(player);
		if (position == TIE_POSITION) {
			tie(player, scene);
			return;
		}
		if (Rough.isPosition(position)) {
			Kink.rough(player, Rough.kind(position));
			return;
		}
		// Tied to the cross or the stocks nothing else is asked: they stand there until let go
		if (scene != null && Kink.holdsStill(scene.hers)) {
			player.sendMessage(Text.translatable("message.golfgti.kink_bound_acts"), true);
			return;
		}
		if (Foreplay.isPosition(position) || Toybox.isPosition(position)) {
			extra(player, scene, position);
			return;
		}
		// Only the player's own scene with a grown dancer or villager, and not once the end of it has begun to build
		if (scene == null || scene.hole != HoleActs.position(position) || !scene.choice || scene.his != player || scene.stage < 0 || scene.stage >= scene.stages.size() - 1 || scene.risen
				|| !(scene.hers instanceof DancerEntity || scene.hers instanceof VillagerEntity) || scene.hers.isBaby() || !scene.undress) {
			return;
		}
		if (scene.hers instanceof VillagerEntity villager && !Will.allows(player, villager, position)) {
			return;
		}
		if (!warmEnough(player, scene, position)) {
			return;
		}
		// The time added for the climax is added again to what is chosen, not spent
		int ticks = remaining(scene);
		if (ticks < 20) {
			return;
		}
		Stage rest = scene.stages.get(scene.stages.size() - 1);
		Stage chosen;
		if (position == CAR_POSITION) {
			CarScene.Spot spot = CarScene.find(player, scene.hers);
			if (spot == null) {
				player.sendMessage(Text.translatable("message.golfgti.no_car"), true);
				return;
			}
			chosen = new Stage(BONNET_HIM, BONNET_HER + spot.level(), Place.FRONT, spot.apart(), ticks);
			if (scene.car == null) {
				scene.homeAt = scene.at;
				scene.homeYaw = scene.yaw;
				scene.homeBed = scene.bed;
			} else {
				scene.car.releaseFromScene();
			}
			scene.car = spot.car();
			scene.carAt = spot.car().getPos();
			scene.carYaw = spot.car().getYaw();
			scene.at = spot.at();
			scene.yaw = spot.yaw();
			scene.bed = false;
			// They stand side by side after, hand in hand, and do not lie in the road
			rest = hands(80);
		} else {
			chosen = HoleActs.position(position) ? hole(position - HoleActs.FIRST_POSITION, scene.hers, Size.of(player), ticks) : act(position, scene.hers, ticks);
			if (chosen == null) {
				return;
			}
			if (scene.car != null) {
				leaveCar(scene);
				rest = asleep(100);
			}
		}
		scene.stages = List.of(chosen, rest);
		if (scene.hers instanceof VillagerEntity villager) {
			Will.chose(player, villager, position);
		}
		scene.position = position;
		scene.fore = false;
		scene.toy = Toybox.NONE;
		scene.toyAlong = false;
		scene.swapped = scene.reverse && Toybox.reversible(position);
		arrange(scene);
		scene.stage = -1;
		scene.left = 0;
	}

	/** The time a scene has left for its acts, as an act chosen now may have it; under a second there is none. */
	private static int remaining(Scene scene) {
		int ticks = scene.left;
		for (int i = scene.stage + 1; i < scene.stages.size() - 1; i++) {
			ticks += scene.stages.get(i).ticks();
		}
		if (scene.finale >= scene.stage) {
			ticks -= Pace.EXTRA;
		}
		return scene.play ? Math.min(ticks, PLAY_ACT) : ticks;
	}

	/**
	 * Asked for an act before there has been enough of what comes first: a villager says so once, and the act is not
	 * begun; asked again it is, and they think the less of the player for it. One who has had enough is pleased.
	 */
	private static boolean warmEnough(ServerPlayerEntity player, Scene scene, int position) {
		if (!Foreplay.wanted(position) || !(scene.hers instanceof VillagerEntity villager)) {
			return true;
		}
		int nature = Foreplay.nature(Person.bits(villager));
		switch (Foreplay.answer(nature, scene.warmth, scene.askedWarm)) {
			case ASKS -> {
				scene.askedWarm++;
				villager.playSound(SoundEvents.ENTITY_VILLAGER_NO, 0.8f, villager.getSoundPitch());
				player.sendMessage(Text.translatable("message.golfgti.fore_asks", villager.getDisplayName()), false);
				return false;
			}
			case RUSHED -> {
				if (!scene.rushed) {
					scene.rushed = true;
					Courtship.like(villager, player, -2);
					player.sendMessage(Text.translatable("message.golfgti.fore_rushed", villager.getDisplayName()), true);
				}
			}
			default -> {
				if (!scene.warmed && Foreplay.needs(nature) > 0) {
					scene.warmed = true;
					Will.pleased(villager);
					Courtship.like(villager, player, 1);
				}
			}
		}
		return true;
	}

	/** Foreplay, a toy, a plug, or who leads: asked for at the menu of positions, in the player's own scene with a grown dancer or villager. */
	private static void extra(ServerPlayerEntity player, Scene scene, int position) {
		if (scene == null || scene.hole || scene.solo || !scene.choice || scene.his != player || scene.stage < 0 || scene.stage >= scene.stages.size() - 1 || scene.risen
				|| !(scene.hers instanceof DancerEntity || scene.hers instanceof VillagerEntity) || scene.hers.isBaby() || !scene.undress) {
			return;
		}
		LivingEntity hers = scene.hers;
		int bits = Person.bits(hers);
		Stage now = scene.stages.get(scene.stage);
		switch (position) {
			case Toybox.REVERSE -> {
				if (!(hers instanceof VillagerEntity)) {
					player.sendMessage(Text.translatable("message.golfgti.lead_not", hers.getDisplayName()), true);
					return;
				}
				if (scene.reverse) {
					scene.reverse = false;
					Toys.wear(hers, Toybox.STRAP, false);
					player.sendMessage(Text.translatable("message.golfgti.lead_yours"), true);
					return;
				}
				if (Toybox.taste(bits, Toybox.LEADING) == Taste.REFUSES) {
					hers.playSound(SoundEvents.ENTITY_VILLAGER_NO, 0.8f, hers.getSoundPitch());
					player.sendMessage(Text.translatable("message.golfgti.lead_refused", hers.getDisplayName()), true);
					return;
				}
				boolean strap = Toybox.needsStrap(!male(hers));
				if (strap && !Toys.has(player, Toys.STRAP_ON)) {
					player.sendMessage(Text.translatable("message.golfgti.lead_no_strap"), true);
					return;
				}
				scene.reverse = true;
				Toys.wear(hers, Toybox.STRAP, strap);
				player.sendMessage(Text.translatable("message.golfgti.lead_theirs", hers.getDisplayName()), true);
			}
			case Toybox.PLUG -> {
				boolean on = (hers.getAttachedOrElse(Toys.WORN, 0) & Toybox.PLUGGED) != 0;
				if (!on && !Toys.has(player, Toys.PLUG)) {
					player.sendMessage(Text.translatable("message.golfgti.toy_none"), true);
					return;
				}
				if (!on && !takes(player, hers, Toybox.WORN)) {
					return;
				}
				Toys.wear(hers, Toybox.PLUGGED, !on);
				player.sendMessage(Text.translatable(on ? "message.golfgti.plug_out" : "message.golfgti.plug_in", hers.getDisplayName()), true);
			}
			case Toybox.TOY_ALONG -> {
				if (scene.toyAlong) {
					scene.toyAlong = false;
					player.sendMessage(Text.translatable("message.golfgti.toy_away"), true);
					return;
				}
				int toy = Toys.pick(player);
				if (toy == Toybox.NONE) {
					player.sendMessage(Text.translatable("message.golfgti.toy_none"), true);
					return;
				}
				if (!scene.stripped || now.his() <= HAND_LEFT) {
					player.sendMessage(Text.translatable("message.golfgti.toy_no_act"), true);
					return;
				}
				if (!takes(player, hers, Toybox.USED)) {
					return;
				}
				scene.toyAlong = true;
				scene.toy = toy;
				player.sendMessage(Text.translatable("message.golfgti.toy_along", hers.getDisplayName()), true);
			}
			default -> {
				int ticks = remaining(scene);
				if (ticks < 20) {
					return;
				}
				int toy = Toybox.NONE;
				Stage chosen;
				if (position == Toybox.TOY_ON) {
					toy = Toys.pick(player);
					if (toy == Toybox.NONE) {
						player.sendMessage(Text.translatable("message.golfgti.toy_none"), true);
						return;
					}
					if (!takes(player, hers, Toybox.USED)) {
						return;
					}
					chosen = handOnThem(hers, ticks);
				} else if (position == Foreplay.KISS) {
					chosen = kiss(ticks);
				} else if (position == Foreplay.CARESS) {
					chosen = new Stage(KISS, KISS, Place.FACING, 0.6, ticks);
					if (!scene.stripped) {
						scene.stripped = true;
						strip(scene.his, male(scene.his));
						strip(hers, male(hers));
					}
				} else {
					chosen = new Stage(KNEEL, LYING, Place.SIDE, 0.8, ticks);
				}
				Stage rest = scene.stages.get(scene.stages.size() - 1);
				if (scene.car != null) {
					leaveCar(scene);
					rest = asleep(100);
				}
				scene.stages = List.of(chosen, rest);
				scene.position = position;
				scene.fore = Foreplay.isPosition(position);
				scene.toy = toy;
				scene.toyAlong = false;
				scene.swapped = false;
				arrange(scene);
				scene.stage = -1;
				scene.left = 0;
			}
		}
	}

	/** Whether the other takes a toy or a plug: one who refuses it says so, one who likes it is pleased. */
	private static boolean takes(ServerPlayerEntity player, LivingEntity hers, int what) {
		// A dancer is at her work, and takes what is brought
		int taste = hers instanceof VillagerEntity ? Toybox.taste(Person.bits(hers), what) : Taste.NEUTRAL;
		if (taste == Taste.REFUSES) {
			hers.playSound(SoundEvents.ENTITY_VILLAGER_NO, 0.8f, hers.getSoundPitch());
			player.sendMessage(Text.translatable("message.golfgti.toy_refused", hers.getDisplayName()), true);
			return false;
		}
		if (taste == Taste.LIKES && hers instanceof VillagerEntity villager) {
			Will.pleased(villager);
			Courtship.like(villager, player, 1);
		}
		return true;
	}

	/** A player alone takes a toy to it: what is heard of it. */
	static void buzz(ServerPlayerEntity player, int toy) {
		Scene scene = BUSY.get(player);
		if (scene != null && scene.solo) {
			scene.toy = toy;
		}
	}

	/**
	 * A villager alone on a bed near her, undressed, with a toy: nobody is with her, and nobody who passes takes it
	 * for a scene. False if she cannot begin, or has no free bed by her.
	 */
	static boolean beginAlone(VillagerEntity her, int ticks, int toy, Consumer<Boolean> after) {
		if (busy(her) || !her.isAlive() || her.isBaby() || !her.getWorld().getGameRules().getBoolean(Village.ADULT_RULE)) {
			return false;
		}
		Scene scene = new Scene();
		scene.his = her;
		scene.hers = her;
		scene.at = her.getPos();
		scene.yaw = her.getBodyYaw();
		scene.solo = true;
		scene.undress = true;
		scene.rooted = true;
		scene.after = after;
		scene.toy = toy;
		scene.stages = List.of(new Stage(SPREAD, SPREAD, Place.FRONT, 0, ticks));
		toBed(scene);
		if (!scene.bed) {
			return false;
		}
		SCENES.add(scene);
		BUSY.put(her, scene);
		return true;
	}

	/** On a bed, a dancer or a grown villager of the right temperament may ask the player to be tied to it. */
	private static void asks(Scene scene) {
		if (!scene.bed || !scene.choice) {
			return;
		}
		LivingEntity other = scene.his instanceof ServerPlayerEntity ? scene.hers : scene.his;
		ServerPlayerEntity player = (ServerPlayerEntity) (other == scene.hers ? scene.his : scene.hers);
		int chance = other instanceof DancerEntity ? 30 : other instanceof VillagerEntity ? switch (Onlookers.temperament(Person.bits(other))) {
			case Onlookers.AMUSED -> 35;
			case Onlookers.INDIFFERENT -> 12;
			default -> 0;
		} : 0;
		if (!other.isBaby() && player.getRandom().nextInt(100) < chance) {
			scene.tied = true;
			other.setAttached(TIED, 1);
			player.sendMessage(Text.translatable("message.golfgti.tie_asks", other.getDisplayName()), false);
		}
	}

	/** The player ties the other to the bed or unties them: they lie with their arms over their head. */
	private static void tie(ServerPlayerEntity player, Scene scene) {
		if (scene == null || !scene.choice || scene.his != player || !scene.undress || scene.solo || scene.hers.isBaby()
				|| !(scene.hers instanceof DancerEntity || scene.hers instanceof VillagerEntity)) {
			return;
		}
		if (!scene.bed) {
			player.sendMessage(Text.translatable("message.golfgti.tie_bed"), true);
			return;
		}
		scene.tied = !scene.tied;
		if (scene.tied) {
			scene.hers.setAttached(TIED, 1);
		} else {
			scene.hers.removeAttached(TIED);
		}
		player.sendMessage(Text.translatable(scene.tied ? "message.golfgti.tied" : "message.golfgti.untied", scene.hers.getDisplayName()), true);
	}

	/**
	 * One player alone at a wall, at the hole of a panel: the same act as with a partner standing before him, but the
	 * other is not drawn and nobody sees. False if he cannot begin.
	 */
	static boolean beginSolo(ServerPlayerEntity player, Vec3d at, float yaw, int ticks, Consumer<Boolean> after) {
		if (busy(player) || !player.isAlive() || player.isSpectator() || !player.getWorld().getGameRules().getBoolean(Village.ADULT_RULE) || !Arousal.ready(player)) {
			return false;
		}
		Scene scene = new Scene();
		scene.his = player;
		scene.hers = player;
		scene.at = at;
		scene.yaw = yaw;
		scene.solo = true;
		scene.undress = true;
		scene.rooted = true;
		scene.after = after;
		scene.stages = List.of(new Stage(STAND, KNEEL, Place.FACING, 0.5, ticks));
		arrange(scene);
		SCENES.add(scene);
		BUSY.put(player, scene);
		return true;
	}

	/** The two come away from the car, to where they were: it is let go. */
	private static void leaveCar(Scene scene) {
		if (scene.car != null) {
			scene.car.releaseFromScene();
			scene.car = null;
			scene.at = scene.homeAt;
			scene.yaw = scene.homeYaw;
			scene.bed = scene.homeBed;
		}
	}

	/** Whether the car of a scene is still as the two were put to it: there, whole, empty, and where it was. */
	private static boolean carHolds(Scene scene) {
		dev.golfgti.entity.GolfEntity car = scene.car;
		return !car.isRemoved() && car.isAlive() && car.getWorld() == scene.his.getWorld() && !car.isOverturned() && !car.hasPassengers()
				&& car.getPos().squaredDistanceTo(scene.carAt) < 0.25 && Math.abs(MathHelper.wrapDegrees(car.getYaw() - scene.carYaw)) < 10f;
	}

	/** What a dancer has on, to be put back on her; for the kiss she is down to her skirt. */
	private static int half(LivingEntity body) {
		if (body instanceof DancerEntity dancer) {
			int costume = dancer.costume();
			if (costume < DancerEntity.TOPLESS) {
				dancer.show(dancer.look(), DancerEntity.TOPLESS);
			}
			return costume;
		}
		return -1;
	}

	/** The player bares their skin, as in a scene, for a performance. */
	static void undressPlayer(ServerPlayerEntity player) {
		strip(player, male(player));
	}

	/** And puts their clothes back on; not while a scene has them. */
	static void dressPlayer(ServerPlayerEntity player) {
		if (!busy(player)) {
			player.removeAttached(UNDRESSED);
		}
	}

	/** Has one of the two undress. */
	private static void strip(LivingEntity body, boolean man) {
		if (body instanceof DancerEntity dancer) {
			dancer.show(dancer.look(), DancerEntity.NUDE);
		} else if (body instanceof VillagerEntity) {
			body.setAttached(UNDRESSED, 1);
		} else if (body instanceof PlayerEntity) {
			body.setAttached(UNDRESSED, man ? 1 : 2);
		}
	}

	private static void sound(Scene scene, SoundEvent sound, float volume) {
		sound(scene, sound, volume, 1f);
	}

	private static void sound(Scene scene, SoundEvent sound, float volume, float pitch) {
		scene.his.getWorld().playSound(null, scene.at.x, scene.at.y + 0.8, scene.at.z, sound, SoundCategory.NEUTRAL, volume, pitch * (0.92f + 0.16f * scene.his.getRandom().nextFloat()));
	}

	/** How worked up the two are: nought until the last act begins to build to its end, then up to one. */
	private static float arousal(Scene scene) {
		return scene.risen ? Pace.arousal(scene.age - scene.risingFrom, scene.rise) : 0f;
	}

	/**
	 * What is to be heard of them: kisses, then breath in time with them, a voice now and then, and the bed. As they
	 * build to the end the breath comes closer and louder and the voices more often.
	 */
	private static void sounds(Scene scene, Stage stage) {
		if (stage.his() == ASLEEP) {
			return;
		}
		if (stage.his() == KISS) {
			if (scene.age % 32 == 8) {
				sound(scene, GolfGti.LOVE_KISS, 0.5f);
			}
			return;
		}
		if (scene.toy != Toybox.NONE && scene.age % 40 == 1) {
			sound(scene, GolfGti.TOY_BUZZ, scene.toy == Toybox.WAND ? 0.5f : 0.35f, scene.toy == Toybox.WAND ? 0.8f : 1.1f);
		}
		float worked = arousal(scene);
		int every = 15 - Math.round(8 * worked);
		if (!scene.stripped || scene.age % every != 0) {
			return;
		}
		sound(scene, GolfGti.LOVE_BREATH, 0.45f + 0.4f * worked, 1f + 0.12f * worked);
		if (scene.bed) {
			sound(scene, GolfGti.BED_CREAK, 0.4f + 0.2f * worked);
		}
		if (ActFit.passing(stage.his()) || stage.hers() == STRADDLE_HER || stage.hers() == STRADDLE_HIM) {
			return;
		}
		// Whoever has their mouth full is not the one heard
		boolean hers = stage.hers() != KNEEL && stage.hers() != SIXTY_OVER && stage.hers() != SIXTY_OVER_MAN;
		boolean his = stage.his() != KNEEL_LOW && stage.his() != KNEEL && stage.his() != SIXTY_UNDER && stage.his() != SIXTY_UNDER_BACK;
		int turn = scene.his.getRandom().nextInt(6 - Math.round(3 * worked));
		if (hers && turn < 2) {
			sound(scene, male(second(scene)) ? GolfGti.LOVE_MOAN_M : GolfGti.LOVE_MOAN_F, 0.6f + 0.3f * worked, 1f + 0.1f * worked);
		} else if (his && turn == 2) {
			sound(scene, male(first(scene)) ? GolfGti.LOVE_MOAN_M : GolfGti.LOVE_MOAN_F, 0.5f + 0.3f * worked, 1f + 0.1f * worked);
		}
	}

	/** Where one of the two is and the way it faces: a point of its own, as height, how far before it and how far to its left, is in the world by it. */
	private record Spot(Vec3d at, float yaw) {
		Vec3d of(double[] p) {
			float rad = this.yaw * MathHelper.RADIANS_PER_DEGREE;
			return new Vec3d(this.at.x - MathHelper.sin(rad) * p[1] + MathHelper.cos(rad) * p[2], this.at.y + p[0], this.at.z + MathHelper.cos(rad) * p[1] + MathHelper.sin(rad) * p[2]);
		}
	}

	/** How big a body is drawn, a dancer by her height. */
	private static float drawn(LivingEntity body) {
		return body instanceof DancerEntity dancer ? Figure.of(dancer.look()).height() : size(body);
	}

	private static double[] array(Vec3d v) {
		return new double[] {v.x, v.y, v.z};
	}

	/** The time of the stroke, as the clients keep it. */
	private static float timeOf(ServerWorld world) {
		return world.getTime() % 24000;
	}

	// ---------------------------------------------------------------- water

	/** Bursts of water across an act, and how long each lasts. */
	private static final int BURSTS = 3, BURST = 70;

	/**
	 * One makes water on the other lying: three bursts across the act, each a stream of droplets from the one, in an
	 * arc, onto the chest of the other, with the splash and the sound of it where it lands.
	 */
	private static void water(Scene scene, Stage stage, ServerWorld world, Spot one, Spot other) {
		boolean onThem = ActFit.passing(stage.his());
		LivingEntity giving = onThem ? scene.his : scene.hers;
		LivingEntity taking = onThem ? scene.hers : scene.his;
		Spot from = onThem ? one : other;
		Spot to = onThem ? other : one;
		int into = stage.ticks() - scene.left;
		int length = Math.min(BURST, stage.ticks() / 4);
		int within = -1;
		for (int burst = 0; burst < BURSTS; burst++) {
			int start = stage.ticks() * (2 * burst + 1) / (2 * BURSTS) - length / 2;
			if (into >= start && into < start + length) {
				within = into - start;
			}
		}
		if (within < 0) {
			return;
		}
		Vec3d at = from.of(ActFit.spout(onThem ? stage.his() : stage.hers(), subject(giving)));
		Vec3d goal = to.of(ActFit.lyingChest(subject(taking)));
		net.minecraft.util.math.random.Random random = giving.getRandom();
		for (int i = 0; i < 2; i++) {
			Vec3d aim = goal.add((random.nextDouble() - 0.5) * 0.12, 0, (random.nextDouble() - 0.5) * 0.12);
			double[] v = Stream.launch(array(at), array(aim), Stream.FLIGHT);
			world.spawnParticles(GolfGti.STREAM, at.x, at.y, at.z, 0, v[0], v[1], v[2], 1.0);
		}
		if (within % 3 == 0) {
			world.spawnParticles(ParticleTypes.SPLASH, goal.x, goal.y + 0.02, goal.z, 3, 0.07, 0.0, 0.07, 0.0);
			world.spawnParticles(GolfGti.STREAM, goal.x, goal.y + 0.02, goal.z, 0, (random.nextDouble() - 0.5) * 0.08, 0.07 + random.nextDouble() * 0.04, (random.nextDouble() - 0.5) * 0.08, 1.0);
		}
		if (within == 0) {
			world.playSound(null, at.x, at.y, at.z, SoundEvents.ENTITY_PLAYER_SPLASH, SoundCategory.NEUTRAL, 0.3f, 1.4f);
		}
		if (within % 4 == 0) {
			world.playSound(null, goal.x, goal.y, goal.z, SoundEvents.BLOCK_POINTED_DRIPSTONE_DRIP_WATER, SoundCategory.NEUTRAL, 0.6f, 0.9f + 0.2f * random.nextFloat());
		}
	}

	// ---------------------------------------------------------------- the climax

	/** The ticks in the climax of a man's spurts, counted from where it begins. */
	private static final int[] SPURTS = {4, 15, 27, 39, 50};

	/** Where what a man spills lands, on the other as they are in the position: the mouth of one at his sex, the belly of one over or under him, the back of one on all fours. */
	private static double[] landing(int pose, float scale) {
		float[] rig = FolkPose.rig(pose, 0f, scale);
		if (CarActs.her(pose)) {
			return FolkActs.back(rig, scale);
		}
		if (HoleActs.hers(pose)) {
			// Bent over at a window: what he spills falls on the small of her back, as her build has it
			Figure figure = Figure.nearest(scale);
			return DancerRig.point(DancerPose.joints(pose, 0f, figure), figure, DancerRig.HIPS, 0, -2.5, 2);
		}
		return switch (pose) {
			case KNEEL, SIXTY_OVER, SIXTY_OVER_MAN, SIXTY_UNDER, SIXTY_UNDER_BACK -> FolkPose.mouth(rig, scale);
			case BENT -> FolkActs.back(rig, scale);
			default -> FolkActs.belly(rig, scale);
		};
	}

	/**
	 * The last act builds to its end: from the tick the rise begins it is told to both, so that both figures and every
	 * client quicken and deepen together, and then whoever the act is for climaxes.
	 */
	private static void building(Scene scene, Stage stage, ServerWorld world, Spot one, Spot other) {
		int base = stage.ticks() - Pace.EXTRA;
		int rise = Pace.riseFor(base);
		int tau = stage.ticks() - scene.left - (base - rise);
		if (tau < 0) {
			return;
		}
		int who = climaxers(stage);
		if (!scene.risen) {
			scene.risen = true;
			scene.rise = rise;
			scene.risingFrom = scene.age;
			first(scene).setAttached(CLIMAX, Pace.code(world.getTime(), rise, (who & Pace.HIS) != 0, (who & Pace.HERS) != 0));
			if (!scene.solo) {
				second(scene).setAttached(CLIMAX, Pace.code(world.getTime(), rise, (who & Pace.HERS) != 0, (who & Pace.HIS) != 0));
			}
		}
		int c = tau - rise;
		if (c < 0 || c >= Pace.CLIMAX) {
			return;
		}
		if (!scene.spent && c >= 2) {
			scene.spent = true;
			if ((who & Pace.HIS) != 0) {
				Arousal.climax(first(scene));
			}
			if ((who & Pace.HERS) != 0 && !scene.solo) {
				Arousal.climax(second(scene));
			}
		}
		float stroke = Pace.stroke(timeOf(world), tau, rise);
		for (int side = 0; side < 2; side++) {
			if ((who & (side == 0 ? Pace.HIS : Pace.HERS)) == 0) {
				continue;
			}
			LivingEntity body = side == 0 ? first(scene) : second(scene);
			LivingEntity with = side == 0 ? second(scene) : first(scene);
			Spot spot = side == 0 ? one : other;
			Spot beside = side == 0 ? other : one;
			boolean man = male(body);
			if (c == 2 || c == 22 || c == 42 || scene.granted && (c == 12 || c == 32 || c == 52)) {
				sound(scene, man ? GolfGti.LOVE_MOAN_M : GolfGti.LOVE_MOAN_F, (c == 2 ? 1.0f : 0.8f) + (scene.granted ? 0.5f : 0f), 1.1f);
			}
			if (c == 2 || c == 32 || scene.granted && c % 10 == 2) {
				world.spawnParticles(ParticleTypes.HEART, scene.at.x, scene.at.y + 1.9, scene.at.z, scene.granted ? 10 : 4, 0.35, 0.15, 0.35, 0.0);
			}
			if (!man || scene.solo || Arrays.binarySearch(SPURTS, c) < 0) {
				continue;
			}
			int pose = side == 0 ? stage.his() : stage.hers();
			int theirs = side == 0 ? stage.hers() : stage.his();
			Vec3d tip = spot.of(ActFit.tip(pose, stroke, size(body), Size.of(body)));
			Vec3d goal = beside.of(landing(theirs, drawn(with)));
			net.minecraft.util.math.random.Random random = body.getRandom();
			for (int i = 0; i < 6; i++) {
				Vec3d aim = goal.add((random.nextDouble() - 0.5) * 0.08, (random.nextDouble() - 0.5) * 0.06, (random.nextDouble() - 0.5) * 0.08);
				double[] v = Stream.launch(array(tip), array(aim), Stream.FLIGHT);
				world.spawnParticles(GolfGti.SPURT, tip.x, tip.y, tip.z, 0, v[0], v[1], v[2], 1.0);
			}
		}
	}

	private static void dress(LivingEntity body, int costume) {
		if (body instanceof DancerEntity dancer && costume >= 0) {
			dancer.show(dancer.look(), costume);
		}
		body.removeAttached(UNDRESSED);
	}

	private static void tick(MinecraftServer server) {
		for (Scene scene : new ArrayList<>(SCENES)) {
			run(scene);
		}
	}

	private static void run(Scene scene) {
		LivingEntity his = scene.his;
		LivingEntity hers = scene.hers;
		if (!his.isAlive() || !hers.isAlive() || his.isRemoved() || hers.isRemoved() || his.getWorld() != hers.getWorld()
				|| his.squaredDistanceTo(hers) > 36 || scene.age > 20 && (his.isSneaking() || hers.isSneaking())
				|| Holdup.cowed(his) || Holdup.cowed(hers)) {
			// Broken off while they lie together after, it was had whole
			end(scene, scene.rest && scene.stage == scene.stages.size() - 1);
			return;
		}
		if (scene.car != null) {
			if (!carHolds(scene)) {
				end(scene, false);
				return;
			}
			scene.car.holdForScene();
		}
		scene.age++;
		if (scene.age % 20 == 0 && scene.stripped && !scene.risen) {
			// The way to it warms them
			Arousal.add(his, 2);
			Arousal.add(hers, 2);
		}
		if (scene.stage >= 0 && scene.stage < scene.stages.size() - 1 && (scene.fore || scene.stages.get(scene.stage).his() <= HAND_LEFT)) {
			scene.warmth++;
			if (scene.fore && scene.age % 20 == 0) {
				Arousal.add(his, Foreplay.gain(scene.position));
			}
		}
		if (scene.age % 20 == 0 && !scene.risen && (scene.toy != Toybox.NONE || (hers.getAttachedOrElse(Toys.WORN, 0) & Toybox.PLUGGED) != 0)) {
			Arousal.add(his, 1);
		}
		boolean entered = false;
		if (scene.edging && ++scene.edgeAge > EDGE_MAX) {
			scene.edging = false;
			scene.granted = true;
		}
		if (scene.stage < 0 || (scene.edging ? scene.left <= 0 : --scene.left <= 0)) {
			if (++scene.stage >= scene.stages.size()) {
				end(scene, true);
				return;
			}
			Stage stage = scene.stages.get(scene.stage);
			scene.left = stage.ticks();
			boolean turned = stage.place() == Place.FACING || stage.place() == Place.OVER;
			// A player may ask for a position until the two lie down after
			boolean pick = scene.choice && scene.stage < scene.stages.size() - 1;
			if (scene.undress && !scene.stripped && stage.his() > HAND_LEFT) {
				scene.stripped = true;
				strip(his, male(his));
				strip(hers, male(hers));
			}
			LivingEntity one = first(scene);
			LivingEntity other = second(scene);
			pose(one, stage.his(), scene.rooted, stage.place() == Place.UNDER ? scene.yaw + 180f : scene.yaw, pick, !male(other));
			if (!scene.solo) {
				pose(other, stage.hers(), scene.rooted, turned ? scene.yaw + 180f : scene.yaw, pick, !male(one));
			}
			// Each act has its own end to build to
			scene.risen = false;
			scene.spent = false;
			his.removeAttached(CLIMAX);
			hers.removeAttached(CLIMAX);
			entered = true;
			scene.hisFrom = one.getPos();
			scene.hersFrom = other.getPos();
			scene.moved = 0;
		}
		if (!scene.rooted) {
			return;
		}
		Stage stage = scene.stages.get(scene.stage);
		if (scene.hole && entered) {
			scene.at = holeAt(scene, stage);
		}
		float yaw = scene.yaw;
		float rad = yaw * MathHelper.RADIANS_PER_DEGREE;
		Vec3d ahead = new Vec3d(-MathHelper.sin(rad), 0, MathHelper.cos(rad));
		Vec3d right = new Vec3d(-MathHelper.cos(rad), 0, -MathHelper.sin(rad));
		boolean low = lying(stage.his()) || lying(stage.hers());
		boolean under = stage.place() == Place.UNDER;
		boolean turned = stage.place() == Place.FACING || stage.place() == Place.OVER;
		// Two facing each other from far off share the room between them, so that on a bed neither is out over its end
		Vec3d first = switch (stage.place()) {
			case SIDE -> scene.at.subtract(right.multiply(stage.apart() / 2));
			case FACING -> scene.at.subtract(ahead.multiply(Math.max(0, stage.apart() - 0.6) / 2));
			default -> scene.at;
		};
		scene.moved++;
		float hisYaw = under ? yaw + 180f : yaw;
		float hersYaw = turned ? yaw + 180f : yaw;
		LivingEntity lead = first(scene);
		LivingEntity led = second(scene);
		hold(lead, eased(scene, lead, scene.hisFrom, first), hisYaw, entered, low);
		Vec3d second = switch (stage.place()) {
			case FACING -> first.add(ahead.multiply(stage.apart()));
			case FRONT -> scene.at.add(ahead.multiply(stage.apart()));
			case OVER, UNDER -> scene.at;
			default -> scene.at.add(right.multiply(stage.apart() / 2));
		};
		if (!scene.solo) {
			hold(led, eased(scene, led, scene.hersFrom, second), hersYaw, entered, low);
		}
		if (scene.glanceAt != null && scene.age < scene.glanceUntil && his instanceof VillagerEntity) {
			float toward = (float) (MathHelper.atan2(scene.glanceAt.z - his.getZ(), scene.glanceAt.x - his.getX()) * MathHelper.DEGREES_PER_RADIAN) - 90f;
			his.setHeadYaw(toward);
		}
		if (scene.age % 25 == 0 && stage.his() != ASLEEP && his.getWorld() instanceof ServerWorld world) {
			world.spawnParticles(ParticleTypes.HEART, scene.at.x, scene.at.y + 2.0, scene.at.z, 1, 0.3, 0.15, 0.3, 0.0);
		}
		if (his.getWorld() instanceof ServerWorld world && scene.stripped) {
			Spot one = new Spot(first, hisYaw);
			Spot other = new Spot(second, hersYaw);
			if (ActFit.passing(stage.his()) || stage.hers() == STRADDLE_HER || stage.hers() == STRADDLE_HIM) {
				water(scene, stage, world, one, other);
			} else if (scene.stage == scene.finale) {
				building(scene, stage, world, one, other);
			}
		}
		sounds(scene, stage);
		talk(scene, stage);
	}

	/** What the other says to a player as it goes on: by what they are at, and how they take it. Not through a gag. */
	private static void talk(Scene scene, Stage stage) {
		if (scene.solo || !scene.undress || !(scene.his instanceof ServerPlayerEntity player) || !(scene.hers instanceof DancerEntity || scene.hers instanceof VillagerEntity)
				|| Kink.gagged(scene.hers)) {
			return;
		}
		boolean resting = stage.his() == ASLEEP;
		if (resting ? scene.afterSaid || scene.left != stage.ticks() - 30 : !Talk.due(scene.age)) {
			return;
		}
		scene.afterSaid |= resting;
		int bits = Person.bits(scene.hers);
		boolean liked = scene.position >= 0 && scene.position < Taste.ACTS && Taste.of(bits, scene.position) == Taste.LIKES;
		Talk.Mood mood = Talk.mood(resting, scene.risen, scene.fore || stage.his() <= HAND_LEFT, scene.rushed && scene.said < 2, swapped(scene),
				scene.toy != Toybox.NONE, liked);
		player.sendMessage(Text.translatable(Talk.key(mood, bits, scene.said++), scene.hers.getDisplayName()), false);
	}

	/** The ticks the two take to go from the places of one stage to those of the next. */
	private static final int SETTLE = 10;

	/** Where one is on its way to its place: a player is put there at once, as is anyone who is far from it. */
	private static Vec3d eased(Scene scene, LivingEntity body, Vec3d from, Vec3d to) {
		if (body instanceof ServerPlayerEntity || from == null || scene.moved >= SETTLE || from.squaredDistanceTo(to) > 4.0) {
			return to;
		}
		double t = (double) scene.moved / SETTLE;
		return from.add(to.subtract(from).multiply(t * t * (3 - 2 * t)));
	}

	public static boolean lying(int pose) {
		return pose == LYING || pose == ASLEEP || pose == ASTRIDE || pose == OVER || pose == SPREAD || pose == SIXTY_UNDER || pose == SIXTY_UNDER_BACK;
	}

	/** Keeps one of the two where the stage has it. A player is put there once and then kept from walking off. */
	private static void hold(LivingEntity body, Vec3d at, float yaw, boolean entered, boolean low) {
		if (body instanceof ServerPlayerEntity player) {
			if (entered) {
				// Looking across the two of them, so that the camera behind has both side on, and low enough to stay under a ceiling
				player.teleport(player.getServerWorld(), at.x, at.y, at.z, yaw + 90f, low ? 18f : 14f);
			} else if (player.squaredDistanceTo(at) > 0.6 * 0.6) {
				player.teleport(player.getServerWorld(), at.x, at.y, at.z, player.getYaw(), player.getPitch());
			}
			if (entered || player.age % 5 == 0) {
				player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 12, 10, false, false, false));
			}
			return;
		}
		body.refreshPositionAndAngles(at.x, at.y, at.z, yaw, 0f);
		body.setBodyYaw(yaw);
		body.setHeadYaw(yaw);
		body.setVelocity(Vec3d.ZERO);
		if (body instanceof MobEntity mob) {
			mob.getNavigation().stop();
		}
		if (body instanceof VillagerEntity villager) {
			villager.getBrain().forget(MemoryModuleType.WALK_TARGET);
		}
	}

	private static void end(Scene scene, boolean whole) {
		if (scene.car != null) {
			scene.car.releaseFromScene();
			scene.car = null;
		}
		SCENES.remove(scene);
		BUSY.remove(scene.his);
		BUSY.remove(scene.hers);
		scene.his.removeAttached(POSE);
		scene.his.removeAttached(CLIMAX);
		scene.hers.removeAttached(CLIMAX);
		scene.hers.removeAttached(POSE);
		scene.his.removeAttached(TIED);
		scene.hers.removeAttached(TIED);
		scene.his.removeAttached(Toys.WORN);
		scene.hers.removeAttached(Toys.WORN);
		Kink.sceneEnded(scene.his, scene.hers);
		if (scene.undress) {
			dress(scene.his, scene.hisCostume);
			dress(scene.hers, scene.hersCostume);
		}
		// Left one inside the other, a step apart
		LivingEntity moved = scene.hers instanceof ServerPlayerEntity ? scene.his : scene.hers;
		if (scene.rooted && !scene.solo && !(moved instanceof ServerPlayerEntity) && scene.his.isAlive() && scene.hers.isAlive()
				&& scene.his.squaredDistanceTo(scene.hers) < 0.8 * 0.8) {
			LivingEntity other = moved == scene.his ? scene.hers : scene.his;
			float rad = scene.yaw * MathHelper.RADIANS_PER_DEGREE;
			Vec3d apart = new Vec3d(moved.getX() - other.getX(), 0, moved.getZ() - other.getZ());
			Vec3d way = apart.lengthSquared() < 0.01 ? new Vec3d(-MathHelper.cos(rad), 0, -MathHelper.sin(rad)) : apart.normalize();
			Vec3d step = way.multiply(1.0 - apart.length());
			if (moved.getWorld().isSpaceEmpty(moved, moved.getBoundingBox().offset(step))) {
				moved.refreshPositionAndAngles(moved.getX() + step.x, moved.getY(), moved.getZ() + step.z, moved.getYaw(), 0f);
			}
		}
		int last = scene.stages.size() - 1;
		lastRest = !scene.rest ? 0 : scene.stage > last ? Integer.MAX_VALUE : scene.stage == last ? scene.stages.get(last).ticks() - scene.left : 0;
		if (scene.after != null) {
			scene.after.accept(whole);
		}
		Filming.sceneEnded(scene.his, scene.hers, scene.undress && scene.rooted && scene.stripped, whole || lastRest >= 60, scene.age);
		Will.ended(scene.his, scene.hers, scene.undress && scene.rooted, whole, scene.spent, lastRest);
	}
}
